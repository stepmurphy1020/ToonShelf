package com.splishsplash.toonshelf.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Card games ToonShelf knows. Games without a free public database are entered by hand. */
enum class CardGame(val label: String, val hasDatabase: Boolean) {
    POKEMON("Pokémon", true),
    MAGIC("Magic", true),
    YUGIOH("Yu-Gi-Oh!", true),
    ONE_PIECE("One Piece", true),
    NARUTO("Naruto", false),
    SPORTS("Sports", false),
    /** Funko Pop vinyl figures: not cards, but collected, valued and traded the same way. */
    FUNKO("Funko Pop!", false),
    OTHER("Other", false);

    companion object {
        fun fromName(name: String?): CardGame = entries.firstOrNull { it.name == name } ?: OTHER

        /** "Pokemon", "MTG", "Magic: The Gathering", "YuGiOh", "One Piece Card Game", "Baseball"… */
        fun fromWord(word: String?): CardGame? {
            val w = word?.lowercase()?.filter { it.isLetterOrDigit() } ?: return null
            return when {
                w.isEmpty() -> null
                w.startsWith("pok") -> POKEMON
                w == "mtg" || w.startsWith("magic") -> MAGIC
                w.startsWith("yugi") || w == "ygo" -> YUGIOH
                w.startsWith("onepiece") || w == "optcg" -> ONE_PIECE
                w.startsWith("naruto") || w.startsWith("kayou") -> NARUTO
                w.startsWith("funko") || w == "pop" || w == "pops" -> FUNKO
                w in setOf("sports", "baseball", "basketball", "football", "soccer", "hockey", "nba", "nfl", "mlb", "nhl", "wwe", "ufc", "f1", "racing") -> SPORTS
                else -> fromName(word.trim().uppercase().replace(' ', '_')).takeIf { it != OTHER }
            }
        }
    }
}

/** Printing/finish. Each game uses a subset; prices are looked up per finish. */
enum class CardFinish(val label: String) {
    NORMAL("Normal"),
    FOIL("Foil"),
    HOLO("Holo"),
    REVERSE_HOLO("Reverse holo"),
    FIRST_EDITION("1st Edition"),
    PARALLEL("Parallel"),
    ETCHED("Etched"),
    OTHER("Other");

    companion object {
        fun fromName(name: String?): CardFinish = entries.firstOrNull { it.name == name } ?: NORMAL

        /** "foil", "Holofoil", "Reverse Holofoil", "1st Edition Holofoil", "etched", "true"… */
        fun fromWord(word: String?): CardFinish? {
            val w = word?.lowercase()?.filter { it.isLetterOrDigit() } ?: return null
            return when {
                w.isEmpty() || w in setOf("normal", "nonfoil", "false", "no", "0", "regular", "unlimited") -> NORMAL
                w.contains("reverse") -> REVERSE_HOLO
                w.contains("1st") || w.contains("first") -> FIRST_EDITION
                w.contains("etched") -> ETCHED
                w.contains("parallel") || w == "alt" || w.contains("altart") -> PARALLEL
                w.contains("holo") -> HOLO
                w.contains("foil") || w in setOf("true", "yes", "1") -> FOIL
                else -> fromName(word.trim().uppercase().replace(' ', '_')).takeIf { it != NORMAL } ?: OTHER
            }
        }
    }
}

enum class CardCondition(val label: String, val short: String) {
    MINT("Mint", "M"),
    NEAR_MINT("Near mint", "NM"),
    LIGHTLY_PLAYED("Lightly played", "LP"),
    MODERATELY_PLAYED("Moderately played", "MP"),
    HEAVILY_PLAYED("Heavily played", "HP"),
    DAMAGED("Damaged", "DMG");

    companion object {
        fun fromName(name: String?): CardCondition? = entries.firstOrNull { it.name == name }

        fun fromWord(word: String?): CardCondition? {
            val w = word?.lowercase()?.replace("_", " ")?.replace("-", " ")?.trim() ?: return null
            return when (w) {
                "m", "mint", "gem mint" -> MINT
                "nm", "near mint", "nearmint", "nm m", "excellent", "ex" -> NEAR_MINT
                "lp", "lightly played", "light played", "slightly played", "sp", "good", "gd" -> LIGHTLY_PLAYED
                "mp", "moderately played", "played", "pl" -> MODERATELY_PLAYED
                "hp", "heavily played", "poor" -> HEAVILY_PLAYED
                "d", "dmg", "damaged" -> DAMAGED
                else -> fromName(word.trim().uppercase().replace(' ', '_'))
            }
        }
    }
}

enum class Grader(val label: String) {
    PSA("PSA"), BGS("BGS"), CGC("CGC"), SGC("SGC"), TAG("TAG"), OTHER("Other");

    companion object {
        fun fromName(name: String?): Grader? = entries.firstOrNull { it.name == name }
        fun fromWord(word: String?): Grader? {
            val w = word?.trim()?.uppercase()?.filter { it.isLetterOrDigit() } ?: return null
            return when {
                w.isEmpty() || w in setOf("NONE", "RAW", "UNGRADED", "NO") -> null
                w.startsWith("PSA") -> PSA
                w.startsWith("BGS") || w.startsWith("BECKETT") -> BGS
                w.startsWith("CGC") -> CGC
                w.startsWith("SGC") -> SGC
                w.startsWith("TAG") -> TAG
                else -> OTHER
            }
        }
    }
}

