package com.splishsplash.toonshelf.collection

import java.text.Normalizer

/**
 * Word matching for card searches, so every game behaves the same: the words you type can come in
 * any order, and punctuation doesn't matter ("ace sabo luffy" finds "Ace & Sabo & Luffy",
 * "blue eyes white dragon" finds "Blue-Eyes White Dragon", "alolan muk" finds "Muk & Alolan Muk-GX").
 */
object CardWords {
    /** Lower-case words without accents or punctuation: "Flabébé's Blue-Eyes" → flabebe, s, blue, eyes. */
    fun words(s: String?): List<String> {
        if (s.isNullOrBlank()) return emptyList()
        val plain = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        return plain.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    }

    /** True when every word of [query] is inside some word of [fields] (so "zard" finds Charizard). */
    fun matches(query: String, vararg fields: String?): Boolean = matches(words(query), fields.toList())

    fun matches(want: List<String>, fields: List<String?>): Boolean {
        if (want.isEmpty()) return false
        val have = fields.flatMap { words(it) }
        return want.all { w -> have.any { it.contains(w) } }
    }

    /**
     * Closest names first: the exact name, then names with the fewest extra words ("Blue-Eyes White
     * Dragon" before "Blue-Eyes Alternative White Dragon"). Keeps the source's order otherwise.
     */
    fun <T> rank(query: String, items: List<T>, name: (T) -> String): List<T> {
        val want = words(query).filter { w -> w.any(Char::isLetter) }
        if (want.isEmpty()) return items
        return items.sortedBy { item ->
            val have = words(name(item))
            val extra = have.count { h -> want.none { h.contains(it) } }
            val missing = want.count { w -> have.none { it.contains(w) } }
            missing * 100 + extra
        }
    }

    /** The word most likely to narrow a search: the longest (ties: the first). */
    fun keyWord(query: String): String? = words(query).maxByOrNull { it.length }
}
