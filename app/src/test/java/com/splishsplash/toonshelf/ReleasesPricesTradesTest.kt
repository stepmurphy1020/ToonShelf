package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.PriceHistory
import com.splishsplash.toonshelf.collection.Trades
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.PricePoint
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.online.ReleaseCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleasesPricesTradesTest {
    private val day = 86_400_000L
    private val now = 20_000 * day

    // ------------------------------------------------------------------ releases

    private val eleceed = Comic(id = 1, title = "Eleceed", chapter = 310.0, mangadexId = "m1", status = ReadStatus.READING, latestRelease = 310.0)
    private val show = Comic(id = 2, title = "Severance", kind = MediaKind.SHOW, chapter = 4.0, tvmazeId = 44933, status = ReadStatus.READING, updatedAt = now - 5 * day)

    @Test fun newChapterIsFlaggedAndNotified() {
        val out = ReleaseCheck.apply(listOf(eleceed), mapOf(1L to 311.0), emptyMap(), now)
        val e = out.updated.single()
        assertEquals(311.0, e.latestRelease!!, 0.0)
        assertEquals("Ch. 311", e.releaseNote)
        assertTrue(ReleaseCheck.hasNew(e))
        assertEquals(listOf("Eleceed: Ch. 311"), out.news)
        // Catching up clears the badge.
        assertFalse(ReleaseCheck.hasNew(e.copy(chapter = 311.0)))
    }

    @Test fun firstCheckSetsABaselineWithoutNotifying() {
        val out = ReleaseCheck.apply(listOf(eleceed.copy(latestRelease = null)), mapOf(1L to 320.0), emptyMap(), now)
        assertTrue(out.news.isEmpty())
        assertTrue(ReleaseCheck.hasNew(out.updated.single()))
        // An older or equal chapter number changes nothing.
        assertTrue(ReleaseCheck.apply(listOf(eleceed), mapOf(1L to 300.0), emptyMap(), now).updated.isEmpty())
    }

    @Test fun showEpisodes() {
        val ep = ReleaseCheck.Episode(now - day, "S2 E5")
        val out = ReleaseCheck.apply(listOf(show), emptyMap(), mapOf(2L to ep), now)
        assertEquals(listOf("Severance: S2 E5"), out.news)
        val flagged = out.updated.single()
        assertTrue(ReleaseCheck.hasNew(flagged))
        // The same episode isn't announced twice, and not after you've updated the entry since.
        assertTrue(ReleaseCheck.apply(listOf(flagged), emptyMap(), mapOf(2L to ep), now).news.isEmpty())
        assertTrue(ReleaseCheck.apply(listOf(show.copy(updatedAt = now)), emptyMap(), mapOf(2L to ep), now).news.isEmpty())
        // Episodes older than a week aren't news.
        assertTrue(ReleaseCheck.apply(listOf(show.copy(updatedAt = 0)), emptyMap(), mapOf(2L to ReleaseCheck.Episode(now - 30 * day, "S1 E1")), now).news.isEmpty())
    }

    @Test fun whatGetsChecked() {
        assertTrue(ReleaseCheck.wanted(eleceed))
        assertTrue(ReleaseCheck.wanted(show))
        assertFalse(ReleaseCheck.wanted(eleceed.copy(status = ReadStatus.COMPLETED)))
        assertFalse(ReleaseCheck.wanted(Comic(title = "Frieren", kind = MediaKind.ANIME, malId = 52991, status = ReadStatus.READING)))
    }

    @Test fun parsing() {
        assertEquals(mapOf("m1" to "c9"), ReleaseCheck.parseLatestUploads("""{"data":[{"id":"m1","attributes":{"latestUploadedChapter":"c9"}},{"id":"m2","attributes":{}}]}"""))
        assertEquals(mapOf("c9" to 311.5), ReleaseCheck.parseChapterNumbers("""{"data":[{"id":"c9","attributes":{"chapter":"311.5"}},{"id":"c8","attributes":{"chapter":null}}]}"""))
        assertEquals(422.0, ReleaseCheck.parseMangaUpdatesLatest("""{"series_id":1,"latest_chapter":422}""")!!, 0.0)
        assertNull(ReleaseCheck.parseMangaUpdatesLatest("""{"series_id":1}"""))
        val ep = ReleaseCheck.parsePreviousEpisode("""{"id":1,"_embedded":{"previousepisode":{"season":2,"number":5,"airstamp":"2025-02-14T02:00:00+00:00"}}}""")!!
        assertEquals("S2 E5", ep.note)
        assertEquals(1739498400000L, ep.airedAt)
    }

    // ------------------------------------------------------------------ prices

    private val zard = Card(id = 1, game = CardGame.POKEMON, name = "Charizard", setName = "Base Set", number = "4", marketPrice = 330.0, quantity = 2)
    private val pika = Card(id = 2, game = CardGame.POKEMON, name = "Pikachu", number = "58", marketPrice = 4.0)
    private val wanted = Card(id = 3, game = CardGame.POKEMON, name = "Blastoise", number = "2", marketPrice = 120.0, wishlist = true)

    @Test fun moversCompareTheStartOfTheWindowWithNow() {
        val today = 20_000L
        val points = listOf(PricePoint(1, today - 9, 250.0), PricePoint(1, today - 7, 300.0), PricePoint(1, today, 330.0), PricePoint(2, today - 6, 5.0), PricePoint(3, today - 6, 100.0))
        val m = PriceHistory.movers(listOf(zard, pika, wanted), points, today - 7)
        assertEquals(listOf(1L, 2L), m.map { it.card.id }) // wishlist cards aren't yours
        assertEquals(60.0, m[0].change, 0.001) // +$30 × 2 copies
        assertEquals(10.0, m[0].percent, 0.001)
        assertEquals(-1.0, m[1].change, 0.001)
    }

    @Test fun alertsFireOnlyWhenCrossing() {
        val withAlerts = zard.copy(alertAbove = 300.0, alertBelow = 200.0)
        assertEquals(1, PriceHistory.alerts(mapOf(1L to 290.0), listOf(withAlerts)).size)
        assertTrue(PriceHistory.alerts(mapOf(1L to 310.0), listOf(withAlerts)).isEmpty()) // already above
        assertTrue(PriceHistory.alerts(mapOf(1L to null), listOf(withAlerts)).isEmpty()) // no earlier price
        val fell = PriceHistory.alerts(mapOf(1L to 210.0), listOf(withAlerts.copy(marketPrice = 195.0)))
        assertTrue(fell.single().contains("fell to $195.00"))
    }

    // ------------------------------------------------------------------ trades

    @Test fun tradeMatchesBothWays() {
        val theirZard = zard.copy(id = 10, forTrade = true, quantity = 1)
        val theirWant = pika.copy(id = 11, wishlist = true)
        val myWant = zard.copy(id = 20, wishlist = true, number = "004")
        val myPika = pika.copy(id = 21, forTrade = true)
        val m = Trades.matches(theirs = listOf(theirZard, theirWant), mine = listOf(myWant, myPika, wanted))
        assertEquals(listOf(10L), m.theyHaveYouWant.map { it.id })
        assertEquals(listOf(21L), m.youHaveTheyWant.map { it.id })
        // Not up for trade: no match.
        assertTrue(Trades.matches(listOf(theirZard.copy(forTrade = false)), listOf(myWant)).isEmpty)
    }

    @Test fun tradeListText() {
        val text = Trades.listText(listOf(zard.copy(forTrade = true), pika.copy(forTrade = true)), "Sam")
        assertTrue(text.startsWith("Sam's trade list (3 cards)"))
        assertTrue(text.contains("• Charizard — Base Set · #4"))
        assertTrue(text.contains("×2"))
    }
}
