package com.splishsplash.toonshelf.data

/**
 * Seasons of one series on your shelf, worked out from the titles: "Real Girl", "Real Girl Season 2"
 * and "Real Girl 2nd Season" share a series. Pure, so it's tested on its own.
 */
object Series {
    private val seasonWords = listOf(
        Regex("\\bseason\\s*(\\d+)\\b"),
        Regex("\\b(\\d+)(?:st|nd|rd|th)\\s+season\\b"),
        Regex("\\bpart\\s*(\\d+)\\b"),
        Regex("\\bcour\\s*(\\d+)\\b"),
        Regex("\\bs(\\d+)\\b"),
    )
    private val romans = mapOf("ii" to 2, "iii" to 3, "iv" to 4, "v" to 5, "vi" to 6)
    private val trailingRoman = Regex("\\s(ii|iii|iv|v|vi)$")
    private val trailingNumber = Regex("\\s(\\d{1,2})$")

    private fun base(title: String): String {
        var t = title.lowercase().trim()
        val colon = t.indexOf(':')
        if (colon >= 4) t = t.substring(0, colon)
        t = t.replace(Regex("\\((tv|\\d{4})\\)"), " ")
            .replace(Regex("\\bfinal season\\b"), " ")
            .replace(Regex("\\bthe movie\\b|\\bmovie\\b"), " ")
        seasonWords.forEach { t = t.replace(it, " ") }
        t = t.replace(Regex("\\s+"), " ").trim()
        t = t.replace(trailingRoman, "").replace(trailingNumber, "").trim()
        return t
    }

    /** The series a title belongs to: its name with season and part numbers taken off. */
    fun key(title: String): String {
        val k = base(title).filter { it.isLetterOrDigit() }
        return k.ifEmpty { title.lowercase().filter { it.isLetterOrDigit() } }
    }

    /** Which season a title is: 1 for the first (no number), else the number in it. */
    fun number(title: String): Int {
        val t = title.lowercase()
        seasonWords.forEach { r -> r.find(t)?.groupValues?.get(1)?.toIntOrNull()?.let { return it } }
        trailingRoman.find(t.substringBefore(':').trim())?.let { return romans.getValue(it.groupValues[1]) }
        trailingNumber.find(t.trim())?.groupValues?.get(1)?.toIntOrNull()?.let { if (it in 2..20) return it }
        if (Regex("\\bfinal season\\b").containsMatchIn(t)) return 99
        return 1
    }

    /** The entries in [all] that share [me]'s series (and tab), in season order. Just [me] when it stands alone. */
    fun seasonsOf(me: Comic, all: List<Comic>): List<Comic> {
        val key = key(me.title)
        return all.filter { it.kind.section == me.kind.section && (it.id == me.id || key(it.title) == key) }
            .sortedWith(compareBy({ number(it.title) }, { it.addedAt }, { it.id }))
    }
}
