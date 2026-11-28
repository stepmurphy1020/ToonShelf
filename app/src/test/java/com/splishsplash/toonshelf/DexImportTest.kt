package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.CardResult
import com.splishsplash.toonshelf.collection.DexImport
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The snapshot is in the shape the page script returns, as WebView hands it back (JSON-quoted). */
class DexImportTest {
    @Test fun profileLinks() {
        assertEquals("SomeCollector", DexImport.profileName("https://dextcg.com/users/SomeCollector"))
        assertEquals("SomeCollector", DexImport.profileName("app.dextcg.com/public/users/SomeCollector/collection"))
        assertEquals("Some_Collector", DexImport.profileName(" @Some_Collector "))
        assertNull(DexImport.profileName("not a link at all"))
        assertEquals("https://app.dextcg.com/public/users/A/collection", DexImport.collectionUrl("A"))
    }

    private val snapshot = "\"" + """
        {"tiles":[
          ["u1","/cards/base2-21","firstEdition","https://img.example/base2%2F21_thumbnail.png"],
          ["u2","/cards/base2-21","",""],
          ["u3","/cards/base2-21","",""],
          ["u4","/cards/jpn_m1s-89","",""],
          ["u4","/cards/jpn_m1s-89","",""]
        ],"atEnd":true,"error":false}
    """.trimIndent().replace("\"", "\\\"").replace("\n", "") + "\""

    @Test fun readsAndGroupsCopies() {
        val snap = DexImport.parseSnapshot(snapshot)
        assertTrue(snap.atEnd)
        assertFalse(snap.error)
        assertEquals(5, snap.tiles.size)
        val entries = DexImport.group(snap.tiles).associateBy { it.cardId to it.finish }
        assertEquals(1, entries.getValue("base2-21" to CardFinish.FIRST_EDITION).quantity)
        assertEquals(2, entries.getValue("base2-21" to CardFinish.NORMAL).quantity)
        // The same copy seen twice while scrolling counts once.
        val jp = entries.getValue("jpn_m1s-89" to CardFinish.NORMAL)
        assertEquals(1, jp.quantity)
        assertTrue(jp.japanese)
        assertEquals("89", jp.number)
    }

    @Test fun findsCardsNamedAfterTheirDexId() {
        val broken = com.splishsplash.toonshelf.data.Card(game = CardGame.POKEMON, name = "jpn_sv2a-192", notes = "From Dex (jpn_sv2a-192)")
        assertEquals("jpn_sv2a-192", DexImport.placeholderId(broken))
        assertNull(DexImport.placeholderId(broken.copy(name = "Kangaskhan ex")))
        assertNull(DexImport.placeholderId(broken.copy(notes = "")))
        assertTrue(DexImport.PAGE_HEADERS.getValue("Accept").startsWith("text/html"))
    }

    @Test fun foldersBecomeBinders() {
        assertEquals("https://app.dextcg.com/public/users/A/folders/f1", DexImport.folderUrl("/users/A/folders/f1"))
        assertEquals("https://app.dextcg.com/public/users/A/folders/f1", DexImport.folderUrl("/public/users/A/folders/f1"))
        val raw = """{"folders":[["/users/A/folders/f1","Vintage"],["/users/A/folders/f2",""]],"atEnd":true,"empty":false}"""
        // WebView hands the string back JSON-quoted; both forms parse.
        val quoted = org.json.JSONArray().put(raw).toString().removePrefix("[").removeSuffix("]")
        for (json in listOf(raw, quoted)) {
            assertEquals(listOf("/users/A/folders/f1" to "Vintage", "/users/A/folders/f2" to "Dex folder 2"), DexImport.parseFolders(json).folders)
        }

        val coll = listOf(
            DexImport.Tile("u1", "base2-21", "firstEdition", null), DexImport.Tile("u2", "base2-21", null, null),
            DexImport.Tile("u3", "base2-21", null, null), DexImport.Tile("u4", "sv10-204", null, null),
        )
        // Folder pages may reuse the per-copy ids, or not: both work.
        val vintage = listOf(DexImport.Tile("u1", "base2-21", "firstEdition", null), DexImport.Tile("x9", "base2-21", null, null))
        val assigned = DexImport.assignFolders(coll, listOf("Vintage" to vintage))
        assertEquals(listOf("Vintage", "Vintage", null, null), assigned.map { it.folder })
        val drafts = DexImport.drafts(DexImport.group(assigned), emptyMap(), emptyMap(), "Dex", 0L)
        assertEquals(setOf("Vintage", "Dex"), drafts.mapNotNull { it.binderName }.toSet())
        assertEquals(2, drafts.filter { it.binderName == "Vintage" }.sumOf { it.card.quantity })
    }

