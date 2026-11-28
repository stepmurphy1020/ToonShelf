package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.CardInfoParser
import com.splishsplash.toonshelf.collection.MarketLinks
import com.splishsplash.toonshelf.collection.PokemonCards
import com.splishsplash.toonshelf.collection.YgoCards
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.Grader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardInfoTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource("cards/$name")!!.readText(Charsets.UTF_8)

    @Test fun pokemonDetailsAndMarkets() {
        val r = PokemonCards.parseList(res("pokemon-search.json")).first { it.sourceId == "gym2-2" }
        val info = r.info!!
        val d = info.details.toMap()
        assertEquals("Ken Sugimori", d["Illustrator"])
        assertEquals("Fire", d["Energy"])
        assertEquals("2/132", d["Number"])
        assertEquals("Oct 16, 2000", d["Released"])
        assertEquals("6", d["National Pokédex"])
        assertEquals("Gym", d["Series"])
        // Variants it comes in, each with TCGplayer (USD) and Cardmarket (EUR).
        assertEquals(setOf(CardFinish.FIRST_EDITION, CardFinish.HOLO), r.finishes.toSet())
        val holo = info.pricesFor(CardFinish.HOLO)
        assertEquals(listOf("TCGplayer", "Cardmarket"), holo.map { it.market })
        assertEquals("€", holo[1].currency)
        assertEquals(630.65, holo[1].price!!, 0.001)
        assertTrue(holo[0].url!!.contains("tcgplayer/gym2-2"))
    }

    @Test fun yugiohPriceList() {
        val r = YgoCards.parseList(res("ygo-search.json")).first()
        val info = r.info!!
        assertEquals("DARK", info.details.toMap()["Attribute"])
        assertEquals("2500 / 2100", info.details.toMap()["ATK / DEF"])
        assertEquals(listOf("TCGplayer", "Cardmarket", "eBay", "Amazon", "CoolStuffInc"), info.pricesFor(CardFinish.NORMAL).map { it.market })
    }

    @Test fun tilesFillInSearchLinks() {
        val card = Card(game = CardGame.POKEMON, name = "Team Rocket's Houndour", setName = "Destined Rivals", number = "37")
        val tiles = MarketLinks.tiles(card, null, CardFinish.NORMAL)
        assertEquals(listOf("TCGplayer", "Cardmarket", "CardTrader", "eBay"), tiles.map { it.market })
        assertTrue(tiles.all { it.price == null && it.url != null })
        val ebay = tiles.last().url!!
        assertTrue(ebay.contains("LH_Sold=1") && ebay.contains("Houndour"))
        // A slab searches for its grade too; sports cards skip the TCG marketplaces.
        val slab = Card(game = CardGame.SPORTS, name = "Mike Trout", year = "2011", grader = Grader.PSA, grade = "10")
        val st = MarketLinks.tiles(slab, null, CardFinish.NORMAL)
        assertEquals(listOf("eBay"), st.map { it.market })
        assertTrue(st.single().url!!.contains("PSA+10"))
    }

    @Test fun dates() {
        assertEquals("May 30, 2025", CardInfoParser.date("2025/05/30"))
        assertEquals("Jan 2, 2020", CardInfoParser.date("2020-01-02"))
        assertNotNull(CardInfoParser.date("1999-01-09"))
    }
}

class HttpErrorsTest {
    @Test fun serverTroubleIsNotCalledNoConnection() {
        val busy = com.splishsplash.toonshelf.online.Http.explain(com.splishsplash.toonshelf.online.Http.ServerTroubleException("Pokémon TCG API", 500))
        assertTrue(busy.contains("having trouble") && busy.contains("500"))
        assertTrue(com.splishsplash.toonshelf.online.Http.explain(java.net.UnknownHostException("api")).startsWith("No connection"))
        assertTrue(com.splishsplash.toonshelf.online.Http.explain(java.net.SocketTimeoutException(), "Pokémon search").startsWith("Pokémon search took too long"))
    }
}
