package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.online.Recommendations
import com.splishsplash.toonshelf.online.Recommendations.Filters
import com.splishsplash.toonshelf.online.Recommendations.Kind
import com.splishsplash.toonshelf.online.Recommendations.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationsTest {
    private val json = """{"data":{"s0":{"recommendations":{"nodes":[
        {"rating":1380,"mediaRecommendation":{"id":119257,"idMal":132214,"title":{"english":"Omniscient Reader","romaji":"Jeonjijeok Dokja Sijeom"},"countryOfOrigin":"KR","format":"MANGA","status":"RELEASING","averageScore":86,"genres":["Action"],"coverImage":{"large":"x"},"siteUrl":"https://anilist.co/manga/119257"}},
        {"rating":775,"mediaRecommendation":{"id":85143,"title":{"english":"Tower of God"},"countryOfOrigin":"KR","format":"MANGA","status":"HIATUS","genres":["Action","Mystery"]}}]}},
      "s1":{"recommendations":{"nodes":[{"rating":50,"mediaRecommendation":{"id":85143,"title":{"english":"Tower of God"},"countryOfOrigin":"KR","format":"MANGA","status":"HIATUS","genres":["Action","Mystery"]}},
        {"rating":40,"mediaRecommendation":{"id":30013,"title":{"romaji":"One Piece"},"countryOfOrigin":"JP","format":"MANGA","status":"RELEASING","genres":["Adventure"]}}]}}}}"""
    private val seeds = listOf(Comic(id = 1, title = "Solo Leveling", score = 9.0), Comic(id = 2, title = "The Beginning After the End", score = 8.0))

    @Test fun forYouAddsUpAcrossYourTitles() {
        val recs = Recommendations.parseForYou(json, seeds)
        val tog = recs.first { it.title == "Tower of God" }
        assertEquals(listOf("Solo Leveling", "The Beginning After the End"), tog.because)
        assertEquals(Kind.MANHWA, tog.kind)
        assertEquals("Hiatus", tog.status)
        assertEquals(Kind.MANGA, recs.first { it.title == "One Piece" }.kind)
        assertEquals(ComicType.MANHWA, tog.toComic().type)
        assertEquals(ReadStatus.PLAN_TO_READ, tog.toComic().status)
    }

    @Test fun yourShelfAndFiltersAreRespected() {
        val recs = Recommendations.parseForYou(json, seeds)
        val shelf = Recommendations.Shelf.of(listOf(Comic(title = "Omniscient Reader")))
        assertTrue(shelf.has(recs.first { it.title == "Omniscient Reader" }))
        assertFalse(shelf.has(recs.first { it.title == "Tower of God" }))
        val hiatus = Filters(kinds = setOf(Kind.MANHWA), statuses = setOf(Status.HIATUS))
        assertEquals(listOf("Tower of God"), recs.filter { Recommendations.matches(it, hiatus) }.map { it.title })
        val q = Recommendations.discoverQuery("MANGA", Filters(kinds = setOf(Kind.MANHUA), statuses = setOf(Status.COMPLETED)), listOf("Action"), listOf(1, 2), 2)
        assertTrue(q, q.contains("countryOfOrigin: \"CN\"") && q.contains("status_in: [FINISHED]") && q.contains("genre_in: [\"Action\"]") && q.contains("id_not_in: [1, 2]") && q.contains("page: 2"))
    }

    @Test fun tmdbLeavesAnimeToTheAnimeFilter() {
        val tv = """{"results":[{"id":1,"name":"Severance","poster_path":"/a.jpg","vote_average":8.4,"first_air_date":"2022-02-18","genre_ids":[18,9648],"original_language":"en"},
            {"id":2,"name":"Frieren","genre_ids":[16,10759],"original_language":"ja"}]}"""
        val recs = Recommendations.parseTmdb(tv, movie = false, genreNames = mapOf(18 to "Drama", 9648 to "Mystery"))
        assertEquals(listOf("Severance"), recs.map { it.title })
        assertEquals(listOf("Drama", "Mystery"), recs[0].genres)
        assertEquals(84, recs[0].score)
    }

    @Test fun readingProgressCountsNotFinishing() {
        fun c(ch: Double?, status: ReadStatus = ReadStatus.READING, score: Double? = null, latest: Double? = null) =
            Comic(title = "x", chapter = ch, status = status, score = score, latestRelease = latest, anilistId = 1)
        val S = Recommendations
        // An ongoing manhwa you're 200 chapters into counts as a favourite; 3 chapters in doesn't.
        assertTrue(S.strength(c(200.0))!! >= 7.5)
        assertTrue(S.strength(c(3.0))!! < 7.0)
        assertTrue(S.strength(c(120.0, latest = 120.0))!! > S.strength(c(120.0, latest = 150.0))!!)
        // Most of a short series counts: 55 of the 60 chapters out is a favourite; 55 of 600 less so.
        assertTrue(S.strength(c(55.0, latest = 60.0))!! >= 7.0)
        assertTrue(S.strength(c(55.0, latest = 60.0))!! > S.strength(c(55.0, latest = 600.0))!!)
        // Your score wins; Plan to read and Dropped never count; finishing a comic adds nothing.
        assertEquals(6.0, S.strength(c(300.0, score = 6.0))!!, 0.0)
        assertEquals(null, S.strength(c(50.0, status = ReadStatus.DROPPED)))
        assertEquals(null, S.strength(c(null, status = ReadStatus.PLAN_TO_READ)))
        assertEquals(S.strength(c(40.0))!!, S.strength(c(40.0, status = ReadStatus.COMPLETED))!!, 0.0)
        // Seeds: the deep reads, best first, without needing anything finished.
        val seeds = S.seeds(listOf(c(5.0).copy(id = 1), c(250.0).copy(id = 2), c(60.0).copy(id = 3)), 12) { it.anilistId }
        assertEquals(listOf(2L, 3L), seeds.map { it.id })
    }

    @Test fun theRightSeriesGivesTheChapterCount() {
        val r = Recommendations.Rec("anilist:1", Kind.MANHWA, "Overgeared", emptyList(), null, "Ongoing", 80, emptyList(), null, 2020, null)
        val results = """{"results":[
            {"record":{"series_id":70540119793,"title":"Overgeared","type":"Manhwa","year":"2017"}},
            {"record":{"series_id":40462659965,"title":"Overgeared (Novel)","type":"Novel","year":"2014"}},
            {"record":{"series_id":20429731215,"title":"Overgeared (Team Argo)","type":"Manhwa","year":"2020"}}]}"""
        assertEquals(20429731215L, Recommendations.pickSeries(results, r))
        assertEquals(161, Recommendations.parseLatest("""{"title":"SSS-Class Revival Hunter","latest_chapter":161}"""))
        assertEquals(null, Recommendations.pickSeries("""{"results":[{"record":{"series_id":1,"title":"Something Else","type":"Manhwa"}}]}""", r))
    }

    @Test fun searchingByNameAsksForMatches() {
        val q = Recommendations.discoverQuery("MANGA", Recommendations.Filters(query = "solo leveling"), emptyList(), listOf(5), 1)
        assertTrue(q, q.contains("search: \"solo leveling\"") && q.contains("SEARCH_MATCH") && !q.contains("averageScore_greater"))
    }
}
