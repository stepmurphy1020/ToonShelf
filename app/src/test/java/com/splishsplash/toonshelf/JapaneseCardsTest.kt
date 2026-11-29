package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.JapaneseCards
import com.splishsplash.toonshelf.collection.TcgCsv
import com.splishsplash.toonshelf.data.CardFinish
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JapaneseCardsTest {
    private val names = mapOf("muk" to "ベトベトン", "kangaskhan" to "ガルーラ", "mrmime" to "バリヤード", "mew" to "ミュウ", "mewtwo" to "ミュウツー")

    @Test fun englishNamesBecomeJapanese() {
        assertEquals(JapaneseCards.Query("ベトベトン", "アローラ", null), JapaneseCards.parse("alolan muk", names))
        assertEquals(JapaneseCards.Query("ベトベトン", "アローラ", null), JapaneseCards.parse("Muk & Alolan Muk", names))
        assertEquals(JapaneseCards.Query("ガルーラ", null, "192"), JapaneseCards.parse("kangaskhan 192", names))
        assertEquals(JapaneseCards.Query("バリヤード", null, null), JapaneseCards.parse("Mr. Mime", names))
        // The longer name wins: "mewtwo" isn't read as "mew".
        assertEquals("ミュウツー", JapaneseCards.parse("mewtwo", names)?.japanese)
        assertEquals(JapaneseCards.Query("ガルーラ", null, null), JapaneseCards.parse("ガルーラ", names))
        assertNull(JapaneseCards.parse("not a pokemon", names))
    }

    @Test fun regionalFormsAndNumbersNarrowTheList() {
        val json = """[{"id":"SV2a-089","localId":"089","name":"ベトベトン","image":"https://assets.tcgdex.net/ja/SV/SV2a/089"},
            {"id":"SM10-109","localId":"109","name":"ベトベトン&アローラベトベトンGX"},{"id":"SM8a-019","localId":"019","name":"アローラベトベトン"}]"""
        val alolan = JapaneseCards.parseList(json, JapaneseCards.Query("ベトベトン", "アローラ", null)).map { it.id }
        assertEquals(listOf("SM8a-019", "SM10-109"), alolan)
        assertEquals(listOf("SV2a-089"), JapaneseCards.parseList(json, JapaneseCards.Query("ベトベトン", null, "89")).map { it.id })
    }

    @Test fun tcgplayerGivesTheEnglishNameSetAndPrice() {
        val group = TcgCsv.Group(23689, "SM10: Double Blaze", "SM10")
        val product = TcgCsv.Product("Muk & Alolan Muk GX - 109/095", "https://www.tcgplayer.com/product/573707", mapOf(CardFinish.HOLO to 42.5), 573707)
        val r = JapaneseCards.result("SM10-109", "ベトベトン&アローラベトベトンGX", group, product)
        assertEquals("tcgdex-ja:SM10-109", r.sourceId)
        assertEquals("Muk & Alolan Muk GX", r.name)
        assertEquals("Double Blaze", r.setName)
        assertEquals("109", r.number)
        assertEquals(42.5, r.priceFor(CardFinish.HOLO)!!, 0.0)
        assertEquals("https://tcgplayer-cdn.tcgplayer.com/product/573707_in_1000x1000.jpg", r.imageUrl)
        // Not on TCGplayer: the Japanese name and TCGdex's picture.
        val bare = JapaneseCards.result("SV2a-089", "ベトベトン", null, null, "https://assets.tcgdex.net/ja/SV/SV2a/089")
        assertEquals("ベトベトン", bare.name)
        assertEquals("https://assets.tcgdex.net/ja/SV/SV2a/089/high.png", bare.imageUrl)
    }
}
