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
}
