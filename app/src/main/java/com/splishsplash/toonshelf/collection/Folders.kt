package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.Binder
import com.splishsplash.toonshelf.data.BinderKind
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import org.json.JSONObject

// Pure: what's in each binder / smart folder / group, and how a binder's pages are laid out.

/**
 * A smart folder's rules. Every rule that's set must match; text rules ignore case and match
 * anywhere ("char" finds Charizard). Wishlist cards are left out unless [wishlist] is on.
 */
data class SmartRule(
    val game: CardGame? = null,
    /** Card name, player or character. */
    val name: String = "",
    /** Set name or set code. */
    val set: String = "",
    val rarity: String = "",
    val finish: CardFinish? = null,
    val language: String = "",
    /** true = only graded slabs, false = only raw cards, null = either. */
    val graded: Boolean? = null,
    /** Value of one copy. */
    val minValue: Double? = null,
    val maxValue: Double? = null,
    val wishlist: Boolean = false,
) {
    fun matches(c: Card): Boolean {
        fun has(field: String?, want: String) = want.isBlank() || field?.contains(want.trim(), ignoreCase = true) == true
        if (c.wishlist != wishlist) return false
        if (game != null && c.game != game) return false
        if (!(has(c.name, name) || (name.isNotBlank() && has(c.subject, name)))) return false
        if (!(has(c.setName, set) || (set.isNotBlank() && has(c.setCode, set)))) return false
        if (!has(c.rarity, rarity)) return false
        if (finish != null && c.finish != finish) return false
        if (language.isNotBlank()) {
            // Cards with no language recorded count as English.
            if (!has(c.language ?: "English", language)) return false
        }
        if (graded != null && c.isGraded != graded) return false
        val v = c.unitValue
        if (minValue != null && (v == null || v < minValue)) return false
        if (maxValue != null && (v == null || v > maxValue)) return false
        return true
    }

    /** A short line for the folder tile: "Pokémon · name has "char" · over $20". */
    fun describe(): String = listOfNotNull(
        game?.label,
        name.takeIf { it.isNotBlank() }?.let { "name has \"$it\"" },
        set.takeIf { it.isNotBlank() }?.let { "set has \"$it\"" },
        rarity.takeIf { it.isNotBlank() }?.let { "rarity has \"$it\"" },
        finish?.label,
        language.takeIf { it.isNotBlank() },
        when (graded) { true -> "graded"; false -> "raw"; null -> null },
        minValue?.let { "over ${formatRuleMoney(it)}" },
        maxValue?.let { "under ${formatRuleMoney(it)}" },
        if (wishlist) "wishlist" else null,
    ).joinToString(" · ").ifEmpty { "Every card" }

    fun encode(): String = JSONObject().apply {
        game?.let { put("game", it.name) }
        if (name.isNotBlank()) put("name", name)
        if (set.isNotBlank()) put("set", set)
        if (rarity.isNotBlank()) put("rarity", rarity)
        finish?.let { put("finish", it.name) }
        if (language.isNotBlank()) put("language", language)
        graded?.let { put("graded", it) }
        minValue?.let { put("minValue", it) }
        maxValue?.let { put("maxValue", it) }
        if (wishlist) put("wishlist", true)
    }.toString()

    companion object {
        fun decode(json: String?): SmartRule = runCatching {
            val o = JSONObject(json ?: return SmartRule())
            SmartRule(
                game = o.optString("game").ifEmpty { null }?.let { CardGame.fromName(it) },
                name = o.optString("name"), set = o.optString("set"), rarity = o.optString("rarity"),
                finish = o.optString("finish").ifEmpty { null }?.let { CardFinish.fromName(it) },
                language = o.optString("language"),
                graded = if (o.has("graded")) o.optBoolean("graded") else null,
                minValue = if (o.has("minValue")) o.optDouble("minValue") else null,
                maxValue = if (o.has("maxValue")) o.optDouble("maxValue") else null,
                wishlist = o.optBoolean("wishlist"),
            )
        }.getOrDefault(SmartRule())

        private fun formatRuleMoney(v: Double) = if (v % 1.0 == 0.0) "$" + v.toLong() else "$" + String.format(java.util.Locale.US, "%.2f", v)
    }
}

