package com.splishsplash.toonshelf.online

import com.splishsplash.toonshelf.data.MetaSource
import org.json.JSONArray
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * A TV show's seasons from TVmaze (free, no key): how many episodes each has aired. Your progress
 * stays one running episode count; this turns it into "Season 3 · Episode 5" and back.
 */
object TvSeasons {
    /** Episodes aired per season, in order (season 1 first). Specials aren't counted. */
    data class Seasons(val counts: List<Int>, val ended: Boolean) {
        val aired: Int get() = counts.sum()

        /** Running episode count → season and episode (1-based). 0 → S1 E0. Past the end → the last season. */
        fun place(episodes: Int): Pair<Int, Int> {
            var left = episodes
            counts.forEachIndexed { i, n ->
                if (left <= n || i == counts.lastIndex) return (i + 1) to left
                left -= n
            }
            return 1 to episodes
        }

        /** Episodes before [season] starts (1-based): where "jump to season 3" puts you. */
        fun before(season: Int): Int = counts.take((season - 1).coerceAtLeast(0)).sum()
    }

    /** TVmaze /shows/{id}/episodes → aired episodes per season (airdate on or before [today]). */
    fun parse(json: String, ended: Boolean, today: LocalDate = LocalDate.now()): Seasons {
        val a = JSONArray(json)
        val bySeason = sortedMapOf<Int, Int>()
        for (i in 0 until a.length()) {
            val e = a.optJSONObject(i) ?: continue
            if (e.isNull("number")) continue // specials
            val s = e.optInt("season").takeIf { it > 0 } ?: continue
            val date = e.optString("airdate").takeIf { it.length == 10 }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (date == null || date.isAfter(today)) continue
            bySeason[s] = (bySeason[s] ?: 0) + 1
        }
        // Seasons in order, none skipped (a gap counts as empty).
        val last = bySeason.keys.maxOrNull() ?: 0
        return Seasons((1..last).map { bySeason[it] ?: 0 }, ended)
    }

    private val cache = ConcurrentHashMap<Int, Pair<Long, Seasons>>()

    @Throws(IOException::class)
    fun fetch(tvmazeId: Int): Seasons? {
        cache[tvmazeId]?.let { (at, s) -> if (System.currentTimeMillis() - at < 24L * 3600 * 1000) return s }
        val show = Http.request(MetaSource.TVMAZE, "https://api.tvmaze.com/shows/$tvmazeId") ?: return null
        val ended = org.json.JSONObject(show).optString("status") == "Ended"
        val eps = Http.request(MetaSource.TVMAZE, "https://api.tvmaze.com/shows/$tvmazeId/episodes") ?: return null
        return parse(eps, ended).takeIf { it.counts.isNotEmpty() }?.also { cache[tvmazeId] = System.currentTimeMillis() to it }
    }
}
