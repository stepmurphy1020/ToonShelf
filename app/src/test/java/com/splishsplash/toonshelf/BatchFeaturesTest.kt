package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.backup.WeeklyBackup
import com.splishsplash.toonshelf.collection.CardDraft
import com.splishsplash.toonshelf.collection.CardNames
import com.splishsplash.toonshelf.collection.DexImport
import com.splishsplash.toonshelf.collection.GridScan
import com.splishsplash.toonshelf.collection.ScanGuess
import com.splishsplash.toonshelf.collection.Spares
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.Grader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchFeaturesTest {
    private fun card(id: Long, src: String, qty: Int = 1, trade: Boolean = false, wish: Boolean = false, finish: CardFinish = CardFinish.NORMAL) =
        Card(id = id, game = CardGame.POKEMON, name = "Scraggy", sourceId = src, quantity = qty, forTrade = trade, wishlist = wish, finish = finish)

    @Test fun sparesKeepOneAndTradeTheRest() {
        val cards = listOf(
            card(1, "a", qty = 3),                 // 2 spare, split off
            card(2, "b"), card(3, "b"),            // 1 spare: second row goes up
            card(4, "c", qty = 2, trade = true),   // already up for trade
            card(5, "d"),                          // only one
            card(6, "a", finish = CardFinish.HOLO), // different finish: not a spare of "a"
            card(7, "e", wish = true, qty = 4),    // wishlist: ignored
            card(8, "f", qty = 2).copy(grader = Grader.PSA, grade = "10"), // slab: ignored
        )
        val groups = Spares.find(cards)
        assertEquals(setOf("a", "b", "c"), groups.map { it.card.sourceId }.toSet())
        assertEquals(3, groups.sumOf { it.extra })
        val (changed, added) = Spares.tradeExtras(groups)
        assertEquals(1, changed.first { it.id == 1L }.quantity)
        assertEquals(listOf(2), added.filter { it.sourceId == "a" }.map { it.quantity })
        assertTrue(added.all { it.forTrade && it.id == 0L })
        assertTrue(changed.first { it.sourceId == "b" }.forTrade)
        assertTrue(changed.none { it.sourceId == "c" })
    }

    @Test fun dexSyncTurnsWantedIntoOwned() {
        val here = listOf(card(1, "sv1-1", wish = true), card(2, "sv1-2"), Card(id = 3, game = CardGame.POKEMON, name = "X", notes = "From Dex (jpn_1)", wishlist = true))
        val drafts = listOf(
            CardDraft(card(0, "sv1-1", qty = 2), "Dex"),              // you got the wanted one
            CardDraft(card(0, "sv1-2", wish = true), "Dex"),          // wanted, but you own it
            CardDraft(card(0, "sv1-3"), "Dex"),                       // new
            CardDraft(Card(game = CardGame.POKEMON, name = "X", notes = "From Dex (jpn_1)"), "Dex"), // got the Japanese one
        )
        val s = DexImport.sync(drafts, here)
        assertEquals(listOf("sv1-3"), s.add.map { it.card.sourceId })
        assertEquals(listOf(1L, 3L), s.got.map { it.first.id })
        assertEquals(1, s.alreadyHave)
    }

    @Test fun gridPlacesLinesInCells() {
        val lines = listOf(
            GridScan.Line("Scraggy", 0.05f, 0.05f, 0.25f, 0.08f),
            GridScan.Line("Pikachu", 0.40f, 0.40f, 0.60f, 0.43f),
            GridScan.Line("outside", 1.2f, 0.5f, 1.4f, 0.55f),
        )
        val cells = GridScan.cells(lines, 3, 3)
        assertEquals(listOf("Scraggy"), cells[0].map { it.text })
        assertEquals(listOf("Pikachu"), cells[4].map { it.text })
        assertEquals(2, cells.sumOf { it.size })
        val sl = GridScan.scanLines(cells[0])
        assertEquals(0f, sl.single().top, 0.001f)
        val g = GridScan.guesses(listOf(GridScan.Line("Scraggy", 0.1f, 0.1f, 0.3f, 0.12f), GridScan.Line("HP 70", 0.3f, 0.1f, 0.45f, 0.12f), GridScan.Line("045/198", 0.1f, 0.4f, 0.2f, 0.42f)), 2, 2, CardGame.POKEMON)
        assertTrue(g[0] is ScanGuess.DatabaseCard)
        assertNull(g[3])
    }

    @Test fun weeklyBackupKeepsFour() {
        val names = (1..6).map { "ToonShelf-backup-2026-11-0$it.json" } + "other.json"
        assertEquals(listOf("ToonShelf-backup-2026-11-02.json", "ToonShelf-backup-2026-11-01.json"), WeeklyBackup.toPrune(names))
        assertTrue(WeeklyBackup.fileName().matches(Regex("ToonShelf-backup-[0-9]{4}-[0-9]{2}-[0-9]{2}[.]json")))
    }

    @Test fun baseNames() {
        assertEquals("Scrafty", CardNames.baseName("Scrafty ex"))
        assertEquals("Charizard", CardNames.baseName("Charizard VMAX"))
        assertEquals("Mr. Mime", CardNames.baseName("Mr. Mime"))
        assertEquals("V", CardNames.baseName("V"))
    }
}