/** One line in the collection: a printing, in one finish/condition/grade, with how many copies. */
@Entity(tableName = "cards", indices = [Index("binderId"), Index("game")])
data class Card(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val game: CardGame,
    val name: String,
    val setName: String? = null,
    val setCode: String? = null,
    val number: String? = null,
    val rarity: String? = null,
    /** How many cards the set has, when the database says (for set completion). */
    val setTotal: Int? = null,
    /** The card's image online; kept for sharing even when [imageUri] is a local copy. */
    val imageUrl: String? = null,
    /** What the app shows: a downloaded copy, your own photo, or [imageUrl]. */
    val imageUri: String? = null,
    /** The database's id for this printing (Scryfall id, pokemontcg id, YGO set code, OPTCG id). */
    val sourceId: String? = null,
    val finish: CardFinish = CardFinish.NORMAL,
    val condition: CardCondition? = null,
    val language: String? = null,
    val quantity: Int = 1,
    /** Per copy, in USD. */
    val purchasePrice: Double? = null,
    /** Market price per copy (USD) from the database; refreshed daily. */
    val marketPrice: Double? = null,
    val priceUpdatedAt: Long? = null,
    /** Market price when it was added, for "up / down since added". */
    val priceAtAdd: Double? = null,
    /** Your own value per copy (graded slabs, sports cards); wins over [marketPrice]. */
    val manualValue: Double? = null,
    val grader: Grader? = null,
    /** "10", "9.5", "Authentic"… */
    val grade: String? = null,
    val certNumber: String? = null,
    val binderId: Long? = null,
    /** On the wishlist: wanted, not owned (not counted in value or set completion). */
    val wishlist: Boolean = false,
    // Sports / manual cards.
    val year: String? = null,
    /** Player or character. */
    val subject: String? = null,
    val team: String? = null,
    val notes: String = "",
    val addedAt: Long = 0,
    val updatedAt: Long = 0,
    /** Pocket in its binder's pages (0 = first pocket of page 1); null = next free pocket. */
    val slot: Int? = null,
    /** Up for trade: shown in your trade list and to friends. */
    val forTrade: Boolean = false,
    /** Price alerts: notify when the market price rises to [alertAbove] or falls to [alertBelow]. */
    val alertAbove: Double? = null,
    val alertBelow: Double? = null,
) {
    /** Value of one copy: your own value, else market, else what you paid. */
    val unitValue: Double? get() = manualValue ?: marketPrice ?: purchasePrice
    val totalValue: Double get() = if (wishlist) 0.0 else (unitValue ?: 0.0) * quantity
    val isGraded: Boolean get() = grader != null && !grade.isNullOrBlank()
    /** "Base Set · 4/102", "OP01 · OP01-001", "2018 Topps · #250". */
    val setLine: String
        get() = listOfNotNull(
            listOfNotNull(year, setName ?: setCode).joinToString(" ").ifBlank { null },
            number?.let { n -> if (setTotal != null && n.all(Char::isDigit)) "$n/$setTotal" else if (n.startsWith("#")) n else "#$n" },
        ).joinToString(" · ")
}

/** A card's market price on one day (days since 1970). One row per card per day. */
@Entity(tableName = "price_points", primaryKeys = ["cardId", "day"])
data class PricePoint(val cardId: Long, val day: Long, val price: Double)

/** The whole collection's value on one day. */
@Entity(tableName = "value_points")
data class ValuePoint(@PrimaryKey val day: Long, val value: Double)

/** What a folder in the Collection tab is. */
enum class BinderKind(val label: String) {
    /** Holds cards you put in it, laid out in pocket pages. */
    BINDER("Binder"),
    /** Fills itself with every card matching its rules. */
    SMART("Smart folder"),
    /** Holds binders and smart folders. */
    GROUP("Group"),
    /** A deck list: cards and counts, checked against what you own. Holds no cards itself. */
    DECK("Deck"),
    /** One slot per Pokémon in a range, filled with one of your cards of each. */
    POKEDEX("Pokédex");

    companion object {
        fun fromName(name: String?): BinderKind = entries.firstOrNull { it.name == name } ?: BINDER
    }
}

@Entity(tableName = "binders")
data class Binder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Index into the binder colour swatches. */
    val color: Int = 0,
    val sortOrder: Int = 0,
    val createdAt: Long = 0,
    val kind: BinderKind = BinderKind.BINDER,
    /** The group this sits in, if any. */
    val parentId: Long? = null,
    /** A smart folder's rules, as JSON (see SmartRule). */
    val rule: String? = null,
    /** Pockets per page: columns × rows (2×2, 3×3 or 4×3). */
    val columns: Int = 3,
    val rows: Int = 3,
    /** The card shown on the binder's tile; null = its most valuable card. */
    val coverCardId: Long? = null,
    /** One of the folder icons (FolderIcons); null = the cover card only. */
    val icon: String? = null,
    /** Show "owned of total" with a bar (wanted cards count toward the total). */
    val trackProgress: Boolean = true,
    /** A wanted card only counts as collected when you own that exact variant (not just the card). */
    val trackVariants: Boolean = false,
    /** A fixed number of pages, like a real album; null = pages grow as cards are added. */
    val pageCount: Int? = null,
    /** Page 1 stays empty, like an album's first page facing the cover. */
    val skipFirstPage: Boolean = false,
    /** Left out of the shelf file friends see. */
    val isPrivate: Boolean = false,
) {
    val pocketsPerPage: Int get() = (columns * rows).coerceAtLeast(1)
}

/** Money, USD: "$1,234.50". */
fun formatMoney(v: Double?): String = if (v == null) "–" else "$" + String.format(java.util.Locale.US, "%,.2f", v)
