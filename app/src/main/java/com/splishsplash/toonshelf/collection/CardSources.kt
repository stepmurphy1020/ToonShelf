package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.online.Http
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** One printing a card database knows, with its market price per finish (USD). */
data class CardResult(
    val game: CardGame,
    /** The database's id for this printing; stored on the card for price refreshes. */
    val sourceId: String,
    val name: String,
    val setName: String?,
    val setCode: String?,
    val number: String?,
    val rarity: String?,
    val setTotal: Int?,
    val imageUrl: String?,
    /** Finishes this printing comes in, with a market price when known. */
    val prices: Map<CardFinish, Double?>,
    val year: String? = null,
    /** Extra details and marketplace prices, for the card's page. */
    val info: CardInfo? = null,
    /** The set's printed code ("PBL"), when the database gives one; helps find it on TCGplayer. */
    val printCode: String? = null,
) {
    val finishes: List<CardFinish> get() = prices.keys.toList().ifEmpty { listOf(CardFinish.NORMAL) }
    /** The price for [f]; a card that only comes holo or only normal uses that price for either. */
    fun priceFor(f: CardFinish): Double? = prices[f] ?: prices.values.firstOrNull { it != null }.takeIf { prices.size == 1 }
        ?: when (f) {
            CardFinish.NORMAL -> prices[CardFinish.HOLO]
            CardFinish.HOLO -> prices[CardFinish.NORMAL]
            else -> null
        }
}

interface CardSource {
    val game: CardGame
    /** Minimum gap between requests, to stay well inside each site's limits. */
    val minIntervalMs: Long

    @Throws(IOException::class)
    fun search(text: String): List<CardResult>

    /** Current prices for these source ids (sourceId → result). Ids it can't find are left out. */
    @Throws(IOException::class)
    fun lookup(sourceIds: List<String>): Map<String, CardResult>
}

private fun JSONObject.str(name: String): String? = if (!has(name) || isNull(name)) null else optString(name).trim().ifEmpty { null }
private fun JSONObject.dbl(name: String): Double? = str(name)?.toDoubleOrNull()?.takeIf { it > 0 }
private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

// ================================================================================== Magic

/** Scryfall — no key; asks for a User-Agent and Accept header and ≤10 requests/second. */
class ScryfallCards : CardSource {
    override val game = CardGame.MAGIC
    override val minIntervalMs = 150L

    override fun search(text: String): List<CardResult> {
        val url = "https://api.scryfall.com/cards/search?q=${Http.enc(text)}&unique=prints&order=released"
        return parseList(Http.fetch("Scryfall", url) ?: return emptyList()).take(60)
    }

    override fun lookup(sourceIds: List<String>): Map<String, CardResult> = sourceIds.chunked(75).flatMap { chunk ->
        val body = JSONObject().put("identifiers", JSONArray(chunk.map { JSONObject().put("id", it) })).toString()
        parseList(Http.fetch("Scryfall", "https://api.scryfall.com/cards/collection", "POST", body) ?: return@flatMap emptyList())
    }.associateBy { it.sourceId }

    companion object {
        fun parseList(json: String): List<CardResult> = JSONObject(json).optJSONArray("data").objects().mapNotNull(::parse)

        fun parse(c: JSONObject): CardResult? {
            val id = c.str("id") ?: return null
            val prices = c.optJSONObject("prices") ?: JSONObject()
            val finishes = c.optJSONArray("finishes")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: listOf("nonfoil")
            val byFinish = LinkedHashMap<CardFinish, Double?>()
            if ("nonfoil" in finishes) byFinish[CardFinish.NORMAL] = prices.dbl("usd")
            if ("foil" in finishes) byFinish[CardFinish.FOIL] = prices.dbl("usd_foil")
            if ("etched" in finishes) byFinish[CardFinish.ETCHED] = prices.dbl("usd_etched")
            val image = c.optJSONObject("image_uris")?.str("normal")
                ?: c.optJSONArray("card_faces").objects().firstNotNullOfOrNull { it.optJSONObject("image_uris")?.str("normal") }
            return CardResult(
                CardGame.MAGIC, id, c.str("name") ?: return null,
                setName = c.str("set_name"), setCode = c.str("set")?.uppercase(), number = c.str("collector_number"),
                rarity = c.str("rarity")?.replaceFirstChar { it.uppercase() }, setTotal = null,
                imageUrl = image, prices = byFinish, year = c.str("released_at")?.take(4),
                info = CardInfoParser.magic(c),
            )
        }

        /** Number of cards in a set, for set completion. */
        fun parseSetTotal(json: String): Int? = JSONObject(json).optInt("card_count").takeIf { it > 0 }
    }

