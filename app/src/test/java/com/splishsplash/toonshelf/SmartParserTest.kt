package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.importer.ImportFormat
import com.splishsplash.toonshelf.importer.ImportPlanner
import com.splishsplash.toonshelf.importer.SmartParser
import com.splishsplash.toonshelf.importer.NotesListParser
import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.MetaSource
import com.splishsplash.toonshelf.online.OnlineMapping
import com.splishsplash.toonshelf.online.OnlineResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class SmartParserTest {

    private fun one(text: String) = SmartParser.parse(text).drafts.single().comic

    @Test fun numberedPlainLine() {
        val c = one("1. Solo Leveling - ch 179 - 9/10")
        assertEquals("Solo Leveling", c.title)
        assertEquals(179.0, c.chapter!!, 0.0)
        assertEquals(9.0, c.score!!, 0.0)
    }

    @Test fun altTitleChapterTotalAndStars() {
        val c = one("Omniscient Reader's Viewpoint | ORV (Ch. 150/200) ★★★★☆")
        assertEquals("Omniscient Reader's Viewpoint", c.title)
        assertEquals(listOf("ORV"), c.altTitles)
        assertEquals(150.0, c.chapter!!, 0.0)
        assertEquals(200, c.totalChapters)
        assertEquals(8.0, c.score!!, 0.0)
    }

    @Test fun headingSetsStatus() {
        val r = SmartParser.parse("## Dropped\nTower of God c 550")
        val d = r.drafts.single()
        assertEquals("Tower of God", d.comic.title)
        assertEquals(ReadStatus.DROPPED, d.comic.status)
        assertTrue(d.statusSet)
        assertEquals(550.0, d.comic.chapter!!, 0.0)
    }

    @Test fun colonStaysInTitle() {
        val c = one("The Breaker: New Waves")
        assertEquals("The Breaker: New Waves", c.title)
        assertTrue(c.altTitles.isEmpty())
    }

    @Test fun noiseWordInParensIsNotAnAlternate() {
        val c = one("Nano Machine (Korean)")
        assertEquals("Nano Machine", c.title)
        assertTrue(c.altTitles.isEmpty())
    }

    @Test fun csvWithFivePointRatings() {
        val csv = """
            Name,Progress,Rating
            Lookism,"480/500",4
            Eleceed,"387/400",5
            Nano Machine,200,3
            Solo Leveling,179,5
            Tower of God,550,2
        """.trimIndent()
        val r = SmartParser.parse(csv)
        assertEquals(ImportFormat.TABLE, r.format)
        val look = r.drafts.first().comic
        assertEquals("Lookism", look.title)
        assertEquals(480.0, look.chapter!!, 0.0)
        assertEquals(500, look.totalChapters)
        assertEquals(8.0, look.score!!, 0.0)
        assertTrue(r.notes.any { it.contains("5-point") })
    }

    @Test fun markdownTable() {
        val md = """
            | Title | Chapter | Score | Status |
            |---|---|---|---|
            | Eleceed | 387 | 9 | Reading |
            | The Breaker | 41 | 8 | completed |
        """.trimIndent()
        val r = SmartParser.parse(md)
        assertEquals(ImportFormat.TABLE, r.format)
        assertEquals(2, r.drafts.size)
        assertEquals(ReadStatus.COMPLETED, r.drafts[1].comic.status)
    }

    @Test fun malXmlZeroScoreAndPlanToRead() {
        val xml = """
            <?xml version="1.0"?><myanimelist>
            <manga><manga_title><![CDATA[Berserk & Co]]></manga_title><my_read_chapters>0</my_read_chapters>
            <manga_chapters>0</manga_chapters><my_score>0</my_score><my_status>Plan to Read</my_status>
            <my_comments><![CDATA[]]></my_comments></manga>
            <manga><series_title>Vagabond &amp; Friends</series_title><my_read_chapters>120</my_read_chapters>
            <my_score>9</my_score><my_status>Completed</my_status></manga>
            </myanimelist>
        """.trimIndent()
        val r = SmartParser.parse(xml)
        assertEquals(ImportFormat.MAL_XML, r.format)
        val a = r.drafts[0].comic
        assertEquals("Berserk & Co", a.title)
        assertNull(a.score)
        assertEquals(ReadStatus.PLAN_TO_READ, a.status)
        assertTrue(r.drafts[0].statusSet)
        assertEquals("Vagabond & Friends", r.drafts[1].comic.title)
        assertEquals(9.0, r.drafts[1].comic.score!!, 0.0)
    }

    @Test fun gzipIsDetected() {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write("<myanimelist><manga><manga_title>X Y</manga_title></manga></myanimelist>".toByteArray()) }
        val text = SmartParser.decode(bos.toByteArray())
        assertEquals("X Y", SmartParser.parse(text).drafts.single().comic.title)
    }

    @Test fun jsonGenericKeys() {
        val json = """{"data":[{"Name":"Eleceed","chapters read":"45/120","My Score":8.5,"aka":["일렉시드","Cat, Lightning"]}]}"""
        val c = one(json)
        assertEquals("Eleceed", c.title)
        assertEquals(45.0, c.chapter!!, 0.0)
        assertEquals(120, c.totalChapters)
        assertEquals(8.5, c.score!!, 0.0)
        assertEquals(listOf("일렉시드", "Cat, Lightning"), c.altTitles)
    }

    @Test fun importUpdatesExistingViaAlternate() {
        val shelf = listOf(Comic(id = 1, title = "Solo Leveling", altTitles = listOf("Only I Level Up")))
        val drafts = SmartParser.parse("Solo Leveling - ch 100\nOnly I Level Up - ch 150").drafts
        val rows = ImportPlanner.plan(drafts, shelf)
        assertEquals(1, rows.size)
        assertEquals(1L, rows[0].existing!!.id)
        assertEquals(150.0, rows[0].updated!!.chapter!!, 0.0)
    }

    @Test fun sameTitleTwiceMerges() {
        val drafts = SmartParser.parse("Eleceed - ch 100\neleceed - ch 200").drafts
        val rows = ImportPlanner.plan(drafts, emptyList())
        assertEquals(1, rows.size)
        assertEquals(2, rows[0].sourceCount)
        assertEquals(200.0, rows[0].draft.comic.chapter!!, 0.0)
    }

    @Test fun updateNeverOverwrites() {
        val existing = Comic(id = 1, title = "Eleceed", chapter = 300.0, score = 9.0, review = "mine")
        val incoming = Comic(title = "Eleceed", chapter = 200.0, score = 4.0, review = "other", link = "http://l")
        val u = ImportPlanner.applyImportUpdate(existing, incoming)
        assertEquals(300.0, u.chapter!!, 0.0)
        assertEquals(9.0, u.score!!, 0.0)
        assertEquals("mine", u.review)
        assertEquals("http://l", u.link)
    }

    @Test fun enrichKeepsUserFields() {
        val c = Comic(id = 1, title = "Solo Leveling", chapter = 179.0, score = 8.0, review = "r")
        val media = OnlineResult.of(MetaSource.ANILIST, "105398", listOf("Solo Leveling", "Na Honjaman Level Up", "나 혼자만 레벨업", "Only I Level Up"),
            "https://img/cover.jpg", 201, ComicType.MANHWA, 2018, null)!!
        assertTrue(OnlineMapping.isExactMatch(c, media))
        val e = OnlineMapping.enrich(c, media)
        assertEquals("Solo Leveling", e.title)
        assertTrue(e.altTitles.containsAll(listOf("Na Honjaman Level Up", "나 혼자만 레벨업", "Only I Level Up")))
        assertEquals("https://img/cover.jpg", e.coverUri)
        assertEquals(179.0, e.chapter!!, 0.0)
        assertEquals(8.0, e.score!!, 0.0)
        assertEquals(105398, e.anilistId)
    }

    @Test fun typoSuggestionThreshold() {
        val c = Comic(title = "Overgeard")
        val media = OnlineResult.of(MetaSource.MANGADEX, "x", listOf("Overgeared"), null, null, ComicType.MANHWA, null, null)!!
        assertFalse(OnlineMapping.isExactMatch(c, media))
        assertTrue(OnlineMapping.similarity(c, media) >= 0.85)
    }

    @Test fun notesEntryLineSuperscriptRoundTrip() {
        assertEquals("⁸.⁵", NotesListParser.toSuperscript(8.5))
        val e = NotesListParser.parseEntryLine("Eleceed 387 ⁸.⁵")!!
        assertEquals(8.5, e.score!!, 0.0)
    }
}
