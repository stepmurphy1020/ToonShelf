package com.splishsplash.toonshelf.online

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.MetaSource
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.importer.ImportDraft
import com.splishsplash.toonshelf.importer.ImportFormat
import com.splishsplash.toonshelf.importer.ParseResult
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Imports your MangaDex library (reading statuses, follows, your ratings and, optionally, the last
 * chapter you read) through a MangaDex personal API client. Your password is only sent to MangaDex's
 * own sign-in server to get a 15-minute token; ToonShelf never stores it. Everything lands in the
 * normal import preview, so nothing is saved until you tap Import.
 */
object MangaDexLibrary {
    class LoginException(message: String) : IOException(message)

    private const val API = "https://api.mangadex.org"
    private const val TOKEN_URL = "https://auth.mangadex.org/realms/mangadex/protocol/openid-connect/token"
    private const val ALL_RATINGS = "&contentRating%5B%5D=safe&contentRating%5B%5D=suggestive&contentRating%5B%5D=erotica&contentRating%5B%5D=pornographic"

    /** Personal client ids look like "personal-client-…". */
    fun looksLikeClientId(s: String?): Boolean = s != null && s.trim().startsWith("personal-client-") && s.trim().length > 20

    // ------------------------------------------------------------------ pure parsing (unit-tested)

    data class Tokens(val access: String, val refresh: String?)

    fun parseTokens(json: String): Tokens {
        val o = JSONObject(json)
        val access = o.optString("access_token").ifEmpty { null } ?: throw LoginException(loginError(o))
        return Tokens(access, o.optString("refresh_token").ifEmpty { null })
    }

    private fun loginError(o: JSONObject): String = when (o.optString("error")) {
        "invalid_grant" -> "MangaDex didn't accept that username and password."
        "invalid_client", "unauthorized_client" -> "MangaDex didn't accept the client ID and secret. Check they're from Settings › API Clients and that the client is approved."
        else -> o.optString("error_description").ifEmpty { "MangaDex sign-in failed." }
    }

    /** {"statuses": {"<manga id>": "reading", …}} */
    fun parseStatuses(json: String): Map<String, ReadStatus> {
        val s = JSONObject(json).optJSONObject("statuses") ?: return emptyMap()
        return s.keys().asSequence().mapNotNull { id -> status(s.optString(id))?.let { id to it } }.toMap()
    }

    fun status(word: String?): ReadStatus? = when (word) {
        "reading", "re_reading" -> ReadStatus.READING
        "completed" -> ReadStatus.COMPLETED
        "on_hold" -> ReadStatus.ON_HOLD
        "dropped" -> ReadStatus.DROPPED
        "plan_to_read" -> ReadStatus.PLAN_TO_READ
        else -> null
    }

    /** {"ratings": {"<manga id>": {"rating": 7}}} — MangaDex rates 1–10, the same scale as ToonShelf. */
    fun parseRatings(json: String): Map<String, Int> {
        val r = JSONObject(json).optJSONObject("ratings") ?: return emptyMap()
        return r.keys().asSequence().mapNotNull { id -> r.optJSONObject(id)?.optInt("rating", 0)?.takeIf { it > 0 }?.let { id to it } }.toMap()
    }

    /** Grouped read markers: {"data": {"<manga id>": ["<chapter id>", …]}}. */
    fun parseReadMarkers(json: String): Map<String, List<String>> {
        val d = JSONObject(json).optJSONObject("data") ?: return emptyMap()
        return d.keys().asSequence().associateWith { id -> d.optJSONArray(id).strings() }
    }

    /** The highest chapter number in a /chapter answer (ordered by chapter, descending). */
    fun parseTopChapter(json: String): Double? = JSONObject(json).optJSONArray("data").let { arr ->
        (0 until (arr?.length() ?: 0)).mapNotNull { i -> arr!!.optJSONObject(i)?.optJSONObject("attributes")?.optString("chapter")?.toDoubleOrNull() }.maxOrNull()
    }

    fun drafts(results: List<OnlineResult>, statuses: Map<String, ReadStatus>, ratings: Map<String, Int>, chapters: Map<String, Double>): List<ImportDraft> =
        results.mapIndexed { i, r ->
            val status = statuses[r.id]
            val comic = OnlineMapping.enrich(Comic(title = r.mainTitle, kind = MediaKind.COMIC, status = status ?: ReadStatus.PLAN_TO_READ), r, now = 0)
                .copy(chapter = chapters[r.id], score = ratings[r.id]?.toDouble(), updatedAt = 0)
            // Followed with no reading status: it's on your list, so "plan to read" stands in.
            ImportDraft(comic, statusSet = status != null, line = i + 1, kindSet = true)
        }

    // ------------------------------------------------------------------ network

