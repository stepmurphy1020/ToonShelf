package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.backup.BackupJson
import com.splishsplash.toonshelf.backup.ShelfFile
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.TypicalLength
import com.splishsplash.toonshelf.data.needsGenres
import com.splishsplash.toonshelf.data.profileStats
import com.splishsplash.toonshelf.importer.SmartParser
import com.splishsplash.toonshelf.online.KitsuSource
import com.splishsplash.toonshelf.online.MyAnimeListSource
import com.splishsplash.toonshelf.online.OnlineMapping
import com.splishsplash.toonshelf.online.TmdbSource
import com.splishsplash.toonshelf.online.TvMazeSource
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsAndBackupTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource("online/$name")!!.readText(Charsets.UTF_8)

    private val shelf = listOf(
        // Watch: 28 eps × 24 min, completed via total; 10 eps of a show with unknown length; a watched movie; a planned movie.
        Comic(id = 1, title = "Frieren", kind = MediaKind.ANIME, status = ReadStatus.COMPLETED, totalChapters = 28, episodeMinutes = 24,
            score = 10.0, review = "beautiful", genres = listOf("Fantasy", "Adventure")),
        Comic(id = 2, title = "Breaking Bad", kind = MediaKind.SHOW, status = ReadStatus.DROPPED, chapter = 10.0, score = 7.5, genres = listOf("Drama")),
        Comic(id = 3, title = "Spirited Away", kind = MediaKind.MOVIE, status = ReadStatus.COMPLETED, episodeMinutes = 125, score = 9.0, genres = listOf("Fantasy")),
        Comic(id = 4, title = "Dune", kind = MediaKind.MOVIE, status = ReadStatus.PLAN_TO_READ),
        // Read: 100 chapters + 5 extras, and a completed one with no progress typed but a known total.
        Comic(id = 5, title = "Eleceed", status = ReadStatus.READING, chapter = 100.0, extraChapters = 5, score = 9.0, review = "peak", genres = listOf("Action")),
        Comic(id = 6, title = "Solo Leveling", status = ReadStatus.COMPLETED, totalChapters = 200, score = 8.0),
    )

    @Test fun watchStats() {
        val w = profileStats(shelf).watch
        assertEquals(4, w.entries)
        assertEquals(38.0, w.units, 0.0) // 28 + 10 episodes
        assertEquals(1, w.moviesWatched)
        // 28×24 + 10×45 (typical show length) + 125
        assertEquals(28L * 24 + 10L * TypicalLength.SHOW_EPISODE + 125, w.minutes)
        assertEquals(1, w.estimatedEntries)
        assertEquals((28 * 24 + 10 * 45 + 125) / 1440.0, w.days, 1e-9)
        assertEquals((10.0 + 7.5 + 9.0) / 3, w.meanScore!!, 1e-9)
        assertEquals(2, w.completed)
        assertEquals(1, w.dropped)
        assertEquals(1, w.byStatus[ReadStatus.PLAN_TO_READ])
        assertEquals(1, w.scoreDistribution[7]) // 7.5 counts as 7
        assertEquals(1, w.reviews)
        assertEquals("Fantasy" to 2, w.topGenres.first())
        assertEquals(2, w.byKind[MediaKind.MOVIE])
    }

    @Test fun readStats() {
        val r = profileStats(shelf).read
        assertEquals(2, r.entries)
        assertEquals(305.0, r.units, 0.0) // 100 + 5 extras + 200
        assertEquals(305L * TypicalLength.CHAPTER, r.minutes)
        assertEquals(8.5, r.meanScore!!, 1e-9)
        assertEquals(1, r.reviews)
    }

    @Test fun manhwaChaptersCountFiveAndAHalfMinutes() {
        val m = Comic(id = 50, title = "Webtoon", kind = MediaKind.COMIC, type = com.splishsplash.toonshelf.data.ComicType.MANHWA, chapter = 10.0)
        assertEquals(55L, profileStats(listOf(m)).read.minutes)
        val j = m.copy(type = com.splishsplash.toonshelf.data.ComicType.MANGA)
        assertEquals(40L, profileStats(listOf(j)).read.minutes)
    }

    @Test fun emptyProfile() {
        val s = profileStats(emptyList())
        assertNull(s.watch.meanScore)
        assertEquals(0L, s.read.minutes)
        assertTrue(s.read.topGenres.isEmpty())
    }

    @Test fun episodeLengthsFromSources() {
        assertEquals(24, KitsuSource.parse(res("kitsu-anime-search.json"), MediaKind.ANIME).first().episodeMinutes)
        assertEquals(60, TvMazeSource.parseSearch(res("tvmaze-search.json")).first().episodeMinutes)
        val mal = MyAnimeListSource.parseNode(JSONObject("""{"id":1,"title":"X","media_type":"tv","average_episode_duration":1440}"""), MediaKind.ANIME)!!
        assertEquals(24, mal.episodeMinutes)
        val movie = TmdbSource.parseSearch("""{"results":[{"id":129,"title":"Spirited Away"}]}""", MediaKind.MOVIE).single()
        assertEquals(125, TmdbSource.applyDetails(movie, """{"runtime":125}""").episodeMinutes)
        val show = TmdbSource.parseSearch("""{"results":[{"id":1,"name":"S"}]}""", MediaKind.SHOW).single()
        assertEquals(47, TmdbSource.applyDetails(show, """{"episode_run_time":[],"last_episode_to_air":{"runtime":47}}""").episodeMinutes)
    }

    @Test fun genresPassAlsoFillsMissingLength() {
        val linked = Comic(title = "Frieren", kind = MediaKind.ANIME, kitsuId = "46474", genres = listOf("Fantasy"))
        assertTrue(linked.needsGenres()) // has genres, but no episode length yet
        val r = KitsuSource.parse(res("kitsu-anime-search.json"), MediaKind.ANIME).first()
        val after = OnlineMapping.addGenres(linked, r)
        assertEquals(24, after.episodeMinutes)
        assertEquals(listOf("Fantasy"), after.genres)
        assertFalse(after.needsGenres())
        assertFalse(Comic(title = "Eleceed", genres = listOf("Action")).needsGenres()) // comics don't need a length
    }

    @Test fun backupAndSharedShelfKeepEpisodeLength() {
        val back = SmartParser.parse(BackupJson.encode(shelf)).drafts.map { it.comic }
        assertEquals(24, back.first { it.title == "Frieren" }.episodeMinutes)
        val friend = ShelfFile.decode(ShelfFile.encode(shelf, "S", "o", true)).comics
        assertEquals(125, friend.first { it.title == "Spirited Away" }.episodeMinutes)
        // A friend's stats come out the same as yours.
        assertEquals(profileStats(shelf).watch.minutes, profileStats(friend).watch.minutes)
    }
}
