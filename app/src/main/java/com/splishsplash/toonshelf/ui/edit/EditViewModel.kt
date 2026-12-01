package com.splishsplash.toonshelf.ui.edit

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.TitleKeys
import com.splishsplash.toonshelf.data.findCollisions
import com.splishsplash.toonshelf.data.formatNumber
import com.splishsplash.toonshelf.data.liveMatches
import com.splishsplash.toonshelf.data.fillIdsFrom
import com.splishsplash.toonshelf.data.sourceKeys
import com.splishsplash.toonshelf.online.OnlineMapping
import com.splishsplash.toonshelf.online.OnlineResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class EditForm(
    val id: Long = 0,
    val kind: MediaKind = MediaKind.COMIC,
    val title: String = "",
    val alts: List<String> = emptyList(),
    val status: ReadStatus = ReadStatus.READING,
    val type: ComicType? = null,
    val chapter: String = "",
    val total: String = "",
    val score: Double? = null,
    val coverUri: String? = null,
    val link: String = "",
    val review: String = "",
    /** Holds the entry's source ids (MangaDex, AniList, …); only those fields are used. */
    val links: Comic = Comic(title = ""),
    val addedAt: Long = 0,
    val extraChapters: Int = 0,
) {
    val isNew get() = id == 0L

    fun toComic(): Comic = baseComic().fillIdsFrom(links)

    // Built on [links] (the entry as stored, or what a lookup / draft brought), so what the form doesn't
    // show (genres, dates, cover link, new-chapter info) is kept when you save.
    private fun baseComic(): Comic = links.copy(
        id = id,
        kind = kind,
        title = TitleKeys.cleanTitle(title),
        altTitles = TitleKeys.dedupe(alts, title),
        type = if (kind == MediaKind.COMIC) type else null,
        status = status,
        chapter = if (kind.hasProgress) chapter.replace(',', '.').toDoubleOrNull() else null,
        totalChapters = total.toIntOrNull(),
        score = score,
        review = review.trim(),
        coverUri = coverUri,
        link = link.trim().ifEmpty { null },
        addedAt = addedAt,
        extraChapters = extraChapters,
    )

    companion object {
        fun from(c: Comic) = EditForm(
            id = c.id, kind = c.kind, title = c.title, alts = c.altTitles, status = c.status, type = c.type,
            chapter = c.chapter?.let(::formatNumber).orEmpty(), total = c.totalChapters?.toString().orEmpty(),
            score = c.score, coverUri = c.coverUri, review = c.review,
            // An AniList / MyAnimeList page isn't where you read it: leave the Link box for that.
            link = c.link?.takeUnless(com.splishsplash.toonshelf.data.ReadSite::isInfoPage).orEmpty(),
            links = c, addedAt = c.addedAt, extraChapters = c.extraChapters,
        )
    }
}

data class OnlineSearch(
    val query: String = "",
    val loading: Boolean = false,
    /** Results from every active source, in source order (MangaDex first). */
    val results: List<OnlineResult> = emptyList(),
    val error: String? = null,
    /** Sources that failed this search, shown as a small note. */
    val failed: List<String> = emptyList(),
    /** "SOURCE:id" → title of the shelf entry it already matches. */
    val onShelf: Map<String, String> = emptyMap(),
    val picking: Boolean = false,
    /** Sources still answering while the first results are already showing. */
    val waiting: List<String> = emptyList(),
)

sealed interface SaveOutcome {
    data class Saved(val id: Long) : SaveOutcome
    data class Collision(val existing: List<Comic>) : SaveOutcome
}

class EditViewModel(private val c: AppContainer, private val editId: Long, startKind: MediaKind = MediaKind.COMIC, val findOnly: Boolean = false) : ViewModel() {
    /** Find-online mode: set when a result was picked, so the screen saves and closes. */
    private val _picked = MutableStateFlow(false)
    val picked: StateFlow<Boolean> = _picked.asStateFlow()

    private val _form = MutableStateFlow(EditForm(kind = startKind))
    val form: StateFlow<EditForm> = _form.asStateFlow()

    private val _loaded = MutableStateFlow(editId == 0L)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _search = MutableStateFlow<OnlineSearch?>(null)
    val search: StateFlow<OnlineSearch?> = _search.asStateFlow()

    private val _collision = MutableStateFlow<List<Comic>>(emptyList())
    val collision: StateFlow<List<Comic>> = _collision.asStateFlow()

    /** Covers copied during this edit; any not saved are deleted when the screen closes. */
    private val copiedCovers = mutableSetOf<String>()
    private var saved = false
    private var searchJob: Job? = null

    val shelfMatches: StateFlow<List<Comic>> = combine(_form, c.repository.comics) { f, all ->
        if (!f.isNew) emptyList() else liveMatches(all, f.title, kind = f.kind).take(4)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        // Opened pre-filled ("Already read" in Recommendations, a shared page for something new).
        if (editId == 0L) c.takeDraft()?.let { d -> _form.value = EditForm.from(d.copy(id = 0)).copy(link = d.link.orEmpty()) }
        if (editId != 0L) viewModelScope.launch {
            c.repository.get(editId)?.let { _form.value = EditForm.from(it) }
            _loaded.value = true
            if (findOnly) openSearch()
        }
    }

    fun update(block: (EditForm) -> EditForm) = _form.update(block)

    /** Switching what this is drops the online links, since source ids belong to one kind. */
    fun setKind(kind: MediaKind) = _form.update { f ->
        if (f.kind == kind) f else f.copy(kind = kind, links = Comic(title = ""), type = if (kind == MediaKind.COMIC) f.type else null)
    }

