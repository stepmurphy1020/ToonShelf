package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.Evolutions
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.Series
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class DetailPagesTest {
    private fun sp(n: Int, name: String) = """"species":{"name":"$name","url":"https://pokeapi.co/api/v2/pokemon-species/$n/"}"""
    private val charmander = """{"chain":{${sp(4, "charmander")},"evolves_to":[{${sp(5, "charmeleon")},"evolves_to":[{${sp(6, "charizard")},"evolves_to":[]}]}]}}"""
    private val eevee = """{"chain":{${sp(133, "eevee")},"evolves_to":[{${sp(134, "vaporeon")},"evolves_to":[]},{${sp(135, "jolteon")},"evolves_to":[]}]}}"""

    @Test fun evolutionLineFromAnyStage() {
        val names = { n: Int -> Evolutions.line(charmander, n).map { s -> s.map { it.slug } } }
        val all = listOf(listOf("charmander"), listOf("charmeleon"), listOf("charizard"))
        assertEquals(all, names(4))
        assertEquals(all, names(5))
        assertEquals(all, names(6))
    }

    @Test fun branchesShowEveryBranchFromTheBase() {
        assertEquals(listOf(listOf(133), listOf(134, 135)), Evolutions.line(eevee, 133).map { s -> s.map { it.number } })
        assertEquals(listOf(listOf(133), listOf(135)), Evolutions.line(eevee, 135).map { s -> s.map { it.number } })
    }

    @Test fun chainUrlFromSpecies() {
        assertEquals("https://pokeapi.co/api/v2/evolution-chain/2/", Evolutions.chainUrl("""{"evolution_chain":{"url":"https://pokeapi.co/api/v2/evolution-chain/2/"}}"""))
    }

    @Test fun seasonsShareAKey() {
        val k = Series.key("Real Girl")
        listOf("Real Girl Season 2", "Real Girl 2nd Season", "Real Girl II", "Real Girl Part 2", "Real Girl: Second Term", "Real Girl (TV)")
            .forEach { assertEquals(it, k, Series.key(it)) }
        assertNotEquals(k, Series.key("Real Girlfriend"))
        assertEquals(Series.key("Kaiju No. 8"), Series.key("Kaiju No. 8 Season 2"))
        assertEquals(Series.key("Re:Zero kara Hajimeru"), Series.key("Re:Zero kara Hajimeru 2nd Season"))
        assertEquals("86", Series.key("86"))
    }

    @Test fun seasonNumbers() {
        assertEquals(1, Series.number("Real Girl"))
        assertEquals(2, Series.number("Real Girl Season 2"))
        assertEquals(3, Series.number("Real Girl 3rd Season"))
        assertEquals(2, Series.number("Moonlit Ronin II"))
        assertEquals(1, Series.number("86"))
    }

    @Test fun seasonsInOrderWithinTheTab() {
        fun a(id: Long, t: String, kind: MediaKind = MediaKind.ANIME) = Comic(id = id, title = t, kind = kind, addedAt = id)
        val me = a(1, "Real Girl Season 2")
        val all = listOf(me, a(2, "Real Girl"), a(3, "Other Show"), a(4, "Real Girl", MediaKind.COMIC), a(5, "Real Girl 3rd Season"))
        assertEquals(listOf(2L, 1L, 5L), Series.seasonsOf(me, all).map { it.id })
    }
}
