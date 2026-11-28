package com.splishsplash.toonshelf.online

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.MetaSource
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.formatNumber
import org.json.JSONObject
import java.io.IOException
import java.time.OffsetDateTime

/**
 * The daily "anything new?" check for what you're reading and watching. Comics are checked on
 * MangaDex (two requests per 100 titles) or MangaUpdates; shows on TVmaze. Anime and movies aren't
 * covered: no free source gives anime air dates cheaply.
 */
object ReleaseCheck {
    /** A show episode that aired: when, and "S2 E5". */
    data class Episode(val airedAt: Long, val note: String)

    data class Outcome(val updated: List<Comic>, val news: List<String>)

    // ------------------------------------------------------------------ pure (unit-tested)

    /** The "new" badge: a comic has chapters past your progress, or a show aired since you last updated it. */
    fun hasNew(c: Comic): Boolean = when (c.kind) {
        MediaKind.COMIC -> c.newReleaseAt != null && (c.latestRelease ?: 0.0) > (c.chapter ?: 0.0)
        else -> c.newReleaseAt != null
    }

    /** Titles the check looks at: reading comics with a MangaDex / MangaUpdates id, watching shows with a TVmaze id. */
    fun wanted(c: Comic): Boolean = c.status == ReadStatus.READING && when (c.kind) {
        MediaKind.COMIC -> c.mangadexId != null || c.mangaUpdatesId != null
        MediaKind.SHOW -> c.tvmazeId != null
        else -> false
    }

    /**
     * Folds check results into the shelf. A comic's latest chapter only ever goes up; it's flagged
     * new when it passes your progress. Notifications are only for real news: never for the first
     * check of a title (that just sets the baseline), and for shows only for episodes from the last
     * week that aired after you last updated the entry.
     */
    fun apply(comics: List<Comic>, chapters: Map<Long, Double>, episodes: Map<Long, Episode>, now: Long): Outcome {
        val updated = ArrayList<Comic>()
        val news = ArrayList<String>()
        for (c in comics) {
            val ch = chapters[c.id]
            if (ch != null && ch > (c.latestRelease ?: -1.0)) {
                val behind = ch > (c.chapter ?: 0.0)
                val note = "Ch. ${formatNumber(ch)}"
                updated += c.copy(latestRelease = ch, releaseNote = note, newReleaseAt = if (behind) now else c.newReleaseAt)
                if (behind && c.latestRelease != null) news += "${c.title}: $note"
                continue
            }
            val ep = episodes[c.id] ?: continue
            val fresh = ep.airedAt > c.updatedAt && ep.airedAt > (c.newReleaseAt ?: 0L) && ep.airedAt <= now && now - ep.airedAt < WEEK
            if (fresh) {
                updated += c.copy(newReleaseAt = ep.airedAt, releaseNote = ep.note)
                news += "${c.title}: ${ep.note}"
            }
        }
        return Outcome(updated, news)
    }

    private const val WEEK = 7L * 24 * 60 * 60 * 1000

    /** /manga?ids[]=… → manga id to its latest uploaded chapter's id. */
    fun parseLatestUploads(json: String): Map<String, String> {
        val data = JSONObject(json).optJSONArray("data") ?: return emptyMap()
        return (0 until data.length()).mapNotNull { i ->
            val m = data.optJSONObject(i) ?: return@mapNotNull null
            val ch = m.optJSONObject("attributes")?.optString("latestUploadedChapter")?.ifEmpty { null } ?: return@mapNotNull null
            m.optString("id").ifEmpty { null }?.let { it to ch }
        }.toMap()
    }

