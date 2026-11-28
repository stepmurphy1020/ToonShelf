package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.MetaSource
import com.splishsplash.toonshelf.data.findCollisions
import com.splishsplash.toonshelf.data.findDuplicateGroups
import com.splishsplash.toonshelf.data.mergeComics
import com.splishsplash.toonshelf.data.needsLookup
import com.splishsplash.toonshelf.data.sourceKeys
import com.splishsplash.toonshelf.importer.ImportPlanner
import com.splishsplash.toonshelf.online.AniListSource
import com.splishsplash.toonshelf.online.KitsuSource
import com.splishsplash.toonshelf.online.MangaDexSource
import com.splishsplash.toonshelf.online.MangaUpdatesSource
import com.splishsplash.toonshelf.online.MyAnimeListSource
import com.splishsplash.toonshelf.online.OnlineMapping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parsers are checked against real responses saved in src/test/resources/online. */
class OnlineSourcesTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource("online/$name")!!.readText(Charsets.UTF_8)

    @Test fun mangaDexParsesTitlesTypeAndCover() {
        val r = MangaDexSource.parse(res("mangadex-search.json")).first()
        assertEquals(MetaSource.MANGADEX, r.source)
        assertEquals("7e544761-7d3d-4fce-8137-719814d7d138", r.id)
        assertEquals("Eleceed", r.mainTitle)
        assertTrue("일렉시드" in r.altTitles)
        assertEquals(ComicType.MANHWA, r.type)
        assertEquals(2018, r.year)
        assertTrue(r.coverUrl!!.startsWith("https://uploads.mangadex.org/covers/7e544761-7d3d-4fce-8137-719814d7d138/"))
        assertNull(r.chapters) // ongoing
        assertTrue(OnlineMapping.isExactMatch(Comic(title = "Eleceed"), r))
    }

    @Test fun aniListParses() {
        val r = AniListSource.parse(res("anilist-search.json")).first()
        assertEquals("Solo Leveling", r.mainTitle)
        assertTrue(r.altTitles.containsAll(listOf("Na Honjaman Level Up", "Only I Level Up")))
        assertEquals(ComicType.MANHWA, r.type)
        assertEquals("105398", r.id)
    }

    @Test fun mangaUpdatesSearchThenDetailsAddsAssociatedNames() {
        val r = MangaUpdatesSource.parseSearch(res("mangaupdates-search.json")).first()
        assertEquals("Eleceed", r.mainTitle)
        assertEquals("10076623491", r.id)
        assertEquals(ComicType.MANHWA, r.type)
        val full = MangaUpdatesSource.applyDetails(r, res("mangaupdates-series.json"))
        assertTrue(full.altTitles.size > r.altTitles.size)
        assertTrue("Velocidad eléctrica" in full.altTitles)
    }

    @Test fun kitsuParses() {
        val r = KitsuSource.parse(res("kitsu-search.json")).first()
        assertEquals("54688", r.id)
        assertEquals("Eleceed", r.mainTitle)
        assertTrue("일렉시드" in r.altTitles)
        assertEquals(ComicType.MANHWA, r.type)
        assertEquals(2018, r.year)
    }

    @Test fun myAnimeListParsesAndSkipsNovels() {
        val json = """{"data":[
            {"node":{"id":121496,"title":"Na Honjaman Level Up","main_picture":{"large":"https://cdn.myanimelist.net/x.jpg"},
              "alternative_titles":{"synonyms":["Only I Level Up"],"en":"Solo Leveling","ja":"나 혼자만 레벨업"},
              "num_chapters":201,"media_type":"manhwa","start_date":"2018-03-04","status":"finished"}},
            {"node":{"id":2,"title":"Some Novel","media_type":"light_novel"}}]}"""
        val list = MyAnimeListSource.parse(json)
        assertEquals(1, list.size)
        val r = list[0]
        assertEquals("Solo Leveling", r.mainTitle)
        assertEquals(201, r.chapters)
        assertEquals(ComicType.MANHWA, r.type)
    }

    @Test fun enrichSetsTheSourceIdAndKeepsUserFields() {
        val r = MangaDexSource.parse(res("mangadex-search.json")).first()
        val c = Comic(id = 3, title = "Eleceed", chapter = 387.0, score = 9.0, review = "peak")
        val e = OnlineMapping.enrich(c, r, coverUri = "/data/covers/a.jpg")
        assertEquals(r.id, e.mangadexId)
        assertEquals("/data/covers/a.jpg", e.coverUri)
        assertEquals(387.0, e.chapter!!, 0.0)
        assertEquals(9.0, e.score!!, 0.0)
        assertEquals("peak", e.review)
        assertEquals(ComicType.MANHWA, e.type)
    }

    @Test fun anySharedSourceIdIsADuplicate() {
        val shelf = listOf(
            Comic(id = 1, title = "Eleceed", mangadexId = "abc"),
            Comic(id = 2, title = "Totally Different Name", mangadexId = "abc"),
            Comic(id = 3, title = "Solo Leveling", mangaUpdatesId = 5),
            Comic(id = 4, title = "Only I Level Up", mangaUpdatesId = 6),
        )
        val groups = findDuplicateGroups(shelf).map { g -> g.map { it.id }.sorted() }
        assertEquals(listOf(listOf(1L, 2L)), groups)
        val hits = findCollisions(shelf, "New title", emptyList(), Comic(title = "x", mangadexId = "abc").sourceKeys(), 0)
        assertEquals(listOf(1L, 2L), hits.map { it.id })
    }

    @Test fun mergeKeepsEverySourceId() {
        val kept = Comic(id = 1, title = "Eleceed", anilistId = 9)
        val other = Comic(id = 2, title = "Eleceed!", mangadexId = "abc", anilistId = 10, kitsuId = "54688")
        val m = mergeComics(kept, listOf(other), now = 1)
        assertEquals(9, m.anilistId)
        assertEquals("abc", m.mangadexId)
        assertEquals("54688", m.kitsuId)
    }

    @Test fun importFillsMissingSourceIdsOnly() {
        val existing = Comic(id = 1, title = "Eleceed", anilistId = 9)
        val u = ImportPlanner.applyImportUpdate(existing, Comic(title = "Eleceed", anilistId = 10, mangadexId = "abc"))
        assertEquals(9, u.anilistId)
        assertEquals("abc", u.mangadexId)
    }

    @Test fun entriesWithACoverAndMostInfoAreNotLookedUpAgain() {
        assertTrue(Comic(title = "A").needsLookup())
        // Cover but little else: still worth a lookup.
        assertTrue(Comic(title = "A", coverUri = "/c.jpg").needsLookup())
        assertTrue(Comic(title = "A", coverUri = "/c.jpg", type = ComicType.MANHWA).needsLookup())
        // Cover plus two of type / alternates / total: skipped.
        assertFalse(Comic(title = "A", coverUri = "/c.jpg", type = ComicType.MANHWA, altTitles = listOf("B")).needsLookup())
        assertFalse(Comic(title = "A", coverUri = "/c.jpg", altTitles = listOf("B"), totalChapters = 100).needsLookup())
        // Lots of info but no cover: looked up.
        assertTrue(Comic(title = "A", type = ComicType.MANHWA, altTitles = listOf("B"), totalChapters = 100).needsLookup())
        // Already linked to a source: never looked up again.
        assertFalse(Comic(title = "A", kitsuId = "1").needsLookup())
    }
}
