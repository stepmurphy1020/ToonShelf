package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardGame
import org.json.JSONArray
import org.json.JSONObject

/** One expansion (set) of a card game. [released] is yyyy-mm-dd when known. */
data class Expansion(
    val game: CardGame,
    /** Pokémon set id ("sv10"), Magic set code ("M10"), Yu-Gi-Oh! set name, One Piece set id ("OP01"). */
    val id: String,
    val name: String,
    val series: String?,
    val released: String?,
    val total: Int?,
    val logoUrl: String?,
)

// Pure: reading each game's set list, and which of your cards belong to a set. Unit-tested.
object Expansions {
    private fun JSONObject.s(k: String): String? = if (!has(k) || isNull(k)) null else optString(k).trim().ifEmpty { null }
    private fun JSONArray?.objs(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    /** Pokémon TCG API /v2/sets. */
    fun parsePokemon(json: String): List<Expansion> = JSONObject(json).optJSONArray("data").objs().mapNotNull { s ->
        Expansion(
            CardGame.POKEMON, s.s("id") ?: return@mapNotNull null, s.s("name") ?: return@mapNotNull null, s.s("series"),
            s.s("releaseDate")?.replace('/', '-'), s.optInt("printedTotal").takeIf { it > 0 } ?: s.optInt("total").takeIf { it > 0 },
            s.optJSONObject("images")?.let { it.s("logo") ?: it.s("symbol") },
        )
    }

    /** Scryfall /sets: paper sets that are real releases (not tokens, art series or digital-only). */
    private val magicTypes = setOf("core", "expansion", "masters", "draft_innovation", "commander", "starter", "funny", "duel_deck", "from_the_vault", "spellbook", "premium_deck", "arsenal", "box")
    fun parseMagic(json: String): List<Expansion> = JSONObject(json).optJSONArray("data").objs()
        .filter { !it.optBoolean("digital") && it.s("set_type") in magicTypes && it.optInt("card_count") > 0 }
        .mapNotNull { s ->
            Expansion(
                CardGame.MAGIC, s.s("code")?.uppercase() ?: return@mapNotNull null, s.s("name") ?: return@mapNotNull null,
                s.s("block") ?: s.s("set_type")?.replace('_', ' ')?.replaceFirstChar { it.uppercase() },
                s.s("released_at"), s.optInt("card_count"), null,
            )
        }

    /** YGOPRODeck cardsets.php: one entry per set name. */
    fun parseYugioh(json: String): List<Expansion> = JSONArray(json).objs().mapNotNull { s ->
        val name = s.s("set_name") ?: return@mapNotNull null
        Expansion(CardGame.YUGIOH, name, name, s.s("set_code"), s.s("tcg_date"), s.optInt("num_of_cards").takeIf { it > 0 }, s.s("set_image"))
    }.distinctBy { it.id }

    /** One Piece: the sets in the downloaded card list. */
    fun onePiece(cards: List<CardResult>): List<Expansion> = cards.filter { it.setCode != null }.groupBy { it.setCode!! }.map { (code, list) ->
        Expansion(CardGame.ONE_PIECE, code, list.first().setName ?: code, null, null, list.mapNotNull { it.number }.distinct().size, null)
    }

    /** Newest first; sets without a date go last, by name. */
    fun sorted(sets: List<Expansion>): List<Expansion> =
        sets.sortedWith(compareByDescending<Expansion> { it.released ?: "" }.thenBy { it.name })

    fun inSet(e: Expansion, c: Card): Boolean = c.game == e.game && when (e.game) {
        CardGame.POKEMON, CardGame.MAGIC, CardGame.ONE_PIECE -> c.setCode.equals(e.id, ignoreCase = true) || c.setName.equals(e.name, ignoreCase = true)
        else -> c.setName.equals(e.name, ignoreCase = true)
    }

    /** Different cards (by number) you own from the set. */
    fun owned(e: Expansion, cards: List<Card>): Int =
        cards.filter { !it.wishlist && inSet(e, it) }.map { (it.number ?: it.name).lowercase().trimStart('0') }.distinct().size

    /** Whether you own this printing from a set's card list: same database id, or same number in the set. */
    fun ownsResult(r: CardResult, e: Expansion, cards: List<Card>): Card? = cards.firstOrNull { !it.wishlist && it.sourceId == r.sourceId }
        ?: cards.firstOrNull { c -> !c.wishlist && inSet(e, c) && c.number != null && c.number.trimStart('0').equals(r.number?.trimStart('0'), ignoreCase = true) }

    /** A set's cards in number order ("4", "10", "TG05"…). */
    fun byNumber(list: List<CardResult>): List<CardResult> = list.sortedWith(
        compareBy<CardResult>({ it.number?.filter(Char::isDigit)?.toIntOrNull() ?: Int.MAX_VALUE }, { it.number.orEmpty() }, { it.name })
    )
}

/** One Pokémon in the Pokédex. */
data class DexEntry(val number: Int, val slug: String) {
    /** "mr-mime" → "Mr. Mime", "ho-oh" → "Ho-Oh". */
    val name: String get() = DISPLAY[slug] ?: slug.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
    val sprite: String get() = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/$number.png"

