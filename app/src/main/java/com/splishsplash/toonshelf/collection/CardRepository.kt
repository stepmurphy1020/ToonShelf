package com.splishsplash.toonshelf.collection

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.splishsplash.toonshelf.ToonShelfApp
import com.splishsplash.toonshelf.data.Binder
import com.splishsplash.toonshelf.data.BinderKind
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.PricePoint
import com.splishsplash.toonshelf.data.ValuePoint
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.ToonDatabase
import com.splishsplash.toonshelf.online.Http
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.TimeUnit

/** A database result turned into a card for your collection. Prices are per copy, USD. */
fun CardResult.toCard(finish: CardFinish, now: Long = System.currentTimeMillis()): Card {
    val price = priceFor(finish)
    return Card(
        game = game, name = name, setName = setName, setCode = setCode, number = number, rarity = rarity,
        setTotal = setTotal, imageUrl = imageUrl, imageUri = imageUrl, sourceId = sourceId, finish = finish,
        language = if (sourceId.startsWith(JapaneseCards.PREFIX)) "Japanese" else null,
        marketPrice = price, priceAtAdd = price, priceUpdatedAt = if (price != null) now else null,
        year = year, addedAt = now, updatedAt = now,
    )
}

/** Picks the database result for an imported card: same number (and set when known), else same name. */
fun bestMatch(card: Card, results: List<CardResult>): CardResult? {
    fun n(s: String?) = s?.lowercase()?.filter { it.isLetterOrDigit() }?.trimStart('0').orEmpty()
    val byNumber = if (card.number.isNullOrBlank()) results else results.filter { n(it.number) == n(card.number) }
    val bySet = byNumber.filter { r ->
        (card.setCode != null && n(r.setCode) == n(card.setCode)) ||
            (card.setName != null && r.setName?.equals(card.setName, ignoreCase = true) == true)
    }
    val pool = bySet.ifEmpty { if (card.setCode == null && card.setName == null) byNumber else emptyList() }
        .ifEmpty { if (card.number.isNullOrBlank() && card.setName == null) byNumber else emptyList() }
    return pool.firstOrNull { it.name.equals(card.name, ignoreCase = true) } ?: pool.firstOrNull()
}

/** What the scanner found, for the Add card screen to open with. */
sealed interface PendingScan {
    /** A printing tapped in the scanner's results. */
    data class Pick(val result: CardResult) : PendingScan
    /** A pre-filled card (PSA slab, or what was read off a card with no database). */
    data class Draft(val card: Card) : PendingScan
    /** No match picked: open the search with this text. */
    data class Query(val game: CardGame, val text: String, val japanese: Boolean = false) : PendingScan
}

data class LinkProgress(val running: Boolean = false, val done: Int = 0, val total: Int = 0, val matched: Int = 0, val message: String? = null)

