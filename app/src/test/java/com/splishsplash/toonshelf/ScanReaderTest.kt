package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.ScanGuess
import com.splishsplash.toonshelf.collection.ScanLine
import com.splishsplash.toonshelf.collection.ScanReader
import com.splishsplash.toonshelf.data.CardGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Text as ML Kit reads it off real cards: each line with its position (0 top → 1 bottom) and height. */
class ScanReaderTest {
    private fun lines(vararg l: Triple<String, Float, Float>) = l.map { ScanLine(it.first, it.second, it.third) }
    private fun t(text: String, top: Float, h: Float = 0.03f) = Triple(text, top, h)

    @Test fun yugiohSetCode() {
        val g = ScanReader.read(lines(t("Dark Magician", 0.05f, 0.06f), t("[SPELLCASTER / NORMAL]", 0.70f), t("LOB-EN005", 0.62f), t("ATK/2500 DEF/2100", 0.90f)), null)
        g as ScanGuess.DatabaseCard
        assertEquals(CardGame.YUGIOH, g.game)
        assertEquals("LOB-EN005", g.number)
        assertEquals("LOB", g.setCode)
        assertEquals("Dark Magician", g.query)
    }

    @Test fun onePieceCardId() {
        val g = ScanReader.read(lines(t("LEADER", 0.05f), t("Roronoa Zoro", 0.85f, 0.05f), t("OP01-001", 0.95f)), null)
        g as ScanGuess.DatabaseCard
        assertEquals(CardGame.ONE_PIECE, g.game)
        assertEquals("OP01-001", g.query)
        assertEquals("OP01", g.setCode)
    }

    @Test fun pokemonNameAndNumber() {
        val g = ScanReader.read(
            lines(
                t("BASIC", 0.03f, 0.02f), t("Charizard", 0.05f, 0.06f), t("HP 120", 0.05f, 0.04f),
                t("Fire Spin 100", 0.55f), t("weakness resistance retreat cost", 0.82f), t("4/102 ★", 0.94f, 0.02f),
            ),
            null,
        )
        g as ScanGuess.DatabaseCard
        assertEquals(CardGame.POKEMON, g.game)
        assertEquals("Charizard", g.query)
        assertEquals("4", g.number)
    }

    @Test fun pokemonModernNumbering() {
        val g = ScanReader.read(lines(t("Pikachu ex", 0.05f, 0.06f), t("HP 200", 0.05f), t("Weakness Retreat", 0.85f), t("SVP EN 027/091", 0.95f)), CardGame.POKEMON)
        g as ScanGuess.DatabaseCard
        assertEquals("Pikachu ex", g.query)
        assertEquals("27", g.number)
    }

    @Test fun magicCard() {
        val g = ScanReader.read(
            lines(t("Lightning Bolt", 0.04f, 0.05f), t("Instant", 0.55f), t("0157 C", 0.93f, 0.02f), t("M10 • EN Christopher Moeller", 0.95f, 0.02f)),
            null,
        )
        g as ScanGuess.DatabaseCard
        assertEquals(CardGame.MAGIC, g.game)
        assertEquals("Lightning Bolt", g.query)
        assertEquals("M10", g.setCode)
        assertEquals("157", g.number)
    }

    @Test fun psaSlabLabel() {
        val g = ScanReader.read(
            lines(t("1999 POKEMON GAME", 0.05f), t("CHARIZARD-HOLO", 0.08f), t("#4 GEM MT 10", 0.08f), t("PSA", 0.11f), t("12345678", 0.11f)),
            CardGame.POKEMON,
        )
        g as ScanGuess.PsaSlab
        assertEquals("12345678", g.cert)
        assertTrue(g.gradeHint!!.contains("10"))
    }

    @Test fun sportsCardForTheManualForm() {
        val g = ScanReader.read(lines(t("MIKE TROUT", 0.05f, 0.06f), t("2011 Topps Update", 0.9f), t("No. US175", 0.93f)), CardGame.SPORTS)
        g as ScanGuess.Manual
        assertEquals("MIKE TROUT", g.name)
        assertEquals("2011", g.year)
        assertEquals("Topps", g.brand)
        assertEquals("US175", g.number)
    }

    private fun r(id: String, number: String?, set: String?) =
        com.splishsplash.toonshelf.collection.CardResult(CardGame.POKEMON, id, "Charizard", "Base", set, number, null, null, null, emptyMap(), null)

    @Test fun rankPutsTheScannedPrintingFirst() {
        val guess = ScanGuess.DatabaseCard(CardGame.POKEMON, "Charizard", "4", "BS")
        val ranked = ScanReader.rank(guess, listOf(r("a", "11", "XY"), r("b", "4", "XY"), r("c", "4", "BS")))
        assertEquals(listOf("c", "b", "a"), ranked.map { it.sourceId })
        assertEquals("Charizard 4", ScanReader.query(guess))
        assertEquals("!\"Lightning Bolt\" e:m10", ScanReader.query(ScanGuess.DatabaseCard(CardGame.MAGIC, "Lightning Bolt", "157", "M10")))
    }

    @Test fun nothingUseful() {
        assertNull(ScanReader.read(emptyList(), null))
        assertNull(ScanReader.read(lines(t("1 2 3", 0.5f)), CardGame.POKEMON))
    }
}
