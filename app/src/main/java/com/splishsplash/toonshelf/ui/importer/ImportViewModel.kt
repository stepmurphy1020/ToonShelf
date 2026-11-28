package com.splishsplash.toonshelf.ui.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.importer.ParseResult
import com.splishsplash.toonshelf.backup.CardJson
import com.splishsplash.toonshelf.backup.ShelfFile
import com.splishsplash.toonshelf.importer.withKind
import com.splishsplash.toonshelf.data.TitleKeys
import com.splishsplash.toonshelf.data.needsLookup
import com.splishsplash.toonshelf.importer.ImportFormat
import com.splishsplash.toonshelf.importer.ImportPlanner
import com.splishsplash.toonshelf.importer.PlanRow
import com.splishsplash.toonshelf.importer.SmartParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ImportUi(
    val text: String = "",
    val fileName: String? = null,
    val previewing: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val format: ImportFormat? = null,
    val notes: List<String> = emptyList(),
    val rows: List<PlanRow> = emptyList(),
    val lookupOnline: Boolean = true,
    val defaultStatus: ReadStatus = ReadStatus.READING,
    /** "Import as": what rows are when the list doesn't say (a pasted text list, a CSV). */
    val importKind: MediaKind = MediaKind.COMIC,
    val kindChoosable: Boolean = false,
    val done: String? = null,
    /** Cards inside a ToonShelf backup being restored. */
    val cardsInFile: Int = 0,
) {
    /** The tab most rows will land on, for the "Reading" vs "Watching" wording. */
    val section get() = importKind.section
    val anyWithoutStatus get() = rows.any { !it.draft.statusSet }
    val droppedCandidates get() = rows.filter { it.droppedHint && !it.draft.statusSet }
    val toImport get() = rows.count { it.included && (it.isNew || it.changesExisting) } + cardsInFile
    val unresolvedScores get() = rows.count { it.included && it.needsScorePick }
}

class ImportViewModel(private val c: AppContainer) : ViewModel() {
    private val _ui = MutableStateFlow(ImportUi())
    val ui: StateFlow<ImportUi> = _ui.asStateFlow()
    private var shelf: List<Comic> = emptyList()

    /** The parsed drafts before "Import as" is applied, so changing it can re-plan. */
    private var parsed: ParseResult? = null

    init {
        // A list pulled from MyAnimeList in Settings.
        viewModelScope.launch {
            c.pendingImport.collect { r -> if (r != null) { c.consumeImport(); showParsed(r) } }
        }
        // Text shared from another app, now or while this screen is open.
        viewModelScope.launch {
            c.sharedText.collect { t ->
                if (t != null) {
                    c.consumeSharedText()
                    _ui.update { it.copy(text = t, fileName = null, previewing = false, rows = emptyList()) }
                    preview()
                }
            }
        }
    }

    fun setText(t: String) = _ui.update { it.copy(text = t, fileName = null, error = null) }

    /** [read] runs on the IO dispatcher and returns the file's bytes (gzip is detected). */
    fun loadFile(name: String?, read: () -> ByteArray) = viewModelScope.launch {
        _ui.update { it.copy(busy = true, error = null) }
        val text = withContext(Dispatchers.IO) { runCatching { SmartParser.decode(read()) } }
        text.onSuccess { t -> _ui.update { it.copy(text = t, fileName = name, busy = false) }; preview() }
            .onFailure { _ui.update { it.copy(busy = false, error = "Couldn't read that file") } }
    }

    fun preview() = viewModelScope.launch {
        val text = _ui.value.text
        if (text.isBlank()) return@launch
        _ui.update { it.copy(busy = true, error = null) }
        val result = withContext(Dispatchers.Default) {
            runCatching {
                shelf = c.repository.getAll()
                val parsed = SmartParser.parse(text)
                parsed to Unit
            }
        }
        result.onSuccess { (p, _) -> showParsed(p) }
            .onFailure { _ui.update { it.copy(busy = false, error = "Couldn't read that list") } }
    }

