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
    /** Card name, player or character. Several can be split with commas or underscores: "Scraggy, Scrafty". */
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
    /** Also show the printings you don't have yet (greyed), from the card database. */
    val showMissing: Boolean = true,
) {
    /** The card database can fill in what you're missing: needs a card name (and, if a game is picked, one with a database). */
    val looksUpMissing: Boolean get() = showMissing && !wishlist && names.isNotEmpty() && (game == null || game.hasDatabase)

    /** The names this folder looks for; a card matches if it has any of them. */
    val names: List<String> get() = splitNames(name)

    /** Whether a database printing fits the rules (the ones a printing can be checked against). */
    fun fits(r: CardResult): Boolean {
        fun has(field: String?, want: String) = want.isBlank() || field?.contains(want.trim(), ignoreCase = true) == true
        if (game != null && r.game != game) return false
        if (names.isNotEmpty() && names.none { has(r.name, it) }) return false
        if (!(has(r.setName, set) || (set.isNotBlank() && has(r.setCode, set)))) return false
        if (!has(r.rarity, rarity)) return false
        if (finish != null && finish !in r.finishes) return false
        if (graded == true) return false
        val v = r.priceFor(finish ?: r.finishes.first())
        if (minValue != null && (v == null || v < minValue)) return false
        if (maxValue != null && (v == null || v > maxValue)) return false
        return true
    }

    fun matches(c: Card): Boolean {
        fun has(field: String?, want: String) = want.isBlank() || field?.contains(want.trim(), ignoreCase = true) == true
        if (c.wishlist != wishlist) return false
        if (game != null && c.game != game) return false
        if (names.isNotEmpty() && names.none { has(c.name, it) || has(c.subject, it) }) return false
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
        names.takeIf { it.isNotEmpty() }?.let { n -> "name has " + n.joinToString(" or ") { "\"$it\"" } },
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
        if (!showMissing) put("missing", false)
    }.toString()

    companion object {
        /** "Scraggy, Scrafty" or "scrag_scraf" -> each name on its own. */
        fun splitNames(text: String): List<String> = text.split(',', '_', ';', '|').map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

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
                showMissing = o.optBoolean("missing", true),
            )
        }.getOrDefault(SmartRule())

        private fun formatRuleMoney(v: Double) = if (v % 1.0 == 0.0) "$" + v.toLong() else "$" + String.format(java.util.Locale.US, "%.2f", v)
    }
}

object Folders {
    /**
     * A smart folder's missing printings: database results that fit the rules and that you don't own.
     * Each comes with your wishlist copy when you already want it.
     */
    fun missing(rule: SmartRule, results: List<CardResult>, cards: List<Card>): List<Pair<CardResult, Card?>> {
        val owned = cards.filter { !it.wishlist }.mapNotNull { it.sourceId }.toSet()
        val wanted = cards.filter { it.wishlist && it.sourceId != null }.associateBy { it.sourceId }
        return results.filter { rule.fits(it) && it.sourceId !in owned }.distinctBy { it.sourceId }.map { it to wanted[it.sourceId] }
    }

    /** Cards in a folder: a binder's own cards, a smart folder's matches, or everything in a group's folders. */
    fun cardsIn(folder: Binder, cards: List<Card>, folders: List<Binder>, depth: Int = 0): List<Card> = when (folder.kind) {
        BinderKind.BINDER -> cards.filter { !it.wishlist && it.binderId == folder.id }
        BinderKind.SMART -> SmartRule.decode(folder.rule).let { r -> cards.filter(r::matches) }
        // A card in two of the group's folders counts once.
        BinderKind.GROUP -> if (depth > 4) emptyList() else
            childrenOf(folder, folders).flatMap { cardsIn(it, cards, folders, depth + 1) }.distinctBy { it.id }
        // A deck or Pokédex folder holds no cards: it shows the ones you own that it lists.
        BinderKind.DECK -> DeckList.decode(folder.rule).let { d -> d.cards.mapNotNull { e -> d.ownedRows(e, cards).maxByOrNull { it.unitValue ?: 0.0 } } }.distinctBy { it.id }
        BinderKind.POKEDEX -> PokedexFolder.decode(folder.rule).filled(cards, Pokedex.cached).values.toList()
    }

