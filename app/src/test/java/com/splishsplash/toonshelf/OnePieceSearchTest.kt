package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.OnePieceCards
import com.splishsplash.toonshelf.collection.OnePieceTcg
import com.splishsplash.toonshelf.data.CardFinish
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Test

class OnePieceSearchTest {
    private val products = """{"results":[
        {"productId":657260,"name":"Ace & Sabo & Luffy","extendedData":[{"name":"Rarity","value":"SR"},{"name":"Number","value":"OP13-007"}]},
        {"productId":657261,"name":"Ace & Sabo & Luffy (Alternate Art)","extendedData":[{"name":"Rarity","value":"SR"},{"name":"Number","value":"OP13-007"}]},
        {"productId":657262,"name":"Monkey.D.Luffy","extendedData":[{"name":"Rarity","value":"L"},{"name":"Number","value":"OP13-001"}]},
        {"productId":1,"name":"Booster Box","extendedData":[]}]}"""
    private val prices = """{"results":[{"productId":657260,"marketPrice":3.1,"subTypeName":"Normal"},{"productId":657261,"marketPrice":40.0,"subTypeName":"Foil"}]}"""

    @Test fun tcgplayerRowsReadLikeTheOptcgApi() {
        val rows = OnePieceTcg.rows(products, prices, "Carrying On His Will")
        val all = OnePieceCards.parse(JSONArray(rows + rows).toString()) // duplicates collapse
        assertEquals(3, all.size)
        val aa = all.first { it.name == "Ace & Sabo & Luffy" && it.finishes == listOf(CardFinish.PARALLEL) }
        assertEquals(40.0, aa.priceFor(CardFinish.PARALLEL)!!, 0.0)
        assertEquals("OP13", aa.setCode)
        assertEquals("https://tcgplayer-cdn.tcgplayer.com/product/657261_in_1000x1000.jpg", aa.imageUrl)
        assertEquals("OP13", OnePieceTcg.codeOf("OP13 RE"))
        assertEquals("ST22", OnePieceTcg.codeOf("ST-22"))
        assertEquals("OP14", OnePieceTcg.codeOf("OP14-EB04"))
    }

    @Test fun wordsInAnyOrderAndNumbers() {
        val all = OnePieceCards.parse(JSONArray(OnePieceTcg.rows(products, prices, "Carrying On His Will")).toString())
        fun names(q: String) = OnePieceCards.search(all, q).map { it.number + " " + it.name }.toSet()
        assertEquals(setOf("OP13-007 Ace & Sabo & Luffy"), names("ace sabo luffy"))
        assertEquals(setOf("OP13-007 Ace & Sabo & Luffy"), names("luffy ace sabo"))
        assertEquals(setOf("OP13-007 Ace & Sabo & Luffy", "OP13-001 Monkey.D.Luffy"), names("luffy"))
        assertEquals(setOf("OP13-001 Monkey.D.Luffy"), names("monkey d luffy"))
        assertEquals(setOf("OP13-007 Ace & Sabo & Luffy"), names("OP13-007"))
        assertEquals(3, OnePieceCards.search(all, "op13").size)
    }
}