    private suspend fun showParsed(p: ParseResult) {
        parsed = p
        shelf = c.repository.getAll()
        val kind = _ui.value.importKind
        val rows = withContext(Dispatchers.Default) { ImportPlanner.plan(p.drafts.withKind(kind), shelf) }
        val cardCount = if (p.format == ImportFormat.JSON) CardJson.decode(_ui.value.text).first.size else 0
        if (rows.isEmpty() && cardCount == 0) _ui.update { it.copy(busy = false, error = "No entries found in that list.") }
        else _ui.update {
            it.copy(
                busy = false, previewing = true, format = p.format, rows = rows, cardsInFile = cardCount,
                notes = p.notes + if (cardCount > 0) listOf("Also restores $cardCount cards and their binders.") else emptyList(),
                kindChoosable = p.drafts.any { d -> !d.kindSet },
                // A MAL anime list is all anime: word the preview for watching.
                importKind = if (p.drafts.isNotEmpty() && p.drafts.all { d -> d.kindSet }) p.drafts.first().comic.kind else kind,
            )
        }
    }

    /** Changing "Import as" re-plans every row (edits made to rows are reset). */
    fun setImportKind(kind: MediaKind) = viewModelScope.launch {
        _ui.update { it.copy(importKind = kind) }
        parsed?.let { showParsed(it) }
    }

    fun back() = _ui.update { it.copy(previewing = false, rows = emptyList()) }

    fun estimateMinutes(count: Int): String = c.enricher.estimateMinutes(count).let { r ->
        if (r.first == r.last) "${r.first}" else "${r.first}–${r.last}"
    }

    fun setLookup(on: Boolean) = _ui.update { it.copy(lookupOnline = on) }
    fun setDefaultStatus(s: ReadStatus) = _ui.update { it.copy(defaultStatus = s) }

    fun toggle(rowId: Int) = updateRow(rowId) { it.copy(included = !it.included) }

    fun setAll(included: Boolean) = _ui.update { u -> u.copy(rows = u.rows.map { it.copy(included = included) }) }

    fun pickScore(rowId: Int, score: Double) = updateRow(rowId) { ImportPlanner.pickScore(it, score, shelf) }

    /** "Dropped?" — one button applies Dropped to every flagged row. */
    fun applyDropped() = _ui.update { u ->
        u.copy(rows = u.rows.map { r ->
            if (r.droppedHint && !r.draft.statusSet) {
                val d = r.draft.copy(comic = r.draft.comic.copy(status = ReadStatus.DROPPED), statusSet = true)
                ImportPlanner.rematch(r, d, shelf)
            } else r
        })
    }

    fun editRow(rowId: Int, title: String, altsText: String, chapter: String, score: Double?, status: ReadStatus?) =
        updateRow(rowId) { r ->
            val alts = altsText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val comic = r.draft.comic.copy(
                title = TitleKeys.cleanTitle(title).ifEmpty { r.draft.comic.title },
                altTitles = TitleKeys.dedupe(alts, title),
                chapter = chapter.replace(',', '.').toDoubleOrNull(),
                score = score,
                status = status ?: ReadStatus.PLAN_TO_READ,
            )
            ImportPlanner.rematch(r, r.draft.copy(comic = comic, statusSet = status != null), shelf)
        }

    private fun updateRow(rowId: Int, f: (PlanRow) -> PlanRow) =
        _ui.update { u -> u.copy(rows = u.rows.map { if (it.rowId == rowId) f(it) else it }) }

    fun runImport() = viewModelScope.launch {
        val u = _ui.value
        _ui.update { it.copy(busy = true) }
        val outcome = c.repository.runImport(u.rows, u.defaultStatus)
        // A ToonShelf backup also carries the card collection.
        val (cards, binders) = if (u.format == ImportFormat.JSON && !ShelfFile.isShelf(u.text)) CardJson.decode(u.text) else emptyList<com.splishsplash.toonshelf.data.Card>() to emptyList()
        val restoredCards = if (cards.isNotEmpty() || binders.isNotEmpty()) c.cards.restore(cards, binders) else 0
        if (u.lookupOnline) {
            // Only entries still missing a cover or most of their info get looked up.
            val ids = (outcome.addedIds + outcome.updatedIds).filter { id -> c.repository.get(id)?.needsLookup() == true }
            if (ids.isNotEmpty()) c.enricher.start(ids)
        }
        _ui.update {
            it.copy(
                busy = false,
                done = "Added ${outcome.addedIds.size} · Updated ${outcome.updatedIds.size}" +
                    if (restoredCards > 0) " · $restoredCards cards restored" else "",
            )
        }
    }
}
