package com.splishsplash.toonshelf.importer

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.ReadStatus

enum class ImportFormat(val label: String) {
    NOTES_LIST("Your list format (Title chapter ⁸)"),
    JSON("JSON / ToonShelf backup"),
    MAL_XML("MyAnimeList XML"),
    MAL_ACCOUNT("Your MyAnimeList account"),
    MANGADEX_ACCOUNT("Your MangaDex library"),
    TABLE("Table (CSV / TSV / Markdown)"),
    PLAIN_TEXT("Plain text list"),
}

/**
 * One parsed item. [comic] has id 0; when the source gave no status, [statusSet] is false and
 * comic.status holds PLAN_TO_READ as a placeholder (so the merge rule lets any real status win).
 */
data class ImportDraft(
    val comic: Comic,
    val statusSet: Boolean,
    val line: Int = 0,
    /** True when the source said what this is (a MAL anime list, a backup); else the Import screen's choice applies. */
    val kindSet: Boolean = false,
)

data class ParseResult(
    val format: ImportFormat,
    val drafts: List<ImportDraft>,
    val notes: List<String> = emptyList(),
)

internal fun draft(
    title: String,
    altTitles: List<String> = emptyList(),
    status: ReadStatus? = null,
    line: Int = 0,
    kindSet: Boolean = false,
    build: (Comic) -> Comic = { it },
): ImportDraft {
    val base = Comic(title = title, altTitles = altTitles, status = status ?: ReadStatus.PLAN_TO_READ)
    return ImportDraft(build(base), statusSet = status != null, line = line, kindSet = kindSet)
}

/** Applies the Import screen's "Import as" choice to drafts whose source didn't say what they are. */
fun List<ImportDraft>.withKind(kind: com.splishsplash.toonshelf.data.MediaKind): List<ImportDraft> =
    map { if (it.kindSet) it else it.copy(comic = it.comic.copy(kind = kind)) }

/** Rounds to the app's 0.5 steps and clamps to 0–10. */
internal fun normalizeScore(v: Double?): Double? {
    if (v == null || v.isNaN()) return null
    return (Math.round(v.coerceIn(0.0, 10.0) * 2) / 2.0)
}
