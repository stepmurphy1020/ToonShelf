package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.online.ChapterCounts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterCountsTest {
    @Test fun exactTitlesOnly() {
        val json = """{"results":[{"hit_title":"Your Throne","record":{"series_id":5,"title":"Your Throne (Novel)","type":"Novel"}},
            {"hit_title":"Haruman Nega Doego Sipeo","record":{"series_id":7,"title":"Haruman Nega Doego Sipeo","type":"Manhwa"}}]}"""
        assertEquals(7L, ChapterCounts.pickSeries(json, listOf("Your Throne", "Haruman Nega Doego Sipeo")))
        assertNull(ChapterCounts.pickSeries(json, listOf("Something Else")))
        assertEquals(263.0, ChapterCounts.latest("""{"latest_chapter":263,"completed":false}""")!!, 0.0)
        assertEquals(false, ChapterCounts.finished("""{"latest_chapter":263,"completed":false}"""))
    }
}
