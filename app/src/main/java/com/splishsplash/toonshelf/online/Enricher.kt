package com.splishsplash.toonshelf.online

import com.splishsplash.toonshelf.data.outOf
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.ComicRepository
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.idOn
import com.splishsplash.toonshelf.data.idsConflict
import com.splishsplash.toonshelf.data.isLinkedOnline
import com.splishsplash.toonshelf.data.needsGenres
import com.splishsplash.toonshelf.data.sourceIds
import com.splishsplash.toonshelf.data.needsLookup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException

data class EnrichProgress(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val matched: Int = 0,
    val message: String? = null,
)

data class Suggestion(val comicId: Long, val typedTitle: String, val result: OnlineResult, val similarity: Double)

/**
 * Background lookup, run in the application scope so it outlives the Import screen. For each
 * entry it tries the active sources in order (MangaDex first) and stops at the first exact
 * title match; near misses from any source become suggestions you confirm.
 */
class Enricher(
    private val repo: ComicRepository,
    private val lookup: OnlineLookup,
    private val scope: CoroutineScope,
) {
    private val _progress = MutableStateFlow(EnrichProgress())
    val progress: StateFlow<EnrichProgress> = _progress.asStateFlow()

    private val _suggestions = MutableStateFlow<List<Suggestion>>(emptyList())
    val suggestions: StateFlow<List<Suggestion>> = _suggestions.asStateFlow()

    private val _notFound = MutableStateFlow<List<Long>>(emptyList())
    val notFound: StateFlow<List<Long>> = _notFound.asStateFlow()

    private var job: Job? = null
    private val queue = ArrayDeque<Long>()

    /** Rough time for [count] entries: every entry asks the first source; misses ask the rest. */
    fun estimateMinutes(count: Int, kind: MediaKind? = null): IntRange {
        val intervals = lookup.activeSources(kind).map { it.minIntervalMs }
        val low = count * (intervals.firstOrNull() ?: 1_000L) / 60_000.0
        val high = count * intervals.sum().coerceAtLeast(1_000L) / 60_000.0
        return maxOf(1, Math.round(low).toInt())..maxOf(1, Math.round(high).toInt())
    }

    fun start(ids: List<Long>) {
        synchronized(queue) { ids.filter { it !in queue }.forEach(queue::addLast) }
        _progress.update { p ->
            if (p.running) p.copy(total = p.total + ids.size) else EnrichProgress(running = true, total = ids.size)
        }
        if (job?.isActive == true) return
        job = scope.launch { runQueue() }
    }

    fun stop() {
        job?.cancel()
        synchronized(queue) { queue.clear() }
        _progress.update { it.copy(running = false, message = "Stopped") }
    }

    fun dismissMessage() = _progress.update { if (it.running) it else EnrichProgress() }

    private suspend fun runQueue() {
        if (lookup.activeSources().isEmpty()) {
            synchronized(queue) { queue.clear() }
            _progress.update { it.copy(running = false, message = "No online sources are switched on (Settings)") }
            return
        }
        while (scope.isActive) {
            val id = synchronized(queue) { queue.removeFirstOrNull() } ?: break
            val comic = repo.get(id)
            if (comic == null || (!comic.needsLookup() && !comic.needsGenres() && !needsCount(comic))) {
                _progress.update { it.copy(done = it.done + 1) }
                continue
            }
            val outcome = if (comic.needsLookup() || comic.needsGenres()) lookUp(comic) else Outcome.MATCHED
            // Then its chapter count, when it has none (most ongoing manhwa).
            if (outcome != Outcome.OFFLINE) runCatching { chapterCount(id) }
            if (outcome == Outcome.OFFLINE) {
                synchronized(queue) { queue.clear() }
                _progress.update { it.copy(running = false, message = "Stopped — no connection") }
                return
            }
            _progress.update { it.copy(done = it.done + 1, matched = it.matched + if (outcome == Outcome.MATCHED) 1 else 0) }
        }
        _progress.update { it.copy(running = false, message = "Done · ${it.matched} of ${it.total} matched") }
    }

    private enum class Outcome { MATCHED, UNMATCHED, OFFLINE }

    /** A comic with no chapter count at all: no total, and no latest chapter from the daily check. */
    fun needsCount(c: Comic): Boolean = c.kind == MediaKind.COMIC && (
        (c.totalChapters == null && (c.latestRelease ?: 0.0) <= 0.0) ||
            // A total that's behind where you are ("Ch 115 / 100"): out of date.
            (c.chapter != null && (c.outOf() ?: 0.0) in 0.1..(c.chapter - 0.5))
        )

    /**
     * Fills a comic's chapter count from MangaUpdates (it tracks the latest chapter of nearly every
     * series): the total when the series has finished, else the latest chapter out. Unlinked comics
     * are found by title, exact matches only, so nothing gets someone else's count.
     */
    private suspend fun chapterCount(id: Long) {
        val c = repo.get(id) ?: return
        if (!needsCount(c)) return
        val found = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val muId = c.mangaUpdatesId ?: run {
                val body = org.json.JSONObject().put("search", c.title).put("perpage", 10).toString()
                val json = Http.request(com.splishsplash.toonshelf.data.MetaSource.MANGAUPDATES, "https://api.mangaupdates.com/v1/series/search", "POST", body)
                json?.let { ChapterCounts.pickSeries(it, listOf(c.title) + c.altTitles) }
            } ?: return@withContext null
            kotlinx.coroutines.delay(600)
            val series = Http.request(com.splishsplash.toonshelf.data.MetaSource.MANGAUPDATES, "https://api.mangaupdates.com/v1/series/$muId") ?: return@withContext null
            Triple(muId, ChapterCounts.latest(series), ChapterCounts.finished(series))
        } ?: return
        val (muId, latest, finished) = found
        val now = repo.get(id) ?: return
        var next = now.copy(mangaUpdatesId = now.mangaUpdatesId ?: muId)
        if (latest != null && latest > 0) next =
            if (finished) next.copy(totalChapters = latest.toInt())
            // Ongoing: the latest out; an old total that's behind it no longer counts.
            else next.copy(latestRelease = latest, totalChapters = next.totalChapters?.takeIf { it >= latest })
        if (next != now) repo.update(next, touch = false)
        kotlinx.coroutines.delay(600)
    }

    private suspend fun lookUp(comic: Comic): Outcome {
        if (comic.isLinkedOnline()) return genresOnly(comic)
        val near = ArrayList<OnlineResult>()
        var answered = 0
        val sources = lookup.activeSources(comic.kind)
        if (sources.isEmpty()) return Outcome.UNMATCHED // e.g. a movie with no TMDB key
        for (src in sources) {
            val results = try {
                lookup.search(src, comic.title, comic.kind)
            } catch (e: IOException) {
                continue // this site is down or refusing; try the next one
            }
            answered++
            // Accept only if one of the result's normalized titles equals one of the entry's keys.
            val exact = results.firstOrNull { OnlineMapping.isExactMatch(comic, it) }
            if (exact != null) {
                val full = lookup.details(exact)
                repo.applyOnline(OnlineMapping.enrich(comic, full, coverUri = repo.coverFor(full)))
                _notFound.update { it - comic.id }
                return Outcome.MATCHED
            }
            near += results
        }
        if (answered == 0) return Outcome.OFFLINE
        val best = near.map { it to OnlineMapping.similarity(comic, it) }.maxByOrNull { it.second }
        if (best != null && best.second >= 0.85) {
            _suggestions.update { list -> list.filter { it.comicId != comic.id } + Suggestion(comic.id, comic.title, best.first, best.second) }
        } else {
            _notFound.update { if (comic.id in it) it else it + comic.id }
        }
        return Outcome.UNMATCHED
    }

    /**
     * An entry already linked (or with a cover and most info) that has no genres yet: search the
     * sites it's linked to and take genres from the result with the same id — never another
     * season's. Failing that, an exact title match on any site. Nothing else is changed.
     */
    private suspend fun genresOnly(comic: Comic): Outcome {
        val sources = lookup.activeSources(comic.kind)
        if (sources.isEmpty()) return Outcome.UNMATCHED
        var answered = 0
        val linked = sources.filter { comic.idOn(it.source) != null }
        for (src in linked + (sources - linked.toSet())) {
            val results = try {
                lookup.search(src, comic.title, comic.kind)
            } catch (e: IOException) {
                continue
            }
            answered++
            val myId = comic.idOn(src.source)
            val hit = if (myId != null) results.firstOrNull { it.id == myId }
            else results.firstOrNull { OnlineMapping.isExactMatch(comic, it) && !idsConflict(comic.sourceIds(), mapOf(it.source to it.id)) }
            if (hit != null) {
                val full = lookup.details(hit)
                if (full.genres.isEmpty() && full.coverUrl == null && full.episodeMinutes == null) continue
                repo.applyOnline(OnlineMapping.addGenres(comic, full))
                return Outcome.MATCHED
            }
        }
        return if (answered == 0) Outcome.OFFLINE else Outcome.UNMATCHED
    }

    /** Accept keeps the source's title as main and your spelling as an alternate. */
    suspend fun accept(s: Suggestion) {
        repo.get(s.comicId)?.let { c ->
            val full = lookup.details(s.result)
            repo.applyOnline(OnlineMapping.adopt(c, full, coverUri = repo.coverFor(full)))
        }
        _suggestions.update { list -> list.filter { it.comicId != s.comicId } }
    }

    fun reject(s: Suggestion) {
        _suggestions.update { list -> list.filter { it.comicId != s.comicId } }
        _notFound.update { if (s.comicId in it) it else it + s.comicId }
    }

    fun resolved(comicId: Long) {
        _suggestions.update { list -> list.filter { it.comicId != comicId } }
        _notFound.update { it - comicId }
    }
}
