package com.splishsplash.toonshelf.importer

import com.splishsplash.toonshelf.data.TitleKeys

/**
 * A notes-app list: `Title [chapter] [superscript score] [trailing note]`, reviews on the
 * following lines. Ported from docs/reference_parser.py.
 */
object NotesListParser {
    const val SUPERSCRIPTS = "⁰¹²³⁴⁵⁶⁷⁸⁹"
    private const val S = "[$SUPERSCRIPTS]+"
    // A score run may carry a decimal point ("⁸.⁵") so exported half-point scores read back.
    private const val SCORE = "$S(?:[.·]$S)?"
    private const val ARROW = "(?:-|–|into|to|→|>)"

    // Groups: 1 title, 2 chapter, 3 score (with optional "changed from" part), 4 trailing note.
    private val ENTRY = Regex(
        "^(.*?)\\s*(\\d+(?:\\.\\d+)?)?\\s*((?<![^\\s\\d])$SCORE(?:\\s*$ARROW\\s*$SCORE)?)\\s*(.*)$"
    )
    private val SCORE_RUN = Regex(SCORE)
    private val NO_SCORE = Regex("^(.*?\\D)\\s+(\\d+(?:\\.\\d+)?)\\s*$")

    data class Entry(
        val title: String,
        val chapter: Double?,
        val score: Double?,
        val scoreHistory: List<Double>,
        val note: String?,
        val line: Int,
        val reviews: MutableList<String> = mutableListOf(),
    ) {
        /** Review with the "Score changed from" line and trailing note at the top. */
        fun review(): String {
            val parts = ArrayList<String>()
            if (scoreHistory.size > 1) {
                parts += "Score changed from " + scoreHistory.dropLast(1).joinToString(" → ") { fmt(it) }
            }
            note?.let { parts += it }
            parts += reviews
            return parts.joinToString("\n\n")
        }
    }

    /** True when several lines carry a superscript score. */
    fun looksLikeNotesList(text: String): Boolean {
        val lines = text.lines().map(::clean).filter { it.isNotEmpty() }
        val scored = lines.count { !it.startsWith("(") && ENTRY.matches(it) }
        return scored >= minOf(3, maxOf(1, lines.size / 2))
    }

    fun parseEntryLine(line: String): Entry? = parseEntry(clean(line), 0)

    private fun parseEntry(s: String, lineNo: Int): Entry? {
        if (s.isEmpty() || s.startsWith("(")) return null
        ENTRY.matchEntire(s)?.let { m ->
            val title = TitleKeys.cleanTitle(m.groupValues[1])
            if (title.isNotEmpty()) {
                val scores = SCORE_RUN.findAll(m.groupValues[3]).map { superToDouble(it.value) }.toList()
                var tail = m.groupValues[4].trim().trimStart('-', '–', '—', ' ').trim()
                if (tail.startsWith("(") && tail.endsWith(")")) tail = tail.substring(1, tail.length - 1).trim()
                return Entry(
                    title = title,
                    chapter = m.groupValues[2].takeIf { it.isNotEmpty() }?.toDouble(),
                    score = scores.last(),
                    scoreHistory = if (scores.size > 1) scores else emptyList(),
                    note = tail.ifEmpty { null },
                    line = lineNo,
                )
            }
        }
        NO_SCORE.matchEntire(s)?.let { m ->
            return Entry(TitleKeys.cleanTitle(m.groupValues[1]), m.groupValues[2].toDouble(), null, emptyList(), null, lineNo)
        }
        return null
    }

    fun parse(text: String): List<Entry> {
        val lines = text.split("\n").map(::clean)
        val entries = ArrayList<Entry>()
        var pendingPrefix: String? = null
        for (i in lines.indices) {
            val s = lines[i]
            if (s.isEmpty()) { pendingPrefix = null; continue }
            val e = parseEntry(s, i + 1)
            if (e != null) {
                entries += pendingPrefix?.let { e.copy(title = TitleKeys.cleanTitle("$it ${e.title}")) } ?: e
                pendingPrefix = null
                continue
            }
            val next = lines.getOrNull(i + 1).orEmpty()
            val prev = lines.getOrNull(i - 1).orEmpty()
            if (!s.startsWith("(") && prev.isEmpty()) {
                // Wrapped title: the first half sits on its own line directly above the entry line.
                if (next.isNotEmpty() && parseEntry(next, 0) != null) { pendingPrefix = s; continue }
                // A lone line between blank lines is a title with no chapter or score yet.
                if (next.isEmpty() && s.any { it.isLetterOrDigit() } && !s.endsWith(":")) {
                    entries += Entry(TitleKeys.cleanTitle(s), null, null, emptyList(), null, i + 1)
                    continue
                }
            }
            val last = entries.lastOrNull() ?: continue
            val r = if (s.startsWith("(") && s.endsWith(")")) s.substring(1, s.length - 1).trim()
            else s.trimStart('(').trim()
            if (r.isNotEmpty()) last.reviews += r
        }
        return entries
    }

    fun toDrafts(text: String): List<ImportDraft> = parse(text).map { e ->
        draft(e.title, line = e.line) {
            it.copy(chapter = e.chapter, score = normalizeScore(e.score), review = e.review())
        }
    }

    fun superToDouble(run: String): Double {
        val ascii = run.map { c ->
            val d = SUPERSCRIPTS.indexOf(c)
            if (d >= 0) ('0' + d) else '.'
        }.joinToString("")
        return ascii.toDouble()
    }

    fun toSuperscript(value: Double): String =
        fmt(value).map { c -> if (c in '0'..'9') SUPERSCRIPTS[c - '0'] else '.' }.joinToString("")

    private fun fmt(v: Double): String = com.splishsplash.toonshelf.data.formatNumber(v)

    /** Trims and turns non-breaking and other odd spaces into plain ones. */
    private fun clean(line: String): String =
        line.replace(Regex("[\\u00A0\\u2000-\\u200B\\u202F\\u3000\\t]"), " ").trim().removePrefix("﻿")
}
