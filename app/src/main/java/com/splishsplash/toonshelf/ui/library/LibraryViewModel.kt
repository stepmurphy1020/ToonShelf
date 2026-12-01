package com.splishsplash.toonshelf.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.backup.BackupJson
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.Section
import com.splishsplash.toonshelf.data.TitleKeys
import com.splishsplash.toonshelf.data.findDuplicateGroups
import com.splishsplash.toonshelf.data.groupSignature
import com.splishsplash.toonshelf.data.needsGenres
import com.splishsplash.toonshelf.data.needsLookup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SortOrder(val label: String) {
    RECENTLY_UPDATED("Recently updated"),
    TITLE("Title A–Z"),
    SCORE("Highest score"),
    CHAPTERS("Most progress"),
    RECENTLY_ADDED("Recently added"),
}

data class LibraryFilter(
    val section: Section = Section.READ,
    /** Watch tab only: which of Anime / Shows / Movies to show (empty = all). */
    val watchKinds: Set<MediaKind> = emptySet(),
    val query: String = "",
    val status: ReadStatus? = null,
    val types: Set<ComicType> = emptySet(),
    /** Show entries with any of these genres (empty = all). */
    val genres: Set<String> = emptySet(),
    val minScore: Float = 0f,
    val sort: SortOrder = SortOrder.RECENTLY_UPDATED,
) {
    val sheetActive get() = types.isNotEmpty() || genres.isNotEmpty() || minScore > 0f || sort != SortOrder.RECENTLY_UPDATED

    /** The kind a new entry gets from the Add button on this tab. */
    val addKind: MediaKind
        get() = if (section == Section.READ) MediaKind.COMIC else watchKinds.singleOrNull() ?: MediaKind.ANIME
}

/** A visible row; [matchedAlt] is set when the search hit an alternate title, not the main one. */
data class LibraryRow(val comic: Comic, val matchedAlt: String?)

data class LibraryState(
    val loaded: Boolean = false,
    /** Entries on each tab, for the Read / Watch tab labels. */
    val sectionTotals: Map<Section, Int> = emptyMap(),
    val kindCounts: Map<MediaKind?, Int> = emptyMap(),
    val rows: List<LibraryRow> = emptyList(),
    val statusCounts: Map<ReadStatus?, Int> = emptyMap(),
    val duplicateGroups: Int = 0,
    /** Genres on this tab, most common first, for the filter sheet. */
    val genres: List<String> = emptyList(),
    /** Titles with a new chapter or episode, per tab, for the bottom bar badges. */
    val newCounts: Map<Section, Int> = emptyMap(),
) {
    val total get() = sectionTotals.values.sum()
}

class LibraryViewModel(private val c: AppContainer) : ViewModel() {
    private val _filter = MutableStateFlow(
        LibraryFilter(section = Section.entries.firstOrNull { it.name == c.prefs.lastSection } ?: Section.READ)
    )
    val filter: StateFlow<LibraryFilter> = _filter.asStateFlow()

    val enrich = c.enricher.progress
    val suggestions = c.enricher.suggestions
    val notFound = c.enricher.notFound
    val backup = c.autoBackup.state

    /** Set when +1 reaches the known total: offer to mark Completed. */
    private val _finishPrompt = MutableStateFlow<Comic?>(null)
    val finishPrompt: StateFlow<Comic?> = _finishPrompt.asStateFlow()