    fun setTotal(code: String): Int? = Http.fetch("Scryfall", "https://api.scryfall.com/sets/${Http.enc(code.lowercase())}")?.let(::parseSetTotal)
}

// ================================================================================== Pokémon

/** The Pokémon TCG API — no key needed for light use (about 1,000 requests a day). */
class PokemonCards : CardSource {
    override val game = CardGame.POKEMON
    override val minIntervalMs = 600L

    override fun search(text: String): List<CardResult> {
        // "charizard 4/102" or "charizard 4" narrows to that number.
        val m = Regex("^(.*?)\\s+#?(\\w+)(?:/\\d+)?$").find(text.trim())
        val (rawName, number) = if (m != null && m.groupValues[2].any(Char::isDigit)) m.groupValues[1] to m.groupValues[2] else text.trim() to null
        // The database writes "Muk & Alolan Muk-GX", "Mewtwo-EX"; the wildcard below catches the ending either way.
        val name = rawName.replace(Regex("[\\s-]+(GX|EX|gx)$"), "").trim().ifEmpty { rawName }
        // Each word on its own (name:*alolan* name:*muk*): any order, and "&", "-" or "." can't break the query.
        val words = CardWords.words(name).filter { it.length > 1 || it.all(Char::isDigit) }.ifEmpty { CardWords.words(name) }
        if (words.isEmpty() && number == null) return emptyList()
        val q = buildString {
            words.forEach { append("name:*").append(it).append("* ") }
            number?.let { append("number:").append(it.replace(Regex("[^A-Za-z0-9]"), "")) }
        }.trim()
        val url = "https://api.pokemontcg.io/v2/cards?q=${Http.enc(q)}&pageSize=60&orderBy=-set.releaseDate"
        val found = try {
            val first = parseList(Http.fetch("Pokémon TCG API", url) ?: return emptyList())
            if (first.isNotEmpty() || words.isEmpty()) first else {
                // "flabebe" → Flabébé: the database tells é from e, so ask for each word up to its first
                // accent-prone vowel ("flab") and keep the names that really match, accents aside.
                val loose = buildString {
                    words.forEach { w ->
                        val cut = (3 until w.length).firstOrNull { w[it] in "aeiou" } ?: w.length
                        append("name:*").append(w.substring(0, cut)).append("* ")
                    }
                    number?.let { append("number:").append(it.replace(Regex("[^A-Za-z0-9]"), "")) }
                }.trim()
                parseList(Http.fetch("Pokémon TCG API", "https://api.pokemontcg.io/v2/cards?q=${Http.enc(loose)}&pageSize=60&orderBy=-set.releaseDate") ?: "{}")
                    .filter { CardWords.matches(name, it.name) }
            }
        } catch (e: IOException) {
            // The Pokémon TCG API is down or too slow: TCGdex has the same cards, with prices.
            return runCatching { TcgDex.search(rawName, number) }.getOrElse { throw e }.let { TcgCsv.fill(it, onlyMissing = true, maxSets = 6) }
        }
        // New sets have no prices in this database any more: TCGplayer's fill them in.
        return TcgCsv.fill(CardWords.rank(rawName, found) { it.name }, onlyMissing = true, maxSets = 6)
    }

    override fun lookup(sourceIds: List<String>): Map<String, CardResult> {
        // Japanese cards found through TCGdex aren't in this database; their prices come from TCGplayer by set and number.
        val (dex, ours) = sourceIds.filterNot { it.startsWith(JapaneseCards.PREFIX) }.partition { it.startsWith(TcgDex.PREFIX) }
        val fromDex = if (dex.isEmpty()) emptyList() else TcgDex.cards(dex.map { it.removePrefix(TcgDex.PREFIX) })
        val fromApi = try {
            ours.chunked(25).flatMap { chunk ->
                val q = chunk.joinToString(" OR ") { "id:\"$it\"" }
                parseList(Http.fetch("Pokémon TCG API", "https://api.pokemontcg.io/v2/cards?q=${Http.enc(q)}&pageSize=250") ?: return@flatMap emptyList())
            }
        } catch (e: IOException) {
            if (fromDex.isEmpty()) throw e else emptyList()
        }
        return TcgCsv.fill(fromApi + fromDex, onlyMissing = false).associateBy { it.sourceId }
    }

