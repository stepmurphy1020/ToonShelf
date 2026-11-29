package com.splishsplash.toonshelf.data

// No Android imports: profile stats are computed (and tested) on the plain JVM.

/** Typical lengths used when a source gave none, so watch time is never blank. Marked "≈" in the UI. */
object TypicalLength {
    const val ANIME_EPISODE = 24
    const val SHOW_EPISODE = 45
    const val MOVIE = 110
    /** Rough minutes to read one manga (or untyped) chapter. */
    const val CHAPTER = 4
    /** Manhwa chapters run longer: about five and a half minutes. */
    const val MANHWA_CHAPTER = 5.5

    fun chapterMinutes(type: ComicType?): Double = if (type == ComicType.MANHWA) MANHWA_CHAPTER else CHAPTER.toDouble()
}

/** MAL-style numbers for one tab (Read or Watch) of a profile — yours or a friend's. */
data class SectionStats(
    val section: Section,
    val entries: Int,
    val byStatus: Map<ReadStatus, Int>,
    val byKind: Map<MediaKind, Int>,
    val meanScore: Double?,
    val scored: Int,
    /** Score bucket (1–10; 8.5 counts as 8) → entries. */
    val scoreDistribution: Map<Int, Int>,
    /** Episodes watched (Watch) or chapters read (Read), extras included. */
    val units: Double,
    /** Movies marked watched (Watch tab). */
    val moviesWatched: Int,
    val minutes: Long,
    /** Entries whose time uses a typical length because no real length is known. */
    val estimatedEntries: Int,
    val reviews: Int,
    val topGenres: List<Pair<String, Int>>,
) {
    val days: Double get() = minutes / 1440.0
    val completed get() = byStatus[ReadStatus.COMPLETED] ?: 0
    val dropped get() = byStatus[ReadStatus.DROPPED] ?: 0
}

data class ProfileStats(val read: SectionStats, val watch: SectionStats) {
    fun of(s: Section) = if (s == Section.READ) read else watch
}

/** How far into an entry someone is: their progress, or the full count once it's completed. */
private fun Comic.unitsDone(): Double {
    val main = chapter ?: if (status == ReadStatus.COMPLETED) totalChapters?.toDouble() ?: 0.0 else 0.0
    return main + extraChapters
}

fun profileStats(comics: List<Comic>): ProfileStats {
    fun section(s: Section): SectionStats {
        val list = comics.filter { it.kind.section == s }
        val scores = list.mapNotNull { it.score }
        var minutes = 0L
        var estimated = 0
        var units = 0.0
        var movies = 0
        for (c in list) {
            when (c.kind) {
                MediaKind.MOVIE -> if (c.status == ReadStatus.COMPLETED) {
                    movies++
                    minutes += c.episodeMinutes ?: TypicalLength.MOVIE.also { estimated++ }
                }
                MediaKind.ANIME, MediaKind.SHOW -> {
                    val eps = c.unitsDone()
                    units += eps
                    if (eps > 0) {
                        val per = c.episodeMinutes
                            ?: (if (c.kind == MediaKind.ANIME) TypicalLength.ANIME_EPISODE else TypicalLength.SHOW_EPISODE).also { estimated++ }
                        minutes += Math.round(eps * per)
                    }
                }
                MediaKind.COMIC -> {
                    val ch = c.unitsDone()
                    units += ch
                    minutes += Math.round(ch * TypicalLength.chapterMinutes(c.type))
                }
            }
        }
        val genres = list.flatMap { it.genres }.groupingBy { it }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(10).map { it.key to it.value }
        return SectionStats(
            section = s,
            entries = list.size,
            byStatus = ReadStatus.entries.associateWith { st -> list.count { it.status == st } },
            byKind = s.kinds.associateWith { k -> list.count { it.kind == k } },
            meanScore = if (scores.isEmpty()) null else scores.average(),
            scored = scores.size,
            scoreDistribution = (1..10).associateWith { b -> scores.count { it.toInt().coerceIn(1, 10) == b } },
            units = units,
            moviesWatched = movies,
            minutes = minutes,
            estimatedEntries = if (s == Section.READ) list.count { it.unitsDone() > 0 } else estimated,
            reviews = list.count { it.review.isNotBlank() },
            topGenres = genres,
        )
    }
    return ProfileStats(section(Section.READ), section(Section.WATCH))
}