    /**
     * Signs in, then reads statuses, follows, missing titles, ratings and (if [withProgress]) the last
     * read chapter of each title. [onProgress] gets a short line to show while it works.
     */
    @Throws(IOException::class)
    fun fetch(clientId: String, secret: String, username: String, password: String, withProgress: Boolean, onProgress: (String) -> Unit): ParseResult {
        onProgress("Signing in to MangaDex…")
        val session = Session(clientId.trim(), secret.trim(), login(clientId.trim(), secret.trim(), username.trim(), password))

        onProgress("Reading your library…")
        val statuses = parseStatuses(session.get("$API/manga/status") ?: "{}")

        val results = LinkedHashMap<String, OnlineResult>()
        var offset = 0
        while (offset < 10_000) {
            val page = session.get("$API/user/follows/manga?limit=100&offset=$offset&includes%5B%5D=cover_art") ?: break
            val parsed = MangaDexSource.parse(page)
            parsed.forEach { results[it.id] = it }
            val total = JSONObject(page).optInt("total", 0)
            onProgress("Reading your follows… ${results.size} of $total")
            offset += 100
            if (parsed.isEmpty() || offset >= total) break
        }
        // Titles with a reading status you don't follow.
        val missing = statuses.keys.filter { it !in results }
        for (chunk in missing.chunked(100)) {
            val ids = chunk.joinToString("") { "&ids%5B%5D=$it" }
            session.get("$API/manga?limit=100&includes%5B%5D=cover_art$ALL_RATINGS$ids")?.let { MangaDexSource.parse(it).forEach { r -> results[r.id] = r } }
            onProgress("Reading your library… ${results.size} titles")
        }

        val ratings = HashMap<String, Int>()
        for (chunk in results.keys.chunked(100)) {
            session.get("$API/rating?" + chunk.joinToString("&") { "manga%5B%5D=$it" })?.let { ratings.putAll(parseRatings(it)) }
        }

        val chapters = HashMap<String, Double>()
        if (withProgress) {
            val read = HashMap<String, List<String>>()
            for (chunk in results.keys.chunked(100)) {
                session.get("$API/manga/read?grouped=true&" + chunk.joinToString("&") { "ids%5B%5D=$it" })?.let { read.putAll(parseReadMarkers(it)) }
            }
            // One call per title with read chapters: the highest-numbered of the chapters you marked read.
            val withMarks = read.filterValues { it.isNotEmpty() }
            for ((n, entry) in withMarks.entries.withIndex()) {
                onProgress("Finding your last chapter… ${n + 1} of ${withMarks.size}")
                val top = entry.value.chunked(100).mapNotNull { ids ->
                    session.get(
                        "$API/chapter?manga=${entry.key}&limit=1&order%5Bchapter%5D=desc$ALL_RATINGS&includeUnavailable=1" +
                            ids.joinToString("") { "&ids%5B%5D=$it" }
                    )?.let(::parseTopChapter)
                }.maxOrNull()
                top?.let { chapters[entry.key] = it }
            }
        }

        val drafts = drafts(results.values.toList(), statuses, ratings, chapters)
        return ParseResult(
            ImportFormat.MANGADEX_ACCOUNT, drafts,
            listOfNotNull(
                "From your MangaDex library: ${drafts.size} titles, ${ratings.size} rated.",
                if (withProgress) "Chapter = the highest chapter you marked read on MangaDex." else null,
            ),
        )
    }

    private fun login(clientId: String, secret: String, username: String, password: String): Tokens =
        parseTokens(postForm(mapOf("grant_type" to "password", "username" to username, "password" to password, "client_id" to clientId, "client_secret" to secret)))

    private fun postForm(fields: Map<String, String>): String {
        val conn = (URL(TOKEN_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("User-Agent", Http.USER_AGENT)
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        }
        try {
            conn.outputStream.use { o -> o.write(fields.entries.joinToString("&") { (k, v) -> "$k=${Http.enc(v)}" }.toByteArray()) }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299 && !body.trim().startsWith("{")) throw IOException("MangaDex sign-in HTTP $code")
            return body
        } finally {
            conn.disconnect()
        }
    }

    /** Access tokens last 15 minutes; refreshed after 12 so a long progress pass doesn't fail half way. */
    private class Session(val clientId: String, val secret: String, var tokens: Tokens) {
        private var issued = System.currentTimeMillis()
        private var last = 0L

        fun get(url: String): String? {
            if (System.currentTimeMillis() - issued > 12 * 60_000) refresh()
            // MangaDex allows about 5 requests a second; stay well under it.
            val wait = last + 300 - System.currentTimeMillis()
            if (wait > 0) Thread.sleep(wait)
            last = System.currentTimeMillis()
            return try {
                Http.request(MetaSource.MANGADEX, url, headers = mapOf("Authorization" to "Bearer ${tokens.access}"))
            } catch (e: KeyRejectedException) {
                refresh()
                Http.request(MetaSource.MANGADEX, url, headers = mapOf("Authorization" to "Bearer ${tokens.access}"))
            }
        }

        private fun refresh() {
            val r = tokens.refresh ?: throw LoginException("MangaDex sign-in expired. Try again.")
            val t = parseTokens(postForm(mapOf("grant_type" to "refresh_token", "refresh_token" to r, "client_id" to clientId, "client_secret" to secret)))
            tokens = Tokens(t.access, t.refresh ?: r)
            issued = System.currentTimeMillis()
        }
    }

    private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).ifEmpty { null } }
}
