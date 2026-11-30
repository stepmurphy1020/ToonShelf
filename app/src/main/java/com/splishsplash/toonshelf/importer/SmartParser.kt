package com.splishsplash.toonshelf.importer

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.Genres
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.TitleKeys
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.util.zip.GZIPInputStream

/** Detects the format of pasted text or a file and parses it into drafts. Nothing is saved here. */
object SmartParser {

    /** Decodes file bytes as UTF-8, gunzipping first when the gzip magic bytes 1F 8B are present. */
    fun decode(bytes: ByteArray): String {
        val raw = if (bytes.size >= 2 && bytes[0] == 0x1F.toByte() && bytes[1] == 0x8B.toByte()) {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
        } else bytes
        return String(raw, Charsets.UTF_8).removePrefix("﻿")
    }

    fun parse(input: String): ParseResult {
        val text = input.replace("\r\n", "\n").replace('\r', '\n').removePrefix("﻿")
        val trimmed = text.trimStart()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            runCatching { return parseJson(trimmed) }
        }
        if (text.contains("<myanimelist", ignoreCase = true) || text.contains("<manga>", ignoreCase = true) ||
            text.contains("<anime>", ignoreCase = true)
        ) {
            return parseMal(text)
        }
        if (NotesListParser.looksLikeNotesList(text)) {
            return ParseResult(ImportFormat.NOTES_LIST, NotesListParser.toDrafts(text))
        }
        parseTable(text)?.let { return it }
        return ParseResult(ImportFormat.PLAIN_TEXT, PlainTextParser.parse(text))
    }

    // ---------------------------------------------------------------- field names

    enum class Field { TITLE, ALT, CHAPTER, TOTAL, MINUTES, SCORE, STATUS, REVIEW, COVER, COVER_URL, GENRES, LINK, TYPE, KIND, ANILIST, MANGADEX, MANGAUPDATES, KITSU, MAL, TMDB, TVMAZE, EXTRA, ADDED, UPDATED, STARTED, COMPLETED }

    private val fieldNames: Map<String, Field> = buildMap {
        fun put(f: Field, vararg names: String) = names.forEach { put(normKey(it), f) }
        put(Field.TITLE, "title", "name", "series", "manhwa", "manga", "manhua", "comic", "webtoon", "main title",
            "english title", "manga_title", "series_title")
        put(Field.ALT, "alt", "alts", "alternate title", "alternate titles", "alternative title", "alternative titles",
            "aka", "other titles", "other names", "synonyms", "romaji", "native", "korean title", "original title",
            "alt titles", "altTitles")
        put(Field.CHAPTER, "chapter", "ch", "progress", "last read", "last chapter", "current chapter", "chapters read",
            "episode", "ep", "my_read_chapters")
        put(Field.TOTAL, "total", "total chapters", "series chapters", "latest chapter", "out of", "totalChapters")
        put(Field.MINUTES, "episodeMinutes", "episode length", "episode minutes", "duration", "runtime")
        put(Field.SCORE, "score", "rating", "my score", "stars", "grade")
        put(Field.STATUS, "status", "my status", "reading status", "state", "list")
        put(Field.REVIEW, "review", "notes", "note", "comment", "comments", "thoughts")
        put(Field.COVER, "cover", "image", "thumbnail", "poster", "coverUri")
        put(Field.COVER_URL, "coverUrl", "cover url", "image url", "poster url")
        put(Field.GENRES, "genres", "genre", "tags", "categories")
        put(Field.LINK, "link", "url", "read link", "source", "site")
        put(Field.TYPE, "type", "format", "kind", "origin", "country")
        put(Field.ANILIST, "anilistId", "anilist id", "anilist")
        put(Field.MANGADEX, "mangadexId", "mangadex id", "mangadex")
        put(Field.MANGAUPDATES, "mangaUpdatesId", "mangaupdates id", "mangaupdates", "mu id")
        put(Field.KITSU, "kitsuId", "kitsu id", "kitsu")
        put(Field.MAL, "malId", "mal id", "myanimelist id", "series_mangadb_id")
        put(Field.TMDB, "tmdbId", "tmdb id", "tmdb")
        put(Field.TVMAZE, "tvmazeId", "tvmaze id", "tvmaze")
        put(Field.KIND, "kind", "media", "media kind")
        put(Field.EXTRA, "extraChapters", "extra chapters", "extras")
        put(Field.ADDED, "addedAt", "added", "date added")
        put(Field.UPDATED, "updatedAt", "updated", "last updated")
        put(Field.STARTED, "startedAt", "date started", "start date", "started on")
        put(Field.COMPLETED, "completedAt", "date completed", "finish date", "finished on", "completed on")
    }

    private fun normKey(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    fun fieldFor(name: String): Field? = fieldNames[normKey(name)]

    // ---------------------------------------------------------------- shared cell parsing

    /** A record keyed by field, built from a JSON object or a table row. */
    private class Record {
        val values = LinkedHashMap<Field, MutableList<String>>()
        /** Alternate titles that came as a JSON array: already one per item, never split. */
        val exactAlts = ArrayList<String>()
        val exactGenres = ArrayList<String>()
        fun add(f: Field, v: String?) {
            val t = v?.trim().orEmpty()
            if (t.isNotEmpty()) values.getOrPut(f) { mutableListOf() } += t
        }
        fun first(f: Field) = values[f]?.firstOrNull()
    }

    private class ScoreCell(val value: Double, val plainNumber: Boolean)

    private fun splitAlts(cell: String): List<String> {
        val parts = if (Regex("[|;\\n]").containsMatchIn(cell)) cell.split(Regex("[|;\\n]")) else cell.split(", ")
        return parts.map { it.trim() }.filter { it.isNotEmpty() }
    }

    private val numberRe = Regex("\\d+(?:\\.\\d+)?")
    private val progressRe = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:/|of)\\s*(\\d+)", RegexOption.IGNORE_CASE)

    private fun parseScoreCell(cell: String): ScoreCell? {
        val s = cell.trim()
        if (s.any { it in NotesListParser.SUPERSCRIPTS }) {
            Regex("[${NotesListParser.SUPERSCRIPTS}.]+").findAll(s).lastOrNull()?.let {
                return ScoreCell(NotesListParser.superToDouble(it.value), false)
            }
        }
        PlainTextParser.starScore(s)?.let { return ScoreCell(it, false) }
        progressRe.find(s)?.let { m ->
            val x = m.groupValues[1].toDouble(); val y = m.groupValues[2].toDouble()
            if (y > 0) return ScoreCell(x / y * 10, false)
        }
        return numberRe.find(s)?.value?.toDoubleOrNull()?.let { ScoreCell(it, true) }
    }

    /** Builds a draft from a record; returns null when it has no title. */
    private fun recordToDraft(r: Record, line: Int, scoreCell: ScoreCell?): ImportDraft? {
        val title = r.first(Field.TITLE)?.let(TitleKeys::cleanTitle)?.takeIf { it.isNotEmpty() } ?: return null
        var chapter: Double? = null
        var total: Int? = null
        r.first(Field.CHAPTER)?.let { cell ->
            val p = progressRe.find(cell)
            if (p != null) { chapter = p.groupValues[1].toDouble(); total = p.groupValues[2].toInt() }
            else chapter = numberRe.find(cell)?.value?.toDouble()
        }
        r.first(Field.TOTAL)?.let { cell -> numberRe.find(cell)?.value?.toDouble()?.toInt()?.let { total = it } }
        val status = r.first(Field.STATUS)?.let { ReadStatus.fromWord(it) }
        val alts = r.exactAlts + r.values[Field.ALT].orEmpty().flatMap(::splitAlts)
        return draft(title, TitleKeys.dedupe(alts, title), status, line, kindSet = r.first(Field.KIND) != null) { c ->
            c.copy(
                chapter = chapter,
                totalChapters = total,
                score = normalizeScore(scoreCell?.value),
                review = r.values[Field.REVIEW].orEmpty().joinToString("\n\n"),
                coverUri = r.first(Field.COVER) ?: r.first(Field.COVER_URL),
                coverUrl = r.first(Field.COVER_URL) ?: r.first(Field.COVER)?.takeIf { u -> u.startsWith("http") },
                genres = Genres.tidy(r.exactGenres + r.values[Field.GENRES].orEmpty().flatMap { g -> g.split(Regex("[,;|/]")) }),
                link = r.first(Field.LINK),
                type = r.first(Field.TYPE)?.let { ComicType.fromWord(it) },
                anilistId = r.first(Field.ANILIST)?.toDoubleOrNull()?.toInt(),
                mangadexId = r.first(Field.MANGADEX),
                mangaUpdatesId = r.first(Field.MANGAUPDATES)?.toDoubleOrNull()?.toLong(),
                kitsuId = r.first(Field.KITSU),
                malId = r.first(Field.MAL)?.toDoubleOrNull()?.toInt(),
                episodeMinutes = r.first(Field.MINUTES)?.let { numberRe.find(it)?.value?.toDoubleOrNull()?.toInt() }?.takeIf { it > 0 },
                tmdbId = r.first(Field.TMDB)?.toDoubleOrNull()?.toInt(),
                tvmazeId = r.first(Field.TVMAZE)?.toDoubleOrNull()?.toInt(),
                kind = MediaKind.fromName(r.first(Field.KIND)?.uppercase()),
                extraChapters = r.first(Field.EXTRA)?.toDoubleOrNull()?.toInt() ?: 0,
                addedAt = r.first(Field.ADDED)?.toLongOrNull() ?: 0,
                updatedAt = r.first(Field.UPDATED)?.toLongOrNull() ?: 0,
                startedAt = r.first(Field.STARTED)?.toLongOrNull()?.takeIf { it > 0 },
                completedAt = r.first(Field.COMPLETED)?.toLongOrNull()?.takeIf { it > 0 },
            )
        }
    }

    /** Doubles plain-number scores when 5+ of them exist and none exceed 5. */
    private fun buildWithScaleCheck(
        rows: List<Pair<Record, Int>>,
        allowScaleCheck: Boolean,
        notes: MutableList<String>,
    ): List<ImportDraft> {
        val cells = rows.map { (r, _) -> r.first(Field.SCORE)?.let(::parseScoreCell) }
        val plain = cells.filterNotNull().filter { it.plainNumber }.map { it.value }
        val fivePoint = allowScaleCheck && plain.size >= 5 && plain.all { it <= 5.0 }
        if (fivePoint) notes += "Scores looked like a 5-point scale and were doubled."
        return rows.mapIndexedNotNull { i, (r, line) ->
            val cell = cells[i]?.let { if (fivePoint && it.plainNumber) ScoreCell(it.value * 2, true) else it }
            recordToDraft(r, line, cell)
        }
    }

    // ---------------------------------------------------------------- JSON

    private fun parseJson(text: String): ParseResult {
        val root = JSONTokener(text).nextValue()
        var isBackup = false
        val array: JSONArray = when (root) {
            is JSONArray -> root
            is JSONObject -> {
                isBackup = root.optString("app") == "ToonShelf"
                val key = root.keys().asSequence().firstOrNull {
                    it.lowercase() in setOf("comics", "entries", "items", "list", "data") && root.opt(it) is JSONArray
                } ?: throw IllegalArgumentException("No list in JSON")
                root.getJSONArray(key)
            }
            else -> throw IllegalArgumentException("Not JSON")
        }
        val rows = ArrayList<Pair<Record, Int>>()
        for (i in 0 until array.length()) {
            val item = array.opt(i)
            val r = Record()
            when (item) {
                is String -> r.add(Field.TITLE, item)
                is JSONObject -> item.keys().forEach { k ->
                    val f = fieldFor(k) ?: return@forEach
                    when (val v = item.opt(k)) {
                        is JSONArray -> for (j in 0 until v.length()) {
                            val s = v.opt(j)?.toString()?.trim().orEmpty()
                            if (s.isEmpty()) continue
                            when (f) {
                                Field.ALT -> r.exactAlts += s
                                Field.GENRES -> r.exactGenres += s
                                else -> r.add(f, s)
                            }
                        }
                        null, JSONObject.NULL -> Unit
                        is JSONObject -> Unit
                        else -> r.add(f, v.toString())
                    }
                }
            }
            rows += r to (i + 1)
        }
        val notes = mutableListOf<String>()
        if (isBackup && (root as? JSONObject)?.optString("type") == "shelf") {
            val who = root.optJSONObject("owner")?.optString("name")?.ifEmpty { null } ?: "A friend"
            notes += "This is $who's shared shelf. To just look at it, open it from the Friends tab instead; importing copies it into your shelf."
        } else if (isBackup) notes += "ToonShelf backup file."
        val drafts = buildWithScaleCheck(rows, allowScaleCheck = !isBackup, notes)
        return ParseResult(ImportFormat.JSON, drafts, notes)
    }

    // ---------------------------------------------------------------- MyAnimeList XML

    private val mangaBlock = Regex("<manga>(.*?)</manga>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val animeBlock = Regex("<anime>(.*?)</anime>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

    private fun tag(block: String, name: String): String? {
        val m = Regex("<$name>(.*?)</$name>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).find(block)
            ?: return null
        var v = m.groupValues[1].trim()
        val cdata = Regex("^<!\\[CDATA\\[(.*)]]>$", RegexOption.DOT_MATCHES_ALL).find(v)
        v = if (cdata != null) cdata.groupValues[1] else decodeEntities(v)
        return v.trim().ifEmpty { null }
    }

    private fun decodeEntities(s: String): String =
        Regex("&(#x[0-9a-fA-F]+|#\\d+|amp|lt|gt|quot|apos);").replace(s) { m ->
            when (val e = m.groupValues[1]) {
                "amp" -> "&"; "lt" -> "<"; "gt" -> ">"; "quot" -> "\""; "apos" -> "'"
                else -> {
                    val code = if (e.startsWith("#x")) e.substring(2).toInt(16) else e.substring(1).toInt()
                    String(Character.toChars(code))
                }
            }
        }

    private fun parseMal(text: String): ParseResult {
        val drafts = mangaBlock.findAll(text).mapIndexedNotNull { i, m ->
            val b = m.groupValues[1]
            val title = (tag(b, "manga_title") ?: tag(b, "series_title"))?.let(TitleKeys::cleanTitle) ?: return@mapIndexedNotNull null
            val read = tag(b, "my_read_chapters")?.toDoubleOrNull()?.takeIf { it > 0 }
            val total = (tag(b, "manga_chapters") ?: tag(b, "series_chapters"))?.toIntOrNull()?.takeIf { it > 0 }
            val score = tag(b, "my_score")?.toDoubleOrNull()?.takeIf { it > 0 }
            val status = tag(b, "my_status")?.let { ReadStatus.fromWord(it) }
            val malId = tag(b, "manga_mangadb_id")?.toIntOrNull() ?: tag(b, "series_mangadb_id")?.toIntOrNull()
            draft(title, status = status, line = i + 1) {
                it.copy(
                    chapter = read,
                    totalChapters = total,
                    score = normalizeScore(score),
                    review = tag(b, "my_comments").orEmpty(),
                    type = tag(b, "series_type")?.let { t -> ComicType.fromWord(t) },
                    malId = malId?.takeIf { id -> id > 0 },
                )
            }
        }.toList()
        // An anime list export: episodes go in the progress field, every row is anime.
        val anime = animeBlock.findAll(text).mapIndexedNotNull { i, m ->
            val b = m.groupValues[1]
            val title = tag(b, "series_title")?.let(TitleKeys::cleanTitle) ?: return@mapIndexedNotNull null
            val status = tag(b, "my_status")?.let { ReadStatus.fromWord(it) }
            ImportDraft(
                draft(title, status = status, line = i + 1) {
                    it.copy(
                        kind = MediaKind.ANIME,
                        chapter = tag(b, "my_watched_episodes")?.toDoubleOrNull()?.takeIf { e -> e > 0 },
                        totalChapters = tag(b, "series_episodes")?.toIntOrNull()?.takeIf { e -> e > 0 },
                        score = normalizeScore(tag(b, "my_score")?.toDoubleOrNull()?.takeIf { s -> s > 0 }),
                        review = tag(b, "my_comments").orEmpty(),
                        malId = tag(b, "series_animedb_id")?.toIntOrNull()?.takeIf { id -> id > 0 },
                    )
                }.comic,
                statusSet = status != null, line = i + 1, kindSet = true,
            )
        }.toList()
        return ParseResult(ImportFormat.MAL_XML, drafts.map { it.copy(kindSet = true) } + anime)
    }

    // ---------------------------------------------------------------- CSV / TSV / ; / Markdown

    private fun parseTable(text: String): ParseResult? {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return null
        var best: Pair<Char, List<String>>? = null
        for (d in listOf(',', '\t', ';', '|')) {
            if (!firstLine.contains(d)) continue
            val cells = splitRow(firstLine, d)
            if (cells.size < 2 || cells.none { fieldFor(it) == Field.TITLE }) continue
            if (best == null || cells.size > best.second.size) best = d to cells
        }
        val (delim, header) = best ?: return null
        val fields = header.map { fieldFor(it) }
        val rows = ArrayList<Pair<Record, Int>>()
        val records = readRows(text, delim)
        records.drop(1).forEach { (cells, line) ->
            if (cells.all { it.isBlank() }) return@forEach
            if (cells.all { it.trim().matches(Regex(":?-{2,}:?")) || it.isBlank() }) return@forEach
            val r = Record()
            cells.forEachIndexed { i, c -> fields.getOrNull(i)?.let { r.add(it, c) } }
            rows += r to line
        }
        val notes = mutableListOf<String>()
        val drafts = buildWithScaleCheck(rows, allowScaleCheck = true, notes)
        return ParseResult(ImportFormat.TABLE, drafts, notes)
    }

    private fun splitRow(line: String, d: Char): List<String> = readRows(line, d).firstOrNull()?.first.orEmpty()

    /** Splits rows with quote handling (quoted fields may hold the delimiter, quotes and new lines). */
    private fun readRows(text: String, d: Char): List<Pair<List<String>, Int>> {
        val out = ArrayList<Pair<List<String>, Int>>()
        var cells = ArrayList<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var line = 1
        var rowLine = 1
        var i = 0
        fun endRow() {
            cells += cell.toString(); cell.clear()
            var row: List<String> = cells.map { it.trim() }
            if (d == '|') {
                if (row.firstOrNull()?.isEmpty() == true) row = row.drop(1)
                if (row.lastOrNull()?.isEmpty() == true) row = row.dropLast(1)
            }
            out += row to rowLine
            cells = ArrayList()
        }
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes && c == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                c == '"' && (inQuotes || cell.isBlank()) -> { inQuotes = !inQuotes; if (inQuotes) cell.clear() }
                !inQuotes && c == d -> { cells += cell.toString(); cell.clear() }
                !inQuotes && c == '\n' -> { endRow(); line++; rowLine = line }
                else -> { if (c == '\n') line++; cell.append(c) }
            }
            i++
        }
        if (cell.isNotEmpty() || cells.isNotEmpty()) endRow()
        return out
    }
}

/** Converts a draft into a shelf entry, applying the default status when the source had none. */
fun ImportDraft.toComic(defaultStatus: ReadStatus, now: Long): Comic = comic.copy(
    id = 0,
    status = if (statusSet) comic.status else defaultStatus,
    addedAt = comic.addedAt.takeIf { it > 0 } ?: now,
    updatedAt = now,
)
