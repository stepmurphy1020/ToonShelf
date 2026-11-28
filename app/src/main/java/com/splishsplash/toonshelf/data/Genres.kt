package com.splishsplash.toonshelf.data

// No Android imports: used by the parsers and their JVM tests.

/** Tidies genre names from different sites into one spelling, so filters don't show "Sci-Fi" twice. */
object Genres {
    private val aliases = mapOf(
        "science fiction" to "Sci-Fi", "sci fi" to "Sci-Fi", "scifi" to "Sci-Fi", "sci-fi" to "Sci-Fi",
        "shonen" to "Shounen", "shounen" to "Shounen", "shojo" to "Shoujo", "shoujo" to "Shoujo",
        "seinen" to "Seinen", "josei" to "Josei",
        "boys love" to "Boys' Love", "boys' love" to "Boys' Love", "yaoi" to "Boys' Love", "shounen ai" to "Boys' Love",
        "girls love" to "Girls' Love", "girls' love" to "Girls' Love", "yuri" to "Girls' Love", "shoujo ai" to "Girls' Love",
        "slice of life" to "Slice of Life", "martial arts" to "Martial Arts",
        "rom com" to "Romance", "romcom" to "Romance",
        "action & adventure" to "Action", "sci-fi & fantasy" to "Fantasy",
    )

    fun clean(name: String): String? {
        val t = name.trim().replace(Regex("\\s+"), " ")
        if (t.isEmpty() || t.length > 40) return null
        aliases[t.lowercase()]?.let { return it }
        return t.split(' ').joinToString(" ") { w -> w.replaceFirstChar { c -> c.uppercaseChar() } }
    }

    /** Cleans, dedupes (case-insensitively) and keeps the first-seen order. */
    fun tidy(names: List<String>): List<String> {
        val seen = HashSet<String>()
        return names.mapNotNull(::clean).filter { seen.add(it.lowercase()) }
    }
}
