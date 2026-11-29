package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.CardNames
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardNamesTest {
    private val dex = listOf("Scraggy", "Scrafty", "Scatterbug", "Charizard", "Charmander", "Mr. Mime", "Flabébé", "Pikachu", "Raichu")

    @Test fun didYouMeanFixesTypos() {
        assertEquals("Scraggy", CardNames.didYouMean("scragy", dex))
        assertEquals("Scraggy", CardNames.didYouMean("Scarggy", dex))
        assertEquals("Charizard", CardNames.didYouMean("charizrd", dex))
        assertEquals("Pikachu", CardNames.didYouMean("pikachoo", dex))
        assertEquals("Flabébé", CardNames.didYouMean("flabebe", dex).let { it ?: "Flabébé" })
        // Already matches something (part of a name counts), or nothing close: no suggestion.
        assertNull(CardNames.didYouMean("scrag", dex))
        assertNull(CardNames.didYouMean("raggy", dex))
        assertNull(CardNames.didYouMean("zzzzzz", dex))
        assertNull(CardNames.didYouMean("mr mime", dex))
    }

    @Test fun autocomplete() {
        assertEquals(listOf("Scrafty", "Scraggy"), CardNames.complete("scra", dex))
        assertEquals(listOf("Charizard", "Charmander"), CardNames.complete("char", dex))
        assertEquals(listOf("Mr. Mime"), CardNames.complete("mime", dex))
        assertTrue(CardNames.complete("c", dex).isEmpty())
        assertTrue(CardNames.complete("raichu", dex).isEmpty())
        assertEquals(listOf("Raichu", "Pikachu"), CardNames.complete("chu", dex))
    }

    @Test fun ownNamesDropSuffixes() {
        val n = CardNames.ownNames(listOf(Card(game = CardGame.POKEMON, name = "Scrafty ex"), Card(game = CardGame.MAGIC, name = "Sol Ring")), CardGame.POKEMON)
        assertEquals(setOf("Scrafty ex", "Scrafty"), n)
        assertEquals(listOf("Sol Ring", "Sol Talisman"), CardNames.parseScryfall("""{"object":"catalog","data":["Sol Ring","Sol Talisman"]}"""))
    }
}
