package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.Section
import com.splishsplash.toonshelf.ui.library.LibraryFilter
import com.splishsplash.toonshelf.ui.library.badgeCounts
import com.splishsplash.toonshelf.ui.library.computeShelf
import org.junit.Assert.assertEquals
import org.junit.Test

class NewFirstTest {
    @Test fun aNewChapterOrEpisodeComesToTheTop() {
        val old = Comic(id = 1, title = "Old update, new chapter", chapter = 10.0, updatedAt = 100, latestRelease = 11.0, newReleaseAt = 900)
        val recent = Comic(id = 2, title = "Updated recently", chapter = 5.0, updatedAt = 500)
        val cleared = Comic(id = 3, title = "Caught up", chapter = 11.0, updatedAt = 50, latestRelease = 11.0, newReleaseAt = 950)
        val rows = computeShelf(listOf(old, recent, cleared), LibraryFilter(section = Section.READ)).rows.map { it.comic.id }
        // 1 has a chapter past your progress; 3 is caught up, so its old flag doesn't lift it.
        assertEquals(listOf(1L, 2L, 3L), rows)

        val show = Comic(id = 4, title = "Show", kind = MediaKind.SHOW, chapter = 3.0, updatedAt = 10, newReleaseAt = 800)
        val other = Comic(id = 5, title = "Other", kind = MediaKind.SHOW, chapter = 3.0, updatedAt = 400)
        assertEquals(listOf(4L, 5L), computeShelf(listOf(other, show), LibraryFilter(section = Section.WATCH)).rows.map { it.comic.id })
    }

    @Test fun clearingTheBadgeKeepsTheTitlesOnTop() {
        val a = Comic(id = 1, title = "A", chapter = 1.0, updatedAt = 10, latestRelease = 2.0, newReleaseAt = 500)
        val b = Comic(id = 2, title = "B", chapter = 1.0, updatedAt = 400)
        assertEquals(mapOf(Section.READ to 1), badgeCounts(listOf(a, b), emptyMap()))
        // Cleared at 600: no count, but A is still new and still first.
        assertEquals(emptyMap<Section, Int>(), badgeCounts(listOf(a, b), mapOf("READ" to 600L)))
        assertEquals(listOf(1L, 2L), computeShelf(listOf(b, a), LibraryFilter(section = Section.READ)).rows.map { it.comic.id })
        // Something found after clearing counts again.
        assertEquals(mapOf(Section.READ to 1), badgeCounts(listOf(a.copy(newReleaseAt = 700)), mapOf("READ" to 600L)))
    }
}
