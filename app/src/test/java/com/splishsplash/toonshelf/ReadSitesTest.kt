package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.data.ReadSite
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadSitesTest {
    @Test fun searchLinksAndPlainSites() {
        assertEquals("https://mangadex.org/search?q=Solo+Leveling", ReadSite("MangaDex", "https://mangadex.org/search?q={title}").searchUrl("Solo Leveling"))
        // A plain address jumps to that site's first match for the title.
        assertEquals("https://duckduckgo.com/?q=%5Csite%3Aexample.com+Solo+Leveling", ReadSite("Example", "https://www.example.com/home").searchUrl("Solo Leveling"))
        assertEquals("https://duckduckgo.com/?q=%5Csite%3Areader.example.net+Tower+of+God", ReadSite("R", "reader.example.net").searchUrl("Tower of God"))
        assertEquals("Example", ReadSite.nameFor("https://www.example.com/series"))
        val list = listOf(ReadSite("A", "a.com"), ReadSite("B", "https://b.org/s?q={title}"))
        assertEquals(list, ReadSite.decode(ReadSite.encode(list)))
        assertEquals(emptyList<ReadSite>(), ReadSite.decode("junk"))
    }

    @Test fun databasePagesAreNotWhereYouRead() {
        val mine = listOf(ReadSite("Reader", "reader.example.net"))
        // Info pages from looking a title up don't count, so Read now searches your site instead.
        assertEquals(false, ReadSite.isReadingLink("https://anilist.co/manga/105398", mine))
        assertEquals(false, ReadSite.isReadingLink("https://www.mangaupdates.com/series/abc", mine))
        assertEquals(false, ReadSite.isReadingLink("https://mangadex.org/title/1", mine))
        // MangaDex counts once it's one of your sites; any other page you added always counts.
        assertEquals(true, ReadSite.isReadingLink("https://mangadex.org/title/1", mine + ReadSite.PRESETS[0]))
        assertEquals(true, ReadSite.isReadingLink("https://reader.example.net/series/solo", mine))
        assertEquals(true, ReadSite.isReadingLink("https://another.example.org/read/1", emptyList()))
        assertEquals(false, ReadSite.isReadingLink(null, mine))
    }

    @Test fun infoPagesAreNotShownAsTheLink() {
        assertEquals(true, ReadSite.isInfoPage("https://anilist.co/manga/1"))
        assertEquals(false, ReadSite.isInfoPage("https://mangadex.org/title/1"))
        assertEquals(false, ReadSite.isInfoPage("https://reader.example.net/x"))
    }

    @Test fun adPagesAreNotReadingLinks() {
        assertEquals(false, ReadSite.isReadingLink("http://xml-v4.ads.example/click?i=1", emptyList()))
    }
}