    val state: StateFlow<LibraryState> = combine(c.repository.comics, _filter, c.prefs.dismissedGroups, c.prefs.badgeSeen) { all, f, dismissed, seen ->
        val groups = findDuplicateGroups(all).count { groupSignature(it) !in dismissed }
        computeShelf(all, f).copy(
            duplicateGroups = groups,
            newCounts = badgeCounts(all, seen),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState())

    fun setSection(s: Section) {
        c.prefs.lastSection = s.name
        _filter.update { it.copy(section = s, status = null, watchKinds = emptySet(), types = emptySet(), genres = emptySet()) }
    }

    fun toggleWatchKind(k: MediaKind?) = _filter.update { f ->
        f.copy(watchKinds = if (k == null) emptySet() else if (f.watchKinds == setOf(k)) emptySet() else setOf(k))
    }

    fun setQuery(q: String) = _filter.update { it.copy(query = q) }
    val posterView = c.prefs.posterView
    fun setPosterView(on: Boolean) = c.prefs.setPosterView(on)
    fun setStatus(s: ReadStatus?) = _filter.update { it.copy(status = s) }
    fun setSheet(types: Set<ComicType>, genres: Set<String>, minScore: Float, sort: SortOrder) =
        _filter.update { it.copy(types = types, genres = genres, minScore = minScore, sort = sort) }

    fun plusOne(comic: Comic) = viewModelScope.launch {
        val updated = c.repository.bumpChapter(comic.id, +1) ?: return@launch
        val total = updated.totalChapters
        if (total != null && updated.status != ReadStatus.COMPLETED &&
            (comic.chapter ?: 0.0) < total && (updated.chapter ?: 0.0) >= total
        ) {
            if (c.prefs.autoComplete.value) {
                c.repository.setStatus(updated.id, ReadStatus.COMPLETED)
                _autoCompleted.value = updated.title
            } else _finishPrompt.value = updated
        }
    }

    /** Title just marked Completed automatically, for a short "Marked completed" message. */
    private val _autoCompleted = MutableStateFlow<String?>(null)
    val autoCompleted: StateFlow<String?> = _autoCompleted.asStateFlow()
    fun autoCompletedShown() { _autoCompleted.value = null }

    fun markCompleted(comic: Comic) = viewModelScope.launch {
        c.repository.setStatus(comic.id, ReadStatus.COMPLETED)
        _finishPrompt.value = null
    }

    fun dismissFinish() { _finishPrompt.value = null }

    /** Clears the bottom-bar "new" count for the tab you're on. The titles keep their NEW tag and their place at the top. */
    fun clearNew() = c.prefs.clearBadge(_filter.value.section)

    /** Entries on this tab still missing info (no cover or most details), for "Fill missing info online". */
    suspend fun idsNeedingLookup(section: Section = _filter.value.section): List<Long> =
        c.repository.getAll().filter { it.kind.section == section && (it.needsLookup() || it.needsGenres() || c.enricher.needsCount(it)) }.map { it.id }

    fun estimateMinutes(count: Int): String = c.enricher.estimateMinutes(count).let { r ->
        if (r.first == r.last) "${r.first}" else "${r.first}–${r.last}"
    }

    fun sourceNames(section: Section = _filter.value.section): String = section.kinds
        .flatMap { k -> c.lookup.activeSources(k) }.distinct().joinToString { it.source.label }

    fun startLookup(ids: List<Long>) = c.enricher.start(ids)
    fun stopLookup() = c.enricher.stop()
    fun dismissLookupMessage() = c.enricher.dismissMessage()
}


/**
 * Search, filters, counts and sort for one shelf — yours or a friend's — so both screens behave
 * the same. Pure: no database, no Android.
 */
fun computeShelf(all: List<Comic>, f: LibraryFilter): LibraryState {
    val totals = Section.entries.associateWith { s -> all.count { it.kind.section == s } }
    val inSection = all.filter { it.kind.section == f.section }
    val q = TitleKeys.normalize(f.query)
    val qLower = f.query.trim().lowercase()
    fun matchedAlt(cm: Comic): Pair<Boolean, String?> {
        if (qLower.isEmpty()) return true to null
        fun hit(t: String) = t.lowercase().contains(qLower) || (q.isNotEmpty() && TitleKeys.normalize(t).contains(q))
        if (hit(cm.title)) return true to null
        val alt = cm.altTitles.firstOrNull(::hit) ?: return false to null
        return true to alt
    }
    val searched = inSection.mapNotNull { cm ->
        val (ok, alt) = matchedAlt(cm)
        if (ok) LibraryRow(cm, alt) else null
    }
    val sheetFiltered = searched.filter { r ->
        (f.section != Section.READ || f.types.isEmpty() || r.comic.type in f.types) &&
            (f.genres.isEmpty() || r.comic.genres.any { it in f.genres }) &&
            (f.minScore <= 0f || (r.comic.score ?: -1.0) >= f.minScore)
    }
    val kindCounts: Map<MediaKind?, Int> = buildMap {
        put(null, sheetFiltered.size)
        f.section.kinds.forEach { k -> put(k, sheetFiltered.count { it.comic.kind == k }) }
    }
    val kindFiltered = sheetFiltered.filter { f.watchKinds.isEmpty() || it.comic.kind in f.watchKinds }
    val counts: Map<ReadStatus?, Int> = buildMap {
        put(null, kindFiltered.size)
        ReadStatus.entries.forEach { s -> put(s, kindFiltered.count { it.comic.status == s }) }
    }
    val rows = kindFiltered.filter { f.status == null || it.comic.status == f.status }.let { list ->
        when (f.sort) {
            // A new chapter or episode counts as an update, so it comes to the top.
            SortOrder.RECENTLY_UPDATED -> list.sortedByDescending { r -> lastActivity(r.comic) }
            SortOrder.TITLE -> list.sortedBy { TitleKeys.normalize(it.comic.title) }
            SortOrder.SCORE -> list.sortedWith(compareByDescending<LibraryRow> { it.comic.score ?: -1.0 }.thenBy { it.comic.title.lowercase() })
            SortOrder.CHAPTERS -> list.sortedByDescending { it.comic.chapter ?: -1.0 }
            SortOrder.RECENTLY_ADDED -> list.sortedWith(compareByDescending<LibraryRow> { it.comic.addedAt }.thenByDescending { it.comic.id })
        }
    }
    val genres = inSection.flatMap { it.genres }.groupingBy { it }.eachCount()
        .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).map { it.key }
    return LibraryState(true, totals, kindCounts, rows, counts, 0, genres)
}

/**
 * The bottom-bar counts: titles with something new that was found after you last cleared that
 * tab's count ([seen]: section name → time).
 */
fun badgeCounts(all: List<Comic>, seen: Map<String, Long>): Map<Section, Int> = all
    .filter { com.splishsplash.toonshelf.online.ReleaseCheck.hasNew(it) && (it.newReleaseAt ?: 0L) > (seen[it.kind.section.name] ?: 0L) }
    .groupingBy { it.kind.section }.eachCount()

/** When an entry last changed: you updating it, or a new chapter or episode being found. */
fun lastActivity(c: Comic): Long =
    if (com.splishsplash.toonshelf.online.ReleaseCheck.hasNew(c)) maxOf(c.updatedAt, c.newReleaseAt ?: 0L) else c.updatedAt