    @Test fun decksAndWantedFromFolders() {
        assertEquals("deck", DexImport.folderType("/users/A/folders/d2?screenTitle=Kangaskhan&type=deck"))
        val coll = listOf(DexImport.Tile("u1", "base2-21", null, null), DexImport.Tile("u2", "me1-164", null, null))
        val binder = listOf(DexImport.Tile("u1", "base2-21", null, null), DexImport.Tile("w9", "gym1-36", null, "https://img/g.png"))
        val deck = listOf(DexImport.Tile("u2", "me1-164", null, null), DexImport.Tile("d1", "xy2-109", null, null), DexImport.Tile("d2", "xy2-109", null, null))
        val plan = DexImport.planFolders(coll, listOf(Triple("Favourites", "binder", binder), Triple("Kangaskhan", "deck", deck)))
        // Owned card goes in the binder; the card the binder lists but you don't own comes in wanted.
        assertEquals("Favourites", plan.tiles.single { it.entryId == "u1" }.folder)
        assertTrue(plan.tiles.single { it.entryId == "w9" }.wanted)
        // A Dex deck becomes a binder too: your copy moves in, the cards you're missing come in wanted.
        assertEquals("Kangaskhan", plan.tiles.single { it.entryId == "u2" }.folder)
        assertTrue(plan.decks.isEmpty())
        val missing = plan.tiles.filter { it.folder == "Kangaskhan" && it.wanted }
        assertEquals(listOf("xy2-109", "xy2-109"), missing.map { it.cardId })
        val drafts = DexImport.drafts(DexImport.group(plan.tiles), emptyMap(), emptyMap(), "Dex", 0L)
        assertTrue(drafts.single { it.card.number == "36" }.card.wishlist)
    }

    @Test fun variants() {
        assertEquals(CardFinish.NORMAL, DexImport.finishOf(null))
        assertEquals(CardFinish.FIRST_EDITION, DexImport.finishOf("firstEdition"))
        assertEquals(CardFinish.REVERSE_HOLO, DexImport.finishOf("reverseHolo"))
        assertEquals(CardFinish.HOLO, DexImport.finishOf("holo"))
    }

    @Test fun cardPageTitles() {
        assertEquals("Mega Kangaskhan ex" to "Mega Symphonia", DexImport.parseTitle("<title>Mega Kangaskhan ex - Mega Symphonia | Dex - for TCG Collectors</title>"))
        assertEquals("Kangaskhan" to "Trading Card Game Classic: Blastoise & Suicune ex Deck",
            DexImport.parseTitle("<title>Kangaskhan - Trading Card Game Classic: Blastoise &amp; Suicune ex Deck | Dex - for TCG Collectors</title>"))
        assertNull(DexImport.parseTitle("<title>Dex - for TCG Collectors</title>"))
    }

    @Test fun draftsUseTheDatabaseOrDexNames() {
        val entries = DexImport.group(DexImport.parseSnapshot(snapshot).tiles)
        val found = mapOf(
            "base2-21" to CardResult(CardGame.POKEMON, "base2-21", "Kangaskhan", "Jungle", "base2", "21", "Rare", 64, "https://img/k.png",
                mapOf(CardFinish.HOLO to 5.0, CardFinish.FIRST_EDITION to 12.0), "1999"),
        )
        val drafts = DexImport.drafts(entries, found, mapOf("jpn_m1s-89" to ("Mega Kangaskhan ex" to "Mega Symphonia")), "Dex", 0L)
        val first = drafts.single { it.card.finish == CardFinish.FIRST_EDITION }.card
        assertEquals(12.0, first.marketPrice!!, 0.0)
        // No badge on a holo-only card: its normal print is the holo.
        val plain = drafts.single { it.card.name == "Kangaskhan" && it.card.finish == CardFinish.HOLO }.card
        assertEquals(2, plain.quantity)
        assertEquals("base2-21", plain.sourceId)
        val jp = drafts.single { it.card.language == "Japanese" }.card
        assertEquals("Mega Kangaskhan ex", jp.name)
        assertEquals("Mega Symphonia", jp.setName)
        assertTrue(drafts.all { it.binderName == "Dex" })
    }
}
