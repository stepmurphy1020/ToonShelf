package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.backup.CardJson
import com.splishsplash.toonshelf.collection.Folders
import com.splishsplash.toonshelf.collection.SmartRule
import com.splishsplash.toonshelf.collection.binderSummaries
import com.splishsplash.toonshelf.data.Binder
import com.splishsplash.toonshelf.data.BinderKind
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.Grader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldersTest {
    private val zard = Card(id = 1, game = CardGame.POKEMON, name = "Charizard", setName = "Base Set", setCode = "base1", number = "4", rarity = "Rare Holo", finish = CardFinish.HOLO, marketPrice = 300.0, binderId = 10)
    private val zardJp = Card(id = 2, game = CardGame.POKEMON, name = "Charizard ex", setName = "Pokemon 151", number = "201", language = "Japanese", marketPrice = 40.0, binderId = 11)
    private val pika = Card(id = 3, game = CardGame.POKEMON, name = "Pikachu", setName = "Jungle", number = "60", marketPrice = 2.0, binderId = 10)
    private val slab = Card(id = 4, game = CardGame.POKEMON, name = "Blastoise", grader = Grader.PSA, grade = "9", marketPrice = 150.0)
    private val bolt = Card(id = 5, game = CardGame.MAGIC, name = "Lightning Bolt", setName = "Magic 2010", setCode = "M10", marketPrice = 3.0, binderId = 11)
    private val wanted = Card(id = 6, game = CardGame.POKEMON, name = "Charizard VMAX", wishlist = true, marketPrice = 90.0)
    private val cards = listOf(zard, zardJp, pika, slab, bolt, wanted)

    private val vintage = Binder(id = 10, name = "Vintage", parentId = 30)
    private val modern = Binder(id = 11, name = "Modern", parentId = 30)
    private val zards = Binder(id = 20, name = "Charizards", kind = BinderKind.SMART, rule = SmartRule(name = "chariz").encode(), parentId = 30)
    private val pokemonGroup = Binder(id = 30, name = "Pokémon", kind = BinderKind.GROUP)
    private val folders = listOf(vintage, modern, zards, pokemonGroup)

    @Test fun smartRules() {
        assertEquals(listOf(1L, 2L), cards.filter(SmartRule(name = "chariz")::matches).map { it.id })
        assertEquals(listOf(6L), cards.filter(SmartRule(name = "chariz", wishlist = true)::matches).map { it.id })
        assertEquals(listOf(2L), cards.filter(SmartRule(language = "japanese")::matches).map { it.id })
        assertEquals(listOf(4L), cards.filter(SmartRule(graded = true)::matches).map { it.id })
        assertEquals(listOf(1L, 4L), cards.filter(SmartRule(game = CardGame.POKEMON, minValue = 100.0)::matches).map { it.id })
        assertEquals(listOf(5L), cards.filter(SmartRule(set = "m10")::matches).map { it.id })
        assertEquals(listOf(1L), cards.filter(SmartRule(finish = CardFinish.HOLO, rarity = "holo")::matches).map { it.id })
        assertEquals("Pokémon · name has \"char\" · over $20", SmartRule(game = CardGame.POKEMON, name = "char", minValue = 20.0).describe())
    }

    @Test fun ruleRoundTrip() {
        val r = SmartRule(game = CardGame.MAGIC, name = "bolt", finish = CardFinish.FOIL, graded = false, minValue = 1.5, maxValue = 10.0, wishlist = true)
        assertEquals(r, SmartRule.decode(r.encode()))
        assertEquals(SmartRule(), SmartRule.decode(null))
        assertEquals(SmartRule(), SmartRule.decode("not json"))
    }

    @Test fun groupsAndTopLevel() {
        assertEquals(listOf(1L, 3L), Folders.cardsIn(vintage, cards, folders).map { it.id })
        // The group holds Vintage, Modern and the Charizard smart folder: each card once.
        assertEquals(setOf(1L, 2L, 3L, 5L), Folders.cardsIn(pokemonGroup, cards, folders).map { it.id }.toSet())
        assertEquals(listOf(pokemonGroup), Folders.topLevel(folders))
        // The slab is in no binder; smart folders don't hold cards.
        assertEquals(listOf(4L), Folders.loose(cards, folders).map { it.id })
        val tiles = binderSummaries(cards, folders)
        assertEquals(2, tiles.size)
        assertEquals(3, tiles.first().folders)
        assertNull(tiles.last().binder)
    }

    @Test fun wantedCardsSitInTheirBinderButDontCount() {
        val want = wanted.copy(binderId = 10)
        val all = cards - wanted + want
        assertEquals(listOf(6L), Folders.wantedIn(vintage, all).map { it.id })
        assertFalse(Folders.cardsIn(vintage, all, folders).any { it.wishlist })
        assertTrue(Folders.wantedIn(zards, all).isEmpty())
        val tile = binderSummaries(all, folders, shown = listOf(vintage), withLoose = false).single()
        assertEquals(1, tile.wanted)
        assertEquals(302.0, tile.value, 0.001) // the wanted card adds nothing
        assertEquals(listOf(1L, 3L, 6L), Folders.pockets(Folders.cardsIn(vintage, all, folders) + Folders.wantedIn(vintage, all), 9).filterNotNull().map { it.id }.sorted())
    }

    @Test fun coverPicksChosenCardElseMostValuable() {
        val inVintage = Folders.cardsIn(vintage, cards, folders)
        assertEquals(1L, Folders.cover(vintage, inVintage)!!.id)
        assertEquals(3L, Folders.cover(vintage.copy(coverCardId = 3), inVintage)!!.id)
    }

    @Test fun pocketsKeepSlotsAndFillGaps() {
        val a = zard.copy(slot = 4)
        val b = pika.copy(slot = null)
        val c = bolt.copy(slot = 4) // pocket 4 is taken: goes to the first free one
        val p = Folders.pockets(listOf(a, b, c), perPage = 9)
        assertEquals(9, p.size)
        assertEquals(1L, p[4]!!.id)
        assertTrue(p[0] != null && p[1] != null)
        assertEquals(6, p.count { it == null })

        // A full page always gets an empty page after it.
        val full = (0 until 4).map { Card(id = 100L + it, game = CardGame.OTHER, name = "c$it", slot = it) }
        assertEquals(8, Folders.pockets(full, perPage = 4).size)
    }

    @Test fun movingCards() {
        val p = Folders.pockets(listOf(zard.copy(slot = 0), pika.copy(slot = 1)), perPage = 4)
        val swapped = Folders.move(p, 0, 1)
        assertEquals(3L, swapped[0]!!.id)
        assertEquals(1L, swapped[1]!!.id)
        val toEmpty = Folders.move(p, 0, 3)
        assertNull(toEmpty[0])
        assertEquals(1L, toEmpty[3]!!.id)
        val changed = Folders.changedSlots(toEmpty)
        assertEquals(listOf(1L to 3), changed.map { it.id to it.slot })
        assertFalse(Folders.changedSlots(p).any())
    }

    @Test fun foldersSurviveBackup() {
        val json = CardJson.binder(zards.copy(columns = 4, rows = 3, coverCardId = 2))
        val back = CardJson.parseBinder(json)!!
        assertEquals(BinderKind.SMART, back.kind)
        assertEquals(30L, back.parentId)
        assertEquals(4, back.columns)
        assertEquals(2L, back.coverCardId)
        assertEquals(SmartRule(name = "chariz"), SmartRule.decode(back.rule))
        assertEquals(7, CardJson.parseCard(CardJson.item(zard.copy(slot = 7)))!!.slot)
        // A binder from an older backup is a plain 3×3 binder.
        val old = CardJson.parseBinder(org.json.JSONObject("""{"id":1,"name":"Old","color":2}"""))!!
        assertEquals(BinderKind.BINDER, old.kind)
        assertEquals(9, old.pocketsPerPage)
    }
}

