package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.online.MangaDexLibrary
import com.splishsplash.toonshelf.online.MangaDexSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Response shapes follow MangaDex's OpenAPI spec (api.mangadex.org/docs/static/api.yaml); ids are examples. */
class MangaDexLibraryTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource("online/$name")!!.readText(Charsets.UTF_8)
    private val eleceed = "7e544761-7d3d-4fce-8137-719814d7d138"

    @Test fun tokensAndLoginErrors() {
        val t = MangaDexLibrary.parseTokens("""{"access_token":"aaa","refresh_token":"rrr","expires_in":900}""")
        assertEquals("aaa", t.access)
        assertEquals("rrr", t.refresh)
        val e = runCatching { MangaDexLibrary.parseTokens("""{"error":"invalid_grant","error_description":"Invalid user credentials"}""") }.exceptionOrNull()
        assertTrue(e is MangaDexLibrary.LoginException)
        assertTrue(e!!.message!!.contains("username and password"))
        assertTrue(MangaDexLibrary.looksLikeClientId("personal-client-1234abcd-5678"))
        assertFalse(MangaDexLibrary.looksLikeClientId("myusername"))
    }

    @Test fun statusesRatingsAndReadMarkers() {
        val s = MangaDexLibrary.parseStatuses("""{"result":"ok","statuses":{"a":"reading","b":"re_reading","c":"plan_to_read","d":"on_hold","e":"dropped","f":"completed"}}""")
        assertEquals(ReadStatus.READING, s["a"])
        assertEquals(ReadStatus.READING, s["b"])
        assertEquals(ReadStatus.PLAN_TO_READ, s["c"])
        assertEquals(ReadStatus.ON_HOLD, s["d"])
        assertEquals(ReadStatus.DROPPED, s["e"])
        assertEquals(ReadStatus.COMPLETED, s["f"])
        assertEquals(mapOf("x" to 7), MangaDexLibrary.parseRatings("""{"result":"ok","ratings":{"x":{"rating":7,"createdAt":"2021-12-27T08:47:37+00:00"},"y":{"rating":0}}}"""))
        assertEquals(listOf("c1", "c2"), MangaDexLibrary.parseReadMarkers("""{"result":"ok","data":{"m":["c1","c2"]}}""")["m"])
        assertEquals(152.5, MangaDexLibrary.parseTopChapter("""{"data":[{"attributes":{"chapter":"152.5"}},{"attributes":{"chapter":"12"}}]}""")!!, 0.0)
        assertNull(MangaDexLibrary.parseTopChapter("""{"data":[{"attributes":{"chapter":null}}]}"""))
    }

    @Test fun draftsCarryStatusScoreAndChapter() {
        val results = MangaDexSource.parse(res("mangadex-search.json")).take(1)
        val d = MangaDexLibrary.drafts(results, mapOf(eleceed to ReadStatus.READING), mapOf(eleceed to 9), mapOf(eleceed to 312.0)).single()
        assertEquals("Eleceed", d.comic.title)
        assertEquals(ReadStatus.READING, d.comic.status)
        assertTrue(d.statusSet)
        assertEquals(9.0, d.comic.score!!, 0.0)
        assertEquals(312.0, d.comic.chapter!!, 0.0)
        assertEquals(eleceed, d.comic.mangadexId)

        // Followed but no reading status: listed as plan to read, marked as a placeholder.
        val f = MangaDexLibrary.drafts(results, emptyMap(), emptyMap(), emptyMap()).single()
        assertFalse(f.statusSet)
        assertNull(f.comic.chapter)
    }
}