    fun addAlt(alt: String) {
        val t = TitleKeys.cleanTitle(alt)
        if (t.isEmpty()) return
        _form.update { it.copy(alts = TitleKeys.dedupe(it.alts + t, it.title)) }
    }

    fun removeAlt(alt: String) = _form.update { it.copy(alts = it.alts - alt) }

    fun bumpChapter(delta: Int) = _form.update { f ->
        val v = ((f.chapter.replace(',', '.').toDoubleOrNull() ?: 0.0) + delta).coerceAtLeast(0.0)
        f.copy(chapter = formatNumber(v))
    }

    fun pickGallery(uri: Uri) = viewModelScope.launch {
        val path = c.repository.copyCover(uri) ?: return@launch
        copiedCovers += path
        _form.update { it.copy(coverUri = path) }
    }

    fun setCoverUrl(url: String?) = _form.update { it.copy(coverUri = url?.trim()?.ifEmpty { null }) }

    // ------------------------------------------------------------------ Find online

    fun openSearch() {
        val q = _form.value.title.trim()
        _search.value = OnlineSearch(query = q)
        if (q.isNotEmpty()) runSearch(q)
    }

    fun closeSearch() { searchJob?.cancel(); _search.value = null }

    fun runSearch(query: String) {
        searchJob?.cancel()
        _search.update { (it ?: OnlineSearch()).copy(query = query, loading = true, error = null) }
        searchJob = viewModelScope.launch {
            if (c.lookup.activeSources(_form.value.kind).isEmpty()) {
                val hint = if (_form.value.kind == MediaKind.MOVIE) "Movies are looked up on TMDB: add your free TMDB key in Settings."
                else "The online sources for this are switched off in Settings."
                _search.update { it?.copy(loading = false, error = hint) }
                return@launch
            }
            val sources = c.lookup.activeSources(_form.value.kind)
            val order = sources.map { it.source }
            val shelf = c.repository.comics.first()
            val selfId = _form.value.id
            val done = mutableListOf<com.splishsplash.toonshelf.online.SourceResults>()
            _search.update { it?.copy(results = emptyList(), failed = emptyList(), onShelf = emptyMap(), waiting = sources.map { s -> s.source.label }) }
            c.lookup.searchEach(query, _form.value.kind).collect { r ->
                done += r
                // Keep source order (MangaDex first) so the list doesn't reshuffle as answers arrive.
                val list = done.sortedBy { order.indexOf(it.source) }.flatMap { it.results }
                val failed = done.filter { it.error != null }.map { it.source.label }
                val onShelf = list.mapNotNull { x ->
                    val key = "${x.source.name}:${x.id}"
                    val hit = shelf.firstOrNull { s -> s.id != selfId && (key in s.sourceKeys() || TitleKeys.keys(s).any { it in x.keys() }) }
                    hit?.let { key to it.title }
                }.toMap()
                val waiting = sources.filter { s -> done.none { it.source == s.source } }.map { it.source.label }
                val finished = waiting.isEmpty()
                val error = when {
                    list.isNotEmpty() || !finished -> null
                    failed.size == done.size -> "No connection. You can still fill it in by hand."
                    else -> "Nothing found — you can still fill it in by hand."
                }
                _search.update { it?.copy(loading = !finished && list.isEmpty(), results = list, failed = failed, onShelf = onShelf, error = error, waiting = waiting) }
            }
        }
    }

    /** Fills the form from [result]; [title] (one of its titles, or what you typed) becomes the main title if given. */
    fun pick(result: OnlineResult, title: String? = null) = viewModelScope.launch {
        _search.update { it?.copy(picking = true) }
        val full = c.lookup.details(result)
        val current = _form.value.toComic()
        val cover = if (current.coverUri == null) c.repository.coverFor(full)?.also { if (it.startsWith("/")) copiedCovers += it } else null
        val adopted = OnlineMapping.adopt(current, full, coverUri = cover)
        val main = title?.trim()?.takeIf { it.isNotEmpty() } ?: adopted.title
        val alts = if (main == adopted.title) adopted.altTitles else TitleKeys.dedupe(listOf(adopted.title) + adopted.altTitles, main)
        _form.update { f ->
            f.copy(
                title = main,
                alts = alts,
                coverUri = adopted.coverUri,
                total = adopted.totalChapters?.toString() ?: f.total,
                type = adopted.type,
                links = adopted,
            )
        }
        c.enricher.resolved(_form.value.id)
        closeSearch()
        if (findOnly) _picked.value = true
    }

    // ------------------------------------------------------------------ Save

    /** Hard check on Save: any key equal, or a shared source id, excluding the entry itself. */
    suspend fun save(force: Boolean = false): SaveOutcome? {
        val f = _form.value
        if (f.title.isBlank()) return null
        val comic = f.toComic()
        if (!force) {
            val hits = findCollisions(c.repository.comics.first(), comic.title, comic.altTitles, comic.sourceKeys(), comic.id, comic.kind)
            if (hits.isNotEmpty()) { _collision.value = hits; return SaveOutcome.Collision(hits) }
        }
        _collision.value = emptyList()
        val id = if (f.isNew) c.repository.add(comic) else { c.repository.update(comic); comic.id }
        saved = true
        return SaveOutcome.Saved(id)
    }

    suspend fun mergeInto(existing: Comic): Long {
        val comic = _form.value.toComic()
        c.repository.mergeNewInto(existing.id, comic)
        saved = true
        _collision.value = emptyList()
        return existing.id
    }

    fun dismissCollision() { _collision.value = emptyList() }

    override fun onCleared() {
        val keep = if (saved) _form.value.coverUri else null
        copiedCovers.filter { it != keep }.forEach(c.repository::discardCover)
    }
}
