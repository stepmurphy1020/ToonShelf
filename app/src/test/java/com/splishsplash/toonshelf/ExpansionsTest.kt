package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.CardResult
import com.splishsplash.toonshelf.collection.DexEntry
import com.splishsplash.toonshelf.collection.Expansions
import com.splishsplash.toonshelf.collection.Pokedex
import com.splishsplash.toonshelf.collection.rarityCounts
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Shapes copied from each API's real answers (trimmed). */
class ExpansionsTest {
    @Test fun setLists() {
        val pk = Expansions.parsePokemon("""{"data":[{"id":"me6","name":"Delta Reign","series":"Mega Evolution","printedTotal":103,"total":141,"releaseDate":"2026/11/06","images":{"symbol":"s","logo":"https://img/logo"}}]}""").single()
        assertEquals("me6", pk.id)
        assertEquals(103, pk.total)
        assertEquals("2026-11-06", pk.released)
        assertEquals("https://img/logo", pk.logoUrl)

        val mtg = Expansions.parseMagic("""{"data":[
            {"code":"m10","name":"Magic 2010","released_at":"2009-07-17","set_type":"core","card_count":249,"digital":false,"block":"Core Set"},
            {"code":"tm10","name":"Magic 2010 Tokens","released_at":"2009-07-17","set_type":"token","card_count":5,"digital":false},
            {"code":"ana","name":"Arena","set_type":"core","card_count":10,"digital":true}]}""")
        assertEquals(listOf("M10"), mtg.map { it.id })

        val ygo = Expansions.parseYugioh("""[{"set_name":"Legend of Blue Eyes White Dragon","set_code":"LOB","num_of_cards":126,"tcg_date":"2002-03-08","set_image":"https://img/LOB.jpg"},
            {"set_name":"Legend of Blue Eyes White Dragon","set_code":"LOB","num_of_cards":126}]""")
        assertEquals(1, ygo.size)
        assertEquals("LOB", ygo.single().series)

        val sorted = Expansions.sorted(listOf(pk.copy(id = "a", released = null), pk.copy(id = "b", released = "2020-01-01"), pk))
        assertEquals(listOf("me6", "b", "a"), sorted.map { it.id })
    }

    private val base = Expansions.parsePokemon("""{"data":[{"id":"base1","name":"Base","series":"Base","printedTotal":102,"releaseDate":"1999/01/09"}]}""").single()

    @Test fun completionAndOwnership() {
        val mine = listOf(
            Card(id = 1, game = CardGame.POKEMON, name = "Charizard", setCode = "BASE1", number = "4", sourceId = "base1-4"),
            Card(id = 2, game = CardGame.POKEMON, name = "Charizard", setName = "Base", number = "4", finish = CardFinish.HOLO),
            Card(id = 3, game = CardGame.POKEMON, name = "Pikachu", setName = "Base", number = "058"),
            Card(id = 4, game = CardGame.POKEMON, name = "Blastoise", setName = "Base", number = "2", wishlist = true),
            Card(id = 5, game = CardGame.POKEMON, name = "Pikachu", setName = "Jungle", number = "60"),
        )
        assertEquals(2, Expansions.owned(base, mine)) // #4 and #58; wishlist and other sets don't count
        val pika = CardResult(CardGame.POKEMON, "base1-58", "Pikachu", "Base", "BASE1", "58", "Common", 102, null, mapOf(CardFinish.NORMAL to 1.0))
        assertEquals(3L, Expansions.ownsResult(pika, base, mine)!!.id)
        val blastoise = pika.copy(sourceId = "base1-2", name = "Blastoise", number = "2")
        assertNull(Expansions.ownsResult(blastoise, base, mine))
        val order = Expansions.byNumber(listOf(pika, blastoise, pika.copy(sourceId = "x", number = "10")))
        assertEquals(listOf("2", "10", "58"), order.map { it.number })
    }

    private val dex = Pokedex.parse(
        """{"results":[
        {"name":"charizard","url":"https://pokeapi.co/api/v2/pokemon-species/6/"},
        {"name":"mr-mime","url":"https://pokeapi.co/api/v2/pokemon-species/122/"},
        {"name":"kangaskhan","url":"https://pokeapi.co/api/v2/pokemon-species/115/"},
        {"name":"mew","url":"https://pokeapi.co/api/v2/pokemon-species/151/"},
        {"name":"mewtwo","url":"https://pokeapi.co/api/v2/pokemon-species/150/"},
        {"name":"houndour","url":"https://pokeapi.co/api/v2/pokemon-species/228/"},
        {"name":"ho-oh","url":"https://pokeapi.co/api/v2/pokemon-species/250/"}]}"""
    )

    @Test fun pokedexMatchesCardNames() {
        val idx = Pokedex.index(dex)
        fun of(n: String) = Pokedex.speciesOf(n, idx)?.number
        assertEquals(228, of("Team Rocket's Houndour"))
        assertEquals(115, of("Mega Kangaskhan ex"))
        assertEquals(6, of("Charizard VMAX"))
        assertEquals(6, of("Blaine's Charizard"))
        assertEquals(122, of("Mr. Mime"))
        assertEquals(150, of("Mewtwo GX"))
        assertEquals(151, of("Mew ex"))
        assertEquals(250, of("Ho-Oh"))
        assertNull(of("Professor's Research"))
        assertNull(of("Fire Energy"))
        assertEquals("Mr. Mime", dex.first { it.number == 122 }.name)
        assertEquals(listOf(6, 115, 122, 150, 151, 228, 250), dex.map(DexEntry::number))

        val caught = Pokedex.caught(listOf(
            Card(id = 1, game = CardGame.POKEMON, name = "Charizard"),
            Card(id = 2, game = CardGame.POKEMON, name = "Dark Charizard"),
            Card(id = 3, game = CardGame.POKEMON, name = "Mew", wishlist = true),
            Card(id = 4, game = CardGame.MAGIC, name = "Charizard"),
        ), dex)
        assertEquals(setOf(6), caught.keys)
        assertEquals(2, caught.getValue(6).size)
    }

    @Test fun rarities() {
        val r = rarityCounts(listOf(
            Card(game = CardGame.POKEMON, name = "a", rarity = "Common", quantity = 3),
            Card(game = CardGame.POKEMON, name = "b", rarity = "Rare Holo"),
            Card(game = CardGame.POKEMON, name = "c", rarity = "Common"),
            Card(game = CardGame.POKEMON, name = "d"),
            Card(game = CardGame.POKEMON, name = "e", rarity = "Rare Holo", wishlist = true),
            Card(game = CardGame.MAGIC, name = "f", rarity = "Mythic"),
        ))
        assertEquals(listOf("Common" to 4, "Rare Holo" to 1, "Unknown" to 1), r.getValue(CardGame.POKEMON))
        assertNotNull(r[CardGame.MAGIC])
        assertTrue(r.keys.size == 2)
    }
}
