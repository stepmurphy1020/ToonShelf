package com.splishsplash.toonshelf.importer

import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.TitleKeys

/** One entry per line, using the plain-text heuristics from the spec, applied in order. */
object PlainTextParser {
    private val headingNoise = Regex("[#*=:\\[\\]()\\-–—_]|\\d+")
    private val listMarker = Regex("^(?:[-*•✓✔]\\s+|\\[[ xX✓✔]?]\\s*|\\d+[.)]\\s+)")
    private val url = Regex("https?://\\S+")
    private val bracketed = Regex("[(\\[]([^)\\]]*)[)\\]]")
    private val chapterRe = Regex(
        "(?:\\b(?:chapter|chap|ch|episode|ep|c)\\.?\\s*|#\\s*|@\\s*|\\bup to\\s+)(\\d+(?:\\.\\d+)?)(?:\\s*(?:/|\\bof\\b)\\s*(\\d+))?",
        RegexOption.IGNORE_CASE,
    )
    private val labeledScore = Regex(
        "\\b(?:my score|score|rating|rated)\\s*[:=]?\\s*(\\d+(?:\\.\\d+)?)(?:\\s*/\\s*(\\d+))?",
        RegexOption.IGNORE_CASE,
    )
    private val emojiScore = Regex("⭐\\s*(\\d+(?:\\.\\d+)?)")
    private val stars = Regex("[★☆✩✭]{2,}")
    private val fraction = Regex("(?<![\\d.])(\\d+(?:\\.\\d+)?)\\s*/\\s*(\\d+)(?![\\d.])")
    private val trailingNumber = Regex("(?:\\s+[-–—:|,]\\s*|\\s*[-–—,|]\\s*)(\\d+(?:\\.\\d+)?)\\s*$")
    private val separators = Regex("\\s*\\|\\s*|\\s+/\\s+|\\s+(?:aka|a\\.k\\.a\\.)\\s+|\\s*;\\s*|\\s+=\\s+|\\s+[-–—]\\s+", RegexOption.IGNORE_CASE)
    private val endJunk = Regex("^[\\s\\-–—|/,:;=]+|[\\s\\-–—|/,:;=]+$")
    private val noiseWords = setOf(
        "season", "part", "novel", "raw", "raws", "official", "korean", "chinese", "english", "japanese", "kr", "cn", "en", "jp",
    )
    private val year = Regex("^\\d{4}$")

    fun starScore(s: String): Double? {
        val run = stars.find(s)?.value ?: return null
        val filled = run.count { it == '★' || it == '✭' }
        return filled.toDouble() / run.length * 10
    }

    fun parse(text: String): List<ImportDraft> {
        var contextStatus: ReadStatus? = null
        var contextType: ComicType? = null
        val out = ArrayList<ImportDraft>()
        text.split("\n").forEachIndexed { index, raw ->
            var s = raw.replace(' ', ' ').trim()
            if (s.isEmpty()) return@forEachIndexed

            // 1. Section headings set context.
            val bare = headingNoise.replace(s, " ").trim().replace(Regex("\\s+"), " ")
            if (bare.isNotEmpty()) {
                ReadStatus.fromWord(bare)?.let { contextStatus = it; return@forEachIndexed }
                if (bare.lowercase() in setOf("manhwa", "manhua", "manga", "webtoon", "webtoons", "other")) {
                    contextType = ComicType.fromWord(bare); return@forEachIndexed
                }
            }
            if (s.startsWith("#")) return@forEachIndexed // any other Markdown heading

            // 2. List markers (possibly stacked: "- [x] 12. Title").
            while (true) {
                val m = listMarker.find(s) ?: break
                s = s.substring(m.range.last + 1).trimStart()
            }

            // 3. Link.
            var link: String? = null
            url.find(s)?.let { link = it.value; s = s.removeRange(it.range) }

            // 4. Status words in brackets.
            var status: ReadStatus? = null
            s = bracketed.replace(s) { m ->
                val st = ReadStatus.fromWord(m.groupValues[1])
                if (st != null && status == null) { status = st; "" } else m.value
            }

            // 5. Chapter.
            var chapter: Double? = null
            var total: Int? = null
            chapterRe.find(s)?.let { m ->
                chapter = m.groupValues[1].toDouble()
                total = m.groupValues[2].takeIf { it.isNotEmpty() }?.toInt()
                s = s.removeRange(m.range)
            }

            // 6. Score.
            var score: Double? = null
            labeledScore.find(s)?.let { m ->
                val x = m.groupValues[1].toDouble()
                val y = m.groupValues[2].toDoubleOrNull()
                score = scaleFraction(x, y ?: 10.0)
                s = s.removeRange(m.range)
            }
            if (score == null) emojiScore.find(s)?.let { m ->
                score = m.groupValues[1].toDouble(); s = s.removeRange(m.range)
            }
            if (score == null) stars.find(s)?.let { m ->
                score = starScore(m.value); s = s.removeRange(m.range)
            }
            fraction.findAll(s).toList().forEach { m ->
                val x = m.groupValues[1].toDouble()
                val y = m.groupValues[2].toDouble()
                val asScore = (y <= 10 && x <= y) || (y == 100.0 && x <= 100)
                if (asScore && score == null) {
                    score = scaleFraction(x, y); s = s.replaceFirst(m.value, "")
                } else if (!asScore && chapter == null) {
                    chapter = x; total = y.toInt(); s = s.replaceFirst(m.value, "")
                }
            }
            if (chapter == null) trailingNumber.find(s)?.let { m ->
                chapter = m.groupValues[1].toDouble(); s = s.removeRange(m.range)
            }

            // 7. Alternate titles: parentheses, then separators.
            val alts = ArrayList<String>()
            var typeHint: ComicType? = null
            s = Regex("\\(([^)]*)\\)").replace(s) { m ->
                val inner = m.groupValues[1].trim()
                when {
                    inner.isEmpty() || year.matches(inner) -> ""
                    inner.lowercase() in noiseWords -> { typeHint = typeHint ?: ComicType.fromWord(inner); "" }
                    !inner.any { it.isLetter() } -> ""
                    else -> { alts += inner; "" }
                }
            }
            s = s.replace(Regex("\\[\\s*]"), "")
            val pieces = separators.split(s)
                .map { endJunk.replace(it, "").replace(Regex("\\s{2,}"), " ").trim() }
                .filter { p -> p.any { it.isLetterOrDigit() } }
                .filter { p ->
                    val st = ReadStatus.fromWord(p)
                    if (st != null) { if (status == null) status = st; false } else true
                }

            // 8. Clean up.
            val title = pieces.firstOrNull()?.let(TitleKeys::cleanTitle) ?: return@forEachIndexed
            val allAlts = TitleKeys.dedupe(pieces.drop(1) + alts, title)
            out += draft(title, allAlts, status ?: contextStatus, index + 1) {
                it.copy(
                    chapter = chapter,
                    totalChapters = total,
                    score = normalizeScore(score),
                    link = link,
                    type = contextType ?: typeHint,
                )
            }
        }
        return out
    }

    private fun scaleFraction(x: Double, y: Double): Double = when {
        y == 10.0 -> x
        y <= 0 -> x
        else -> x / y * 10
    }
}