class DeckAndDexFolderTest {
    private val k1 = com.splishsplash.toonshelf.data.Card(id = 1, game = com.splishsplash.toonshelf.data.CardGame.POKEMON, name = "Kangaskhan", number = "21", sourceId = "base2-21", quantity = 2)
    private val k2 = com.splishsplash.toonshelf.data.Card(id = 2, game = com.splishsplash.toonshelf.data.CardGame.POKEMON, name = "Mega Kangaskhan ex", number = "164", sourceId = "me1-164", wishlist = true)

    @Test fun deckOwnershipAndRules() {
        var d = com.splishsplash.toonshelf.collection.DeckList(com.splishsplash.toonshelf.data.CardGame.POKEMON)
        val kang = com.splishsplash.toonshelf.collection.DeckCard("Kangaskhan", 1, "Jungle", "21", "base2-21")
        d = d.plus(kang).plus(kang).plus(kang).plus(com.splishsplash.toonshelf.collection.DeckCard("Mega Kangaskhan ex", 1, null, "164", "me1-164"))
        assertEquals(4, d.size)
        assertEquals(3, d.cards.first().count)
        assertEquals(2, d.owned(d.cards.first(), listOf(k1, k2)))
        assertEquals(0, d.owned(d.cards.last(), listOf(k1, k2))) // wishlist doesn't count
        assertEquals(2 to 4, d.progress(listOf(k1, k2)))
        assertTrue(d.sizeNote()!!.contains("60"))
        assertEquals(4, d.drawHand(kotlin.random.Random(1)).size) // a 4-card deck deals 4, not 7
        assertEquals(d, com.splishsplash.toonshelf.collection.DeckList.decode(d.encode()))
        assertEquals(2, d.minus(kang).cards.first().count)
    }

    @Test fun binderProgressAndAlbumPages() {
        val b = Binder(id = 5, name = "Album", columns = 2, rows = 2, pageCount = 3, skipFirstPage = true)
        val own = k1.copy(binderId = 5)
        val want = k2.copy(binderId = 5)
        assertEquals(1 to 2, Folders.progress(b, listOf(own, want)))
        // Owning the wanted card anywhere counts it as collected, unless the exact variant is tracked.
        val elsewhere = k2.copy(id = 9, wishlist = false, binderId = null, finish = com.splishsplash.toonshelf.data.CardFinish.HOLO)
        assertEquals(2 to 2, Folders.progress(b, listOf(own, want, elsewhere)))
        assertEquals(1 to 2, Folders.progress(b.copy(trackVariants = true), listOf(own, want, elsewhere)))
        val p = Folders.binderPockets(b, listOf(own, want))
        assertEquals(12, p.size) // 3 pages of 4
        assertTrue(p.take(4).all { it == null }) // first page left empty
        assertEquals(setOf(1L, 2L), p.filterNotNull().map { it.id }.toSet())
    }
}