class CardRepository(
    private val context: Context,
    private val db: ToonDatabase,
    private val scope: CoroutineScope,
    private val onChanged: () -> Unit,
) {
    private val dao = db.cards()
    private val imageDir = File(context.filesDir, "cards").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("cards", Context.MODE_PRIVATE)

    val cards: Flow<List<Card>> = dao.observeAll()
    val binders: Flow<List<Binder>> = dao.observeBinders()
    fun observe(id: Long): Flow<Card?> = dao.observe(id)
    suspend fun get(id: Long) = dao.get(id)
    suspend fun getAll() = dao.getAll()
    suspend fun getBinders() = dao.getBinders()

    // ------------------------------------------------------------------ sources

    val onePiece = object : OnePieceCatalog {
        private val file = File(imageDir, "onepiece-catalog-2.json") // -2: now with TCGplayer's newer sets
        @Volatile private var cached: List<CardResult>? = null

        override fun cards(refreshIfStale: Boolean): List<CardResult> {
            val stale = !file.exists() || System.currentTimeMillis() - file.lastModified() > TimeUnit.DAYS.toMillis(7)
            if (refreshIfStale && stale) runCatching { download() }
            cached?.let { if (!(refreshIfStale && stale)) return it }
            return (if (file.exists()) OnePieceCards.parse(file.readText(Charsets.UTF_8)) else emptyList()).also { cached = it }
        }

        /**
         * Sets, starter decks and promos from the OPTCG API, joined into one list, plus TCGplayer's
         * cards for sets the OPTCG API doesn't have yet. When the OPTCG API is down, TCGplayer's
         * catalogue stands in for all of it.
         */
        private fun download() {
            val parts = listOf("allSetCards", "allSTCards", "allPromoCards").mapNotNull { p ->
                runCatching { Http.fetch("OPTCG API", "https://optcgapi.com/api/$p/") }.getOrNull()
                    ?.trim()?.takeIf { it.startsWith("[") }?.removePrefix("[")?.removeSuffix("]")?.takeIf { it.isNotBlank() }
            }
            val have = if (parts.isEmpty()) emptySet() else runCatching {
                OnePieceCards.parse("[" + parts.joinToString(",") + "]").mapNotNull { it.number?.let(OnePieceTcg::prefixOf) }.toSet()
            }.getOrDefault(emptySet())
            val extra = runCatching { OnePieceTcg.fetch(have, all = parts.isEmpty()) }.getOrDefault(emptyList()).map { it.toString() }
            if (parts.isEmpty() && extra.isEmpty()) throw IOException("No One Piece card list could be downloaded")
            file.writeText("[" + (parts + extra).joinToString(",") + "]", Charsets.UTF_8)
            cached = null
        }
    }

    init { TcgCsv.cacheDir = context.cacheDir }

    val sources: Map<CardGame, CardSource> = listOf(PokemonCards(), ScryfallCards(), YgoCards(), OnePieceCards(onePiece)).associateBy { it.game }
    private val pacing = sources.keys.associateWith { Mutex() to LongArray(1) }

    /** Looks cards up by the database's own ids (e.g. Pokémon TCG API ids read from a Dex profile). */
    suspend fun lookupIds(game: CardGame, ids: List<String>): Map<String, CardResult> =
        if (ids.isEmpty()) emptyMap() else paced(game) { sources.getValue(game).lookup(ids) }

    private suspend fun <T> paced(game: CardGame, block: () -> T): T {
        val (m, last) = pacing.getValue(game)
        val gap = sources.getValue(game).minIntervalMs
        return m.withLock {
            val wait = last[0] + gap - System.currentTimeMillis()
            if (wait > 0) delay(wait)
            try { withContext(Dispatchers.IO) { block() } } finally { last[0] = System.currentTimeMillis() }
        }
    }

    /**
     * The Japanese printings of [card] (an English Pokémon card): Japanese cards of the same
     * Pokémon whose English name matches, every word. Falls back to all of that Pokémon's cards.
     */
    suspend fun japaneseVersions(card: Card): List<CardResult> {
        val all = searchJapanese(card.name)
        val want = CardWords.words(card.name).sorted()
        val same = all.filter { CardWords.words(it.name).sorted() == want }
        return same.ifEmpty { all.filter { CardWords.matches(card.name, it.name) } }.ifEmpty { all }
    }

    /** Japanese Pokémon cards by their English (or Japanese) name. */
    suspend fun searchJapanese(text: String): List<CardResult> = withContext(Dispatchers.IO) {
        if (JapaneseCards.names.isEmpty()) runCatching {
            JapaneseCards.loadNames(context.assets.open("pokemon-ja.tsv").bufferedReader(Charsets.UTF_8).use { it.readText() })
        }
        JapaneseCards.search(text)
    }

    suspend fun search(game: CardGame, text: String): List<CardResult> {
        val src = sources[game] ?: return emptyList()
        return paced(game) { src.search(text) }
    }

    // ------------------------------------------------------------------ saving

    /** Adds a card: downloads its image once for sites that ask for that, and fills the set size. */
    suspend fun add(card: Card): Long {
        val now = System.currentTimeMillis()
        val withImage = localizeImage(card)
        val withTotal = if (withImage.setTotal == null) withImage.copy(setTotal = setTotal(withImage)) else withImage
        val id = dao.insert(withTotal.copy(id = 0, addedAt = if (card.addedAt > 0) card.addedAt else now, updatedAt = now))
        onChanged()
        return id
    }

    /** [c] with TCGplayer's sharp scan when its own picture is missing or small (Pokémon only). */
    private suspend fun sharpen(card: Card): Card {
        val c = TcgCsv.cleanName(card)
        if (!TcgCsv.wantsSharperImage(c)) return c
        val product = withContext(Dispatchers.IO) { runCatching { TcgCsv.find(c) }.getOrNull() } ?: return c
        return TcgCsv.withImage(c, product)
    }

    /** Swaps a card's small picture for TCGplayer's sharp scan, if it has one. Returns the updated card, or null when nothing changed. */
    suspend fun sharperImage(card: Card): Card? {
        val better = sharpen(card)
        if (better == card) return null
        update(better)
        return better
    }

    suspend fun update(card: Card) {
        val old = dao.get(card.id)
        dao.update(card.copy(updatedAt = System.currentTimeMillis()))
        if (old != null && old.imageUri != card.imageUri) deleteLocal(old.imageUri)
        onChanged()
    }

    suspend fun delete(card: Card) {
        dao.delete(card)
        db.prices().forget(card.id)
        deleteLocal(card.imageUri)
        onChanged()
    }

    /** Saves several changed cards at once (bulk move, trade, wishlist). */
    suspend fun updateMany(cards: List<Card>) {
        if (cards.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.updateAll(cards.map { it.copy(updatedAt = now) })
        onChanged()
    }

    /** Deletes several cards, with their price history and saved photos. */
    suspend fun deleteMany(cards: List<Card>) {
        if (cards.isEmpty()) return
        db.withTransaction { cards.forEach { dao.delete(it); db.prices().forget(it.id) } }
        cards.forEach { deleteLocal(it.imageUri) }
        onChanged()
    }

    /** A smart folder for every card of one name (made once; asking again opens the same one). */
    suspend fun smartFolderFor(game: CardGame, name: String): Long {
        val rule = SmartRule(game = game, name = name)
        dao.getBinders().firstOrNull { it.kind == BinderKind.SMART && SmartRule.decode(it.rule).let { r -> r.game == game && r.name.equals(name, ignoreCase = true) && !r.wishlist } }
            ?.let { return it.id }
        return addFolder(Binder(name = name, kind = BinderKind.SMART, rule = rule.encode(), color = (0..7).random()))
    }

    suspend fun addBinder(name: String, color: Int): Long = addFolder(Binder(name = name, color = color))

    /** A new binder, smart folder or group, placed after the others. */
    suspend fun addFolder(b: Binder): Long {
        val all = dao.getBinders()
        val id = dao.insertBinder(b.copy(id = 0, name = b.name.trim(), sortOrder = (all.maxOfOrNull { it.sortOrder } ?: 0) + 1, createdAt = System.currentTimeMillis()))
        onChanged()
        return id
    }

    /**
     * Moves cards imported from Dex earlier into the binder named after their Dex folder (made if
     * needed). [moves] are Dex card id to folder name; a card is found by its database id or the
     * "From Dex (id)" note. Returns how many cards moved.
     */
    suspend fun moveDexCards(moves: List<Pair<String, String>>): Int {
        if (moves.isEmpty()) return 0
        val binders = dao.getBinders().filter { it.kind == BinderKind.BINDER }.associateBy { it.name.lowercase() }.toMutableMap()
        val moved = HashSet<Long>()
        for ((cardId, folder) in moves) {
            val target = binders[folder.lowercase()] ?: run {
                val id = dao.insertBinder(Binder(name = folder.trim(), sortOrder = (binders.values.maxOfOrNull { it.sortOrder } ?: 0) + 1, createdAt = System.currentTimeMillis()))
                Binder(id = id, name = folder.trim()).also { binders[folder.lowercase()] = it }
            }
            val card = dao.getAll().firstOrNull { c ->
                !c.wishlist && c.id !in moved && c.binderId != target.id && (c.sourceId == cardId || c.notes.contains("From Dex ($cardId)"))
            } ?: continue
            dao.update(card.copy(binderId = target.id, slot = null))
            moved += card.id
        }
        if (moved.isNotEmpty()) onChanged()
        return moved.size
    }

    /** Saves where cards sit in their binder's pages. */
    suspend fun saveSlots(cards: List<Card>) {
        if (cards.isEmpty()) return
        dao.updateAll(cards)
        onChanged()
    }

    suspend fun updateBinder(b: Binder) { dao.updateBinder(b); onChanged() }

    /** Removes the folder. A binder's cards stay in the collection with no binder; a group's folders move to the top level. */
    suspend fun deleteBinder(b: Binder) {
        db.withTransaction { dao.unbind(b.id); dao.ungroup(b.id); dao.deleteBinder(b) }
        onChanged()
    }

    /** Imported cards: binders are created (or reused) by name; then they're matched to the databases. */
    suspend fun importDrafts(drafts: List<CardDraft>): Int {
        val inserted = db.withTransaction {
            val byName = dao.getBinders().filter { it.kind == BinderKind.BINDER }.associateBy { it.name.lowercase() }.toMutableMap()
            var order = (byName.values.maxOfOrNull { it.sortOrder } ?: 0)
            val cards = drafts.map { d ->
                val binderId = d.binderName?.takeIf { it.isNotBlank() }?.let { n ->
                    byName[n.lowercase()]?.id ?: dao.insertBinder(
                        Binder(name = n.trim(), color = byName.size % 8, sortOrder = ++order, createdAt = System.currentTimeMillis())
                    ).also { id -> byName[n.lowercase()] = Binder(id, n.trim()) }
                }
                d.card.copy(id = 0, binderId = binderId)
            }
            dao.insertAll(cards).size
        }
        onChanged()
        linkInBackground()
        return inserted
    }

    /** Restores cards and binders from a ToonShelf backup, skipping ones already here. */
    suspend fun restore(cards: List<Card>, binders: List<Binder>): Int {
        val added = db.withTransaction {
            val existingBinders = dao.getBinders().associateBy { it.kind.name + "|" + it.name.lowercase() }.toMutableMap()
            val binderMap = HashMap<Long, Long>()
            val inserted = ArrayList<Binder>()
            for (b in binders) {
                val key = b.kind.name + "|" + b.name.lowercase()
                val id = existingBinders[key]?.id ?: dao.insertBinder(b.copy(id = 0, parentId = null, coverCardId = null)).also {
                    val nb = b.copy(id = it)
                    existingBinders[key] = nb
                    inserted += nb
                }
                binderMap[b.id] = id
            }
            // Groups are re-linked once every folder has its new id.
            for (b in inserted) {
                val parent = b.parentId?.let(binderMap::get)
                if (parent != null) dao.updateBinder(b.copy(parentId = parent, coverCardId = null))
            }
            val have = dao.getAll().map { identity(it) }.toHashSet()
            val fresh = cards.map { it.copy(id = 0, binderId = it.binderId?.let(binderMap::get)) }.filter { identity(it) !in have }
            dao.insertAll(fresh).size
        }
        onChanged()
        return added
    }

    private fun identity(c: Card) = listOf(c.game, c.sourceId ?: (c.name.lowercase() + "|" + c.number), c.finish, c.condition, c.grader, c.grade, c.certNumber, c.binderId, c.wishlist).joinToString("|")

    /** Saves your own photo of a card into app storage. */
    suspend fun copyPhoto(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(imageDir, "photo-" + UUID.randomUUID() + ".jpg")
            context.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { i.copyTo(it) } }
            f.absolutePath
        }.getOrNull()
    }

    /** A file for the camera to write a new photo into, and its content Uri. */
    fun newPhotoTarget(): Pair<File, Uri> {
        val f = File(File(context.cacheDir, "shared").apply { mkdirs() }, "card-" + UUID.randomUUID() + ".jpg")
        return f to androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", f)
    }

    fun discardPhoto(path: String?) = deleteLocal(path)

    private fun deleteLocal(path: String?) {
        if (path != null && path.startsWith(imageDir.absolutePath) && !path.endsWith(".json")) runCatching { File(path).delete() }
    }

    /** YGOPRODeck asks apps to download images rather than keep loading them; One Piece likewise, to go easy on a small site. */
    private suspend fun localizeImage(card: Card): Card {
        val url = card.imageUrl ?: return card
        if (card.imageUri != null && card.imageUri != url) return card
        if (card.game != CardGame.YUGIOH && card.game != CardGame.ONE_PIECE) return card
        val path = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000; readTimeout = 20_000; setRequestProperty("User-Agent", Http.USER_AGENT)
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val f = File(imageDir, UUID.randomUUID().toString() + ".jpg")
                    conn.inputStream.use { i -> f.outputStream().use { i.copyTo(it) } }
                    f.absolutePath
                } finally { conn.disconnect() }
            }.getOrNull()
        }
        return if (path != null) card.copy(imageUri = path) else card
    }

    /** Cards in a set, for completion. Cached per set; a missing answer just leaves completion unknown. */
    private suspend fun setTotal(card: Card): Int? {
        val key = "total.${card.game}.${card.setCode ?: card.setName ?: return null}"
        prefs.getInt(key, 0).takeIf { it > 0 }?.let { return it }
        val total = runCatching {
            when (card.game) {
                CardGame.MAGIC -> card.setCode?.let { code -> paced(CardGame.MAGIC) { ScryfallCards().setTotal(code) } }
                CardGame.YUGIOH -> card.setName?.let { name ->
                    val file = File(imageDir, "ygo-sets.json")
                    val json = if (file.exists() && System.currentTimeMillis() - file.lastModified() < TimeUnit.DAYS.toMillis(30)) file.readText()
                    else paced(CardGame.YUGIOH) { Http.fetch("YGOPRODeck", "https://db.ygoprodeck.com/api/v7/cardsets.php") }?.also { file.writeText(it) }
                    json?.let { YgoCards.parseSetTotals(it)[name] }
                }
                else -> null
            }
        }.getOrNull()
        if (total != null) prefs.edit().putInt(key, total).apply()
        return total
    }

    // ------------------------------------------------------------------ prices

    /** Refreshes market prices for every card with a database id. Returns how many were updated. */
    suspend fun refreshPrices(): Int {
        val all = dao.getAll().filter { it.sourceId != null && sources.containsKey(it.game) }
        val now = System.currentTimeMillis()
        val updated = ArrayList<Card>()
        for ((game, list) in all.groupBy { it.game }) {
            val found = runCatching { paced(game) { sources.getValue(game).lookup(list.mapNotNull { it.sourceId }.distinct()) } }
                .getOrElse { if (game == CardGame.POKEMON) emptyMap() else continue }
            for (c in list) {
                val r = found[c.sourceId]
                // Pokémon: when the card database is down or doesn't have it, TCGplayer's price straight from the set and number.
                val p = r?.priceFor(c.finish)
                    ?: (if (game == CardGame.POKEMON) withContext(Dispatchers.IO) { runCatching { TcgCsv.find(c) }.getOrNull() }
                        ?.let { TcgCsv.priceFor(it.prices, c.finish) } else null)
                    ?: continue
                if (r == null) { updated += c.copy(marketPrice = p, priceUpdatedAt = now).let { sharpen(it) }; continue }
                updated += c.copy(
                    marketPrice = p, priceUpdatedAt = now,
                    imageUrl = c.imageUrl ?: r.imageUrl, imageUri = c.imageUri ?: r.imageUrl,
                    setTotal = c.setTotal ?: r.setTotal,
                )
            }
        }
        // Pokémon cards never linked to the database (typed in or imported): TCGplayer's price by set and number.
        val unlinked = dao.getAll().filter { c ->
            c.game == CardGame.POKEMON && c.sourceId == null && !c.setName.isNullOrBlank() && !c.number.isNullOrBlank() && DexImport.dexIdOf(c)?.startsWith("jpn_") != true
        }
        for (c in unlinked) {
            val product = withContext(Dispatchers.IO) { runCatching { TcgCsv.find(c) }.getOrNull() } ?: continue
            val p = TcgCsv.priceFor(product.prices, c.finish)
            val pictured = if (TcgCsv.wantsSharperImage(c)) TcgCsv.withImage(c, product) else c
            if (p == null && pictured === c) continue
            updated += if (p != null) pictured.copy(marketPrice = p, priceUpdatedAt = now) else pictured
        }
        // Cards the Pokémon database doesn't have (Japanese ones from Dex): priced off their Dex page.
        val dexOnly = dao.getAll().filter { c ->
            c.game == CardGame.POKEMON && (c.sourceId == null || c.sourceId.startsWith("jpn_")) && DexImport.dexIdOf(c)?.startsWith("jpn_") == true
        }
        val dexPrices = HashMap<String, DexImport.Prices>()
        for (id in dexOnly.mapNotNull { DexImport.dexIdOf(it) }.distinct()) {
            withContext(Dispatchers.IO) { runCatching { Http.fetch("Dex", DexImport.cardPageUrl(id), headers = DexImport.PAGE_HEADERS) }.getOrNull() }
                ?.let(DexImport::parsePrices)?.takeIf { !it.isEmpty }?.let { dexPrices[id] = it }
            kotlinx.coroutines.delay(250)
        }
        for (c in dexOnly) {
            // Japanese cards: Dex's price, else TCGplayer's Japanese one; and TCGplayer's sharp scan for the picture.
            val product = withContext(Dispatchers.IO) { runCatching { TcgCsv.find(c) }.getOrNull() }
            val p = dexPrices[DexImport.dexIdOf(c)]?.priceFor(c.finish) ?: product?.let { TcgCsv.priceFor(it.prices, c.finish) }
            var next = TcgCsv.cleanName(c)
            if (product != null && TcgCsv.wantsSharperImage(next)) next = TcgCsv.withImage(next, product)
            if (p != null) next = next.copy(marketPrice = p, priceUpdatedAt = now)
            if (next != c) updated += next
        }
        if (updated.isNotEmpty()) dao.updateAll(updated)
        prefs.edit().putLong("pricesAt", now).apply()
        recordHistory((all + dexOnly + unlinked).associate { it.id to it.marketPrice }, updated, now)
        return updated.size
    }

    /** Today's price for every card and the collection's total, then any price alerts that crossed. */
    private suspend fun recordHistory(before: Map<Long, Double?>, updated: List<Card>, now: Long) {
        val day = PriceHistory.today(now)
        val everything = dao.getAll()
        db.prices().putPrices(everything.mapNotNull { c -> c.marketPrice?.let { PricePoint(c.id, day, it) } })
        db.prices().putValue(ValuePoint(day, everything.sumOf { it.totalValue }))
        val app = context.applicationContext as? com.splishsplash.toonshelf.ToonShelfApp
        if (app?.container?.prefs?.priceAlerts?.value != false) {
            val fired = PriceHistory.alerts(before, updated)
            com.splishsplash.toonshelf.Notifier.show(context, com.splishsplash.toonshelf.Notifier.PRICES, 1002, if (fired.size == 1) "Price alert" else "${fired.size} price alerts", fired)
        }
    }

    fun priceHistory(cardId: Long) = db.prices().observeCard(cardId)
    val valueHistory get() = db.prices().observeValue()
    fun pricesSince(day: Long) = db.prices().observeSince(day)

    val pricesUpdatedAt: Long get() = prefs.getLong("pricesAt", 0)

    fun schedulePrices() {
        val req = PeriodicWorkRequestBuilder<PriceWorker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("card-prices", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    // ------------------------------------------------------------------ matching imports

    /**
     * Gives cards imported from Dex under their Dex id (1.8–1.12) their real name and set, then
     * matches them to the card databases again. Runs once at start-up; does nothing when none need it.
     */
    suspend fun repairDexNames() {
        val broken = dao.getAll().mapNotNull { c -> DexImport.placeholderId(c)?.let { c to it } }
        if (broken.isEmpty()) return
        var fixed = 0
        for ((c, id) in broken) {
            val title = withContext(Dispatchers.IO) {
                runCatching { Http.fetch("Dex", DexImport.cardPageUrl(id), headers = DexImport.PAGE_HEADERS)?.let(DexImport::parseTitle) }.getOrNull()
            } ?: continue
            dao.update(c.copy(name = title.first, setName = title.second ?: c.setName, updatedAt = System.currentTimeMillis()))
            fixed++
            delay(200)
        }
        if (fixed > 0) { onChanged(); linkInBackground() }
    }

    // ------------------------------------------------------------------ expansions and Pokédex

    /** A file kept up to date at most once a week; the old copy is used when offline. */
    private suspend fun weekly(name: String, label: String, url: String): String? = withContext(Dispatchers.IO) {
        val f = File(imageDir, name)
        val stale = !f.exists() || System.currentTimeMillis() - f.lastModified() > TimeUnit.DAYS.toMillis(7)
        if (stale) runCatching { Http.fetch(label, url)?.let { f.writeText(it, Charsets.UTF_8) } }
        if (f.exists()) f.readText(Charsets.UTF_8) else null
    }

    /** Every expansion of [game], newest first. Empty when offline with nothing saved yet. */
    suspend fun expansions(game: CardGame): List<Expansion> = withContext(Dispatchers.IO) {
        val list = runCatching {
            when (game) {
                CardGame.POKEMON -> weekly("sets-pokemon.json", "Pokémon TCG API", "https://api.pokemontcg.io/v2/sets?pageSize=250&orderBy=-releaseDate")?.let(Expansions::parsePokemon)
                CardGame.MAGIC -> weekly("sets-magic.json", "Scryfall", "https://api.scryfall.com/sets")?.let(Expansions::parseMagic)
                CardGame.YUGIOH -> weekly("ygo-sets.json", "YGOPRODeck", "https://db.ygoprodeck.com/api/v7/cardsets.php")?.let(Expansions::parseYugioh)
                CardGame.ONE_PIECE -> Expansions.onePiece(onePiece.cards())
                else -> null
            }
        }.getOrNull().orEmpty()
        Expansions.sorted(list)
    }

    private val setCache = java.util.concurrent.ConcurrentHashMap<String, List<CardResult>>()

    /** Every card in a set, in number order (fetched once per session). */
    suspend fun expansionCards(e: Expansion): List<CardResult> {
        val key = e.game.name + "|" + e.id
        setCache[key]?.let { return it }
        val list = withContext(Dispatchers.IO) {
            when (e.game) {
                CardGame.POKEMON -> {
                    val out = ArrayList<CardResult>()
                    var page = 1
                    while (page <= 4) {
                        val json = paced(CardGame.POKEMON) { Http.fetch("Pokémon TCG API", "https://api.pokemontcg.io/v2/cards?q=${Http.enc("set.id:${e.id}")}&pageSize=250&page=$page") } ?: break
                        val got = PokemonCards.parseList(json)
                        out += got
                        if (got.size < 250) break
                        page++
                    }
                    out
                }
                CardGame.MAGIC -> {
                    val out = ArrayList<CardResult>()
                    var url: String? = "https://api.scryfall.com/cards/search?q=${Http.enc("e:${e.id.lowercase()}")}&unique=prints&order=set"
                    var pages = 0
                    while (url != null && pages < 6) {
                        val json = paced(CardGame.MAGIC) { Http.fetch("Scryfall", url!!) } ?: break
                        out += ScryfallCards.parseList(json)
                        val o = org.json.JSONObject(json)
                        url = if (o.optBoolean("has_more")) o.optString("next_page").ifEmpty { null } else null
                        pages++
                    }
                    out
                }
                CardGame.YUGIOH -> paced(CardGame.YUGIOH) { Http.fetch("YGOPRODeck", "https://db.ygoprodeck.com/api/v7/cardinfo.php?cardset=${Http.enc(e.name)}") }
                    ?.let(YgoCards::parseList).orEmpty().filter { it.setName.equals(e.name, ignoreCase = true) }
                CardGame.ONE_PIECE -> onePiece.cards().filter { it.setCode == e.id }
                else -> emptyList()
            }
        }
        val sorted = Expansions.byNumber(list)
        if (sorted.isNotEmpty()) setCache[key] = sorted
        return sorted
    }

    /** All Pokémon, in National Pokédex order (from PokéAPI, refreshed weekly). */
    suspend fun pokedex(): List<DexEntry> =
        weekly("pokedex.json", "PokéAPI", "https://pokeapi.co/api/v2/pokemon-species?limit=2000")?.let { runCatching { Pokedex.parse(it) }.getOrNull() }.orEmpty()
            .also { if (it.isNotEmpty()) Pokedex.cached = it }

    /** A database card to show on the card page without it being in your collection (set before opening it). */
    @Volatile var preview: CardResult? = null

    private val evoCache = java.util.concurrent.ConcurrentHashMap<Int, List<List<DexEntry>>>()

    /** The evolution line of the Pokémon on a card (PokéAPI, saved for a week). Empty when it can't tell or is offline. */
    suspend fun evolutionLine(cardName: String): List<List<DexEntry>> = withContext(Dispatchers.IO) {
        val dex = Pokedex.cached.ifEmpty { pokedex() }
        val sp = Pokedex.speciesOf(cardName, Pokedex.index(dex)) ?: return@withContext emptyList()
        evoCache[sp.number]?.let { return@withContext it }
        val species = weekly("species-${sp.number}.json", "PokéAPI", "https://pokeapi.co/api/v2/pokemon-species/${sp.number}/") ?: return@withContext emptyList()
        val url = runCatching { Evolutions.chainUrl(species) }.getOrNull() ?: return@withContext emptyList()
        val chain = weekly("evo-${url.trimEnd('/').substringAfterLast('/')}.json", "PokéAPI", url) ?: return@withContext emptyList()
        runCatching { Evolutions.line(chain, sp.number) }.getOrDefault(emptyList()).also { if (it.isNotEmpty()) evoCache[sp.number] = it }
    }

    /** A card from a set's list straight onto your wishlist (or into your collection). */
    suspend fun addFromResult(r: CardResult, wishlist: Boolean): Long {
        val card = r.toCard(r.finishes.first()).copy(wishlist = wishlist)
        return add(card)
    }

    private val infoCache = java.util.concurrent.ConcurrentHashMap<String, CardResult>()

    /** The database's full entry for a card (details, variants, marketplace prices); cached for this session. */
    suspend fun details(card: Card): CardResult? {
        val id = card.sourceId ?: return null
        val key = card.game.name + "|" + id
        infoCache[key]?.let { return it }
        if (!sources.containsKey(card.game)) return null
        val r = runCatching { lookupIds(card.game, listOf(id))[id] }.getOrNull() ?: return null
        infoCache[key] = r
        return r
    }

    /**
     * One more or one fewer copy of [page]'s printing in [finish]. Graded slabs and wishlist entries
     * are left alone; a new finish becomes its own card in the same binder. Returns false when the
     * last copy of [page] itself would go (the screen asks before deleting it).
     */
    suspend fun changeCopies(page: Card, all: List<Card>, finish: CardFinish, delta: Int, result: CardResult?): Boolean {
        if (page.wishlist && delta > 0 && page.finish == finish) {
            update(page.copy(wishlist = false, quantity = 1, slot = page.slot)); return true
        }
        val same = all.firstOrNull { !it.wishlist && !it.isGraded && it.finish == finish && Trades.key(it) == Trades.key(page) }
            ?: page.takeIf { !it.wishlist && it.finish == finish }
        when {
            delta > 0 && same != null -> update(same.copy(quantity = same.quantity + 1))
            delta > 0 -> {
                val now = System.currentTimeMillis()
                val price = result?.priceFor(finish)
                add(
                    page.copy(
                        id = 0, finish = finish, quantity = 1, wishlist = false, slot = null, grader = null, grade = null, certNumber = null,
                        forTrade = false, alertAbove = null, alertBelow = null, manualValue = null, purchasePrice = null,
                        marketPrice = price, priceAtAdd = price, priceUpdatedAt = price?.let { now }, addedAt = now, updatedAt = now,
                    )
                )
            }
            same == null -> Unit
            same.quantity > 1 -> update(same.copy(quantity = same.quantity - 1))
            same.id == page.id -> return false
            else -> delete(same)
        }
        return true
    }

    /** Hand-off from the scanner to the Add card screen, taken once when it opens. */
    @Volatile private var pendingScan: PendingScan? = null
    fun offerScan(p: PendingScan) { pendingScan = p }
    fun takePendingScan(): PendingScan? = pendingScan.also { pendingScan = null }

    private val _link = MutableStateFlow(LinkProgress())
    val link: StateFlow<LinkProgress> = _link.asStateFlow()

    /**
     * Imported cards without a database id get matched by name, number and set, so they gain images
     * and prices. Cards that don't match stay as entered.
     */
    fun linkInBackground() {
        if (_link.value.running) return
        scope.launch {
            val todo = dao.getAll().filter { it.game.hasDatabase && (it.sourceId == null || it.imageUrl == null) }
            if (todo.isEmpty()) return@launch
            _link.value = LinkProgress(running = true, total = todo.size)
            // Magic cards from ManaBox already carry a Scryfall id: one batch call fills them all.
            val withIds = todo.filter { it.game == CardGame.MAGIC && it.sourceId != null }
            if (withIds.isNotEmpty()) runCatching {
                val found = paced(CardGame.MAGIC) { sources.getValue(CardGame.MAGIC).lookup(withIds.mapNotNull { it.sourceId }) }
                dao.updateAll(withIds.mapNotNull { c -> found[c.sourceId]?.let { r -> fill(c, r) } })
                _link.value = _link.value.copy(done = withIds.size, matched = withIds.count { found.containsKey(it.sourceId) })
            }
            var offline = false
            for (c in todo - withIds.toSet()) {
                val results = try { search(c.game, listOfNotNull(c.name, c.number.takeIf { c.game == CardGame.POKEMON }).joinToString(" ")) }
                catch (e: IOException) { offline = true; break }
                val r = bestMatch(c, results)
                if (r != null) dao.update(localizeImage(fill(c, r)))
                _link.value = _link.value.copy(done = _link.value.done + 1, matched = _link.value.matched + if (r != null) 1 else 0)
            }
            onChanged()
            _link.value = _link.value.copy(running = false, message = if (offline) "Stopped — no connection" else "Matched ${_link.value.matched} of ${_link.value.total} cards")
        }
    }

    fun dismissLinkMessage() { if (!_link.value.running) _link.value = LinkProgress() }

    private fun fill(c: Card, r: CardResult): Card {
        val price = r.priceFor(c.finish)
        return c.copy(
            sourceId = r.sourceId, imageUrl = r.imageUrl, imageUri = c.imageUri ?: r.imageUrl,
            setName = c.setName ?: r.setName, setCode = c.setCode ?: r.setCode, number = c.number ?: r.number,
            rarity = c.rarity ?: r.rarity, setTotal = c.setTotal ?: r.setTotal, year = c.year ?: r.year,
            marketPrice = price ?: c.marketPrice, priceAtAdd = c.priceAtAdd ?: price,
            priceUpdatedAt = if (price != null) System.currentTimeMillis() else c.priceUpdatedAt,
        )
    }
}

class PriceWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as ToonShelfApp
        return runCatching { app.container.cards.refreshPrices() }.fold({ Result.success() }, { Result.retry() })
    }
}
