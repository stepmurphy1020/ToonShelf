package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.TcgDex
import com.splishsplash.toonshelf.data.CardFinish
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TcgDexTest {
    @Test fun searchListNewestFirst() {
        assertEquals(listOf("me01-164", "base2-21"), TcgDex.parseSearch("""[{"id":"base2-21","name":"Kangaskhan"},{"id":"me01-164","name":"Mega Kangaskhan ex"}]"""))
        assertEquals(emptyList<String>(), TcgDex.parseSearch("not json"))
        assertEquals(listOf("mep-025"), TcgDex.parseSearch("""[{"id":"base2-21","localId":"21"},{"id":"mep-025","localId":"025"}]""", "25"))
    }

    @Test fun cardPageBecomesAResult() {
        val r = TcgDex.parseCard(
            """{"id":"base2-21","localId":"21","name":"Kangaskhan","image":"https://assets.tcgdex.net/en/base/base2/21","rarity":"Rare",
            "illustrator":"Mitsuhiro Arita","set":{"id":"base2","name":"Jungle","cardCount":{"official":64,"total":64}},
            "pricing":{"tcgplayer":{"unit":"USD","1st-edition":{"marketPrice":17.71},"unlimited":{"marketPrice":5.27}}}}"""
        )!!
        assertEquals("tcgdex:base2-21", r.sourceId)
        assertEquals("Jungle", r.setName)
        assertEquals("21", r.number)
        assertEquals(64, r.setTotal)
        assertEquals("https://assets.tcgdex.net/en/base/base2/21/high.png", r.imageUrl)
        assertEquals(17.71, r.priceFor(CardFinish.FIRST_EDITION)!!, 0.0)
        assertEquals(5.27, r.priceFor(CardFinish.NORMAL)!!, 0.0)

        val bare = TcgDex.parseCard("""{"id":"me01-025","localId":"025","name":"X","set":{"name":"Mega Evolution"},"variants":{"holo":true}}""")!!
        assertEquals("25", bare.number)
        assertEquals(listOf(CardFinish.HOLO), bare.finishes)
        assertNull(TcgDex.parseCard("""{}"""))
    }
}
