package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.CardResult
import com.splishsplash.toonshelf.collection.Folders
import com.splishsplash.toonshelf.collection.SmartRule
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartMissingTest {
    private fun r(id: String, name: String = "Scraggy", set: String = "Paldea Evolved", finish: CardFinish = CardFinish.NORMAL, price: Double? = 0.2) =
        CardResult(CardGame.POKEMON, id, name, set, null, "1", "Common", null, null, mapOf(finish to price))

    @Test fun missingSkipsOwnedAndKeepsWanted() {
        val rule = SmartRule(game = CardGame.POKEMON, name = "Scraggy", graded = false)
        assertTrue(rule.looksUpMissing)
        val cards = listOf(
            Card(game = CardGame.POKEMON, name = "Scraggy", sourceId = "a"),
            Card(id = 7, game = CardGame.POKEMON, name = "Scraggy", sourceId = "b", wishlist = true),
        )
        val m = Folders.missing(rule, listOf(r("a"), r("b"), r("c"), r("d", name = "Scrafty")), cards)
        assertEquals(listOf("b", "c"), m.map { it.first.sourceId })
        assertEquals(7L, m.first().second?.id)
        assertEquals(null, m[1].second)
    }

    @Test fun severalNamesAndPartOfAName() {
        assertEquals(listOf("Scraggy", "Scrafty", "zorua"), SmartRule.splitNames("Scraggy, Scrafty_zorua ,,scraggy"))
        val rule = SmartRule(game = CardGame.POKEMON, name = "scrag, scraf")
        assertTrue(rule.matches(Card(game = CardGame.POKEMON, name = "Scraggy")))
        assertTrue(rule.matches(Card(game = CardGame.POKEMON, name = "Scrafty ex")))
        assertFalse(rule.matches(Card(game = CardGame.POKEMON, name = "Zorua")))
        assertTrue(rule.fits(r("x", name = "Scrafty")))
        assertTrue(rule.describe().contains("\"scrag\" or \"scraf\""))
    }

    @Test fun rulesNarrowTheLookup() {
        val holo = SmartRule(game = CardGame.POKEMON, name = "Scraggy", finish = CardFinish.HOLO, minValue = 1.0)
        assertFalse(holo.fits(r("a")))
        assertTrue(holo.fits(r("b", finish = CardFinish.HOLO, price = 3.0)))
        // Needs a game with a database and a name; can be switched off; survives a save.
        assertTrue(SmartRule(name = "Scraggy").looksUpMissing)
        assertFalse(SmartRule(game = CardGame.NARUTO, name = "Naruto").looksUpMissing)
        assertFalse(SmartRule(game = CardGame.POKEMON).looksUpMissing)
        val off = SmartRule(game = CardGame.POKEMON, name = "Scraggy", showMissing = false)
        assertFalse(SmartRule.decode(off.encode()).looksUpMissing)
        assertTrue(SmartRule.decode(SmartRule(game = CardGame.POKEMON, name = "x").encode()).showMissing)
    }
}
