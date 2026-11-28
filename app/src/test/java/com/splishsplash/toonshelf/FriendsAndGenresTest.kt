package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.backup.BackupJson
import com.splishsplash.toonshelf.backup.ShelfFile
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.Genres
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.Section
import com.splishsplash.toonshelf.importer.ImportPlanner
import com.splishsplash.toonshelf.importer.SmartParser
import com.splishsplash.toonshelf.online.KitsuSource
import com.splishsplash.toonshelf.online.MangaDexSource
import com.splishsplash.toonshelf.online.MangaUpdatesSource
import com.splishsplash.toonshelf.online.OnlineMapping
import com.splishsplash.toonshelf.online.TvMazeSource
import com.splishsplash.toonshelf.ui.friends.copyForMyShelf
import com.splishsplash.toonshelf.ui.friends.findOnMyShelf
import com.splishsplash.toonshelf.ui.library.LibraryFilter
import com.splishsplash.toonshelf.ui.library.computeShelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendsAndGenresTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource("online/$name")!!.readText(Charsets.UTF_8)

    private val shelf = listOf(
        Comic(id = 1, title = "Eleceed", chapter = 387.0, score = 9.0, review = "peak", status = ReadStatus.READING,
            coverUri = "/data/user/0/com.splishsplash.toonshelf/files/covers/a.jpg", coverUrl = "https://uploads.mangadex.org/covers/x/a.jpg.512.jpg",
            genres = listOf("Action", "Comedy"), mangadexId = "7e54", addedAt = 1),
        Comic(id = 2, title = "Frieren", kind = MediaKind.ANIME, chapter = 28.0, score = 10.0, status = ReadStatus.COMPLETED,
            coverUri = "https://cdn.myanimelist.net/f.jpg", genres = listOf("Fantasy", "Adventure"), malId = 52991, addedAt = 2),
        Comic(id = 3, title = "Gallery Cover Only", coverUri = "/data/user/0/x/files/covers/mine.jpg", addedAt = 3),
    )

    @Test fun shelfFileRoundTrip() {
        val json = ShelfFile.encode(shelf, "Alex", "owner-123", includeReviews = true, now = 99)
        assertTrue(ShelfFile.isShelf(json))
        assertFalse(ShelfFile.isShelf(BackupJson.encode(shelf)))
        val s = ShelfFile.decode(json)
        assertEquals("owner-123", s.ownerId)
        assertEquals("Alex", s.ownerName)
        assertEquals(99L, s.exportedAt)
        assertEquals(3, s.comics.size)
        val e = s.comics[0]
        // A local MangaDex copy travels as its web link.
        assertEquals("https://uploads.mangadex.org/covers/x/a.jpg.512.jpg", e.coverUri)
        assertEquals(listOf("Action", "Comedy"), e.genres)
        assertEquals("peak", e.review)
        assertEquals(9.0, e.score!!, 0.0)
        assertEquals(MediaKind.ANIME, s.comics[1].kind)
        // A gallery cover can't travel: no cover rather than a broken path.
        assertNull(s.comics[2].coverUri)
    }

    @Test fun reviewsCanBeLeftOut() {
        val s = ShelfFile.decode(ShelfFile.encode(shelf, "S", "o", includeReviews = false))
        assertEquals("", s.comics[0].review)
        assertEquals(9.0, s.comics[0].score!!, 0.0)
    }

    @Test fun importingAShelfFileByMistakeExplainsIt() {
        val r = SmartParser.parse(ShelfFile.encode(shelf, "Alex", "o", true))
        assertTrue(r.notes.any { it.contains("Alex's shared shelf") })
    }

    @Test fun backupKeepsGenresAndCoverLink() {
        val again = SmartParser.parse(BackupJson.encode(shelf)).drafts.map { it.comic }
        assertEquals(listOf("Action", "Comedy"), again[0].genres)
        assertEquals("https://uploads.mangadex.org/covers/x/a.jpg.512.jpg", again[0].coverUrl)
        assertEquals("/data/user/0/com.splishsplash.toonshelf/files/covers/a.jpg", again[0].coverUri)
    }

    @Test fun genreFilterOnAShelf() {
        val f = LibraryFilter(section = Section.READ, genres = setOf("Comedy"))
        val st = computeShelf(shelf, f)
        assertEquals(listOf(1L), st.rows.map { it.comic.id })
        assertEquals(listOf("Action", "Comedy"), st.genres)
        val watch = computeShelf(shelf, LibraryFilter(section = Section.WATCH, genres = setOf("Comedy")))
        assertTrue(watch.rows.isEmpty())
    }

    @Test fun onYourShelfAndAddingACopy() {
        val mine = listOf(Comic(id = 10, title = "Eleceed", kind = MediaKind.COMIC))
        val theirs = ShelfFile.decode(ShelfFile.encode(shelf, "S", "o", true)).comics
        assertEquals(10L, findOnMyShelf(mine, theirs[0])!!.id)
        assertNull(findOnMyShelf(mine, theirs[1]))
        val copy = copyForMyShelf(theirs[1])
        assertEquals("Frieren", copy.title)
        assertEquals(MediaKind.ANIME, copy.kind)
        assertEquals(ReadStatus.PLAN_TO_READ, copy.status)
        assertNull(copy.score)
        assertNull(copy.chapter)
        assertEquals("", copy.review)
        assertEquals(52991, copy.malId)
        assertEquals(listOf("Fantasy", "Adventure"), copy.genres)
        assertEquals("https://cdn.myanimelist.net/f.jpg", copy.coverUri)
    }

    @Test fun genresFromEachSource() {
        val md = MangaDexSource.parse(res("mangadex-search.json")).first()
        assertTrue(md.genres.containsAll(listOf("Action", "Comedy", "Martial Arts")))
        assertFalse("Long Strip" in md.genres) // format tags aren't genres
        val mu = MangaUpdatesSource.applyDetails(MangaUpdatesSource.parseSearch(res("mangaupdates-search.json")).first(), res("mangaupdates-series.json"))
        assertTrue("Shounen" in mu.genres)
        val k = KitsuSource.parse(res("kitsu-anime-categories.json"), MediaKind.ANIME).first()
        assertTrue(k.genres.containsAll(listOf("Fantasy", "Adventure")))
        val tv = TvMazeSource.parseSearch(res("tvmaze-search.json")).first()
        assertEquals(listOf("Drama", "Crime", "Thriller"), tv.genres)
    }

    @Test fun genresFillOnlyWhenEmpty() {
        val r = MangaDexSource.parse(res("mangadex-search.json")).first()
        val linked = Comic(title = "Eleceed", mangadexId = r.id, score = 9.0, review = "mine")
        val g = OnlineMapping.addGenres(linked, r)
        assertTrue(g.genres.isNotEmpty())
        assertEquals("mine", g.review)
        assertEquals(9.0, g.score!!, 0.0)
        val kept = OnlineMapping.addGenres(linked.copy(genres = listOf("Mine")), r)
        assertEquals(listOf("Mine"), kept.genres)
    }

    @Test fun genreNamesAreTidied() {
        assertEquals(listOf("Sci-Fi", "Shounen", "Slice of Life", "Boys' Love"),
            Genres.tidy(listOf("Science Fiction", "sci-fi", "Shonen", "slice of life", "Yaoi", " ")))
    }

    @Test fun importFillsGenresButNeverReplacesThem() {
        val existing = Comic(id = 1, title = "Eleceed", genres = listOf("Action"))
        val u = ImportPlanner.applyImportUpdate(existing, Comic(title = "Eleceed", genres = listOf("Comedy")))
        assertEquals(listOf("Action"), u.genres)
        val empty = ImportPlanner.applyImportUpdate(Comic(id = 1, title = "Eleceed"), Comic(title = "Eleceed", genres = listOf("Comedy")))
        assertEquals(listOf("Comedy"), empty.genres)
    }
}
