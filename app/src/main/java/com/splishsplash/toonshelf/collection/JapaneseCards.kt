package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.online.Http
import org.json.JSONArray
import java.io.IOException

/**
 * Japanese Pokémon card search. You type the English name ("alolan muk"); it becomes the Japanese
 * one (アローラベトベトン) from PokeAPI's name list, TCGdex finds the Japanese cards, and TCGplayer's
 * Japanese catalogue (via TCGCSV) gives each its English name, set, US price and a sharp scan.
 */
object JapaneseCards {
    const val PREFIX = "tcgdex-ja:"
    private const val API = "https://api.tcgdex.net/v2/ja"

    /** English → Japanese species names; read once from the app's assets (pokemon-ja.tsv). */
    @Volatile var names: Map<String, String> = emptyMap()

    fun loadNames(tsv: String) {
        names = tsv.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { line ->
            val (en, ja) = line.split('\t').takeIf { it.size >= 2 } ?: return@mapNotNull null
            key(en) to ja.trim()
        }.toMap()
    }

    private fun key(s: String) = s.lowercase().replace("é", "e").filter { it.isLetterOrDigit() }

    private val REGIONS = mapOf("alolan" to "アローラ", "galarian" to "ガラル", "hisuian" to "ヒスイ", "paldean" to "パルデア")

    /** What to ask TCGdex for: the Japanese species name, a regional form to prefer, and a number. */
    data class Query(val japanese: String, val region: String?, val number: String?)

    /** "alolan muk 109" → ベトベトン, アローラ, 109. Japanese text is used as it is. Null when no Pokémon name is in it. */
    fun parse(text: String, names: Map<String, String> = this.names): Query? {
        val t = text.trim()
        val m = Regex("^(.*?)\\s+#?(\\w*\\d\\w*)(?:/\\d+)?$").find(t)
        val (words, number) = if (m != null) m.groupValues[1] to m.groupValues[2] else t to null
        if (words.any { Character.UnicodeBlock.of(it).let { b -> b == Character.UnicodeBlock.KATAKANA || b == Character.UnicodeBlock.HIRAGANA || b == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS } }) {
            return Query(words.trim(), null, number)
        }
        val tokens = words.lowercase().split(Regex("[\\s&,]+")).filter { it.isNotBlank() }
        val region = tokens.firstNotNullOfOrNull { REGIONS[it] }
        // The longest run of words that's a Pokémon name ("mr mime", "tapu koko", "muk").
        var best: String? = null
        for (i in tokens.indices) for (j in tokens.size downTo i + 1) {
            val ja = names[key(tokens.subList(i, j).joinToString(""))] ?: continue
            if (best == null || ja.length > best.length) best = ja
            break
        }
        return best?.let { Query(it, region, number) }
    }

    data class Hit(val id: String, val name: String, val image: String?)

    /** TCGdex's list → cards (id, Japanese name, picture), only the regional form when one was asked for. */
    fun parseList(json: String, q: Query): List<Hit> {
        val a = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val want = TcgCsv.numberKey(q.number)
        val all = (0 until a.length()).mapNotNull { a.optJSONObject(it) }
            .filter { want == null || TcgCsv.numberKey(it.optString("localId")) == want }
            .mapNotNull { o -> o.optString("id").ifEmpty { null }?.let { Hit(it, o.optString("name"), o.optString("image").ifEmpty { null }) } }
            .reversed()
        return if (q.region == null) all else all.filter { q.region in it.name }.ifEmpty { all }
    }

    /** "Muk & Alolan Muk GX - 109/095" → "Muk & Alolan Muk GX". */
    fun cleanName(name: String): String = name.replace(Regex("\\s+-\\s+[A-Za-z]*\\d+[A-Za-z]*(/\\d+)?\\s*$"), "").trim()

    /** One TCGdex card joined with its TCGplayer product (when TCGplayer has it). */
    fun result(id: String, japaneseName: String, group: TcgCsv.Group?, product: TcgCsv.Product?, image: String? = null): CardResult {
        val setId = id.substringBeforeLast('-')
        val local = id.substringAfterLast('-')
        val number = if (local.all(Char::isDigit)) local.trimStart('0').ifEmpty { "0" } else local
        val setName = group?.name?.substringAfter(": ", group.name)
        val prices: Map<CardFinish, Double?> = product?.prices?.filterKeys { it != CardFinish.OTHER }?.ifEmpty { null }
            ?: mapOf(CardFinish.NORMAL to null)
        val info = CardInfo(
            listOf("Japanese name" to japaneseName, "Language" to "Japanese"),
            prices.filterValues { it != null }.mapValues { (_, v) -> listOf(MarketPrice("TCGplayer", v, "$", product?.url)) },
        )
        return CardResult(
            CardGame.POKEMON, PREFIX + id, product?.let { cleanName(it.name) } ?: japaneseName,
            setName = setName ?: setId, setCode = setId.uppercase(), number = number, rarity = null, setTotal = null,
            imageUrl = product?.image ?: image?.let { "$it/high.png" },
            prices = prices, info = info,
        )
    }

    /** Japanese cards for [text]: up to [limit], with at most [maxSets] TCGplayer sets downloaded. */
    @Throws(IOException::class)
    fun search(text: String, limit: Int = 30, maxSets: Int = 10): List<CardResult> {
        val q = parse(text) ?: return emptyList()
        val list = parseList(Http.fetch("TCGdex", "$API/cards?name=${Http.enc(q.japanese)}") ?: return emptyList(), q).take(limit)
        if (list.isEmpty()) return emptyList()
        val groups = runCatching { TcgCsv.groups(TcgCsv.JAPANESE) }.getOrDefault(emptyList())
        fun groupOf(id: String) = id.substringBeforeLast('-').let { s -> groups.firstOrNull { it.abbreviation.equals(s, ignoreCase = true) } }
        val wanted = list.mapNotNull { groupOf(it.id)?.id }.distinct().take(maxSets).toSet()
        val sets = wanted.associateWith { g -> runCatching { TcgCsv.set(g, TcgCsv.JAPANESE) }.getOrDefault(emptyMap()) }
        return list.map { h ->
            val g = groupOf(h.id)
            val product = g?.let { sets[it.id] }?.let { TcgCsv.pick(it, h.id.substringAfterLast('-'), null) }
            result(h.id, h.name, g, product, h.image)
        }
    }
}
