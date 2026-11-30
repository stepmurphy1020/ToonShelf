package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.stampDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StartedCompletedTest {
    private val show = Comic(id = 1, title = "Severance", kind = MediaKind.SHOW, status = ReadStatus.PLAN_TO_READ)

    @Test fun datesFillThemselvesIn() {
        val watching = show.copy(status = ReadStatus.READING).stampDates(show, now = 100)
        assertEquals(100L, watching.startedAt)
        assertNull(watching.completedAt)
        val done = watching.copy(status = ReadStatus.COMPLETED).stampDates(watching, now = 900)
        assertEquals(100L, done.startedAt)
        assertEquals(900L, done.completedAt)
        // Logging an episode counts as starting.
        assertEquals(50L, show.copy(chapter = 1.0).stampDates(show, now = 50).startedAt)
    }

    @Test fun datesYouSetStay() {
        val mine = show.copy(status = ReadStatus.READING, startedAt = 7)
        val done = mine.copy(status = ReadStatus.COMPLETED, completedAt = 8).stampDates(mine, now = 999)
        assertEquals(7L, done.startedAt)
        assertEquals(8L, done.completedAt)
        // A new entry (nothing before) isn't stamped as completed today.
        assertNull(show.copy(status = ReadStatus.COMPLETED).stampDates(null, now = 5).completedAt)
    }

    @Test fun completedFillsProgressToTheEnd() {
        val reading = Comic(id = 2, title = "Manhwa", status = ReadStatus.READING, chapter = 40.0, totalChapters = 120)
        assertEquals(120.0, reading.copy(status = ReadStatus.COMPLETED).stampDates(reading, now = 1).chapter!!, 0.0)
        // No total: the latest chapter out.
        val ongoing = reading.copy(totalChapters = null, latestRelease = 88.0)
        assertEquals(88.0, ongoing.copy(status = ReadStatus.COMPLETED).stampDates(ongoing, now = 1).chapter!!, 0.0)
        // Nothing known: left as it is. Already past the end: left as it is.
        val unknown = reading.copy(totalChapters = null)
        assertEquals(40.0, unknown.copy(status = ReadStatus.COMPLETED).stampDates(unknown, now = 1).chapter!!, 0.0)
        val past = reading.copy(chapter = 130.0)
        assertEquals(130.0, past.copy(status = ReadStatus.COMPLETED).stampDates(past, now = 1).chapter!!, 0.0)
        // Shows too: episodes to the end.
        val show = Comic(id = 3, title = "Show", kind = MediaKind.SHOW, status = ReadStatus.READING, chapter = 3.0, totalChapters = 10)
        assertEquals(10.0, show.copy(status = ReadStatus.COMPLETED).stampDates(show, now = 1).chapter!!, 0.0)
    }
}
