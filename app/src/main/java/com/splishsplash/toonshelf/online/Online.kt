package com.splishsplash.toonshelf.online

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.Genres
import com.splishsplash.toonshelf.data.idOn
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.MetaSource
import com.splishsplash.toonshelf.data.TitleKeys
import com.splishsplash.toonshelf.data.withId
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** One search result, the same shape whichever source it came from. */
data class OnlineResult(
    val source: MetaSource,
    val id: String,
    val mainTitle: String,
    /** Every other title the source knows, deduplicated by key, without [mainTitle]. */
    val altTitles: List<String>,
    val coverUrl: String?,
    /** Known total chapters; null while ongoing or unknown. */
    val chapters: Int?,
    val type: ComicType,
    val year: Int?,
    val siteUrl: String?,
    val kind: MediaKind = MediaKind.COMIC,
    val genres: List<String> = emptyList(),
    /** Minutes per episode, or a movie's runtime. */
    val episodeMinutes: Int? = null,
) {
    fun keys(): Set<String> = TitleKeys.keys(mainTitle, altTitles)

    companion object {
        /** Builds a result, picking the main title and deduplicating alternates. */
        fun of(
            source: MetaSource, id: String, titles: List<String?>, coverUrl: String?, chapters: Int?,
            type: ComicType, year: Int?, siteUrl: String?, kind: MediaKind = MediaKind.COMIC,
            genres: List<String> = emptyList(),
            episodeMinutes: Int? = null,
        ): OnlineResult? {
            val clean = titles.mapNotNull { it?.trim()?.ifEmpty { null } }
            val main = clean.firstOrNull() ?: return null
            return OnlineResult(source, id, main, TitleKeys.dedupe(clean.drop(1), main), coverUrl, chapters?.takeIf { it > 0 }, type, year, siteUrl, kind, Genres.tidy(genres), episodeMinutes?.takeIf { it in 1..600 })
        }
    }
}

/** A metadata site. Implementations are blocking; callers run them on Dispatchers.IO. */
interface MetadataSource {
    val source: MetaSource

    /** Minimum gap between two requests to this site, so we stay well inside its limits. */
    val minIntervalMs: Long

    @Throws(IOException::class)
    fun search(text: String, kind: MediaKind): List<OnlineResult>

    /** Fills in what a search result lacks (MangaUpdates needs a second call for alternate names). */
    @Throws(IOException::class)
    fun details(result: OnlineResult): OnlineResult = result
}

/** The site refused our key (TMDB / MyAnimeList): Settings shows it so you can fix it. */
class KeyRejectedException(val source: MetaSource, val invalidKey: Boolean = true) : IOException("${source.label} rejected the key")

class RateLimitedException(val source: MetaSource, val retryAfterSeconds: Int) : IOException("${source.label} is rate limiting")