    companion object {
        fun finishOf(key: String): CardFinish = when (key) {
            "normal", "unlimited", "unlimitedNormal" -> CardFinish.NORMAL
            "holofoil", "unlimitedHolofoil" -> CardFinish.HOLO
            "reverseHolofoil" -> CardFinish.REVERSE_HOLO
            "1stEditionHolofoil", "1stEditionNormal", "1stEdition" -> CardFinish.FIRST_EDITION
            else -> CardFinish.OTHER
        }

        fun parseList(json: String): List<CardResult> = JSONObject(json).optJSONArray("data").objects().mapNotNull(::parse)

        fun parse(c: JSONObject): CardResult? {
            val id = c.str("id") ?: return null
            val set = c.optJSONObject("set") ?: JSONObject()
            val tp = c.optJSONObject("tcgplayer")?.optJSONObject("prices")
            val byFinish = LinkedHashMap<CardFinish, Double?>()
            tp?.keys()?.forEach { k ->
                val p = tp.optJSONObject(k) ?: return@forEach
                val f = finishOf(k)
                if (byFinish[f] == null) byFinish[f] = p.dbl("market") ?: p.dbl("mid")
            }
            if (byFinish.isEmpty()) {
                // No TCGplayer listing: fall back to Cardmarket's average (EUR, close enough for a value estimate).
                byFinish[CardFinish.NORMAL] = c.optJSONObject("cardmarket")?.optJSONObject("prices")?.dbl("averageSellPrice")
            }
            return CardResult(
                CardGame.POKEMON, id, c.str("name") ?: return null,
                setName = set.str("name"), setCode = set.str("id")?.uppercase(), number = c.str("number"),
                rarity = c.str("rarity"), setTotal = set.optInt("printedTotal").takeIf { it > 0 },
                imageUrl = c.optJSONObject("images")?.let { it.str("large") ?: it.str("small") },
                prices = byFinish, year = set.str("releaseDate")?.take(4),
                info = CardInfoParser.pokemon(c), printCode = set.str("ptcgoCode"),
            )
        }
    }
}

// ================================================================================== Yu-Gi-Oh!

/**
 * YGOPRODeck — no key; 20 requests/second. Its guide asks apps not to keep loading images from its
 * site, so ToonShelf downloads a card's image once when you add it.
 */
class YgoCards : CardSource {
    override val game = CardGame.YUGIOH
    override val minIntervalMs = 200L

    override fun search(text: String): List<CardResult> {
        val url = "https://db.ygoprodeck.com/api/v7/cardinfo.php?fname=${Http.enc(text.trim())}&num=40&offset=0"
        val direct = Http.fetch("YGOPRODeck", url)?.let(::parseList).orEmpty()
        if (direct.isNotEmpty()) return direct.take(80)
        // "blue eyes white dragon" (the card is "Blue-Eyes White Dragon"), "magician dark": one word, then all of them.
        val key = CardWords.keyWord(text) ?: return emptyList()
        if (CardWords.words(text).size < 2 && key == text.trim().lowercase()) return emptyList()
        val wide = Http.fetch("YGOPRODeck", "https://db.ygoprodeck.com/api/v7/cardinfo.php?fname=${Http.enc(key)}&num=500&offset=0")
            ?.let(::parseList).orEmpty()
        return CardWords.rank(text, wide.filter { CardWords.matches(text, it.name) }) { it.name }.take(80)
    }

    /** Source ids are "cardId|SETCODE|rarity"; prices come per printing. */
    override fun lookup(sourceIds: List<String>): Map<String, CardResult> {
        val ids = sourceIds.mapNotNull { it.substringBefore('|').toLongOrNull() }.distinct()
        return ids.chunked(40).flatMap { chunk ->
            parseList(Http.fetch("YGOPRODeck", "https://db.ygoprodeck.com/api/v7/cardinfo.php?id=${chunk.joinToString(",")}") ?: return@flatMap emptyList())
        }.associateBy { it.sourceId }.filterKeys { it in sourceIds }
    }

    companion object {
        /** One result per printing (card × set × rarity), each with that printing's price. */
        fun parseList(json: String): List<CardResult> = JSONObject(json).optJSONArray("data").objects().flatMap { c ->
            val id = c.optLong("id")
            val name = c.str("name") ?: return@flatMap emptyList()
            val image = c.optJSONArray("card_images").objects().firstOrNull()?.str("image_url")
            val fallback = c.optJSONArray("card_prices").objects().firstOrNull()?.dbl("tcgplayer_price")
            val sets = c.optJSONArray("card_sets").objects()
            val info = CardInfoParser.yugioh(c)
            if (sets.isEmpty()) listOf(
                CardResult(CardGame.YUGIOH, "$id||", name, null, null, null, null, null, image, mapOf(CardFinish.NORMAL to fallback), info = info)
            ) else sets.map { s ->
                val code = s.str("set_code")
                val rarity = s.str("set_rarity")
                CardResult(
                    CardGame.YUGIOH, "$id|${code.orEmpty()}|${rarity.orEmpty()}", name,
                    setName = s.str("set_name"), setCode = code?.substringBefore('-'), number = code,
                    rarity = rarity, setTotal = null, imageUrl = image,
                    prices = mapOf(CardFinish.NORMAL to (s.dbl("set_price") ?: fallback)),
                    info = info,
                )
            }
        }

        /** set name → number of cards, from cardsets.php. */
        fun parseSetTotals(json: String): Map<String, Int> = JSONArray(json).objects()
            .mapNotNull { s -> s.str("set_name")?.let { it to s.optInt("num_of_cards") } }.filter { it.second > 0 }.toMap()
    }
}

