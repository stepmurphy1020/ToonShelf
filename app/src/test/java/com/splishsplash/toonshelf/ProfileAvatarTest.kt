package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.backup.ShelfFile
import com.splishsplash.toonshelf.data.Avatar
import com.splishsplash.toonshelf.data.Comic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.splishsplash.toonshelf.ui.profile.ProfileBox as P

class ProfileAvatarTest {
    private val comics = listOf(Comic(id = 1, title = "Solo Leveling"))

    @Test fun pictureTravelsInTheShelfFile() {
        val pokemon = Avatar(dex = 25, color = 3)
        val back = ShelfFile.decode(ShelfFile.encode(comics, "Sam", "id-1", includeReviews = false, avatar = pokemon))
        assertEquals(pokemon, back.ownerAvatar)
        assertEquals("Sam", back.ownerName)

        val photo = Avatar(photo = "aGVsbG8=")
        assertEquals(photo, ShelfFile.decode(ShelfFile.encode(comics, "Sam", "id-1", false, avatar = photo)).ownerAvatar)
    }

    @Test fun olderFilesAndNoPictureReadAsEmpty() {
        val text = ShelfFile.encode(comics, "Sam", "id-1", includeReviews = false)
        assertFalse(text.contains("avatar"))
        assertTrue(ShelfFile.decode(text).ownerAvatar.isEmpty)
    }

    @Test fun profileOrderKeepsYoursAndAddsNewBoxesAtTheEnd() {
        assertEquals(P.entries.toList(), P.ordered(emptyList()))
        val mine = P.ordered(listOf("value", "stats", "nonsense", "value"))
        assertEquals(listOf(P.VALUE, P.STATS), mine.take(2))
        assertEquals(P.entries.size, mine.size)
        assertEquals(P.entries.toSet(), mine.toSet())
    }

    @Test fun oversizedOrBadValuesAreDropped() {
        val o = org.json.JSONObject().put("photo", "x".repeat(200_000)).put("dex", -4).put("color", 7)
        val a = Avatar.fromJson(o)
        assertNull(a.photo)
        assertNull(a.dex)
        assertEquals(7, a.color)
    }
}