object Folders {
    /** Cards in a folder: a binder's own cards, a smart folder's matches, or everything in a group's folders. */
    fun cardsIn(folder: Binder, cards: List<Card>, folders: List<Binder>, depth: Int = 0): List<Card> = when (folder.kind) {
        BinderKind.BINDER -> cards.filter { !it.wishlist && it.binderId == folder.id }
        BinderKind.SMART -> SmartRule.decode(folder.rule).let { r -> cards.filter(r::matches) }
        // A card in two of the group's folders counts once.
        BinderKind.GROUP -> if (depth > 4) emptyList() else
            childrenOf(folder, folders).flatMap { cardsIn(it, cards, folders, depth + 1) }.distinctBy { it.id }
    }

    /** Cards you want, placed in this binder's pockets (shown greyed out until you get them). */
    fun wantedIn(folder: Binder, cards: List<Card>): List<Card> =
        if (folder.kind == BinderKind.BINDER) cards.filter { it.wishlist && it.binderId == folder.id } else emptyList()

    fun childrenOf(group: Binder, folders: List<Binder>): List<Binder> =
        folders.filter { it.parentId == group.id && it.id != group.id }

    /** Folders shown on the Collection tab: everything not inside an existing group. */
    fun topLevel(folders: List<Binder>): List<Binder> {
        val groups = folders.filter { it.kind == BinderKind.GROUP }.map { it.id }.toSet()
        return folders.filter { it.parentId == null || it.parentId !in groups }
    }

    /** Cards that are in no binder (smart folders and groups don't hold cards). */
    fun loose(cards: List<Card>, folders: List<Binder>): List<Card> {
        val binders = folders.filter { it.kind == BinderKind.BINDER }.map { it.id }.toSet()
        return cards.filter { !it.wishlist && (it.binderId == null || it.binderId !in binders) }
    }

    /** The tile picture: the chosen cover if it's still in the folder, else the most valuable card. */
    fun cover(folder: Binder?, inside: List<Card>): Card? =
        inside.firstOrNull { folder?.coverCardId != null && it.id == folder.coverCardId } ?: inside.maxByOrNull { it.unitValue ?: 0.0 }

    /**
     * Lays a binder's cards into pockets: each card keeps its pocket when it has one (and nobody got
     * there first); the rest fill the free pockets in [fallbackOrder]. Always ends on a page with at
     * least one empty pocket's worth of room, so there's somewhere to move cards to.
     */
    fun pockets(cards: List<Card>, perPage: Int, fallbackOrder: Comparator<Card> = compareBy({ it.setName.orEmpty() }, { it.number.orEmpty().padStart(6, '0') }, { it.id })): List<Card?> {
        val size = perPage.coerceAtLeast(1)
        val placed = HashMap<Int, Card>()
        val waiting = ArrayList<Card>()
        for (c in cards.sortedBy { it.slot ?: Int.MAX_VALUE }) {
            val s = c.slot
            if (s != null && s >= 0 && s !in placed) placed[s] = c else waiting += c
        }
        var next = 0
        for (c in waiting.sortedWith(fallbackOrder)) {
            while (next in placed) next++
            placed[next] = c
        }
        val last = placed.keys.maxOrNull() ?: -1
        val pages = ((last + 1) / size) + 1
        return List(pages * size) { placed[it] }
    }

    /** Moves the card in pocket [from] to pocket [to], swapping with whatever is there. */
    fun move(pockets: List<Card?>, from: Int, to: Int): List<Card?> {
        if (from == to || from !in pockets.indices || to < 0) return pockets
        val out = pockets.toMutableList()
        while (out.size <= to) out += null
        val a = out[from]
        out[from] = out[to]
        out[to] = a
        return out
    }

    /** Cards whose stored pocket differs from where they now sit. */
    fun changedSlots(pockets: List<Card?>): List<Card> =
        pockets.mapIndexedNotNull { i, c -> c?.takeIf { it.slot != i }?.copy(slot = i) }
}