    companion object {
        private val DISPLAY = mapOf(
            "mr-mime" to "Mr. Mime", "mime-jr" to "Mime Jr.", "mr-rime" to "Mr. Rime", "ho-oh" to "Ho-Oh", "porygon-z" to "Porygon-Z",
            "nidoran-f" to "Nidoran♀", "nidoran-m" to "Nidoran♂", "farfetchd" to "Farfetch'd", "sirfetchd" to "Sirfetch'd",
            "type-null" to "Type: Null", "jangmo-o" to "Jangmo-o", "hakamo-o" to "Hakamo-o", "kommo-o" to "Kommo-o", "flabebe" to "Flabébé",
            "wo-chien" to "Wo-Chien", "chien-pao" to "Chien-Pao", "ting-lu" to "Ting-Lu", "chi-yu" to "Chi-Yu",
        )
    }
}

object Pokedex {
    /** The list once loaded (Pokédex screen or start-up), for Pokédex folders. Empty until then. */
    @Volatile var cached: List<DexEntry> = emptyList()

    /** PokéAPI /pokemon-species?limit=…: national number is the position in the list. */
    fun parse(json: String): List<DexEntry> {
        val results = JSONObject(json).optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).mapNotNull { i ->
            val o = results.optJSONObject(i) ?: return@mapNotNull null
            val number = o.optString("url").trimEnd('/').substringAfterLast('/').toIntOrNull() ?: (i + 1)
            DexEntry(number, o.optString("name").ifEmpty { return@mapNotNull null })
        }.sortedBy { it.number }
    }

    private fun squash(s: String) = s.lowercase().replace("♀", "f").replace("♂", "m").filter { it.isLetterOrDigit() }

    /**
     * Which Pokémon a card shows, from its name: "Team Rocket's Houndour" → Houndour, "Mega
     * Kangaskhan ex" → Kangaskhan, "Mr. Mime" → Mr. Mime. Words are matched whole (and in pairs, for
     * two-word names), so Mew doesn't match Mewtwo. Null for trainers and energy.
     */
    fun speciesOf(cardName: String, bySquashed: Map<String, DexEntry>): DexEntry? {
        val words = cardName.lowercase().replace("♀", " f").replace("♂", " m").split(Regex("[^\\p{L}0-9'.:-]+")).filter { it.isNotBlank() }
        val candidates = words.map(::squash) + words.zipWithNext { a, b -> squash(a + b) } + words.map { squash(it.removeSuffix("'s").removeSuffix("’s")) }
        // Longest first, so "Porygon-Z" beats "Porygon".
        return candidates.filter { it.length >= 3 }.sortedByDescending { it.length }.firstNotNullOfOrNull { bySquashed[it] }
    }

    fun index(entries: List<DexEntry>): Map<String, DexEntry> = entries.associateBy { squash(it.slug) } + entries.associateBy { squash(it.name) }

    /** Pokédex number → your Pokémon cards of it (owned, not wishlist). */
    fun caught(cards: List<Card>, entries: List<DexEntry>): Map<Int, List<Card>> {
        val idx = index(entries)
        return cards.filter { it.game == CardGame.POKEMON && !it.wishlist }
            .mapNotNull { c -> speciesOf(c.name, idx)?.let { it.number to c } }
            .groupBy({ it.first }, { it.second })
    }
}

/** How many of your cards (copies) have each rarity, per game, most common first. */
fun rarityCounts(cards: List<Card>): Map<CardGame, List<Pair<String, Int>>> = cards.filter { !it.wishlist }
    .groupBy { it.game }
    .mapValues { (_, list) ->
        list.groupBy { it.rarity?.trim()?.ifEmpty { null } ?: "Unknown" }
            .map { (r, cs) -> r to cs.sumOf { it.quantity } }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
    }
