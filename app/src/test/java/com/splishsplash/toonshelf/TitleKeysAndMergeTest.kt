package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.Converters
import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.TitleKeys
import com.splishsplash.toonshelf.data.findCollisions
import com.splishsplash.toonshelf.data.findDuplicateGroups
import com.splishsplash.toonshelf.data.liveMatches
import com.splishsplash.toonshelf.data.mergeComics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleKeysAndMergeTest {

    @Test fun normalizeExamples() {
        assertEquals("omniscientreadersviewpoint", TitleKeys.normalize("Omniscient Reader's Viewpoint"))
        assertEquals("omniscientreadersviewpoint", TitleKeys.normalize("omniscient readers viewpoint"))
        assertEquals("sololeveling", TitleKeys.normalize("Solo Leveling"))
        assertEquals("sololeveling", TitleKeys.normalize("Solo-Leveling!"))
        assertEquals("topdungeonfarmer", TitleKeys.normalize("The Top Dungeon Farmer"))
        assertEquals("seressresolvethebattleforhumanity", TitleKeys.normalize("Seres’s Resolve: The Battle for Humanity"))
        assertEquals("pokemon", TitleKeys.normalize("Pokémon"))
        assertEquals("romeoandjuliet", TitleKeys.normalize("Romeo & Juliet"))
        assertEquals("나혼자만레벨업", TitleKeys.normalize("나 혼자만 레벨업"))
        assertEquals("全职高手", TitleKeys.normalize("全职高手"))
        assertNull(TitleKeys.keyOf("!"))
    }

    @Test fun convertersRoundTripAndFallBack() {
        val c = Converters()
        assertEquals(listOf("A, B", "C"), c.toTitles(c.fromTitles(listOf("A, B", "C"))))
        assertEquals(emptyList<String>(), c.toTitles(""))
        assertEquals(ReadStatus.READING, c.toStatus("NONSENSE"))
        assertNull(c.toType("NONSENSE"))
        assertEquals(ComicType.MANHWA, c.toType("MANHWA"))
    }

    @Test fun mergeRules() {
        val kept = Comic(id = 1, title = "Solo Leveling", status = ReadStatus.PLAN_TO_READ, chapter = 50.0,
            score = null, review = "Great", addedAt = 200, coverUri = null)
        val other = Comic(id = 2, title = "Only I Level Up", altTitles = listOf("solo-leveling!", "Na Honjaman"),
            status = ReadStatus.COMPLETED, chapter = 179.0, totalChapters = 179, score = 9.0, review = "Great",
            addedAt = 100, coverUri = "http://x/c.jpg", extraChapters = 3)
        val m = mergeComics(kept, listOf(other), now = 999)
        assertEquals("Solo Leveling", m.title)
        assertEquals(listOf("Only I Level Up", "Na Honjaman"), m.altTitles)
        assertEquals(179.0, m.chapter!!, 0.0)
        assertEquals(179, m.totalChapters)
        assertEquals(9.0, m.score!!, 0.0)
        assertEquals("http://x/c.jpg", m.coverUri)
        assertEquals(ReadStatus.COMPLETED, m.status)
        assertEquals("Great", m.review)
        assertEquals(100, m.addedAt)
        assertEquals(999, m.updatedAt)
        assertEquals(3, m.extraChapters)
    }

    @Test fun duplicateGroupsUseAltsAndAnilist() {
        val shelf = listOf(
            Comic(id = 1, title = "Solo Leveling"),
            Comic(id = 2, title = "Only I Level Up", altTitles = listOf("Solo Leveling")),
            Comic(id = 3, title = "Eleceed", anilistId = 7),
            Comic(id = 4, title = "일렉시드", anilistId = 7),
            Comic(id = 5, title = "Nano Machine"),
        )
        val groups = findDuplicateGroups(shelf).map { g -> g.map { it.id }.sorted() }.sortedBy { it.first() }
        assertEquals(listOf(listOf(1L, 2L), listOf(3L, 4L)), groups)
    }

    @Test fun addingSoloLevelingByHandCollides() {
        val shelf = listOf(Comic(id = 1, title = "Solo Leveling"))
        val hits = findCollisions(shelf, "solo-leveling!", emptyList(), emptySet(), selfId = 0)
        assertEquals(listOf(1L), hits.map { it.id })
        assertTrue(findCollisions(shelf, "Solo Leveling", emptyList(), emptySet(), selfId = 1).isEmpty())
        assertEquals(listOf(1L), liveMatches(shelf, "solo lev").map { it.id })
        assertTrue(liveMatches(shelf, "so").isEmpty())
    }
}
