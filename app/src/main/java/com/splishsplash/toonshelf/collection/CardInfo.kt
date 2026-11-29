package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One marketplace's price for a card (null when it only has a link), in [currency] ("$" or "€"). */
data class MarketPrice(val market: String, val price: Double?, val currency: String, val url: String?)

/**
 * Everything the card database says about a printing beyond the basics: a list of details
 * ("Illustrator" to "Ken Sugimori") and marketplace prices per finish (null = every finish).
 */
data class CardInfo(
    val details: List<Pair<String, String>>,
    val markets: Map<CardFinish?, List<MarketPrice>> = emptyMap(),
) {
    fun pricesFor(finish: CardFinish): List<MarketPrice> = markets[finish] ?: markets[null] ?: markets.values.firstOrNull().orEmpty()
}

// Pure: parsing the extra info from each database's JSON, and links to the marketplaces.
object CardInfoParser {
    private val released = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

    private fun JSONObject.s(k: String): String? = if (!has(k) || isNull(k)) null else optString(k).trim().ifEmpty { null }
    private fun JSONObject.d(k: String): Double? = if (!has(k) || isNull(k)) null else optString(k).toDoubleOrNull()

    /** "2025/05/30" or "2025-05-30" → "May 30, 2025". */
    fun date(raw: String?): String? = raw?.replace('/', '-')?.let { runCatching { LocalDate.parse(it).format(released) }.getOrNull() }

    private fun list(o: JSONObject, k: String): List<String> = o.optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).ifEmpty { null } } }.orEmpty()

    /** Pokémon TCG API card: details, plus TCGplayer (USD, per finish) and Cardmarket (EUR) prices. */
    fun pokemon(c: JSONObject): CardInfo {
        val set = c.optJSONObject("set") ?: JSONObject()
        val details = listOfNotNull(
            c.s("supertype")?.let { st -> "Card type" to (listOf(st) + list(c, "subtypes")).joinToString(" · ") },
            list(c, "types").takeIf { it.isNotEmpty() }?.let { "Energy" to it.joinToString(", ") },
            c.s("hp")?.let { "HP" to it },
            c.s("rarity")?.let { "Rarity" to it },
            c.s("number")?.let { n -> "Number" to (set.optInt("printedTotal").takeIf { it > 0 }?.let { "$n/$it" } ?: n) },
            c.s("artist")?.let { "Illustrator" to it },
            date(set.s("releaseDate"))?.let { "Released" to it },
            set.s("series")?.let { "Series" to it },
            list(c, "nationalPokedexNumbers").takeIf { it.isNotEmpty() }?.let { "National Pokédex" to it.joinToString(", ") },
            c.s("regulationMark")?.let { "Regulation mark" to it },
        )
        val markets = LinkedHashMap<CardFinish?, MutableList<MarketPrice>>()
        val tp = c.optJSONObject("tcgplayer")
        tp?.optJSONObject("prices")?.let { prices ->
            prices.keys().forEach { k ->
                val p = prices.optJSONObject(k) ?: return@forEach
                val f = PokemonCards.finishOf(k)
                if (markets[f]?.any { it.market == "TCGplayer" } == true) return@forEach
                markets.getOrPut(f) { mutableListOf() } += MarketPrice("TCGplayer", p.d("market") ?: p.d("mid"), "$", tp.s("url"))
            }
        }
        c.optJSONObject("cardmarket")?.let { cm ->
            val p = cm.optJSONObject("prices") ?: JSONObject()
            val url = cm.s("url")
            val normal = MarketPrice("Cardmarket", p.d("trendPrice") ?: p.d("averageSellPrice"), "€", url)
            val reverse = MarketPrice("Cardmarket", p.d("reverseHoloTrend") ?: p.d("reverseHoloSell"), "€", url)
            if (markets.isEmpty()) markets[null] = mutableListOf()
            markets.keys.toList().forEach { f -> markets.getValue(f) += if (f == CardFinish.REVERSE_HOLO) reverse else normal }
        }
        return CardInfo(details, markets)
    }

    /** Scryfall card: details, plus TCGplayer (USD) and Cardmarket (EUR) prices per finish. */
    fun magic(c: JSONObject): CardInfo {
        val details = listOfNotNull(
            c.s("type_line")?.let { "Type" to it },
            c.s("mana_cost")?.let { "Mana cost" to it },
            c.s("rarity")?.let { "Rarity" to it.replaceFirstChar { ch -> ch.uppercase() } },
            c.s("collector_number")?.let { "Number" to it },
            c.s("artist")?.let { "Illustrator" to it },
            date(c.s("released_at"))?.let { "Released" to it },
            c.s("set_name")?.let { "Set" to it },
        )
        val prices = c.optJSONObject("prices") ?: JSONObject()
        val uris = c.optJSONObject("purchase_uris") ?: JSONObject()
        fun two(usd: String, eur: String) = listOf(
            MarketPrice("TCGplayer", prices.d(usd), "$", uris.s("tcgplayer")),
            MarketPrice("Cardmarket", prices.d(eur), "€", uris.s("cardmarket")),
        )
        return CardInfo(
            details,
            mapOf(CardFinish.NORMAL to two("usd", "eur"), CardFinish.FOIL to two("usd_foil", "eur_foil"), CardFinish.ETCHED to two("usd_etched", "eur")),
        )
    }

    /** YGOPRODeck card: details, plus its price list (TCGplayer, Cardmarket, eBay, Amazon, CoolStuffInc). */
    fun yugioh(c: JSONObject): CardInfo {
        val details = listOfNotNull(
            (c.s("humanReadableCardType") ?: c.s("type"))?.let { "Card type" to it },
            c.s("attribute")?.let { "Attribute" to it },
            c.s("race")?.let { "Type" to it },
            c.optInt("level", 0).takeIf { it > 0 }?.let { "Level" to it.toString() },
            if (c.has("atk")) "ATK / DEF" to "${c.optInt("atk")} / ${if (c.has("def")) c.optInt("def").toString() else "–"}" else null,
            c.s("archetype")?.let { "Archetype" to it },
        )
        val p = c.optJSONArray("card_prices")?.optJSONObject(0) ?: JSONObject()
        val markets = listOf(
            MarketPrice("TCGplayer", p.d("tcgplayer_price"), "$", null),
            MarketPrice("Cardmarket", p.d("cardmarket_price"), "€", null),
            MarketPrice("eBay", p.d("ebay_price"), "$", null),
            MarketPrice("Amazon", p.d("amazon_price"), "$", null),
            MarketPrice("CoolStuffInc", p.d("coolstuffinc_price"), "$", null),
        ).filter { it.price != null && it.price > 0 }
        return CardInfo(details, mapOf(null to markets))
    }

    /** OPTCG API card: a few details and its TCGplayer market price. */
    fun onePiece(c: JSONObject): CardInfo = CardInfo(
        listOfNotNull(
            c.s("card_type")?.let { "Card type" to it },
            c.s("card_color")?.let { "Colour" to it },
            c.s("rarity")?.let { "Rarity" to it },
            c.s("card_cost")?.let { "Cost" to it },
            c.s("card_power")?.let { "Power" to it },
            c.s("sub_types")?.let { "Types" to it },
            c.s("attribute")?.let { "Attribute" to it },
        ),
        mapOf(null to listOfNotNull(c.d("market_price")?.let { MarketPrice("TCGplayer", it, "$", null) })),
    )
}

