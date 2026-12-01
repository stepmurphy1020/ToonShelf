package com.splishsplash.toonshelf.online

import com.splishsplash.toonshelf.data.TitleKeys
import org.json.JSONObject

/** Reading MangaUpdates' answers for chapter counts (pure, tested). */
object ChapterCounts {
    /** Search results → the series with exactly one of [titles] (novels left out); null when none matches exactly. */
    fun pickSeries(json: String, titles: List<String>): Long? {
        val mine = titles.map(TitleKeys::normalize).filter { it.isNotEmpty() }.toSet()
        val results = JSONObject(json).optJSONArray("results") ?: return null
        return (0 until results.length()).mapNotNull { results.optJSONObject(it) }.firstOrNull { r ->
            val rec = r.optJSONObject("record") ?: return@firstOrNull false
            rec.optString("type").lowercase() !in setOf("novel", "doujinshi") &&
                (TitleKeys.normalize(rec.optString("title")) in mine || TitleKeys.normalize(r.optString("hit_title")) in mine)
        }?.optJSONObject("record")?.optLong("series_id")?.takeIf { it > 0 }
    }

    /** /series/{id} → the latest chapter out. */
    fun latest(json: String): Double? = JSONObject(json).optDouble("latest_chapter", Double.NaN).takeIf { !it.isNaN() && it > 0 }

    /** /series/{id} → whether the series has finished (its count is then the total). */
    fun finished(json: String): Boolean = JSONObject(json).optBoolean("completed", false)
}