    /** /chapter?ids[]=… → chapter id to its number (oneshots without a number are left out). */
    fun parseChapterNumbers(json: String): Map<String, Double> {
        val data = JSONObject(json).optJSONArray("data") ?: return emptyMap()
        return (0 until data.length()).mapNotNull { i ->
            val c = data.optJSONObject(i) ?: return@mapNotNull null
            val n = c.optJSONObject("attributes")?.let { a -> if (a.isNull("chapter")) null else a.optString("chapter").toDoubleOrNull() } ?: return@mapNotNull null
            c.optString("id").ifEmpty { null }?.let { it to n }
        }.toMap()
    }

    /** MangaUpdates /series/{id}: "latest_chapter". */
    fun parseMangaUpdatesLatest(json: String): Double? =
        JSONObject(json).optDouble("latest_chapter", Double.NaN).takeIf { !it.isNaN() && it > 0 }

    /** TVmaze /shows/{id}?embed=previousepisode: the last aired episode. */
    fun parsePreviousEpisode(json: String): Episode? {
        val e = JSONObject(json).optJSONObject("_embedded")?.optJSONObject("previousepisode") ?: return null
        val at = e.optString("airstamp").ifEmpty { null }?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() } ?: return null
        val season = e.optInt("season", 0)
        val number = if (e.isNull("number")) null else e.optInt("number")
        val note = listOfNotNull(season.takeIf { it > 0 }?.let { "S$it" }, number?.let { "E$it" }).joinToString(" ").ifEmpty { "New episode" }
        return Episode(at, note)
    }

    // ------------------------------------------------------------------ network

    private const val ALL_RATINGS = "&contentRating%5B%5D=safe&contentRating%5B%5D=suggestive&contentRating%5B%5D=erotica&contentRating%5B%5D=pornographic"

    /** Checks every [wanted] title. Failures for one source don't stop the others. */
    fun fetch(comics: List<Comic>): Pair<Map<Long, Double>, Map<Long, Episode>> {
        val todo = comics.filter(::wanted)
        val chapters = HashMap<Long, Double>()
        val episodes = HashMap<Long, Episode>()

        // MangaDex: latest upload per title, then those chapters' numbers.
        val byDex = todo.filter { it.kind == MediaKind.COMIC && it.mangadexId != null }.groupBy { it.mangadexId!! }
        for (chunk in byDex.keys.chunked(100)) runCatching {
            val latest = parseLatestUploads(get(MetaSource.MANGADEX, "https://api.mangadex.org/manga?limit=100$ALL_RATINGS" + chunk.joinToString("") { "&ids%5B%5D=$it" }))
            if (latest.isEmpty()) return@runCatching
            val numbers = parseChapterNumbers(get(MetaSource.MANGADEX, "https://api.mangadex.org/chapter?limit=100$ALL_RATINGS&includeUnavailable=1" + latest.values.joinToString("") { "&ids%5B%5D=$it" }))
            for ((manga, chapterId) in latest) {
                val n = numbers[chapterId] ?: continue
                byDex[manga]?.forEach { chapters[it.id] = n }
            }
            Thread.sleep(400)
        }

        // MangaUpdates for comics MangaDex doesn't know.
        for (c in todo.filter { it.kind == MediaKind.COMIC && it.mangadexId == null && it.mangaUpdatesId != null }) runCatching {
            parseMangaUpdatesLatest(get(MetaSource.MANGAUPDATES, "https://api.mangaupdates.com/v1/series/${c.mangaUpdatesId}"))?.let { chapters[c.id] = it }
            Thread.sleep(1_000)
        }

        // TVmaze: one call per show (seasons of one show share it).
        for ((show, entries) in todo.filter { it.kind == MediaKind.SHOW }.groupBy { it.tvmazeId!! }) runCatching {
            parsePreviousEpisode(get(MetaSource.TVMAZE, "https://api.tvmaze.com/shows/$show?embed=previousepisode"))?.let { ep -> entries.forEach { episodes[it.id] = ep } }
            Thread.sleep(600)
        }
        return chapters to episodes
    }

    private fun get(source: MetaSource, url: String): String = Http.request(source, url) ?: throw IOException("${source.label}: not found")
}
