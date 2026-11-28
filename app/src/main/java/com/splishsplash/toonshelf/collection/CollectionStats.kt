package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.Binder
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardGame

// Pure summaries for the Collection tab (yours or a friend's); unit-tested on the JVM.

data class BinderSummary(
    val binder: Binder?, val cards: Int, val value: Double, val cover: Card?, val folders: Int = 0, val wanted: Int = 0,
    /** "Owned of total" when the folder tracks progress. */
    val progress: Pair<Int, Int>? = null,
)

data class SetProgress(
    val game: CardGame,
    val setKey: String,
    val setName: String,
    /** Distinct card numbers you own in this set. */
    val owned: Int,
    /** Cards in the set, when the database told us. */
    val total: Int?,
) {
    val fraction: Float? get() = total?.takeIf { it > 0 }?.let { (owned.toFloat() / it).coerceIn(0f, 1f) }
}

data class CollectionSummary(
    val value: Double,
    val paid: Double,
    /** Market value change since the cards were added (only cards with both prices). */
    val change: Double,
    /** Copies owned (wishlist excluded). */
    val copies: Int,
    val entries: Int,
    val wishlist: Int,
    val games: List<CardGame>,
    val byGame: Map<CardGame, Double>,
)

fun summarize(cards: List<Card>): CollectionSummary {
    val owned = cards.filter { !it.wishlist }
    return CollectionSummary(
        value = owned.sumOf { it.totalValue },
        paid = owned.sumOf { (it.purchasePrice ?: 0.0) * it.quantity },
        change = owned.filter { it.marketPrice != null && it.priceAtAdd != null }.sumOf { (it.marketPrice!! - it.priceAtAdd!!) * it.quantity },
        copies = owned.sumOf { it.quantity },
        entries = owned.size,
        wishlist = cards.count { it.wishlist },
        games = cards.map { it.game }.distinct().sortedBy { it.ordinal },
        byGame = owned.groupBy { it.game }.mapValues { (_, l) -> l.sumOf { it.totalValue } },
    )
}

/** One tile per binder (in order), plus "Not in a binder" when some cards have none. */
/** One tile per folder in [shown] (default: the top level), plus "Not in a binder" when [withLoose]. */
fun binderSummaries(cards: List<Card>, binders: List<Binder>, shown: List<Binder> = Folders.topLevel(binders), withLoose: Boolean = true): List<BinderSummary> {
    val known = shown.map { b ->
        val list = Folders.cardsIn(b, cards, binders)
        BinderSummary(
            b, list.sumOf { it.quantity }, list.sumOf { it.totalValue }, Folders.cover(b, list), Folders.childrenOf(b, binders).size,
            wanted = Folders.wantedIn(b, cards).size,
            progress = if (b.trackProgress) Folders.progress(b, cards) else null,
        )
    }
    val loose = Folders.loose(cards, binders)
    return known + if (withLoose && loose.isNotEmpty()) listOf(
        BinderSummary(null, loose.sumOf { it.quantity }, loose.sumOf { it.totalValue }, loose.maxByOrNull { it.unitValue ?: 0.0 })
    ) else emptyList()
}

/** Set completion: distinct numbers owned per set, against the set's size when known. */
fun setProgress(cards: List<Card>): List<SetProgress> =
    cards.filter { !it.wishlist && (it.setCode != null || it.setName != null) }
        .groupBy { it.game to (it.setCode ?: it.setName!!) }
        .map { (k, list) ->
            SetProgress(
                game = k.first, setKey = k.second,
                setName = list.firstNotNullOfOrNull { it.setName } ?: k.second,
                owned = list.mapNotNull { it.number?.lowercase()?.trimStart('0') ?: it.name.lowercase() }.distinct().size,
                total = list.mapNotNull { it.setTotal }.maxOrNull(),
            )
        }
        .sortedWith(compareByDescending<SetProgress> { it.fraction ?: -1f }.thenBy { it.setName })

enum class CardSort(val label: String) { VALUE("Value"), NAME("Name"), RECENT("Recently added"), SET("Set") }

fun sortCards(cards: List<Card>, sort: CardSort): List<Card> = when (sort) {
    CardSort.VALUE -> cards.sortedByDescending { it.totalValue.takeIf { v -> v > 0 } ?: (it.unitValue ?: 0.0) }
    CardSort.NAME -> cards.sortedBy { it.name.lowercase() }
    CardSort.RECENT -> cards.sortedWith(compareByDescending<Card> { it.addedAt }.thenByDescending { it.id })
    CardSort.SET -> cards.sortedWith(compareBy<Card>({ it.setName ?: it.setCode ?: "~" }, { it.number?.filter(Char::isDigit)?.toIntOrNull() ?: Int.MAX_VALUE }, { it.number }))
}