// ================================================================================== One Piece

/**
 * OPTCG API (optcgapi.com) — free, no key, asks for light use. The whole card list is small, so it's
 * downloaded at most weekly ([OnePieceCatalog]) and searched on the phone.
 */
class OnePieceCards(private val catalog: OnePieceCatalog) : CardSource {
    override val game = CardGame.ONE_PIECE
    override val minIntervalMs = 0L

    override fun search(text: String): List<CardResult> = Companion.search(catalog.cards(), text)

    override fun lookup(sourceIds: List<String>): Map<String, CardResult> {
        val all = catalog.cards(refreshIfStale = true).associateBy { it.sourceId }
        return sourceIds.mapNotNull { id -> all[id]?.let { id to it } }.toMap()
    }

    companion object {
        /** "Monkey.D.Luffy", "Ace & Sabo & Luffy" → words: monkey, d, luffy / ace, sabo, luffy. */
        fun words(s: String): List<String> = s.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

        /**
         * Every word you typed, in any order ("ace sabo luffy" finds "Ace & Sabo & Luffy"), or a card
         * number ("OP13-007", "op13"). Exact names first.
         */
        fun search(all: List<CardResult>, text: String): List<CardResult> {
            val q = text.trim().lowercase()
            if (q.isEmpty()) return emptyList()
            val want = CardWords.words(q)
            val compact = q.filter { it.isLetterOrDigit() }
            return all.filter { r ->
                val num = r.number?.lowercase()?.filter { it.isLetterOrDigit() }.orEmpty()
                CardWords.matches(want, listOf(r.name)) || (num.isNotEmpty() && compact.isNotEmpty() && num.startsWith(compact))
            }.let { CardWords.rank(text, it) { r -> r.name } }.take(80)
        }

        /** Each entry is one printing; "(Parallel)" and similar variants are separate entries. */
        fun parse(json: String): List<CardResult> = parseRows(json).distinctBy { it.sourceId }

        private fun parseRows(json: String): List<CardResult> {
            val rows = JSONArray(json).objects()
            val perSet = rows.groupBy { it.str("set_id") }.mapValues { (_, v) -> v.mapNotNull { it.str("card_set_id") }.distinct().size }
            return rows.mapNotNull { c ->
                val number = c.str("card_set_id") ?: return@mapNotNull null
                val raw = c.str("card_name") ?: return@mapNotNull null
                val variant = Regex("\\((Parallel|Alternate Art|Manga|SP|Box Topper|Reprint|Pre-Release|Jolly Roger Foil)\\)", RegexOption.IGNORE_CASE)
                    .find(raw)?.groupValues?.get(1)
                val finish = when {
                    variant == null -> CardFinish.NORMAL
                    variant.equals("Parallel", true) || variant.equals("Alternate Art", true) -> CardFinish.PARALLEL
                    else -> CardFinish.OTHER
                }
                val name = raw.replace(Regex("\\s*\\((?:\\d+|Parallel|Alternate Art|Manga|SP|Box Topper|Reprint|Pre-Release|Jolly Roger Foil)\\)", RegexOption.IGNORE_CASE), "").trim()
                CardResult(
                    CardGame.ONE_PIECE, "$number|$raw", name,
                    setName = c.str("set_name"), setCode = c.str("set_id"), number = number,
                    rarity = c.str("rarity"), setTotal = perSet[c.str("set_id")],
                    imageUrl = c.str("card_image"),
                    prices = mapOf(finish to (c.dbl("market_price") ?: c.dbl("inventory_price"))),
                    info = CardInfoParser.onePiece(c),
                )
            }
        }
    }
}

/** The One Piece card list, cached on the phone and refreshed at most once a week. */
interface OnePieceCatalog {
    fun cards(refreshIfStale: Boolean = true): List<CardResult>
}
