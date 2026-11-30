package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.online.Http
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * One Piece cards from TCGplayer's catalogue (via TCGCSV), for when the OPTCG API is down or
 * hasn't added the newest sets yet. Rows come out in the OPTCG API's own shape, so the catalogue
 * file and [OnePieceCards.parse] treat both the same.
 */
object OnePieceTcg {
    private const val ROOT = "https://tcgcsv.com/tcgplayer/68"

    /** "OP13-007" → "OP13"; "ST22-001" → "ST22"; "P-001" → "P". */
    fun prefixOf(number: String): String = number.substringBefore('-').uppercase()

    /** A set's code from TCGplayer's abbreviation: "ST-22" → "ST22", "OP14-EB04" → "OP14", "OP13 RE" → "OP13". */
    fun codeOf(abbreviation: String?): String? = abbreviation?.trim()?.substringBefore(' ')?.let { a ->
        val m = Regex("^([A-Za-z]+)-?(\\d+)").find(a) ?: return@let null
        (m.groupValues[1] + m.groupValues[2]).uppercase()
    }

    /** One set's products and prices → OPTCG-shaped rows (cards only; packs and boxes have no number). */
    fun rows(productsJson: String, pricesJson: String, setName: String): List<JSONObject> {
        val price = HashMap<Int, Double>()
        JSONObject(pricesJson).optJSONArray("results").objs().forEach { p ->
            val v = p.optDouble("marketPrice").takeIf { !it.isNaN() && it > 0 } ?: p.optDouble("midPrice").takeIf { !it.isNaN() && it > 0 } ?: return@forEach
            price.merge(p.optInt("productId"), v) { a, _ -> a }
        }
        return JSONObject(productsJson).optJSONArray("results").objs().mapNotNull { p ->
            val ext = p.optJSONArray("extendedData").objs().associate { it.optString("name") to it.optString("value") }
            val number = ext["Number"]?.trim()?.ifEmpty { null } ?: return@mapNotNull null
            val id = p.optInt("productId")
            JSONObject()
                .put("card_set_id", number)
                .put("card_name", p.optString("name").trim())
                .put("set_name", setName)
                .put("set_id", prefixOf(number))
                .put("rarity", ext["Rarity"] ?: JSONObject.NULL)
                .put("card_image", if (id > 0) "https://tcgplayer-cdn.tcgplayer.com/product/${id}_in_1000x1000.jpg" else JSONObject.NULL)
                .put("market_price", price[id] ?: JSONObject.NULL)
                .put("card_text", ext["Description"]?.replace(Regex("<[^>]+>"), "") ?: JSONObject.NULL)
                .put("card_cost", ext["Cost"] ?: JSONObject.NULL)
                .put("card_power", ext["Power"] ?: JSONObject.NULL)
                .put("card_color", ext["Color"] ?: JSONObject.NULL)
                .put("card_type", ext["CardType"] ?: JSONObject.NULL)
        }
    }

    /**
     * Rows for the sets [have] doesn't cover (set codes like "OP13"), or every set when [all].
     * Sets without a code (promos) come along only with [all] or when nothing else covers promos.
     */
    @Throws(IOException::class)
    fun fetch(have: Set<String>, all: Boolean): List<JSONObject> {
        val groups = JSONObject(Http.fetch("TCGCSV", "$ROOT/groups") ?: throw IOException("TCGCSV has no One Piece sets"))
            .optJSONArray("results").objs()
        val wanted = groups.filter { g ->
            val code = codeOf(g.optString("abbreviation").ifEmpty { null })
            all || (code != null && code !in have) || (code == null && "P" !in have)
        }
        return wanted.flatMap { g ->
            val id = g.optInt("groupId")
            runCatching {
                val products = Http.fetch("TCGCSV", "$ROOT/$id/products") ?: return@runCatching emptyList()
                val prices = Http.fetch("TCGCSV", "$ROOT/$id/prices") ?: """{"results":[]}"""
                rows(products, prices, g.optString("name").substringAfter(": ").trim())
            }.getOrDefault(emptyList())
        }
    }

    private fun JSONArray?.objs(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
}
