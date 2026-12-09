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

    @Test fun theSavedPageOnTheSitesNewAddress() {
        assertEquals("https://site.ws/title/x/chapter-45", ReadSite.sameSitePage("https://site.to/title/x/chapter-45", "site.ws"))
        assertEquals("https://site.li/read?id=9&ch=4", ReadSite.sameSitePage("https://www.site.to/read?id=9&ch=4", "https://site.li/search?q={title}"))
        assertEquals("https://site.ws/a", ReadSite.sameSitePage("https://site.ws/a", "site.ws"))
        assertEquals(null, ReadSite.sameSitePage("https://other.to/a", "site.ws"))
        assertEquals(null, ReadSite.sameSitePage(null, "site.ws"))
    }

    @Test fun titlesGoInWithSpacesEncoded() {
        assertEquals("https://site.ws/search?q=Solo+Leveling", ReadSite("S", "https://site.ws/search?q={title}").searchUrl("Solo Leveling"))
        assertEquals("https://site.st/search/Solo%20Leveling", ReadSite("S", "https://site.st/search/{title}").searchUrl("Solo Leveling"))
    }
}
