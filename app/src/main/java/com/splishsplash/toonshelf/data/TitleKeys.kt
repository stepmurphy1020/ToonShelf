package com.splishsplash.toonshelf.data

import java.text.Normalizer

/** Title normalization shared by duplicate checks, import matching and online lookup. */
object TitleKeys {
    private val latinAccents = Regex("[\\u0300-\\u036F]")
    private val apostrophes = Regex("['’`´]")
    private val nonAlnum = Regex("[^\\p{L}\\p{N}]+")

    fun normalize(title: String): String {
        var t = Normalizer.normalize(title, Normalizer.Form.NFKD)
        t = latinAccents.replace(t, "")
        t = Normalizer.normalize(t, Normalizer.Form.NFC).lowercase()
        t = t.replace("&", " and ")
        t = apostrophes.replace(t, "")
        t = nonAlnum.replace(t, " ").trim()
        if (t.startsWith("the ")) t = t.substring(4)
        return t.replace(" ", "")
    }

    /** A usable key, or null when it is shorter than 2 characters. */
    fun keyOf(title: String): String? = normalize(title).takeIf { it.length >= 2 }

    fun keys(title: String, altTitles: List<String>): Set<String> =
        (listOf(title) + altTitles).mapNotNullTo(LinkedHashSet()) { keyOf(it) }

    fun keys(comic: Comic): Set<String> = keys(comic.title, comic.altTitles)

    /**
     * Deduplicates titles by key, keeping the first spelling seen, and drops any whose key
     * equals [excludeTitle]'s. Titles too short to have a key are compared as typed.
     */
    fun dedupe(titles: List<String>, excludeTitle: String? = null): List<String> {
        val seen = HashSet<String>()
        excludeTitle?.let { seen += identity(it) }
        val out = ArrayList<String>()
        for (raw in titles) {
            val t = cleanTitle(raw)
            if (t.isEmpty()) continue
            if (seen.add(identity(t))) out += t
        }
        return out
    }

    private fun identity(t: String): String = keyOf(t) ?: "raw:" + t.trim().lowercase()

    /** Trims and collapses inner runs of spaces. */
    fun cleanTitle(s: String): String = s.trim().replace(Regex("\\s{2,}"), " ")
}
