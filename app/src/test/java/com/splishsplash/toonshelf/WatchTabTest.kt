package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.Section
import com.splishsplash.toonshelf.data.findCollisions
import com.splishsplash.toonshelf.data.findDuplicateGroups
import com.splishsplash.toonshelf.data.labelFor
import com.splishsplash.toonshelf.data.needsLookup
import com.splishsplash.toonshelf.data.progressLabel
import com.splishsplash.toonshelf.importer.ImportFormat
import com.splishsplash.toonshelf.importer.ImportPlanner
import com.splishsplash.toonshelf.importer.SmartParser
import com.splishsplash.toonshelf.importer.withKind
import com.splishsplash.toonshelf.online.AniListSource
import com.splishsplash.toonshelf.online.KitsuSource
import com.splishsplash.toonshelf.online.MalListImport
import com.splishsplash.toonshelf.online.TmdbSource
import com.splishsplash.toonshelf.online.TvMazeSource
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Anime, shows and movies on the Watch tab. */
class WatchTabTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource("online/$name")!!.readText(Charsets.UTF_8)

    @Test fun sameTitleAsMangaAndAnimeIsNotADuplicate() {
        val shelf = listOf(
            Comic(id = 1, title = "Solo Leveling", kind = MediaKind.COMIC, malId = 121496),
            Comic(id = 2, title = "Solo Leveling", kind = MediaKind.ANIME, malId = 121496),
            Comic(id = 3, title = "Ore dake Level Up na Ken", altTitles = listOf("Solo Leveling"), kind = MediaKind.ANIME),
        )
        val groups = findDuplicateGroups(shelf).map { g -> g.map { it.id }.sorted() }
        assertEquals(listOf(listOf(2L, 3L)), groups)
        assertEquals(listOf(1L), findCollisions(shelf, "Solo Leveling", emptyList(), emptySet(), 0, MediaKind.COMIC).map { it.id })
    }

    @Test fun importMatchesOnlyTheSameKind() {
        val shelf = listOf(Comic(id = 1, title = "Frieren", kind = MediaKind.COMIC))
        val drafts = SmartParser.parse("Frieren 12 ⁹\n\nEleceed 30 ⁸\n\nSolo Leveling 5 ⁷").drafts
        val asAnime = ImportPlanner.plan(drafts.withKind(MediaKind.ANIME), shelf)
        assertTrue(asAnime.all { it.isNew })
        val asComics = ImportPlanner.plan(drafts.withKind(MediaKind.COMIC), shelf)
        assertEquals(1L, asComics.first { it.draft.comic.title == "Frieren" }.existing!!.id)
    }

    @Test fun malAnimeXmlExport() {
        val xml = """
            <myanimelist><anime><series_animedb_id>52991</series_animedb_id><series_title><![CDATA[Sousou no Frieren]]></series_title>
            <series_type>TV</series_type><series_episodes>28</series_episodes><my_watched_episodes>20</my_watched_episodes>
            <my_score>10</my_score><my_status>Watching</my_status><my_comments><![CDATA[peak]]></my_comments></anime></myanimelist>
        """.trimIndent()
        val r = SmartParser.parse(xml)
        assertEquals(ImportFormat.MAL_XML, r.format)
        val d = r.drafts.single()
        assertTrue(d.kindSet)
        assertEquals(MediaKind.ANIME, d.comic.kind)
        assertEquals(20.0, d.comic.chapter!!, 0.0)
        assertEquals(28, d.comic.totalChapters)
        assertEquals(52991, d.comic.malId)
        assertEquals(ReadStatus.READING, d.comic.status)
        assertEquals("peak", d.comic.review)
        // "Import as" never overrides what the file said.
        assertEquals(MediaKind.ANIME, r.drafts.withKind(MediaKind.MOVIE).single().comic.kind)
    }

    @Test fun malAccountListPage() {
        val page = JSONObject("""{"data":[
            {"node":{"id":52991,"title":"Sousou no Frieren","alternative_titles":{"en":"Frieren: Beyond Journey's End","synonyms":[]},
              "num_episodes":28,"media_type":"tv","status":"finished_airing","main_picture":{"large":"https://x/f.jpg"}},
             "list_status":{"status":"plan_to_watch","score":0,"num_episodes_watched":0,"comments":""}},
            {"node":{"id":21,"title":"One Piece","num_episodes":0,"media_type":"tv","status":"currently_airing"},
             "list_status":{"status":"watching","score":9,"num_episodes_watched":1100,"comments":"goated"}}]}""")
        val drafts = MalListImport.parsePage(page, MediaKind.ANIME)
        assertEquals(2, drafts.size)
        val f = drafts[0].comic
        assertEquals("Frieren: Beyond Journey's End", f.title)
        assertEquals(ReadStatus.PLAN_TO_READ, f.status)
        assertTrue(drafts[0].statusSet)
        assertNull(f.score)
        assertEquals(28, f.totalChapters)
        assertEquals("https://x/f.jpg", f.coverUri)
        val op = drafts[1].comic
        assertEquals(1100.0, op.chapter!!, 0.0)
        assertEquals(9.0, op.score!!, 0.0)
        assertEquals("goated", op.review)
        assertEquals(21, op.malId)
        assertNull(op.totalChapters) // still airing
    }

    @Test fun aniListAndKitsuAnime() {
        val a = AniListSource.parse(res("anilist-anime-search.json"), MediaKind.ANIME).first()
        assertEquals("Frieren: Beyond Journey’s End", a.mainTitle)
        assertEquals(28, a.chapters)
        assertEquals(MediaKind.ANIME, a.kind)
        val k = KitsuSource.parse(res("kitsu-anime-search.json"), MediaKind.ANIME).first()
        assertEquals("Frieren: Beyond Journey’s End", k.mainTitle)
        assertTrue("Sousou no Frieren" in k.altTitles)
        assertEquals(28, k.chapters)
    }

    @Test fun tvMazeShowWithAkasAndEpisodeCount() {
        val r = TvMazeSource.parseSearch(res("tvmaze-search.json")).first()
        assertEquals("Breaking Bad", r.mainTitle)
        assertEquals(MediaKind.SHOW, r.kind)
        assertEquals(2008, r.year)
        val full = TvMazeSource.applyDetails(r, res("tvmaze-show.json"))
        assertEquals(62, full.chapters)
        assertTrue(full.altTitles.isNotEmpty())
    }

    @Test fun tmdbMovieAndShow() {
        val movie = TmdbSource.parseSearch(
            """{"results":[{"id":129,"title":"Spirited Away","original_title":"千と千尋の神隠し","release_date":"2001-07-20","poster_path":"/abc.jpg"}]}""",
            MediaKind.MOVIE,
        ).single()
        assertEquals("Spirited Away", movie.mainTitle)
        assertEquals(listOf("千と千尋の神隠し"), movie.altTitles)
        assertEquals("https://image.tmdb.org/t/p/w342/abc.jpg", movie.coverUrl)
        assertEquals(2001, movie.year)
        val withAlts = TmdbSource.applyDetails(movie, """{"alternative_titles":{"titles":[{"title":"Sen to Chihiro"}]}}""")
        assertTrue("Sen to Chihiro" in withAlts.altTitles)

        val show = TmdbSource.parseSearch("""{"results":[{"id":1396,"name":"Breaking Bad","original_name":"Breaking Bad","first_air_date":"2008-01-20"}]}""", MediaKind.SHOW).single()
        val ended = TmdbSource.applyDetails(show, """{"status":"Ended","number_of_episodes":62,"alternative_titles":{"results":[{"title":"BB"}]}}""")
        assertEquals(62, ended.chapters)
        assertTrue("BB" in ended.altTitles)
    }

    @Test fun wordingFollowsTheTab() {
        assertEquals("Watching", ReadStatus.READING.labelFor(MediaKind.ANIME))
        assertEquals("Plan to watch", ReadStatus.PLAN_TO_READ.labelFor(Section.WATCH))
        assertEquals("Reading", ReadStatus.READING.labelFor(MediaKind.COMIC))
        assertEquals("Ep 12 / 24", Comic(title = "x", kind = MediaKind.ANIME, chapter = 12.0, totalChapters = 24).progressLabel())
        assertEquals("Watched", Comic(title = "x", kind = MediaKind.MOVIE, status = ReadStatus.COMPLETED).progressLabel())
        assertEquals(ReadStatus.PLAN_TO_READ, ReadStatus.fromWord("plan_to_watch"))
        assertEquals(ReadStatus.READING, ReadStatus.fromWord("Watching"))
    }

    @Test fun clientIdShapeCheck() {
        assertTrue(MalListImport.looksLikeClientId("0123456789abcdef0123456789ABCDEF"))
        assertFalse(MalListImport.looksLikeClientId("SomeUsername"))
        assertFalse(MalListImport.looksLikeClientId(""))
    }

    @Test fun moviesWithACoverAndAnAltTitleAreNotLookedUpAgain() {
        assertTrue(Comic(title = "Up", kind = MediaKind.MOVIE, coverUri = "/c.jpg").needsLookup())
        assertFalse(Comic(title = "Up", kind = MediaKind.MOVIE, coverUri = "/c.jpg", altTitles = listOf("Oben")).needsLookup())
    }
}
