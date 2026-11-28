package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.backup.BackupJson
import com.splishsplash.toonshelf.backup.CardJson
import com.splishsplash.toonshelf.backup.ShelfFile
import com.splishsplash.toonshelf.collection.CardCsv
import com.splishsplash.toonshelf.collection.OnePieceCards
import com.splishsplash.toonshelf.collection.PokemonCards
import com.splishsplash.toonshelf.collection.ScryfallCards
import com.splishsplash.toonshelf.collection.YgoCards
import com.splishsplash.toonshelf.collection.bestMatch
import com.splishsplash.toonshelf.collection.binderSummaries
import com.splishsplash.toonshelf.collection.setProgress
import com.splishsplash.toonshelf.collection.summarize
import com.splishsplash.toonshelf.collection.toCard
import com.splishsplash.toonshelf.data.Binder
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardCondition
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.Grader
import com.splishsplash.toonshelf.data.formatMoney
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource("cards/$name")!!.readText(Charsets.UTF_8)

    // ------------------------------------------------------------------ databases

    @Test fun scryfallPricesPerFinish() {
        val r = ScryfallCards.parseList(res("scryfall-search.json"))
        assertEquals(5, r.size)
        val foilOnly = r[0]
        assertEquals(listOf(CardFinish.FOIL), foilOnly.finishes)
        assertEquals(37.25, foilOnly.priceFor(CardFinish.FOIL)!!, 0.0)
        val both = r[1]
        assertEquals(listOf(CardFinish.NORMAL, CardFinish.FOIL), both.finishes)
        assertEquals(3.23, both.priceFor(CardFinish.NORMAL)!!, 0.0)
        assertEquals(18.20, both.priceFor(CardFinish.FOIL)!!, 0.001)
        assertEquals("SLC", both.setCode)
        assertEquals("83", both.number)
        assertTrue(both.imageUrl!!.startsWith("https://"))
    }

    @Test fun pokemonVariantsAndSetSize() {
        val r = PokemonCards.parseList(res("pokemon-search.json")).first()
        assertEquals("gym2-2", r.sourceId)
        assertEquals(132, r.setTotal)
        assertTrue(CardFinish.FIRST_EDITION in r.finishes)
        assertTrue(CardFinish.HOLO in r.finishes)
        assertEquals(699.99, r.priceFor(CardFinish.FIRST_EDITION)!!, 0.0)
        val card = r.toCard(CardFinish.HOLO, now = 5)
        assertEquals(586.76, card.marketPrice!!, 0.0)
        assertEquals(card.marketPrice, card.priceAtAdd)
        assertEquals("2/132", card.setLine.substringAfter(" · "))
    }

    @Test fun ygoOneResultPerPrinting() {
        val r = YgoCards.parseList(res("ygo-search.json"))
        assertEquals(59 + 43 + 6, r.size)
        val first = r.first()
        assertEquals("Dark Magician", first.name)
        assertEquals("CT13-EN003", first.number)
        assertEquals("CT13", first.setCode)
        assertEquals(6.97, first.priceFor(CardFinish.NORMAL)!!, 0.0)
        assertTrue(first.sourceId.startsWith("46986414|CT13-EN003|"))
    }

    @Test fun onePieceParallelIsItsOwnPrinting() {
        val r = OnePieceCards.parse(res("optcg-card.json"))
        assertEquals(2, r.size)
        assertEquals("Roronoa Zoro", r[0].name)
        assertEquals(CardFinish.NORMAL, r[0].finishes.single())
        assertEquals(CardFinish.PARALLEL, r[1].finishes.single())
        assertEquals(621.28, r[1].priceFor(CardFinish.PARALLEL)!!, 0.0)
        assertTrue(r[0].sourceId != r[1].sourceId)
    }

    // ------------------------------------------------------------------ imports

    @Test fun manaBoxExport() {
        val csv = """
            Binder Name,Binder Type,Name,Set code,Set name,Collector number,Foil,Rarity,Quantity,ManaBox ID,Scryfall ID,Purchase price,Misprint,Altered,Condition,Language,Purchase price currency
            Trade binder,binder,Lightning Bolt,SLC,Secret Lair Countdown,83,foil,rare,2,123,6fd6a0b9-0000-0000-0000-000000000000,12.50,false,false,near_mint,en,USD
            Trade binder,binder,Counterspell,MH2,Modern Horizons 2,267,normal,uncommon,1,124,aaaa0000-0000-0000-0000-000000000000,0.40,false,false,lightly_played,en,USD
        """.trimIndent()
        val r = CardCsv.parse(csv, CardGame.POKEMON)
        assertEquals("ManaBox", r.app)
        assertEquals(2, r.drafts.size)
        val bolt = r.drafts[0]
        assertEquals("Trade binder", bolt.binderName)
        assertEquals(CardGame.MAGIC, bolt.card.game) // Scryfall id → Magic, whatever the default
        assertEquals(CardFinish.FOIL, bolt.card.finish)
        assertEquals(2, bolt.card.quantity)
        assertEquals(12.5, bolt.card.purchasePrice!!, 0.0)
        assertEquals(CardCondition.NEAR_MINT, bolt.card.condition)
        assertEquals("6fd6a0b9-0000-0000-0000-000000000000", bolt.card.sourceId)
        assertEquals("83", bolt.card.number)
        assertEquals(CardCondition.LIGHTLY_PLAYED, r.drafts[1].card.condition)
    }

    @Test fun collectrStyleExportWithGradesAndWatchlist() {
        val csv = """
            Portfolio Name,Category,Set,Product Name,Card Number,Rarity,Variance,Grade,Card Condition,Average Cost Paid,Quantity,Market Price,Price Override,Watchlist,Date Added,Notes
            Main,Pokemon,Base Set,Charizard,4/102,Holo Rare,Holofoil,PSA 9,,"$1,200.00",1,"$2,450.00",,false,2025-01-02,first slab
            Main,One Piece Card Game,Romance Dawn,Roronoa Zoro,OP01-001,L,Parallel,,Near Mint,$500,1,$621.28,,false,2025-01-02,
            Wants,Pokemon,Jungle,Pikachu,60/64,Common,Normal,,,,1,$3.10,,true,2025-01-02,
        """.trimIndent()
        val r = CardCsv.parse(csv, CardGame.MAGIC)
        assertEquals("Collectr", r.app)
        val zard = r.drafts[0].card
        assertEquals(CardGame.POKEMON, zard.game)
        assertEquals(Grader.PSA, zard.grader)
        assertEquals("9", zard.grade)
        assertEquals(1200.0, zard.purchasePrice!!, 0.0)
        assertEquals(2450.0, zard.marketPrice!!, 0.0)
        assertEquals(CardFinish.HOLO, zard.finish)
        assertEquals("first slab", zard.notes)
        assertEquals("Main", r.drafts[0].binderName)
        val zoro = r.drafts[1].card
        assertEquals(CardGame.ONE_PIECE, zoro.game)
        assertEquals(CardFinish.PARALLEL, zoro.finish)
        assertTrue(r.drafts[2].card.wishlist)
    }

    @Test fun sportsSpreadsheet() {
        val csv = "Player,Year,Brand,Set,Card #,Team,Grade,Grading Company,Cert,Value\n" +
            "Mike Trout,2011,Topps,Update,US175,Angels,10,PSA,12345678,1500\n"
        val r = CardCsv.parse(csv, CardGame.POKEMON)
        val c = r.drafts.single().card
        assertEquals(CardGame.SPORTS, c.game)
        assertEquals("Mike Trout", c.name)
        assertEquals("Mike Trout", c.subject)
        assertEquals("2011", c.year)
        assertEquals("US175", c.number)
        assertEquals("Angels", c.team)
        assertEquals(Grader.PSA, c.grader)
        assertEquals("10", c.grade)
        assertEquals("12345678", c.certNumber)
        assertEquals(1500.0, c.manualValue!!, 0.0)
        assertEquals(1500.0, c.unitValue!!, 0.0)
    }

    @Test fun moneyParsing() {
        assertEquals(1234.5, CardCsv.money("$1,234.50")!!, 0.0)
        assertEquals(3.2, CardCsv.money("€3,20")!!, 0.0)
        assertNull(CardCsv.money(""))
        assertNull(CardCsv.money("0"))
    }

    @Test fun matchingImportedCards() {
        val results = PokemonCards.parseList(res("pokemon-search.json"))
        val imported = Card(game = CardGame.POKEMON, name = "Blaine's Charizard", number = "2", setName = "Gym Challenge")
        assertEquals("gym2-2", bestMatch(imported, results)!!.sourceId)
        assertNull(bestMatch(imported.copy(number = "999"), results))
    }

    // ------------------------------------------------------------------ summaries

    private val binders = listOf(Binder(id = 1, name = "Charizards"), Binder(id = 2, name = "Empty"))
    private val cards = listOf(
        Card(id = 1, game = CardGame.POKEMON, name = "Charizard", setCode = "BASE1", setName = "Base", number = "4", setTotal = 102,
            marketPrice = 400.0, priceAtAdd = 300.0, purchasePrice = 250.0, binderId = 1),
        Card(id = 2, game = CardGame.POKEMON, name = "Blastoise", setCode = "BASE1", setName = "Base", number = "2", setTotal = 102,
            marketPrice = 100.0, quantity = 2, binderId = 1),
        Card(id = 3, game = CardGame.SPORTS, name = "Mike Trout", manualValue = 1500.0, marketPrice = 10.0, grader = Grader.PSA, grade = "10"),
        Card(id = 4, game = CardGame.POKEMON, name = "Pikachu", setCode = "BASE1", number = "58", marketPrice = 5.0, wishlist = true),
    )

    @Test fun valueAndChange() {
        val s = summarize(cards)
        assertEquals(400.0 + 200.0 + 1500.0, s.value, 0.0) // wishlist excluded; manual value wins
        assertEquals(250.0, s.paid, 0.0)
        assertEquals(100.0, s.change, 0.0)
        assertEquals(4, s.copies)
        assertEquals(1, s.wishlist)
        assertEquals(listOf(CardGame.POKEMON, CardGame.SPORTS), s.games)
        assertEquals("$2,100.00", formatMoney(s.value))
    }

    @Test fun bindersAndLooseCards() {
        val tiles = binderSummaries(cards, binders)
        assertEquals(3, tiles.size)
        assertEquals(3, tiles[0].cards)
        assertEquals(600.0, tiles[0].value, 0.0)
        assertEquals("Charizard", tiles[0].cover!!.name)
        assertEquals(0, tiles[1].cards)
        assertNull(tiles[2].binder) // "Not in a binder"
        assertEquals(1500.0, tiles[2].value, 0.0)
    }

    @Test fun setCompletionIgnoresWishlist() {
        val base = setProgress(cards).single { it.setKey == "BASE1" }
        assertEquals(2, base.owned)
        assertEquals(102, base.total)
        assertEquals(2f / 102, base.fraction!!, 1e-6f)
    }

    // ------------------------------------------------------------------ backup & sharing

    @Test fun backupCarriesTheCollection() {
        val json = BackupJson.encode(emptyList(), cards = cards, binders = binders)
        val (c2, b2) = CardJson.decode(json)
        assertEquals(cards, c2)
        assertEquals(binders.map { it.name }, b2.map { it.name })
    }

    @Test fun sharedShelfShowsWebImagesOnly() {
        val local = cards[0].copy(imageUri = "/data/user/0/x/files/cards/a.jpg", imageUrl = "https://images.pokemontcg.io/base1/4_hires.png")
        val photo = cards[2].copy(imageUri = "/data/user/0/x/files/cards/photo-1.jpg", imageUrl = null)
        val shelf = ShelfFile.decode(ShelfFile.encode(emptyList(), "Alex", "o", true, cards = listOf(local, photo), binders = binders))
        assertEquals("https://images.pokemontcg.io/base1/4_hires.png", shelf.cards[0].imageUri)
        assertNull(shelf.cards[1].imageUri) // own photos stay on the phone
        assertEquals(2, shelf.binders.size)
        assertFalse(ShelfFile.decode(ShelfFile.encode(emptyList(), "A", "o", true)).cards.isNotEmpty())
    }
}
