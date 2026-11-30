package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.online.Http
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * TCGdex (api.tcgdex.net): a free, open Pokémon card database with TCGplayer prices and sharp
 * pictures. ToonShelf uses it when the Pokémon TCG API is down. Cards found here keep a
 * "tcgdex:" source id, so later lookups come back here too.
 */
object TcgDex {
    private const val API = "https://api.tcgdex.net/v2/en"
    const val PREFIX = "tcgdex:"

    // ------------------------------------------------------------------ pure (unit-tested)

    /** The search list: card ids, newest sets last on TCGdex, so they're turned around. */
    fun parseSearch(json: String, number: String? = null): List<String> {
        val a = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val want = TcgCsv.numberKey(number)
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
            .filter { want == null || TcgCsv.numberKey(it.optString("localId")) == want }
            .mapNotNull { it.optString("id").ifEmpty { null } }.reversed()
    }

    fun finishOf(key: String): CardFinish = when (key.lowercase()) {
        "normal", "unlimited" -> CardFinish.NORMAL
        "holofoil", "holo", "unlimited-holofoil" -> CardFinish.HOLO
        "reverse-holofoil", "reverse" -> CardFinish.REVERSE_HOLO
        "1st-edition", "1st-edition-holofoil", "1st-edition-normal", "firstedition" -> CardFinish.FIRST_EDITION
        else -> CardFinish.OTHER
    }

    /** One card's page → a result, with TCGplayer prices per finish. */
    fun parseCard(json: String): CardResult? {
        val c = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val id = c.optString("id").ifEmpty { return null }
        val name = c.optString("name").trim().ifEmpty { return null }
        val set = c.optJSONObject("set") ?: JSONObject()
        val prices = LinkedHashMap<CardFinish, Double?>()
        val tp = c.optJSONObject("pricing")?.optJSONObject("tcgplayer")
        tp?.keys()?.forEach { k ->
            val p = tp.optJSONObject(k) ?: return@forEach
            val f = finishOf(k)
            if (f == CardFinish.OTHER) return@forEach
            val v = p.optDouble("marketPrice").takeIf { !it.isNaN() && it > 0 } ?: p.optDouble("midPrice").takeIf { !it.isNaN() && it > 0 }
            if (prices[f] == null) prices[f] = v
        }
        if (prices.isEmpty()) c.optJSONObject("variants")?.let { v ->
            if (v.optBoolean("normal")) prices[CardFinish.NORMAL] = null
            if (v.optBoolean("holo")) prices[CardFinish.HOLO] = null
            if (v.optBoolean("reverse")) prices[CardFinish.REVERSE_HOLO] = null
            if (v.optBoolean("firstEdition")) prices[CardFinish.FIRST_EDITION] = null
        }
        val number = c.optString("localId").let { n -> if (n.all(Char::isDigit)) n.trimStart('0').ifEmpty { "0" } else n }.ifEmpty { null }
        val details = listOfNotNull(
            c.optString("category").ifEmpty { null }?.let { "Card type" to it },
            c.optJSONArray("types")?.let { a -> (0 until a.length()).map { a.optString(it) } }?.takeIf { it.isNotEmpty() }?.let { "Energy" to it.joinToString(", ") },
            c.optInt("hp").takeIf { it > 0 }?.let { "HP" to it.toString() },
            c.optString("rarity").ifEmpty { null }?.let { "Rarity" to it },
            c.optString("illustrator").ifEmpty { null }?.let { "Illustrator" to it },
        )
        val markets: Map<CardFinish?, List<MarketPrice>> = prices.filterValues { it != null }.mapValues { (_, v) -> listOf(MarketPrice("TCGplayer", v, "$", null)) }
        return CardResult(
            CardGame.POKEMON, PREFIX + id, name,
            setName = set.optString("name").ifEmpty { null }, setCode = set.optString("id").ifEmpty { null }?.uppercase(),
            number = number, rarity = c.optString("rarity").ifEmpty { null },
            setTotal = set.optJSONObject("cardCount")?.optInt("official")?.takeIf { it > 0 },
            imageUrl = c.optString("image").ifEmpty { null }?.let { "$it/high.png" },
            prices = prices, info = CardInfo(details, markets),
        )
    }

    // ------------------------------------------------------------------ network

    private val pool = Executors.newFixedThreadPool(6)

    /** Cards by name (and number when given): up to [limit], each with its set and prices. */
    @Throws(IOException::class)
    fun search(name: String, number: String?, limit: Int = 30): List<CardResult> {
        // Numbers are matched here: TCGdex writes newer ones with zeros ("025").
        val key = CardWords.keyWord(name) ?: return emptyList()
        fun ask(word: String): List<JSONObject> {
            val list = runCatching { JSONArray(Http.fetch("TCGdex", "$API/cards?name=${Http.enc(word)}") ?: "[]") }.getOrNull() ?: return emptyList()
            // TCGdex matches the words only side by side: ask for one, keep the cards with every word (accents aside).
            return (0 until list.length()).mapNotNull { list.optJSONObject(it) }.filter { CardWords.matches(name, it.optString("name")) }
        }
        // "flabebe" → Flabébé: if the whole word finds nothing, ask for it up to its first accent-prone vowel ("flab").
        val cut = (3 until key.length).firstOrNull { key[it] in "aeiou" } ?: key.length
        val found = ask(key).ifEmpty { if (cut < key.length) ask(key.substring(0, cut)) else emptyList() }
        val kept = JSONArray(found)
        val ids = parseSearch(kept.toString(), number).take(limit)
        return CardWords.rank(name, cards(ids)) { it.name }
    }

    /** Full entries for these TCGdex ids (without the "tcgdex:" prefix), fetched a few at a time. */
    @Throws(IOException::class)
    fun cards(ids: List<String>): List<CardResult> {
        if (ids.isEmpty()) return emptyList()
        val jobs = ids.map { id -> pool.submit(Callable { runCatching { Http.fetch("TCGdex", "$API/cards/${Http.enc(id)}") }.getOrNull()?.let(::parseCard) }) }
        return jobs.mapNotNull { runCatching { it.get(30, TimeUnit.SECONDS) }.getOrNull() }
    }
}
