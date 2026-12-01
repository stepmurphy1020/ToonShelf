package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.data.SharedLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedLinkTest {
    @Test fun aPageIsALinkAListIsNot() {
        assertEquals("https://www.webtoons.com/en/action/x/list?title_no=1", SharedLink.of("https://www.webtoons.com/en/action/x/list?title_no=1"))
        // Browsers and apps often put the page title first.
        assertEquals("https://reader.example.net/series/solo-leveling", SharedLink.of("Solo Leveling | Reader\nhttps://reader.example.net/series/solo-leveling"))
        assertEquals("https://example.com/a", SharedLink.of("Check this out: https://example.com/a."))
        // A list from Notes goes to Import.
        assertNull(SharedLink.of("Solo Leveling 120\nTower of God 300\nOmniscient Reader 200\nThe Breaker 70\nNano Machine 150"))
        assertNull(SharedLink.of("two links https://a.com and https://b.com"))
        assertNull(SharedLink.of("no link here"))
    }

    @Test fun chapterFromTheAddress() {
        assertEquals(123.0, SharedLink.chapterIn("https://reader.example.net/series/solo-leveling/chapter-123")!!, 0.0)
        assertEquals(45.0, SharedLink.chapterIn("https://reader.example.net/manga/abc/chapter/45/")!!, 0.0)
        assertEquals(12.5, SharedLink.chapterIn("https://reader.example.net/read/x/ch-12.5")!!, 0.0)
        assertEquals(87.0, SharedLink.chapterIn("https://www.webtoons.com/en/action/x/episode-87/viewer?title_no=1234&episode_no=87")!!, 0.0)
        assertEquals(30.0, SharedLink.chapterIn("https://site.example/read?id=55&chapter=30")!!, 0.0)
        // Series pages and ids don't count.
        assertNull(SharedLink.chapterIn("https://www.webtoons.com/en/action/x/list?title_no=1234"))
        assertNull(SharedLink.chapterIn("https://reader.example.net/series/solo-leveling"))
        assertNull(SharedLink.chapterIn("https://reader.example.net/search?q=chapter"))
    }

    @Test fun progressOnlyGoesForward() {
        val c = com.splishsplash.toonshelf.data.Comic(title = "X", chapter = 50.0, status = com.splishsplash.toonshelf.data.ReadStatus.PLAN_TO_READ)
        val (up, ch) = SharedLink.apply(c, "https://r.example/x/chapter-60")
        assertEquals(60.0, up.chapter!!, 0.0)
        assertEquals(60.0, ch!!, 0.0)
        assertEquals(com.splishsplash.toonshelf.data.ReadStatus.READING, up.status)
        val (same, none) = SharedLink.apply(c, "https://r.example/x/chapter-40")
        assertEquals(50.0, same.chapter!!, 0.0)
        assertNull(none)
        assertEquals("https://r.example/x/chapter-40", same.link)
    }

    @Test fun aSharedPageBecomesANewEntry() {
        val link = "https://reader.example.net/series/solo-leveling/chapter-45"
        assertEquals("Solo Leveling", SharedLink.titleIn("Solo Leveling Chapter 45 | Reader\n$link", link))
        assertEquals("Tower of God", SharedLink.titleIn("Read Tower of God Manhwa Online - Reader $link", link))
        assertNull(SharedLink.titleIn(link, link))
        val d = SharedLink.draft("Solo Leveling", link)
        assertEquals(45.0, d.chapter!!, 0.0)
        assertEquals(com.splishsplash.toonshelf.data.ReadStatus.READING, d.status)
        assertEquals(link, d.link)
    }

    @Test fun theNextChapterFromTheSavedPage() {
        assertEquals("https://r.example/title/x/chapter-51", SharedLink.withChapter("https://r.example/title/x/chapter-45", 51.0))
        assertEquals("https://r.example/read?id=9&chapter=51", SharedLink.withChapter("https://r.example/read?id=9&chapter=45", 51.0))
        assertEquals("https://m.webtoons.com/en/a/x/ep-51/viewer?title_no=1&episode_no=51", SharedLink.withChapter("https://m.webtoons.com/en/a/x/ep-45/viewer?title_no=1&episode_no=45", 51.0))
        assertNull(SharedLink.withChapter("https://r.example/title/x", 51.0))
    }
}
