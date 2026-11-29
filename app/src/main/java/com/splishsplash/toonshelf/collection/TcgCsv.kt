package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.online.Http
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * TCGplayer market prices for Pokémon cards, from TCGCSV (tcgcsv.com): a free public mirror of
 * TCGplayer's own catalogue and prices, refreshed daily. The Pokémon card database stopped getting
 * prices in autumn 2026 (new sets have none), so this fills them in. Cards are matched by set and
 * collector number. Each set is two downloads, kept for a day.
 */
object TcgCsv {
    private const val ROOT = "https://tcgcsv.com/tcgplayer"
    /** TCGplayer's catalogues: English Pokémon, and Japanese Pokémon (priced in US dollars too). */
    const val ENGLISH = 3
    const val JAPANESE = 85

    /** Japanese cards are looked up in the Japanese catalogue. */
    fun categoryOf(card: com.splishsplash.toonshelf.data.Card): Int =
        if (card.language.equals("Japanese", ignoreCase = true) || card.sourceId?.startsWith("jpn_") == true ||
            DexImport.dexIdOf(card)?.startsWith("jpn_") == true) JAPANESE else ENGLISH

    /** "Blaine&#x27;s Kangaskhan" → "Blaine's Kangaskhan": web pages' character codes, decoded. */
    fun decodeHtml(s: String): String {
        if ('&' !in s) return s
        return Regex("&(#x[0-9a-fA-F]+|#\\d+|amp|quot|apos|lt|gt|nbsp);").replace(s) { m ->
            when (val code = m.groupValues[1]) {
                "amp" -> "&"; "quot" -> "\""; "apos" -> "'"; "lt" -> "<"; "gt" -> ">"; "nbsp" -> " "
                else -> runCatching {
                    val n = if (code.startsWith("#x")) code.substring(2).toInt(16) else code.substring(1).toInt()
                    String(Character.toChars(n))
                }.getOrDefault(m.value)
            }
        }
    }
    private const val DAY = 24L * 60 * 60 * 1000

    /** Where downloads are kept between runs; set when the app starts. Null keeps them in memory only. */
    @Volatile var cacheDir: File? = null

    data class Group(val id: Int, val name: String, val abbreviation: String?)

    /** One card in a set: its name, TCGplayer page and market price per finish. */
    data class Product(val name: String, val url: String?, val prices: Map<CardFinish, Double>, val id: Int = 0) {
        /** TCGplayer's scan of the card, about 700 × 1000. */
        val image: String? get() = if (id > 0) "https://tcgplayer-cdn.tcgplayer.com/product/${id}_in_1000x1000.jpg" else null
    }

    /**
     * Whether [card]'s picture should be swapped for TCGplayer's scan: it has none, or a small one
     * from somewhere other than the Pokémon database's high-res pictures. Your own photos stay.
     */
    fun wantsSharperImage(card: com.splishsplash.toonshelf.data.Card): Boolean {
        if (card.game != com.splishsplash.toonshelf.data.CardGame.POKEMON) return false
        val uri = card.imageUri
        if (uri != null && uri != card.imageUrl) return false // your photo
        val url = card.imageUrl ?: return true
        return !(url.contains("images.pokemontcg.io") && url.contains("_hires")) && !url.contains("tcgplayer-cdn.tcgplayer.com")
    }

    /** [card] with its name's character codes decoded ("Blaine&#x27;s" → "Blaine's"). */
    fun cleanName(card: com.splishsplash.toonshelf.data.Card): com.splishsplash.toonshelf.data.Card =
        decodeHtml(card.name).let { if (it == card.name) card else card.copy(name = it) }

    /** [card] with TCGplayer's scan as its picture. */
    fun withImage(card: com.splishsplash.toonshelf.data.Card, p: Product): com.splishsplash.toonshelf.data.Card =
        p.image?.let { card.copy(imageUrl = it, imageUri = it) } ?: card

    // ------------------------------------------------------------------ pure (unit-tested)

    fun parseGroups(json: String): List<Group> = JSONObject(json).optJSONArray("results").objs().mapNotNull { g ->
        val id = g.optInt("groupId").takeIf { it > 0 } ?: return@mapNotNull null
        Group(id, g.optString("name").trim(), g.optString("abbreviation").trim().ifEmpty { null })
    }

    /** "Pitch Black", "ME05: Pitch Black", "SM - Cosmic Eclipse" → the same key. */
    fun setKey(name: String): String {
        val n = name.lowercase().replace("&", "and").replace("pokémon", "pokemon").replace("black star promos", "promos")
            .replace(Regex("\\bcollection\\b(?=\\s*\\d{4})"), "promos")
            .filter { it.isLetterOrDigit() }
        return n.replace("promocards", "promos").let { if (it.endsWith("promo")) it + "s" else it }
    }

    private val PREFIX = Regex("^(?:[A-Za-z]{1,5}\\d{0,2}[A-Za-z+]{0,2}\\s*[:\\-]\\s*|EX\\s+)")