/** Shared HTTP for every source: identifies the app with a real User-Agent, as MangaDex requires. */
object Http {
    const val USER_AGENT = "ToonShelf/1.0 (Android; personal reading log)"

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    /** Returns the body, null on 404, throws [RateLimitedException] on 429, [KeyRejectedException] on 401 and IOException otherwise. */
    @Throws(IOException::class)
    fun request(
        source: MetaSource,
        url: String,
        method: String = "GET",
        body: String? = null,
        headers: Map<String, String> = emptyMap(),
    ): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }
        try {
            body?.let { b -> conn.outputStream.use { it.write(b.toByteArray(Charsets.UTF_8)) } }
            val code = conn.responseCode
            if (code == 429) throw RateLimitedException(source, conn.getHeaderField("Retry-After")?.toIntOrNull() ?: 60)
            if (code == 404) return null
            if (code !in 200..299) {
                val err = runCatching { conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } }.getOrNull().orEmpty()
                // MyAnimeList answers a wrong Client ID with 400 "Invalid client id"; 401 means a bad key elsewhere.
                if (code == 401 || err.contains("invalid client id", ignoreCase = true) || err.contains("invalid api key", ignoreCase = true)) {
                    throw KeyRejectedException(source, invalidKey = true)
                }
                if (code == 403) throw KeyRejectedException(source, invalidKey = false)
                throw IOException("${source.label} HTTP $code")
            }
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** The server answered with an error of its own (5xx): it's having trouble, your connection is fine. */
    class ServerTroubleException(val label: String, val code: Int) : IOException("$label HTTP $code")

    /** A short line for the person: the server's having trouble, or the phone can't get online. */
    fun explain(e: Throwable, what: String = "the card database"): String = when (e) {
        is ServerTroubleException -> "${e.label} is having trouble right now (error ${e.code}). Try again in a moment."
        is java.net.UnknownHostException, is java.net.ConnectException, is java.net.NoRouteToHostException -> "No connection. Check you're online and try again."
        is java.net.SocketTimeoutException -> "${what.replaceFirstChar { it.uppercase() }} took too long to answer. Try again in a moment."
        else -> "Couldn't reach $what (${e.message ?: "unknown error"})."
    }

    /**
     * Plain GET/POST for the card databases: the body, or null on 404 and on "no results" 400s
     * (YGOPRODeck answers an empty search with 400). A server error (5xx) or a timeout is tried up to
     * three times with short pauses, since these free APIs hiccup; then it throws.
     */
    @Throws(IOException::class)
    fun fetch(label: String, url: String, method: String = "GET", body: String? = null, headers: Map<String, String> = emptyMap()): String? {
        var last: IOException? = null
        for (attempt in 0 until 3) {
            if (attempt > 0) Thread.sleep(700L * attempt)
            try {
                return fetchOnce(label, url, method, body, headers)
            } catch (e: ServerTroubleException) {
                last = e
            } catch (e: java.net.SocketTimeoutException) {
                last = e
            }
        }
        throw last ?: IOException("$label failed")
    }

    private fun fetchOnce(label: String, url: String, method: String, body: String?, headers: Map<String, String>): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }
        try {
            body?.let { b -> conn.outputStream.use { it.write(b.toByteArray(Charsets.UTF_8)) } }
            val code = conn.responseCode
            if (code == 404) return null
            if (code == 400) {
                val err = runCatching { conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } }.getOrNull().orEmpty()
                if (err.contains("no card", ignoreCase = true) || err.contains("not found", ignoreCase = true)) return null
            }
            if (code >= 500) throw ServerTroubleException(label, code)
            if (code !in 200..299) throw IOException("$label HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

object OnlineMapping {
    /** Exact match: one of the result's normalized titles equals one of the entry's keys. */
    fun isExactMatch(comic: Comic, result: OnlineResult): Boolean = result.keys().any { it in TitleKeys.keys(comic) }

    /**
     * Background enrichment: fills alternates, cover, total, type and the source id, never
     * touching title, status, chapter, score or review.
     */
    fun enrich(comic: Comic, r: OnlineResult, coverUri: String? = r.coverUrl, now: Long = System.currentTimeMillis()): Comic =
        comic.copy(
            altTitles = TitleKeys.dedupe(comic.altTitles + r.mainTitle + r.altTitles, comic.title),
            coverUri = comic.coverUri ?: coverUri,
            coverUrl = comic.coverUrl ?: r.coverUrl,
            genres = comic.genres.ifEmpty { r.genres },
            episodeMinutes = comic.episodeMinutes ?: r.episodeMinutes,
            totalChapters = r.chapters ?: comic.totalChapters,
            type = comic.type ?: r.comicType(),
            updatedAt = now,
        ).withId(r.source, r.id)

    /** Comic types only mean something for comics. */
    private fun OnlineResult.comicType(): ComicType? = if (kind == MediaKind.COMIC) type.takeIf { it != ComicType.OTHER } else null

    /**
     * Picking a result (Add/Edit or accepting a suggestion): the source's title becomes the main
     * title and the typed one stays as an alternate; cover, total and link are kept unless empty.
     */
    fun adopt(comic: Comic, r: OnlineResult, coverUri: String? = r.coverUrl, now: Long = System.currentTimeMillis()): Comic {
        val main = r.mainTitle
        val typed = listOf(comic.title).filter { it.isNotBlank() }
        return comic.copy(
            title = main,
            altTitles = TitleKeys.dedupe(typed + comic.altTitles + r.altTitles, main),
            coverUri = comic.coverUri ?: coverUri,
            coverUrl = comic.coverUrl ?: r.coverUrl,
            genres = comic.genres.ifEmpty { r.genres },
            episodeMinutes = comic.episodeMinutes ?: r.episodeMinutes,
            totalChapters = comic.totalChapters ?: r.chapters,
            type = comic.type ?: r.comicType(),
            updatedAt = now,
        ).withId(r.source, r.id)
    }

    /**
     * Genres only, for entries already linked: fills genres and the online cover link, nothing
     * else, and links the source if it wasn't yet.
     */
    fun addGenres(comic: Comic, r: OnlineResult, now: Long = System.currentTimeMillis()): Comic =
        comic.copy(
            genres = comic.genres.ifEmpty { r.genres },
            coverUrl = comic.coverUrl ?: r.coverUrl,
            episodeMinutes = comic.episodeMinutes ?: r.episodeMinutes,
            updatedAt = now,
        ).let { if (it.idOn(r.source) == null) it.withId(r.source, r.id) else it }

    /** 1 − edit distance ÷ longer length, best over the result's keys. */
    fun similarity(comic: Comic, r: OnlineResult): Double {
        val mine = TitleKeys.keys(comic)
        return r.keys().maxOfOrNull { theirs -> mine.maxOfOrNull { similarity(it, theirs) } ?: 0.0 } ?: 0.0
    }

    fun similarity(a: String, b: String): Double {
        val longer = maxOf(a.length, b.length)
        if (longer == 0) return 1.0
        return 1.0 - levenshtein(a, b).toDouble() / longer
    }

    private fun levenshtein(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }
}
