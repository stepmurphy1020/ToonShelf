package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.MarketLinks
import com.splishsplash.toonshelf.collection.Funko
import com.splishsplash.toonshelf.data.CardGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FunkoTest {
    @Test fun listingTitleBecomesAPop() {
        val g = Funko.parseTitle("Funko POP! Animation: Naruto Shippuden - Kakashi Hatake #182 Vinyl Figure")
        assertEquals("Kakashi Hatake", g.name)
        assertEquals("Naruto Shippuden", g.series)
        assertEquals("182", g.number)
        assertNull(g.sticker)
    }

    @Test fun exclusiveStickersAreKept() {
        val g = Funko.parseTitle("Funko Pop! Marvel: Spider-Man (Glow in the Dark) #593 Hot Topic Exclusive")
        assertEquals("593", g.number)
        assertTrue(g.sticker!!, g.sticker!!.contains("Glow in the Dark"))
        assertTrue(g.sticker!!, g.sticker!!.contains("Hot Topic Exclusive"))
    }

    @Test fun upcLookupPicksTheFunkoItem() {
        val json = """{"code":"OK","total":1,"items":[{"title":"Funko Pop! Games: Pokemon - Pikachu #353","brand":"Funko",
            "images":["http://x/a.jpg","https://x/b.jpg"]}]}"""
        val g = Funko.parseUpc(json, "889698311290")!!
        assertEquals("Pikachu", g.name)
        assertEquals("353", g.number)
        assertEquals("https://x/b.jpg", g.imageUrl)
        val card = g.toDraft()
        assertEquals(CardGame.FUNKO, card.game)
        assertEquals("upc:889698311290", card.sourceId)
        assertNull(Funko.parseUpc("""{"code":"OK","total":0,"items":[]}""", "1"))
    }

    @Test fun boxTextGivesNameAndNumber() {
        val lines = listOf(
            Funko.BoxLine("POP!", 120), Funko.BoxLine("182", 60), Funko.BoxLine("ANIMATION", 20),
            Funko.BoxLine("KAKASHI HATAKE", 70), Funko.BoxLine("VINYL FIGURE", 15),
        )
        val g = Funko.readBox(lines)!!
        assertEquals("Kakashi Hatake", g.name)
        assertEquals("182", g.number)
        assertNull(Funko.readBox(listOf(Funko.BoxLine("POP!", 100))))
    }

    @Test fun geminiAnswerIsRead() {
        val res = """{"candidates":[{"content":{"parts":[{"text":"```json\n{\"name\": \"Goku\", \"series\": \"Dragon Ball Z\", \"number\": \"#615\", \"sticker\": null, \"year\": \"2019\"}\n```"}]}}]}"""
        val g = Funko.parseAi(com.splishsplash.toonshelf.collection.AiScan.text(res)!!)!!
        assertEquals("Goku", g.name)
        assertEquals("615", g.number)
        assertNull(g.sticker)
        assertEquals("2019", g.year)
        assertNull(Funko.parseAi("""{"name": null}"""))
        assertNull(Funko.parseAi("no idea"))
    }

    @Test fun geminiCardAnswersGoToTheRightPlace() {
        val AI = com.splishsplash.toonshelf.collection.AiScan
        val db = AI.parseCard("""{"game": "pokemon", "name": "Charizard", "set": "Base Set", "setCode": null, "number": "4/102", "year": "1999"}""", null)
        assertEquals(com.splishsplash.toonshelf.collection.ScanGuess.DatabaseCard(CardGame.POKEMON, "Charizard", "4", null), db)
        val sports = AI.parseCard("""{"game": "sports", "name": "Shohei Ohtani", "set": "Topps Chrome", "number": "#150", "year": "2018"}""", null)
        assertEquals(com.splishsplash.toonshelf.collection.ScanGuess.Manual("Shohei Ohtani", "2018", "Topps Chrome", "150"), sports)
        // An unknown game falls back to the one picked on screen.
        val hinted = AI.parseCard("""{"game": "weird", "name": "Luffy", "number": "OP01-003"}""", CardGame.ONE_PIECE)
        assertEquals(CardGame.ONE_PIECE, (hinted as com.splishsplash.toonshelf.collection.ScanGuess.DatabaseCard).game)
        assertNull(AI.parseCard("""{"name": null}""", null))
    }

    @Test fun popsGetEbaySoldMercariAndHobbyDb() {
        val pop = Funko.Guess(name = "Kakashi Hatake", number = "182", sticker = "Chase").toDraft()
        assertEquals("Funko Pop Kakashi Hatake #182 Chase", MarketLinks.query(pop))
        val tiles = MarketLinks.tiles(pop, null, pop.finish)
        assertEquals(listOf("eBay", "Mercari", "hobbyDB"), tiles.map { it.market })
        assertTrue(tiles[0].url!!.contains("LH_Sold=1"))
        assertEquals(CardGame.FUNKO, CardGame.fromWord("Funko"))
    }

    @Test fun geminiFlagsJapaneseCardsAndPicksALiveModel() {
        val AI = com.splishsplash.toonshelf.collection.AiScan
        val jp = AI.parseCard("""{"game": "pokemon", "language": "ja", "name": "Muk & Alolan Muk GX", "number": "109/095"}""", null)
            as com.splishsplash.toonshelf.collection.ScanGuess.DatabaseCard
        assertEquals(true, jp.japanese)
        assertEquals("109", jp.number)
        val en = AI.parseCard("""{"game": "pokemon", "language": "en", "name": "Pikachu", "number": "25"}""", null)
            as com.splishsplash.toonshelf.collection.ScanGuess.DatabaseCard
        assertEquals(false, en.japanese)

        val models = """{"models":[
            {"name":"models/gemini-2.5-flash","supportedGenerationMethods":["generateContent"]},
            {"name":"models/gemini-3.5-flash-lite","supportedGenerationMethods":["generateContent","countTokens"]},
            {"name":"models/gemini-3.5-flash-lite-preview-09","supportedGenerationMethods":["generateContent"]},
            {"name":"models/gemini-3.5-flash-image","supportedGenerationMethods":["generateContent"]},
            {"name":"models/text-embedding-004","supportedGenerationMethods":["embedContent"]},
            {"name":"models/gemini-3.5-pro","supportedGenerationMethods":["generateContent"]}]}"""
        assertEquals(listOf("gemini-3.5-flash-lite", "gemini-2.5-flash", "gemini-3.5-flash-lite-preview-09"), AI.pickModels(models))
        assertEquals("API key not valid. Please pass a valid API key.", AI.errorMessage("""{"error":{"code":400,"message":"API key not valid. Please pass a valid API key."}}"""))
    }
}