    /** The TCGplayer set for a Pokémon card database set name (and its PTCGO code when known). */
    fun groupFor(groups: List<Group>, setName: String?, code: String? = null): Group? {
        if (setName != null) {
            val want = setKey(setName.replace(Regex("^HS\\W*"), ""))
            groups.firstOrNull { setKey(it.name) == want }?.let { return it }
            groups.firstOrNull { setKey(it.name.replace(PREFIX, "")) == want }?.let { return it }
            groups.firstOrNull { setKey(it.name.replace(PREFIX, "")) == want + "baseset" }?.let { return it }
            // A product inside a bigger set ("Trading Card Game Classic: Blastoise & Suicune ex Deck" is in
            // "Trading Card Game Classic"): the longest set name it starts with. Cards are then told apart by name.
            groups.filter { g -> setKey(g.name).let { it.length >= 10 && want.startsWith(it) } }.maxByOrNull { setKey(it.name).length }?.let { return it }
        }
        if (code != null) groups.filter { it.abbreviation.equals(code, ignoreCase = true) }.singleOrNull()?.let { return it }
        return null
    }

    fun finishOf(subType: String): CardFinish = when (subType.lowercase().trim()) {
        "normal", "unlimited", "unlimited normal" -> CardFinish.NORMAL
        "holofoil", "unlimited holofoil", "holo" -> CardFinish.HOLO
        "reverse holofoil" -> CardFinish.REVERSE_HOLO
        "1st edition", "1st edition holofoil", "1st edition normal" -> CardFinish.FIRST_EDITION
        else -> CardFinish.OTHER
    }

    /** "004/102", "4", "SV001" → "4", "4", "sv1": the number as both databases agree on it. */
    fun numberKey(number: String?): String? {
        val n = number?.substringBefore('/')?.lowercase()?.filter { it.isLetterOrDigit() } ?: return null
        val m = Regex("^([a-z]*)0*(\\d+)([a-z]*)$").find(n) ?: return n.ifEmpty { null }
        return m.groupValues[1] + m.groupValues[2] + m.groupValues[3]
    }

    /** A set's products and prices joined: card number → the cards with that number (usually one). */
    fun parseSet(productsJson: String, pricesJson: String): Map<String, List<Product>> {
        val prices = HashMap<Int, MutableMap<CardFinish, Double>>()
        JSONObject(pricesJson).optJSONArray("results").objs().forEach { p ->
            val id = p.optInt("productId")
            val v = p.optDouble("marketPrice").takeIf { !it.isNaN() && it > 0 } ?: p.optDouble("midPrice").takeIf { !it.isNaN() && it > 0 }
                ?: return@forEach
            val f = finishOf(p.optString("subTypeName"))
            prices.getOrPut(id) { LinkedHashMap() }.putIfAbsent(f, v)
        }
        val out = HashMap<String, MutableList<Product>>()
        JSONObject(productsJson).optJSONArray("results").objs().forEach { p ->
            val ext = p.optJSONArray("extendedData").objs()
            // Sealed products (packs, boxes) have no rarity or number; cards do.
            if (ext.none { it.optString("name") == "Rarity" || it.optString("name") == "Number" }) return@forEach
            val number = ext.firstOrNull { it.optString("name") == "Number" }?.optString("value")
            val id = p.optInt("productId")
            val product = Product(p.optString("name").trim(), p.optString("url").ifBlank { null }, prices[id].orEmpty(), id)
            numberKey(number)?.let { out.getOrPut(it) { mutableListOf() } += product }
            // Also by name, for old cards printed without a number ("Blaine's Kangaskhan").
            out.getOrPut(NAME + nameKey(product.name)) { mutableListOf() } += product
        }
        return out
    }

