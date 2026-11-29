package com.splishsplash.toonshelf.online

import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.MetaSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.toList
import java.io.IOException

/** What one source returned for a search: results, or the error that stopped it. */
data class SourceResults(val source: MetaSource, val results: List<OnlineResult>, val error: IOException? = null)

/**
 * All metadata sites behind one door. Each site gets its own pacing (one request per
 * [MetadataSource.minIntervalMs]) so a slow or strict site never holds up the others.
 */
class OnlineLookup(
    private val sources: List<MetadataSource>,
    /** The sources you have switched on, in lookup order. */
    private val enabled: () -> List<MetaSource>,
) {
    private class Pace { val mutex = Mutex(); var last = 0L }
    private val pacing = sources.associate { it.source to Pace() }

    /** Switched-on sources in lookup order, optionally only those that cover [kind]. */
    fun activeSources(kind: MediaKind? = null): List<MetadataSource> {
        val on = enabled().filter { kind == null || kind in it.kinds }
        return on.mapNotNull { s -> sources.firstOrNull { it.source == s } }
    }

    private suspend fun <T> paced(src: MetadataSource, block: () -> T): T {
        val p = pacing.getValue(src.source)
        return p.mutex.withLock {
            val wait = p.last + src.minIntervalMs - System.currentTimeMillis()
            if (wait > 0) delay(wait)
            try {
                withContext(Dispatchers.IO) { block() }
            } finally {
                p.last = System.currentTimeMillis()
            }
        }
    }

    /** Searches one source; on HTTP 429 waits for Retry-After and tries once more. */
    suspend fun search(src: MetadataSource, text: String, kind: MediaKind): List<OnlineResult> = try {
        paced(src) { src.search(text, kind) }
    } catch (e: RateLimitedException) {
        delay(e.retryAfterSeconds * 1000L)
        paced(src) { src.search(text, kind) }
    }

    suspend fun details(r: OnlineResult): OnlineResult {
        val src = sources.firstOrNull { it.source == r.source } ?: return r
        return runCatching { paced(src) { src.details(r) } }.getOrDefault(r)
    }

    /** The Find online sheet: every active source at once, each reported separately. */
    suspend fun searchAll(text: String, kind: MediaKind): List<SourceResults> = searchEach(text, kind).toList()

    private class Cached(val at: Long, val results: SourceResults)
    private val recent = java.util.concurrent.ConcurrentHashMap<String, Cached>()

    /**
     * Every active source at once, each one's answer emitted the moment it arrives, so a slow
     * site never holds back the fast ones. A source that takes longer than [SEARCH_TIMEOUT_MS]
     * is reported as failed, a 429 isn't waited out, and answers are reused for ten minutes.
     */
    fun searchEach(text: String, kind: MediaKind): Flow<SourceResults> = channelFlow {
        val q = text.trim().lowercase()
        for (src in activeSources(kind)) launch {
            val key = "${src.source.name}|${kind.name}|$q"
            val hit = recent[key]?.takeIf { System.currentTimeMillis() - it.at < CACHE_MS }
            if (hit != null) { send(hit.results); return@launch }
            val r = try {
                val found = withTimeoutOrNull(SEARCH_TIMEOUT_MS) { paced(src) { src.search(text, kind) } }
                if (found == null) SourceResults(src.source, emptyList(), java.net.SocketTimeoutException("${src.source.label} took too long"))
                else SourceResults(src.source, found).also { recent[key] = Cached(System.currentTimeMillis(), it) }
            } catch (e: IOException) {
                SourceResults(src.source, emptyList(), e)
            }
            send(r)
        }
    }

    private companion object {
        const val SEARCH_TIMEOUT_MS = 9_000L
        const val CACHE_MS = 10 * 60_000L
    }
}
