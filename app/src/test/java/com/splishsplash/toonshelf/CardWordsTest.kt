package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.CardWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardWordsTest {
    @Test fun anyOrderAnyPunctuation() {
        assertTrue(CardWords.matches("ace sabo luffy", "Ace & Sabo & Luffy"))
        assertTrue(CardWords.matches("luffy ace", "Ace & Sabo & Luffy"))
        assertTrue(CardWords.matches("blue eyes white dragon", "Blue-Eyes White Dragon"))
        assertTrue(CardWords.matches("magician dark", "Dark Magician"))
        assertTrue(CardWords.matches("alolan muk gx", "Muk & Alolan Muk-GX"))
        assertTrue(CardWords.matches("flabebe", "Flabébé"))
        assertTrue(CardWords.matches("zard", "Charizard"))
        assertTrue(CardWords.matches("jace mind sculptor", "Jace, the Mind Sculptor"))
        assertTrue(CardWords.matches("ohtani 2018 topps", "Shohei Ohtani", "Topps Chrome", "2018"))
        assertFalse(CardWords.matches("ace sabo zoro", "Ace & Sabo & Luffy"))
        assertFalse(CardWords.matches("", "Anything"))
        assertEquals("magician", CardWords.keyWord("dark magician girl"))
    }

    @Test fun closestNamesFirst() {
        val names = listOf("Blue-Eyes Alternative White Dragon", "Blue-Eyes White Dragon", "Blue-Eyes Abyss Dragon")
        assertEquals("Blue-Eyes White Dragon", CardWords.rank("blue eyes white dragon", names) { it }.first())
        assertEquals("Alolan Muk", CardWords.rank("alolan muk", listOf("Muk & Alolan Muk-GX", "Alolan Muk")) { it }.first())
    }
}