object MarketLinks {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** What to search for: name, then the number and set so the right printing comes first. */
    fun query(c: Card): String =
        if (c.game == CardGame.FUNKO) listOfNotNull("Funko Pop", c.name, c.number?.let { "#$it" }, c.rarity?.substringBefore(" · ")).joinToString(" ")
        // Only the set's main name: "Trading Card Game Classic: Blastoise & Suicune ex Deck" would pull in Blastoise and Suicune listings.
        else listOfNotNull(c.name, c.number?.takeIf { c.game != CardGame.YUGIOH }, c.setName?.substringBefore(':')?.trim()?.ifEmpty { null }).joinToString(" ")

    private fun cardmarketGame(g: CardGame) = when (g) {
        CardGame.POKEMON -> "Pokemon"; CardGame.MAGIC -> "Magic"; CardGame.YUGIOH -> "YuGiOh"; CardGame.ONE_PIECE -> "OnePiece"
        else -> null
    }

    /**
     * The price tiles for a card: the database's prices for this finish (with their links), then
     * search links for the big marketplaces it didn't cover. eBay links to sold listings, which is
     * what a card actually goes for. Sports and other cards get TCGplayer and eBay searches.
     */
    fun tiles(card: Card, info: CardInfo?, finish: CardFinish): List<MarketPrice> {
        val q = query(card)
        val known = info?.pricesFor(finish).orEmpty().map { m ->
            m.copy(url = m.url ?: searchUrl(m.market, card, q))
        }
        val have = known.map { it.market }.toSet()
        // Pops: eBay sold listings (what they really go for), Mercari, and hobbyDB's catalogue.
        if (card.game == CardGame.FUNKO) return listOf("eBay", "Mercari", "hobbyDB").map { MarketPrice(it, null, "$", searchUrl(it, card, q)) }
        val extra = listOfNotNull(
            "TCGplayer".takeIf { it !in have && card.game != CardGame.SPORTS },
            "Cardmarket".takeIf { it !in have && cardmarketGame(card.game) != null },
            "CardTrader".takeIf { card.game != CardGame.SPORTS && card.game != CardGame.OTHER },
            "eBay".takeIf { it !in have },
        ).map { MarketPrice(it, null, "$", searchUrl(it, card, q)) }
        // eBay from the database (Yu-Gi-Oh!) still gets the sold-listings link.
        return known + extra
    }

    fun searchUrl(market: String, card: Card, q: String = query(card)): String? = when (market) {
        "TCGplayer" -> "https://www.tcgplayer.com/search/all/product?q=${enc(q)}"
        "Cardmarket" -> cardmarketGame(card.game)?.let { "https://www.cardmarket.com/en/$it/Products/Search?searchString=${enc(card.name)}" }
        "CardTrader" -> "https://www.cardtrader.com/search?q=${enc(q)}"
        "eBay" -> "https://www.ebay.com/sch/i.html?_nkw=${enc(q + if (card.isGraded) " ${card.grader?.label} ${card.grade}" else "")}&LH_Sold=1&LH_Complete=1"
        "Amazon" -> "https://www.amazon.com/s?k=${enc(q)}"
        "Mercari" -> "https://www.mercari.com/search/?keyword=${enc(q)}&itemStatuses=2"
        "hobbyDB" -> "https://www.hobbydb.com/marketplaces/hobbydb/catalog_items?filters%5Bq%5D=${enc(q)}"
        "CoolStuffInc" -> "https://www.coolstuffinc.com/main_search.php?pa=searchOnName&page=1&q=${enc(card.name)}"
        else -> null
    }
}
