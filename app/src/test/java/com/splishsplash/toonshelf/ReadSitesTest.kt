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
}
