package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.online.TvSeasons
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TvSeasonsTest {
    @Test fun episodesBecomeSeasonAndEpisode() {
        val json = """[{"season":1,"number":1,"airdate":"2020-01-01"},{"season":1,"number":2,"airdate":"2020-01-08"},
            {"season":1,"number":null,"airdate":"2020-01-09"},{"season":2,"number":1,"airdate":"2021-01-01"},
            {"season":2,"number":2,"airdate":"2021-01-08"},{"season":2,"number":3,"airdate":"2021-01-15"},
            {"season":3,"number":1,"airdate":"2030-01-01"}]"""
        val s = TvSeasons.parse(json, ended = false, today = LocalDate.of(2026, 12, 1))
        assertEquals(listOf(2, 3), s.counts) // the special and the unaired episode don't count
        assertEquals(5, s.aired)
        assertEquals(1 to 0, s.place(0))
        assertEquals(1 to 2, s.place(2))
        assertEquals(2 to 1, s.place(3))
        assertEquals(2 to 3, s.place(5))
        assertEquals(2 to 4, s.place(6)) // past what's aired: stays in the last season
        assertEquals(2, s.before(2))
    }
}
