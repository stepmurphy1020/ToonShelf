package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.PricePoint
import com.splishsplash.toonshelf.data.formatMoney

// Pure: price history, movers, price alerts and trade matches. Unit-tested on the JVM.

/** A card whose price moved: from its price at the start of the window to now. */
data class Mover(val card: Card, val from: Double, val to: Double) {
    /** Change across every copy you own. */
    val change: Double get() = (to - from) * card.quantity
    val percent: Double get() = if (from > 0) (to - from) / from * 100 else 0.0
}

object PriceHistory {
    fun today(now: Long = System.currentTimeMillis()): Long = Math.floorDiv(now, 86_400_000L)

    /**
     * Biggest moves since [sinceDay]: each owned card's earliest recorded price in the window
     * against its current price, largest absolute change (times copies) first.
     */
    fun movers(cards: List<Card>, points: List<PricePoint>, sinceDay: Long, limit: Int = 20): List<Mover> {
        val start = points.filter { it.day >= sinceDay }.groupBy { it.cardId }.mapValues { (_, ps) -> ps.minByOrNull { it.day }!!.price }
        return cards.asSequence()
            .filter { !it.wishlist && it.manualValue == null }
            .mapNotNull { c -> val from = start[c.id] ?: return@mapNotNull null; val to = c.marketPrice ?: return@mapNotNull null; Mover(c, from, to) }
            .filter { kotlin.math.abs(it.to - it.from) >= 0.01 }
            .sortedByDescending { kotlin.math.abs(it.change) }
            .take(limit)
            .toList()
    }

    /**
     * Price alerts that fired: the price went from below [Card.alertAbove] to at or over it, or
     * from above [Card.alertBelow] to at or under it. A card with no earlier price doesn't fire.
     */
    fun alerts(before: Map<Long, Double?>, after: List<Card>): List<String> = after.mapNotNull { c ->
        val old = before[c.id] ?: return@mapNotNull null
        val now = c.marketPrice ?: return@mapNotNull null
        val label = c.name + (c.setName?.let { " ($it)" } ?: "")
        when {
            c.alertAbove != null && old < c.alertAbove && now >= c.alertAbove -> "$label rose to ${formatMoney(now)} (alert at ${formatMoney(c.alertAbove)})"
            c.alertBelow != null && old > c.alertBelow && now <= c.alertBelow -> "$label fell to ${formatMoney(now)} (alert at ${formatMoney(c.alertBelow)})"
            else -> null
        }
    }
}

/** Cards that line up between you and a friend. */
data class TradeMatches(
    /** Their cards up for trade that are on your wishlist. */
    val theyHaveYouWant: List<Card>,
    /** Your cards up for trade that are on their wishlist. */
    val youHaveTheyWant: List<Card>,
) {
    val isEmpty: Boolean get() = theyHaveYouWant.isEmpty() && youHaveTheyWant.isEmpty()
}

object Trades {
    /** The same card: the database printing when both know it, else game + name + number. */
    fun key(c: Card): String = c.game.name + "|" + (c.sourceId ?: (c.name.lowercase().filter { it.isLetterOrDigit() } + "#" + c.number.orEmpty().trimStart('0')))

    private fun looseKey(c: Card): String = c.game.name + "|" + c.name.lowercase().filter { it.isLetterOrDigit() } + "#" + c.number.orEmpty().trimStart('0')

    fun matches(theirs: List<Card>, mine: List<Card>): TradeMatches {
        fun wants(list: List<Card>): Set<String> = list.filter { it.wishlist }.flatMap { listOf(key(it), looseKey(it)) }.toSet()
        fun offered(list: List<Card>, wanted: Set<String>) = list.filter { it.forTrade && !it.wishlist && (key(it) in wanted || looseKey(it) in wanted) }
        return TradeMatches(offered(theirs, wants(mine)), offered(mine, wants(theirs)))
    }

    /** Your trade list as plain text, to paste into a chat. */
    fun listText(cards: List<Card>, owner: String?): String = buildString {
        append(if (owner.isNullOrBlank()) "My trade list" else "$owner's trade list")
        append(" (${cards.sumOf { it.quantity }} cards)\n")
        cards.sortedWith(compareBy({ it.game.ordinal }, { it.setName.orEmpty() }, { it.name })).forEach { c ->
            append("\n• ").append(c.name)
            listOfNotNull(c.setLine.takeIf { it.isNotBlank() }, c.finish.takeIf { it != com.splishsplash.toonshelf.data.CardFinish.NORMAL }?.label,
                c.condition?.short, if (c.isGraded) "${c.grader?.label} ${c.grade}" else null).takeIf { it.isNotEmpty() }
                ?.let { append(" — ").append(it.joinToString(", ")) }
            if (c.quantity > 1) append(" ×").append(c.quantity)
            c.unitValue?.let { append(" · ").append(formatMoney(it)) }
        }
    }
}
