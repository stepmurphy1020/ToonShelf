package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.Card

/**
 * Spare copies: raw cards you have two or more of (same printing and finish). Graded slabs are
 * each one of a kind, so they're left out. Pure.
 */
object Spares {
    data class Group(val rows: List<Card>) {
        val total get() = rows.sumOf { it.quantity }
        val forTrade get() = rows.filter { it.forTrade }.sumOf { it.quantity }
        /** Copies past the one you keep that aren't up for trade yet. */
        val extra get() = (total - 1 - forTrade).coerceAtLeast(0)
        val card get() = rows.first()
    }

    private fun key(c: Card) = Trades.key(c) + "|" + c.finish.name

    fun find(cards: List<Card>): List<Group> = cards
        .filter { !it.wishlist && !it.isGraded }
        .groupBy(::key).values
        .map { Group(it.sortedByDescending { r -> r.quantity }) }
        .filter { it.total > 1 }
        .sortedByDescending { it.card.unitValue ?: 0.0 }

    /**
     * Puts every spare up for trade, keeping one copy of each: other rows are marked for trade, and
     * a row holding several is split into the one you keep and the rest. Returns changed rows and
     * new rows to add.
     */
    fun tradeExtras(groups: List<Group>): Pair<List<Card>, List<Card>> {
        val changed = ArrayList<Card>()
        val added = ArrayList<Card>()
        for (g in groups) {
            var extra = g.extra
            if (extra <= 0) continue
            val loose = g.rows.filter { !it.forTrade }
            // The keeper is the row with the most copies; the other rows go up for trade first.
            val keeper = loose.first()
            for (r in loose.drop(1)) {
                if (extra <= 0) break
                if (r.quantity <= extra) { changed += r.copy(forTrade = true); extra -= r.quantity }
                else { changed += r.copy(quantity = r.quantity - extra); added += r.copy(id = 0, quantity = extra, forTrade = true, slot = null); extra = 0 }
            }
            if (extra > 0 && keeper.quantity > 1) {
                val n = minOf(extra, keeper.quantity - 1)
                changed += keeper.copy(quantity = keeper.quantity - n)
                added += keeper.copy(id = 0, quantity = n, forTrade = true, slot = null)
            }
        }
        return changed to added
    }
}
