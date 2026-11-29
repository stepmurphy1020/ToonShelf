package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.online.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.Normalizer

/**
 * Card names for autocomplete and "did you mean": every Pokémon (from the Pokédex list), the names
 * on your own cards, and Scryfall's autocomplete for Magic. The matching itself is pure.
 */
object CardNames {
    /** "Flabébé" -> "flabebe", "Mr. Mime" -> "mr mime": case, accents and punctuation don't count. */
    fun norm(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    /** Names starting with what's typed first, then names containing it; at most [limit]. */
    fun complete(typed: String, names: Collection<String>, limit: Int = 6): List<String> {
        val t = norm(typed)
        if (t.length < 2) return emptyList()
        val unique = names.distinctBy(::norm)
        val starts = unique.filter { n -> norm(n).let { it.startsWith(t) || it.split(' ').any { w -> w.startsWith(t) } } }
            .sortedWith(compareBy({ norm(it).length }, { it }))
        val inside = unique.filter { it !in starts && norm(it).contains(t) }.sortedBy { norm(it).length }
        return (starts + inside).filter { norm(it) != t }.take(limit)
    }

    /** Whether some known name contains what's typed (so it will match something). */
    fun known(typed: String, names: Collection<String>): Boolean {
        val t = norm(typed)
        return t.isEmpty() || names.any { norm(it).contains(t) }
    }

    /**
     * The closest known name to a misspelling ("scragy" -> "Scraggy"), or null when it already
     * matches something or nothing is close. Compares against whole names and their start.
     */
    fun didYouMean(typed: String, names: Collection<String>): String? {
        val t = norm(typed)
        if (t.length < 3 || names.isEmpty() || known(typed, names)) return null
        val allowed = when { t.length <= 4 -> 1; t.length <= 8 -> 2; else -> 3 }
        var best: String? = null
        var bestD = Int.MAX_VALUE
        for (n in names) {
            val m = norm(n)
            val d = minOf(distance(t, m), if (m.length > t.length) distance(t, m.take(t.length)) + 1 else Int.MAX_VALUE)
            if (d < bestD || (d == bestD && best != null && m.length < norm(best).length)) { best = n; bestD = d }
        }
        return best.takeIf { bestD <= allowed }
    }

    /** Edit distance, counting a swap of two neighbouring letters as one edit. */
    fun distance(a: String, b: String): Int {
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
        }
        return d[a.length][b.length]
    }

    /** Names on your own cards, for one game or all of them; "Scraggy ex" also gives "Scraggy". */
    fun ownNames(cards: List<Card>, game: CardGame?): Set<String> = cards.asSequence()
        .filter { game == null || it.game == game }
        .flatMap { c -> listOfNotNull(c.name, c.subject, c.name.removeSuffix(" ex").removeSuffix(" EX").removeSuffix(" GX").removeSuffix(" V").removeSuffix(" VMAX").removeSuffix(" VSTAR")) }
        .filter { it.isNotBlank() }.toSet()

    private val suffix = Regex("\\s+(ex|EX|GX|V|VMAX|VSTAR|V-UNION|BREAK|LV\\.X|Lv\\.X|Prime|LEGEND|δ|☆|★)$")

    /** "Scrafty ex" -> "Scrafty", "Charizard VMAX" -> "Charizard": the name a smart folder looks for. */
    fun baseName(name: String): String {
        var n = name.trim()
        while (true) { val m = suffix.find(n) ?: break; n = n.substring(0, m.range.first).trim() }
        return n.ifEmpty { name.trim() }
    }

    /** Scryfall's autocomplete: up to 20 Magic card names for what's typed. */
    fun parseScryfall(json: String): List<String> = runCatching {
        val a = JSONObject(json).optJSONArray("data") ?: return emptyList()
        (0 until a.length()).map { a.getString(it) }
    }.getOrDefault(emptyList())
}

/** Names to check typing against: Pokédex names for Pokémon (or any game), plus your own cards'. */
suspend fun CardRepository.knownNames(game: CardGame?): List<String> {
    val own = CardNames.ownNames(getAll(), game)
    val dex = if (game == null || game == CardGame.POKEMON) Pokedex.cached.ifEmpty { runCatching { pokedex() }.getOrDefault(emptyList()) }.map { it.name } else emptyList()
    return (dex + own).distinct()
}

/** Autocomplete for a search box; Magic also asks Scryfall. Never throws. */
suspend fun CardRepository.suggestNames(game: CardGame?, typed: String, names: List<String>): List<String> {
    val local = CardNames.complete(typed, names)
    if (game != CardGame.MAGIC || CardNames.norm(typed).length < 2) return local
    val remote = withContext(Dispatchers.IO) {
        runCatching { Http.fetch("Scryfall", "https://api.scryfall.com/cards/autocomplete?q=" + Http.enc(typed.trim())) }.getOrNull()
    }?.let(CardNames::parseScryfall).orEmpty()
    return (local + remote).distinctBy(CardNames::norm).filter { CardNames.norm(it) != CardNames.norm(typed) }.take(6)
}
