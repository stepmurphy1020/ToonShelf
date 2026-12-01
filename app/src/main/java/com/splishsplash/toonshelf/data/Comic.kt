package com.splishsplash.toonshelf.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "comics")
data class Comic(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** Comic, anime, show or movie; decides the tab, the progress unit and the lookup sources. */
    @ColumnInfo(defaultValue = "COMIC") val kind: MediaKind = MediaKind.COMIC,
    val altTitles: List<String> = emptyList(),
    val type: ComicType? = null,
    val status: ReadStatus = ReadStatus.READING,
    val chapter: Double? = null,
    val totalChapters: Int? = null,
    /** Minutes per episode (a movie's runtime), from the online sources; drives watch time. */
    val episodeMinutes: Int? = null,
    val score: Double? = null,
    val review: String = "",
    val coverUri: String? = null,
    /** Where the cover came from online, kept when [coverUri] is a local copy, so a shared shelf can still show it. */
    val coverUrl: String? = null,
    /** Genres from the online sources (Action, Romance, Isekai…), for filtering. */
    @ColumnInfo(defaultValue = "") val genres: List<String> = emptyList(),
    val link: String? = null,
    val anilistId: Int? = null,
    /** Ids on the other metadata sources; each is also a duplicate signal. */
    val mangadexId: String? = null,
    val mangaUpdatesId: Long? = null,
    val kitsuId: String? = null,
    val malId: Int? = null,
    val tmdbId: Int? = null,
    val tvmazeId: Int? = null,
    val addedAt: Long = 0,
    val updatedAt: Long = 0,
    val extraChapters: Int = 0,
    /** Newest chapter (comics) found by the daily release check. */
    val latestRelease: Double? = null,
    /** When the release check last found something new for this entry; cleared when you update your progress. */
    val newReleaseAt: Long? = null,
    /** What was found, for the badge and notification: "Ch. 312", "S2 E5". */
    val releaseNote: String? = null,
    /** When you started it: set when it first becomes Reading / Watching (or you log progress), editable. */
    val startedAt: Long? = null,
    /** When you finished it: set when it becomes Completed, editable. */
    val completedAt: Long? = null,
)

/**
 * Fills in the started / completed dates when the status moves on: started the first time it's
 * Reading (or progress is logged), completed when it's marked Completed. Dates you set stay.
 */
fun Comic.stampDates(before: Comic?, now: Long = System.currentTimeMillis()): Comic {
    var c = this
    val progressed = (c.chapter ?: 0.0) > (before?.chapter ?: 0.0)
    if (c.startedAt == null && ((c.status == ReadStatus.READING && before?.status != ReadStatus.READING) || progressed ||
            (c.status == ReadStatus.COMPLETED && before != null && before.status != ReadStatus.COMPLETED))
    ) c = c.copy(startedAt = now)
    if (c.completedAt == null && c.status == ReadStatus.COMPLETED && before != null && before.status != ReadStatus.COMPLETED) c = c.copy(completedAt = now)
    // Marked Completed: you've read / watched to the end, so the counter goes there too (the total, else the latest out).
    if (c.kind.hasProgress && c.status == ReadStatus.COMPLETED && before != null && before.status != ReadStatus.COMPLETED) {
        val end = listOfNotNull(c.totalChapters?.toDouble(), c.latestRelease).maxOrNull()
        if (end != null && (c.chapter ?: 0.0) < end) c = c.copy(chapter = end)
    }
    return c
}

/** "45", "45.5" — chapters print without a trailing ".0". */
fun formatNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toBigDecimal().stripTrailingZeros().toPlainString()

fun formatScore(score: Double): String = formatNumber(score)

/** "Ch 45 / 120", "Ep 12 / 24", "Ch 120 + 5 extras"; movies show their status instead. */
/** How many there are to read: the total, or for ongoing series the latest chapter out, whichever is more. */
fun Comic.outOf(): Double? = listOfNotNull(totalChapters?.toDouble(), latestRelease).maxOrNull()?.takeIf { it > 0 }

fun Comic.progressLabel(): String {
    if (!kind.hasProgress) return if (status == ReadStatus.COMPLETED) "Watched" else status.labelFor(kind)
    val u = kind.unit
    val ch = chapter
    val of = outOf()?.let(::formatNumber)
    val base = when {
        ch == null && of == null -> if (kind == MediaKind.COMIC) "No chapter yet" else "No episode yet"
        ch == null -> "$u – / $of"
        of != null -> "$u ${formatNumber(ch)} / $of"
        else -> "$u ${formatNumber(ch)}"
    }
    return if (extraChapters > 0) "$base + $extraChapters extra${if (extraChapters == 1) "" else "s"}" else base
}

fun Comic.progressFraction(): Float? {
    val total = outOf() ?: return null
    if (total <= 0) return null
    return ((chapter ?: 0.0) / total).toFloat().coerceIn(0f, 1f)
}
