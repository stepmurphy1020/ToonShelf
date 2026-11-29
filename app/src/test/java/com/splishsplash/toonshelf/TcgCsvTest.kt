package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.CardInfo
import com.splishsplash.toonshelf.collection.CardResult
import com.splishsplash.toonshelf.collection.TcgCsv
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TcgCsvTest {
    private val groups = TcgCsv.parseGroups(
        """{"results":[{"groupId":24688,"name":"ME05: Pitch Black","abbreviation":"PBL"},
        {"groupId":604,"name":"Base Set","abbreviation":"BS"},{"groupId":1,"name":"SM - Cosmic Eclipse","abbreviation":"CEC"},
        {"groupId":2,"name":"SV: Scarlet & Violet Promo Cards","abbreviation":"SVP"},{"groupId":3,"name":"McDonald's Promos 2022","abbreviation":null},
        {"groupId":4,"name":"SV01: Scarlet & Violet Base Set","abbreviation":"SVI"},
        {"groupId":23323,"name":"Trading Card Game Classic","abbreviation":"CLB"}]}"""
    )

    @Test fun setsMatchTheirTcgplayerNames() {
        assertEquals(24688, TcgCsv.groupFor(groups, "Pitch Black")?.id)
        assertEquals(1, TcgCsv.groupFor(groups, "Cosmic Eclipse")?.id)
        assertEquals(2, TcgCsv.groupFor(groups, "Scarlet & Violet Black Star Promos")?.id)
        assertEquals(3, TcgCsv.groupFor(groups, "McDonald's Collection 2022")?.id)
        assertEquals(4, TcgCsv.groupFor(groups, "Scarlet & Violet")?.id)
        assertEquals(604, TcgCsv.groupFor(groups, "Base", "BS")?.id)
        assertEquals(23323, TcgCsv.groupFor(groups, "Trading Card Game Classic: Blastoise & Suicune ex Deck")?.id)
        assertNull(TcgCsv.groupFor(groups, "Nothing Like It"))
    }

    @Test fun pricesJoinByNumberAndFinish() {
        val products = """{"results":[{"productId":10,"name":"Tropius","url":"https://www.tcgplayer.com/product/10",
            "extendedData":[{"name":"Number","value":"001/084"}]},{"productId":11,"name":"Booster Pack","extendedData":[]}]}"""
        val prices = """{"results":[{"productId":10,"marketPrice":0.06,"midPrice":0.15,"subTypeName":"Normal"},
            {"productId":10,"marketPrice":null,"midPrice":0.22,"subTypeName":"Reverse Holofoil"}]}"""
        val set = TcgCsv.parseSet(products, prices)
        val p = TcgCsv.pick(set, "1", "Tropius")!!
        assertEquals(mapOf(CardFinish.NORMAL to 0.06, CardFinish.REVERSE_HOLO to 0.22), p.prices)
        assertEquals("1", TcgCsv.numberKey("001/084"))
        assertEquals("sv1", TcgCsv.numberKey("SV001"))

        val bare = CardResult(CardGame.POKEMON, "me5-1", "Tropius", "Pitch Black", "ME5", "1", null, 84, null,
            mapOf(CardFinish.NORMAL to null), info = CardInfo(emptyList()))
        val filled = TcgCsv.merge(bare, p)
        assertEquals(0.06, filled.priceFor(CardFinish.NORMAL)!!, 0.0)
        assertEquals(0.22, filled.priceFor(CardFinish.REVERSE_HOLO)!!, 0.0)
        assertEquals("TCGplayer", filled.info!!.pricesFor(CardFinish.NORMAL).first().market)
    }

    @Test fun aHoloOnlyCardIsPricedWhenSavedAsNormal() {
        val r = CardResult(CardGame.POKEMON, "x", "Rare", null, null, "5", null, null, null,
            mapOf(CardFinish.HOLO to 3.0, CardFinish.REVERSE_HOLO to 4.0))
        assertEquals(3.0, r.priceFor(CardFinish.NORMAL)!!, 0.0)
        assertEquals(2.0, TcgCsv.priceFor(mapOf(CardFinish.NORMAL to 2.0, CardFinish.REVERSE_HOLO to 1.0), CardFinish.HOLO)!!, 0.0)
    }

    @Test fun sharedNumbersAreToldApartByName() {
        val products = """{"results":[
            {"productId":1,"name":"Lugia ex","extendedData":[{"name":"Number","value":"017/034"}]},
            {"productId":2,"name":"Kangaskhan","extendedData":[{"name":"Number","value":"017/034"}]}]}"""
        val prices = """{"results":[{"productId":1,"marketPrice":1.28,"subTypeName":"Holofoil"},{"productId":2,"marketPrice":2.54,"subTypeName":"Normal"}]}"""
        val p = TcgCsv.pick(TcgCsv.parseSet(products, prices), "17", "Kangaskhan")!!
        assertEquals(2.54, TcgCsv.priceFor(p.prices, CardFinish.NORMAL)!!, 0.0)
    }

    @Test fun smallPicturesAreSwappedForTcgplayerScans() {
        val dex = com.splishsplash.toonshelf.data.Card(game = CardGame.POKEMON, name = "Kangaskhan", imageUrl = "https://dex.example/cards/small.webp", imageUri = "https://dex.example/cards/small.webp")
        val p = TcgCsv.Product("Kangaskhan", null, emptyMap(), 528005)
        assertEquals(true, TcgCsv.wantsSharperImage(dex))
        assertEquals("https://tcgplayer-cdn.tcgplayer.com/product/528005_in_1000x1000.jpg", TcgCsv.withImage(dex, p).imageUri)
        // The database's high-res pictures and your own photos stay.
        assertEquals(false, TcgCsv.wantsSharperImage(dex.copy(imageUrl = "https://images.pokemontcg.io/neo1/9_hires.png", imageUri = "https://images.pokemontcg.io/neo1/9_hires.png")))
        assertEquals(false, TcgCsv.wantsSharperImage(dex.copy(imageUri = "/data/photo.jpg")))
        assertEquals(false, TcgCsv.wantsSharperImage(dex.copy(game = CardGame.MAGIC)))
    }

    @Test fun japaneseCardsMatchTheJapaneseCatalogue() {
        val jp = TcgCsv.parseGroups(
            """{"results":[{"groupId":23599,"name":"SV2a: Pokemon Card 151","abbreviation":"SV2a"},
            {"groupId":24400,"name":"m1S: Mega Symphonia","abbreviation":"m1S"},{"groupId":23726,"name":"Challenge from the Darkness","abbreviation":""}]}"""
        )
        assertEquals(23599, TcgCsv.groupFor(jp, "Pokémon Card 151")?.id)
        assertEquals(24400, TcgCsv.groupFor(jp, "Mega Symphonia")?.id)
        assertEquals(23726, TcgCsv.groupFor(jp, "Challenge from the Darkness")?.id)

        val products = """{"results":[
            {"productId":566535,"name":"Kangaskhan ex - 192/165","extendedData":[{"name":"Rarity","value":"Super Rare"},{"name":"Number","value":"192/165"}]},
            {"productId":575364,"name":"Blaine's Kangaskhan","extendedData":[{"name":"Rarity","value":"Uncommon"}]},
            {"productId":1,"name":"Booster Box","extendedData":[]}]}"""
        val set = TcgCsv.parseSet(products, """{"results":[]}""")
        assertEquals(566535, TcgCsv.pick(set, "192", "Kangaskhan ex")?.id)
        // Old cards have no printed number: matched by name (Dex's own number doesn't get in the way).
        assertEquals(575364, TcgCsv.pick(set, "69", "Blaine&#x27;s Kangaskhan")?.id)
        assertNull(TcgCsv.pick(set, "5", "Booster Box"))

        val card = com.splishsplash.toonshelf.data.Card(game = CardGame.POKEMON, name = "Blaine&#x27;s Kangaskhan", language = "Japanese")
        assertEquals(TcgCsv.JAPANESE, TcgCsv.categoryOf(card))
        assertEquals("Blaine's Kangaskhan", TcgCsv.cleanName(card).name)
        assertEquals("Pokémon & \"Co\" <3", TcgCsv.decodeHtml("Pok&#233;mon &amp; &quot;Co&quot; &lt;3"))
    }
}
