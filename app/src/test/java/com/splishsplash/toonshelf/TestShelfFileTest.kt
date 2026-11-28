package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.backup.ShelfFile
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.Section
import com.splishsplash.toonshelf.ui.library.LibraryFilter
import com.splishsplash.toonshelf.ui.library.computeShelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sample friend's shelf opens with the app's own reader. */
class TestShelfFileTest {
    private val text = javaClass.classLoader!!.getResource("test-friend-shelf.json")!!.readText(Charsets.UTF_8)

    @Test fun opensAsAFriendsShelf() {
        assertTrue(ShelfFile.isShelf(text))
        val s = ShelfFile.decode(text)
        assertEquals("Test Friend", s.ownerName)
        assertEquals(12, s.comics.count { it.kind == MediaKind.COMIC })
        assertEquals(8, s.comics.count { it.kind == MediaKind.ANIME })
        assertTrue(s.comics.all { it.coverUri?.startsWith("https://") == true })
        assertTrue(s.comics.all { it.genres.isNotEmpty() })
        val romance = computeShelf(s.comics, LibraryFilter(section = Section.READ, genres = setOf("Romance")))
        assertTrue(romance.rows.map { it.comic.title }.containsAll(listOf("Who Made Me a Princess", "Remarried Empress")))
    }
}