    /**
     * "Owned of total" for a folder's progress bar, or null where it doesn't apply. A binder counts its
     * cards plus the wanted ones in its pockets; a wanted card counts as collected once you own the
     * card anywhere (or, with Track variants on, that exact variant).
     */
    fun progress(folder: Binder, cards: List<Card>): Pair<Int, Int>? = when (folder.kind) {
        BinderKind.BINDER -> {
            val owned = cards.filter { !it.wishlist && it.binderId == folder.id }
            val wanted = wantedIn(folder, cards)
            val mine = cards.filter { !it.wishlist }
            val got = wanted.count { w -> mine.any { Trades.key(it) == Trades.key(w) && (!folder.trackVariants || it.finish == w.finish) } }
            (owned.size + got) to (owned.size + wanted.size)
        }
        BinderKind.DECK -> DeckList.decode(folder.rule).progress(cards)
        BinderKind.POKEDEX -> PokedexFolder.decode(folder.rule).let { f ->
            if (Pokedex.cached.isEmpty()) null else f.filled(cards, Pokedex.cached).size to f.size
        }
        else -> null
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
    fun pockets(
        cards: List<Card>, perPage: Int,
        fallbackOrder: Comparator<Card> = compareBy({ it.setName.orEmpty() }, { it.number.orEmpty().padStart(6, '0') }, { it.id }),
        /** At least this many pages, empty pockets and all (a fixed-size album). */
        minPages: Int = 0,
        /** Pockets before this stay empty (Skip first page). */
        firstFree: Int = 0,
    ): List<Card?> {
        val size = perPage.coerceAtLeast(1)
        val placed = HashMap<Int, Card>()
        val waiting = ArrayList<Card>()
        for (c in cards.sortedBy { it.slot ?: Int.MAX_VALUE }) {
            val s = c.slot
            if (s != null && s >= firstFree && s !in placed) placed[s] = c else waiting += c
        }
        var next = firstFree
        for (c in waiting.sortedWith(fallbackOrder)) {
            while (next in placed) next++
            placed[next] = c
        }
        val last = placed.keys.maxOrNull() ?: (firstFree - 1)
        val grown = ((last + 1) / size) + 1
        val pages = if (minPages > 0) maxOf(minPages, (last + size) / size) else grown
        return List(pages * size) { placed[it] }
    }

    /** A binder's pages with its own settings (fixed page count, skipped first page). */
    fun binderPockets(b: Binder, cards: List<Card>): List<Card?> =
        pockets(cards, b.pocketsPerPage, minPages = b.pageCount ?: 0, firstFree = if (b.skipFirstPage) b.pocketsPerPage else 0)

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

/** One card in a deck list, with how many copies the deck runs. */
data class DeckCard(
    val name: String,
    val count: Int = 1,
    val setName: String? = null,
    val number: String? = null,
    val sourceId: String? = null,
    val image: String? = null,
)

/**
 * A deck: its game and card list. It holds no cards; each entry is checked against your
 * collection (same printing, or same name and number) to show what you own and what's missing.
 */
data class DeckList(val game: CardGame = CardGame.POKEMON, val cards: List<DeckCard> = emptyList()) {
    val size: Int get() = cards.sumOf { it.count }

    private fun keyOf(e: DeckCard) = Trades.key(Card(game = game, name = e.name, number = e.number, sourceId = e.sourceId))

    /** Your copies (not wishlist) of this entry. */
    fun ownedRows(e: DeckCard, cards: List<Card>): List<Card> {
        val k = keyOf(e)
        val loose = game.name + "|" + e.name.lowercase().filter { it.isLetterOrDigit() } + "#" + e.number.orEmpty().trimStart('0')
        return cards.filter { c -> !c.wishlist && c.game == game && (Trades.key(c) == k || (e.sourceId == null && Trades.key(c).let { it == loose })) }
    }

    fun owned(e: DeckCard, cards: List<Card>): Int = ownedRows(e, cards).sumOf { it.quantity }

    /** Copies you have toward the deck (never more than it needs) and its size. */
    fun progress(cards: List<Card>): Pair<Int, Int> = this.cards.sumOf { minOf(it.count, owned(it, cards)) } to size

    /** Adds one copy (merging with the same printing), or a new entry. */
    fun plus(e: DeckCard): DeckList {
        val i = cards.indexOfFirst { same(it, e) }
        return copy(cards = if (i < 0) cards + e.copy(count = 1) else cards.mapIndexed { j, c -> if (j == i) c.copy(count = c.count + 1) else c })
    }

    /** Removes one copy; the entry goes at zero. */
    fun minus(e: DeckCard): DeckList = copy(cards = cards.mapNotNull { c -> if (same(c, e)) c.copy(count = c.count - 1).takeIf { it.count > 0 } else c })

    private fun same(a: DeckCard, b: DeckCard) = if (a.sourceId != null || b.sourceId != null) a.sourceId == b.sourceId
        else a.name.equals(b.name, ignoreCase = true) && a.number == b.number

    /** The rule this game's decks follow, or null when the size is right (or the game has none). */
    fun sizeNote(): String? = when (game) {
        CardGame.POKEMON -> if (size != 60) "Pokémon decks are exactly 60 cards ($size now)." else null
        CardGame.MAGIC -> if (size < 60) "Magic decks are at least 60 cards ($size now)." else null
        CardGame.YUGIOH -> if (size !in 40..60) "Yu-Gi-Oh! main decks are 40 to 60 cards ($size now)." else null
        CardGame.ONE_PIECE -> if (size != 51) "One Piece decks are 1 leader and 50 cards (51 in all; $size now)." else null
        else -> null
    }

    /** How many cards an opening hand has in this game. */
    val handSize: Int get() = when (game) { CardGame.YUGIOH, CardGame.ONE_PIECE -> 5; else -> 7 }

    /** A shuffled opening hand (each copy is its own card). */
    fun drawHand(random: kotlin.random.Random = kotlin.random.Random.Default): List<DeckCard> =
        cards.flatMap { e -> List(e.count) { e } }.shuffled(random).take(handSize)

    fun encode(): String = JSONObject().put("game", game.name).put("cards", org.json.JSONArray().apply {
        cards.forEach { c ->
            put(JSONObject().put("name", c.name).put("count", c.count).put("setName", c.setName ?: JSONObject.NULL)
                .put("number", c.number ?: JSONObject.NULL).put("sourceId", c.sourceId ?: JSONObject.NULL).put("image", c.image ?: JSONObject.NULL))
        }
    }).toString()

    companion object {
        fun decode(json: String?): DeckList = runCatching {
            val o = JSONObject(json ?: return DeckList())
            val arr = o.optJSONArray("cards")
            fun JSONObject.s(k: String) = if (isNull(k)) null else optString(k).ifEmpty { null }
            DeckList(
                CardGame.fromName(o.optString("game")),
                (0 until (arr?.length() ?: 0)).mapNotNull { i ->
                    val c = arr!!.optJSONObject(i) ?: return@mapNotNull null
                    DeckCard(c.s("name") ?: return@mapNotNull null, c.optInt("count", 1).coerceAtLeast(1), c.s("setName"), c.s("number"), c.s("sourceId"), c.s("image"))
                },
            )
        }.getOrDefault(DeckList())
    }
}

/** A Pokédex folder: national numbers [from]..[to], each filled with your best card of that Pokémon. */
data class PokedexFolder(val from: Int = 1, val to: Int = 151) {
    val size: Int get() = (to - from + 1).coerceAtLeast(0)
    val range: IntRange get() = from..to

    /** Pokédex number → the card filling its slot (your most valuable card of it). */
    fun filled(cards: List<Card>, dex: List<DexEntry>): Map<Int, Card> =
        Pokedex.caught(cards, dex).filterKeys { it in range }.mapValues { (_, cs) -> cs.maxByOrNull { it.unitValue ?: 0.0 }!! }

    fun encode(): String = JSONObject().put("from", from).put("to", to).toString()

    companion object {
        /** Handy ranges: every region, and the whole Pokédex. */
        val REGIONS = listOf(
            "Kanto" to (1..151), "Johto" to (152..251), "Hoenn" to (252..386), "Sinnoh" to (387..493), "Unova" to (494..649),
            "Kalos" to (650..721), "Alola" to (722..809), "Galar" to (810..905), "Paldea" to (906..1025), "Every Pokémon" to (1..1025),
        )

        fun decode(json: String?): PokedexFolder = runCatching {
            val o = JSONObject(json ?: return PokedexFolder())
            val a = o.optInt("from", 1).coerceAtLeast(1)
            PokedexFolder(a, o.optInt("to", 151).coerceAtLeast(a))
        }.getOrDefault(PokedexFolder())
    }
}