    /** The product for a card: same number, and the same name when a number is shared. */
    fun pick(set: Map<String, List<Product>>, number: String?, name: String?): Product? {
        val list = numberKey(number)?.let { set[it] }
            // Not by number: the one card with that name, if there's exactly one.
            ?: return name?.let { set[NAME + nameKey(it)]?.singleOrNull() }
        if (list.size == 1) return list.single()
        fun n(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
        val want = name?.let(::n).orEmpty()
        return list.firstOrNull { n(it.name) == want } ?: list.firstOrNull { want.isNotEmpty() && n(it.name).startsWith(want) } ?: list.first()
    }

    private const val NAME = "name:"

    /** "Kangaskhan ex - 192/165" and "Kangaskhan ex" → the same key. */
    fun nameKey(name: String): String = decodeHtml(name).replace(Regex("\\s+-\\s+[A-Za-z]*\\d+[A-Za-z]*(/\\d+)?\\s*$"), "")
        .lowercase().replace("pokémon", "pokemon").filter { it.isLetterOrDigit() }

    /** A finish's price, or the closest one: holo and normal stand in for each other when a card only comes one way. */
    fun priceFor(prices: Map<CardFinish, Double>, f: CardFinish): Double? = prices[f]
        ?: prices.values.singleOrNull()
        ?: when (f) {
            CardFinish.NORMAL -> prices[CardFinish.HOLO]
            CardFinish.HOLO, CardFinish.FOIL -> prices[CardFinish.NORMAL]
            else -> null
        }

    /** [r] with TCGplayer's current prices from [p]: they replace the old ones finish by finish, and show on the card's page. */
    fun merge(r: CardResult, p: Product): CardResult {
        val fresh = p.prices.filterKeys { it != CardFinish.OTHER }.ifEmpty { p.prices }
        if (fresh.isEmpty()) return if (r.imageUrl == null) r.copy(imageUrl = p.image) else r
        val prices = LinkedHashMap<CardFinish, Double?>()
        fresh.forEach { (f, v) -> prices[f] = v }
        r.prices.forEach { (f, v) -> if (f !in prices && v != null) prices[f] = v }
        val info = r.info ?: CardInfo(emptyList())
        val markets = LinkedHashMap<CardFinish?, List<MarketPrice>>()
        info.markets.forEach { (f, list) -> if (f != null) markets[f] = list }
        val shared = info.markets[null].orEmpty()
        fresh.forEach { (f, v) ->
            val others = (markets[f] ?: shared).filter { it.market != "TCGplayer" }
            markets[f] = listOf(MarketPrice("TCGplayer", v, "$", p.url)) + others
        }
        if (shared.isNotEmpty() && markets.isEmpty()) markets[null] = shared
        return r.copy(prices = prices, info = info.copy(markets = markets), imageUrl = r.imageUrl ?: p.image)
    }

    /** Whether a result has no price at all. */
    fun unpriced(r: CardResult): Boolean = r.prices.values.all { it == null }

    /**
     * Fills [results] with TCGplayer prices. [onlyMissing]: just the ones with no price (searches);
     * otherwise every one (refreshes, since the old database's prices stopped updating). At most
     * [maxSets] sets are downloaded. Failures leave results as they were.
     */
    fun fill(results: List<CardResult>, onlyMissing: Boolean, maxSets: Int = Int.MAX_VALUE): List<CardResult> {
        val todo = results.filter { !onlyMissing || unpriced(it) }
        if (todo.isEmpty()) return results
        val groups = runCatching { groups() }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return results
        val bySet = todo.groupBy { groupFor(groups, it.setName, it.printCode)?.id }.filterKeys { it != null }.keys.take(maxSets)
        val loaded = bySet.mapNotNull { id -> runCatching { id!! to set(id) }.getOrNull() }.toMap()
        return results.map { r ->
            if (onlyMissing && !unpriced(r)) return@map r
            val g = groupFor(groups, r.setName, r.printCode)?.id ?: return@map r
            val product = loaded[g]?.let { pick(it, r.number, r.name) } ?: return@map r
            merge(r, product)
        }
    }

    // ------------------------------------------------------------------ network (cached)

    private val memory = ConcurrentHashMap<String, Pair<Long, String>>()

    private fun cached(name: String, url: String): String? {
        val now = System.currentTimeMillis()
        memory[name]?.let { (at, body) -> if (now - at < DAY) return body }
        val file = cacheDir?.let { File(File(it, "tcgcsv").apply { mkdirs() }, name) }
        if (file != null && file.exists() && now - file.lastModified() < DAY) {
            return file.readText().also { memory[name] = file.lastModified() to it }
        }
        val body = try { Http.fetch("TCGCSV", url) } catch (e: IOException) {
            // Offline: an older copy beats nothing.
            if (file != null && file.exists()) return file.readText() else throw e
        } ?: return null
        memory[name] = now to body
        runCatching { file?.writeText(body) }
        return body
    }

    private val sets = ConcurrentHashMap<Int, Pair<Long, Map<String, List<Product>>>>()

    @Throws(IOException::class)
    fun groups(category: Int = ENGLISH): List<Group> =
        cached(if (category == ENGLISH) "groups.json" else "$category-groups.json", "$ROOT/$category/groups")?.let(::parseGroups).orEmpty()

    /** Group ids are unique across TCGplayer, so one cache serves both catalogues. */
    @Throws(IOException::class)
    fun set(groupId: Int, category: Int = ENGLISH): Map<String, List<Product>> {
        val now = System.currentTimeMillis()
        sets[groupId]?.let { (at, s) -> if (now - at < DAY) return s }
        val products = cached("$groupId-products.json", "$ROOT/$category/$groupId/products") ?: return emptyMap()
        val prices = cached("$groupId-prices.json", "$ROOT/$category/$groupId/prices") ?: return emptyMap()
        return parseSet(products, prices).also { sets[groupId] = now to it }
    }

    /** The TCGplayer product for a card, or null when the set or number isn't found. */
    @Throws(IOException::class)
    fun find(setName: String?, number: String?, name: String?, code: String? = null, category: Int = ENGLISH): Product? {
        val g = groupFor(groups(category), setName, code) ?: return null
        return pick(set(g.id, category), number, name)
    }

    /** The TCGplayer product for one of your cards, in the catalogue for its language. */
    @Throws(IOException::class)
    fun find(card: com.splishsplash.toonshelf.data.Card): Product? =
        find(card.setName, card.number, card.name, category = categoryOf(card))

    private fun JSONArray?.objs(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
}
