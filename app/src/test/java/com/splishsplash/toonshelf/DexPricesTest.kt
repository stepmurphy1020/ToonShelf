package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.DexImport
import com.splishsplash.toonshelf.data.CardFinish
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DexPricesTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource("cards/$name")!!.readText(Charsets.UTF_8)

    @Test fun japaneseCardPriceFromDexPage() {
        val p = DexImport.parsePrices(res("dex-jpn-card.html"))
        assertEquals(1.66, p.byFinish[CardFinish.HOLO]!!, 0.001)
        assertEquals(1.66, p.low!!, 0.001)
        // Asked for another finish, the one price Dex lists is used.
        assertEquals(1.66, p.priceFor(CardFinish.NORMAL)!!, 0.001)
        assertEquals("Kangaskhan ex" to "Pokémon Card 151", DexImport.parseTitle(res("dex-jpn-card.html")))
    }

    @Test fun severalVariants() {
        val html = "<div>Notes</div><b>Normal</b><i>$0.25</i><b>Reverse Holo</b><i>$1,204.50</i>"
        val p = DexImport.parsePrices(html)
        assertEquals(0.25, p.priceFor(CardFinish.NORMAL)!!, 0.001)
        assertEquals(1204.5, p.priceFor(CardFinish.REVERSE_HOLO)!!, 0.001)
        assertTrue(DexImport.parsePrices("<p>nothing</p>").isEmpty)
    }
}
