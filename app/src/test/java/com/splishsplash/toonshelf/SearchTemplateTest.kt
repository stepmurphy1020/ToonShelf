package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.data.ReadSite
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTemplateTest {
    @Test fun aPastedSearchPageBecomesASearchLink() {
        assertEquals("https://site.ws/search?q={title}", ReadSite.searchTemplate("https://site.ws/search?q=solo+leveling"))
        assertEquals("https://site.li/browse?type=all&keyword={title}&page", ReadSite.searchTemplate("https://site.li/browse?type=all&keyword=tower%20of%20god&page"))
        assertEquals("https://site.st/search/{title}", ReadSite.searchTemplate("https://site.st/search/nano-machine/"))
        // Nothing to swap: as it was.
        assertEquals("site.ws", ReadSite.searchTemplate("site.ws"))
        assertEquals("https://site.ws/series/x", ReadSite.searchTemplate("https://site.ws/series/x"))
        assertEquals("https://a.example/s?q={title}", ReadSite.searchTemplate("https://a.example/s?q={title}"))
    }

    @Test fun titlesGoInWithSpacesEncoded() {
        assertEquals("https://site.ws/search?q=Solo+Leveling", ReadSite("S", "https://site.ws/search?q={title}").searchUrl("Solo Leveling"))
        assertEquals("https://site.st/search/Solo%20Leveling", ReadSite("S", "https://site.st/search/{title}").searchUrl("Solo Leveling"))
    }
}
