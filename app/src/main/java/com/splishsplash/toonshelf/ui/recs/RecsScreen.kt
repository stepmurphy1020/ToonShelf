package com.splishsplash.toonshelf.ui.recs

import com.splishsplash.toonshelf.data.labelFor
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.Section
import com.splishsplash.toonshelf.online.Http
import com.splishsplash.toonshelf.online.Recommendations
import com.splishsplash.toonshelf.online.Recommendations.Filters
import com.splishsplash.toonshelf.online.Recommendations.Kind
import com.splishsplash.toonshelf.online.Recommendations.Rec
import com.splishsplash.toonshelf.online.Recommendations.Sort
import com.splishsplash.toonshelf.online.Recommendations.Status
import com.splishsplash.toonshelf.ui.components.BackBar
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.CoverImage
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Recommendations for the Read or Watch tab: "For you" from what you liked, or AniList / TMDB filtered your way. */
class RecsViewModel(private val c: AppContainer, val section: Section, startQuery: String = "") : ViewModel() {
    val kinds: List<Kind> = Kind.entries.filter { it.mediaKind.section == section }

    /** Your reading sites (Settings › Where you read): the panel's "Read on …" searches the first. */
    val readSites = c.prefs.readSites

    data class UiState(
        val loading: Boolean = true,
        val results: List<Rec> = emptyList(),
        val basedOn: List<String> = emptyList(),
        val error: String? = null,
        val note: String? = null,
        val hasMore: Boolean = false,
        val loadingMore: Boolean = false,
    )

    private val _filters = MutableStateFlow(Filters(query = startQuery))
    val filters: StateFlow<Filters> = _filters.asStateFlow()
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    val genres: List<String> = Recommendations.ALL_GENRES_ANILIST.split(',') +
        if (section == Section.WATCH) listOf("Crime", "Documentary", "Family", "History", "War", "Western") else emptyList()

    private var page = 1
    private var shelf: Recommendations.Shelf? = null
    private var mine: List<Comic> = emptyList()
    private var tmdbGenres: Map<Int, String> = emptyMap()

    init { load() }

    fun setFilters(f: Filters) { _filters.value = f; load() }

    private var countsJob: kotlinx.coroutines.Job? = null

    /**
     * Ongoing comics come without a chapter count (AniList leaves it blank): fill those in from
     * MangaUpdates in the background, a card at a time, so the page shows straight away.
     */
    private fun fillChapterCounts() {
        countsJob?.cancel()
        countsJob = viewModelScope.launch {
            val todo = _state.value.results.filter { it.count == null && it.kind.mediaKind == com.splishsplash.toonshelf.data.MediaKind.COMIC }
            for (r in todo) {
                val n = runCatching { withContext(Dispatchers.IO) { Recommendations.chaptersOut(r) } }.getOrNull() ?: continue
                _state.value = _state.value.copy(results = _state.value.results.map { if (it.key == r.key) it.copy(count = n) else it })
                kotlinx.coroutines.delay(250)
            }
        }
    }

    private fun hidden(): Set<String> = c.prefs.recsHidden.value

    private fun keep(r: Rec, f: Filters): Boolean =
        r.key !in hidden() && (f.query.isNotBlank() || shelf?.has(r) != true) &&
            Recommendations.matches(r, f.let { if (r.kind == Kind.MOVIE) it.copy(statuses = emptySet()) else it })

    /** The entry on your shelf this result is, if any (searching by name shows those too, with their status). */
    fun onShelf(r: Rec): Comic? {
        if (shelf?.has(r) != true) return null
        val titles = (listOf(r.title) + r.altTitles).map(com.splishsplash.toonshelf.data.TitleKeys::normalize).filter { it.isNotEmpty() }.toSet()
        return mine.firstOrNull { c ->
            (r.anilistId != null && c.anilistId == r.anilistId) || (r.malId != null && c.malId == r.malId) || (r.tmdbId != null && c.tmdbId == r.tmdbId) ||
                (listOf(c.title) + c.altTitles).any { com.splishsplash.toonshelf.data.TitleKeys.normalize(it) in titles }
        }
    }

    private var loadJob: kotlinx.coroutines.Job? = null

    /** AniList answers once per question per visit: the same filters again come from here. */
    private val answers = java.util.concurrent.ConcurrentHashMap<String, String>()
    /** "For you" doesn't depend on the filters (they're applied here), so it's asked once per visit. */
    private var forYouCache: List<Rec>? = null

    /**
     * Asks AniList, remembering the answer. If AniList says to slow down (its free limit is a few
     * dozen questions a minute), waits as long as it asks and tries once more, saying so on screen.
     */
    private suspend fun ask(query: String): String {
        answers[query]?.let { return it }
        val json = try {
            withContext(Dispatchers.IO) { Recommendations.anilist(query) }
        } catch (e: com.splishsplash.toonshelf.online.RateLimitedException) {
            val wait = e.retryAfterSeconds.coerceIn(3, 60)
            for (s in wait downTo 1) {
                _state.value = _state.value.copy(note = "AniList is busy, trying again in ${s}s…")
                kotlinx.coroutines.delay(1000)
            }
            _state.value = _state.value.copy(note = null)
            withContext(Dispatchers.IO) { Recommendations.anilist(query) }
        }
        answers[query] = json
        return json
    }

    /** TMDB, off the main thread. */
    private suspend fun tmdbIo(key: String, path: String, params: String = ""): String? =
        withContext(Dispatchers.IO) { Recommendations.tmdb(key, path, params) }

    fun load() {
        val f = _filters.value
        page = 1
        _state.value = UiState(loading = true)
        loadJob?.cancel()
        countsJob?.cancel()
        loadJob = viewModelScope.launch {
            // Wait until you've stopped tapping filters, so a few quick taps ask AniList once.
            kotlinx.coroutines.delay(500)
            val r = runCatching { fetch(f, firstPage = true) }
            if (r.exceptionOrNull() is kotlinx.coroutines.CancellationException) return@launch
            _state.value = r.fold(
                { (list, more, based, note) ->
                    UiState(
                        loading = false, results = list, basedOn = based, hasMore = more, note = note,
                        error = if (list.isEmpty()) (if (f.any) "Nothing matches those filters. Try fewer." else "No recommendations yet. Rate a few titles you liked, or pick some filters.") else null,
                    )
                },
                { e ->
                    UiState(loading = false, error = when (e) {
                        is com.splishsplash.toonshelf.online.RateLimitedException -> "AniList needs a short break (too many requests in a minute). Wait a minute, then change a filter or come back."
                        is java.io.IOException -> Http.explain(e, "the recommendations")
                        else -> "Couldn't load recommendations."
                    })
                },
            )
            fillChapterCounts()
        }
    }

    fun loadMore() {
        if (_state.value.loadingMore || !_state.value.hasMore) return
        val f = _filters.value
        page++
        _state.value = _state.value.copy(loadingMore = true)
        viewModelScope.launch {
            val r = runCatching { fetch(f, firstPage = false) }
            val s = _state.value
            _state.value = r.fold(
                { (list, more) -> s.copy(results = (s.results + list).distinctBy { it.key }, hasMore = more, loadingMore = false) },
                { s.copy(loadingMore = false, hasMore = false) },
            )
            fillChapterCounts()
        }
    }

    private data class Batch(val list: List<Rec>, val more: Boolean, val basedOn: List<String> = emptyList(), val note: String? = null)

    private suspend fun fetch(f: Filters, firstPage: Boolean): Batch {
        if (firstPage) {
            mine = c.repository.getAll().filter { it.kind.section == section }
            shelf = Recommendations.Shelf.of(mine)
        }
        val wantAnilist = section == Section.READ || f.kinds.isEmpty() || Kind.ANIME in f.kinds
        val wantTmdb = section == Section.WATCH && (f.kinds.isEmpty() || Kind.TV in f.kinds || Kind.MOVIE in f.kinds)
        val parts = mutableListOf<List<Rec>>()
        var more = false
        val based = mutableListOf<String>()
        var note: String? = null

        if (wantAnilist) {
            val type = if (section == Section.READ) "MANGA" else "ANIME"
            val pool = mine.filter { section == Section.READ || it.kind == com.splishsplash.toonshelf.data.MediaKind.ANIME }
            if (firstPage && f.query.isBlank()) {
                val seeds = Recommendations.seeds(pool, 12) { it.anilistId }
                if (seeds.isNotEmpty()) {
                    val forYou = forYouCache ?: runCatching { Recommendations.parseForYou(ask(Recommendations.forYouQuery(seeds.map { it.anilistId!! })), seeds) }
                        .getOrDefault(emptyList()).also { if (it.isNotEmpty()) forYouCache = it }
                    parts += forYou.filter { keep(it, f) }
                    based += seeds.take(4).map { it.title }
                }
            }
            val genres = f.genres.toList().ifEmpty { if (!f.any) Recommendations.topGenres(pool, 2) else emptyList() }
            // When most of a page is already on your shelf, read on a little so there's something to show.
            val tries = 3
            var kept = 0
            var next = true
            repeat(tries) { t ->
                if (!next || (t > 0 && kept >= 4)) return@repeat
                if (t > 0) { page++; kotlinx.coroutines.delay(1500) }
                val q = Recommendations.discoverQuery(type, f, genres, if (f.query.isNotBlank()) emptyList() else shelf?.anilist?.toList().orEmpty(), page)
                val (found, hasNext) = Recommendations.parseDiscover(ask(q))
                val ok = found.filter { keep(it, f) }
                parts += ok; kept += ok.size; next = hasNext
            }
            more = more || next
        }

        if (wantTmdb) {
            val key = c.prefs.tmdbKey.value?.trim()?.ifEmpty { null }
            if (key == null) note = "Add your TMDB key in Settings › Online sources for TV show and movie recommendations."
            else {
                if (tmdbGenres.isEmpty()) tmdbGenres = runCatching {
                    Recommendations.parseGenres(tmdbIo(key, "genre/tv/list").orEmpty()) + Recommendations.parseGenres(tmdbIo(key, "genre/movie/list").orEmpty())
                }.getOrDefault(emptyMap())
                for (movie in listOf(false, true)) {
                    val kind = if (movie) Kind.MOVIE else Kind.TV
                    if (f.kinds.isNotEmpty() && kind !in f.kinds) continue
                    val mediaKind = if (movie) com.splishsplash.toonshelf.data.MediaKind.MOVIE else com.splishsplash.toonshelf.data.MediaKind.SHOW
                    val path = if (movie) "movie" else "tv"
                    if (firstPage && f.query.isBlank()) {
                        val seeds = Recommendations.seeds(mine.filter { it.kind == mediaKind }, 5) { it.tmdbId }
                        seeds.forEach { s ->
                            runCatching { tmdbIo(key, "$path/${s.tmdbId}/recommendations") }.getOrNull()?.let { json ->
                                parts += Recommendations.parseTmdb(json, movie, tmdbGenres, listOf(s.title), (Recommendations.strength(s) ?: 7.0) / 7.0).filter { keep(it, f) }
                            }
                        }
                        based += seeds.take(2).map { it.title }
                    }
                    val wanted = f.genres.ifEmpty { if (!f.any) Recommendations.topGenres(mine.filter { it.kind == mediaKind }, 2).toSet() else emptySet() }
                    val ids = wanted.mapNotNull { g -> tmdbGenres.entries.firstOrNull { (_, n) -> n.equals(g, true) || (g.equals("Sci-Fi", true) && n.contains("Science Fiction", true)) || n.contains(g, true) }?.key }.distinct()
                    val params = buildList {
                        add("sort_by=" + f.sort.tmdb.let { if (movie && it.startsWith("first_air_date")) "primary_release_date.desc" else it })
                        add("vote_count.gte=" + if (f.sort == Sort.NEWEST) 20 else 150)
                        add("page=$page")
                        if (ids.isNotEmpty()) add("with_genres=" + ids.joinToString(","))
                        if (!movie) f.statuses.mapNotNull { it.tmdb }.takeIf { it.isNotEmpty() }?.let { add("with_status=" + it.joinToString("|")) }
                    }.joinToString("&")
                    // Searching by name: TMDB's search; otherwise its catalogue with your filters.
                    runCatching {
                        if (f.query.isNotBlank()) tmdbIo(key, "search/$path", "query=${Http.enc(f.query.trim())}&page=$page")
                        else tmdbIo(key, "discover/$path", params)
                    }.getOrNull()?.let { json ->
                        parts += Recommendations.parseTmdb(json, movie, tmdbGenres).filter { keep(it, f) }
                        more = more || org.json.JSONObject(json).optInt("total_pages") > page
                    }
                }
            }
        }

        // For-you picks first (strongest first), then the rest, taking turns between sources.
        val (forYou, rest) = parts.flatten().distinctBy { it.key }.partition { it.because.isNotEmpty() }
        val mixed = forYou.sortedByDescending { it.weight } + interleave(parts.map { p -> p.filter { it.because.isEmpty() } })
        return Batch(mixed.distinctBy { it.key }, more, based.distinct(), note)
    }

    private fun interleave(lists: List<List<Rec>>): List<Rec> {
        val out = ArrayList<Rec>()
        val its = lists.map { it.iterator() }
        while (its.any { it.hasNext() }) its.forEach { if (it.hasNext()) out += it.next() }
        return out
    }

    /** Adds it to your shelf: Plan to read / watch, or Reading when you're starting it now ([reading]). */
    val readInApp = c.prefs.readInApp

    fun add(r: Rec, reading: Boolean = false, added: (Long) -> Unit = {}, done: (String) -> Unit) = viewModelScope.launch {
        val id = c.repository.add(r.toComic().let { if (reading) it.copy(status = com.splishsplash.toonshelf.data.ReadStatus.READING, startedAt = System.currentTimeMillis()) else it })
        // Reading it now on your site: a page you share back soon after becomes its link.
        if (reading) c.prefs.noteLookingFor(id)
        added(id)
        _state.value = _state.value.copy(results = _state.value.results.filter { it.key != r.key })
        done(r.title)
    }

    /** Already read / watched it: off this list, and the Add screen opens with it filled in to finish. */
    fun alreadyDone(r: Rec) {
        val done = r.toComic().copy(status = com.splishsplash.toonshelf.data.ReadStatus.COMPLETED, chapter = r.count?.toDouble())
        c.offerDraft(done)
        _state.value = _state.value.copy(results = _state.value.results.filter { it.key != r.key })
    }

    val hiddenKeys = c.prefs.recsHidden
    fun hiddenTitles() = c.prefs.recHiddenTitles()
    fun unhide(keys: Set<String>?) { c.prefs.unhideRecs(keys); load() }

    fun hide(r: Rec) {
        c.prefs.hideRec(r.key, r.title)
        _state.value = _state.value.copy(results = _state.value.results.filter { it.key != r.key })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecsScreen(vm: RecsViewModel, onBack: () -> Unit, onAddDraft: (com.splishsplash.toonshelf.data.MediaKind) -> Unit = {}, onOpenEntry: (Long) -> Unit = {}, onReadIn: (Long, String) -> Unit = { _, _ -> }) {
    val title = if (vm.filters.collectAsStateWithLifecycle().value.query.isNotBlank()) "Find new" else "Recommendations"
    val f by vm.filters.collectAsStateWithLifecycle()
    val st by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var genreDialog by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val plan = if (vm.section == Section.READ) "Plan to read" else "Plan to watch"
    fun open(link: String?) {
        link ?: return
        com.splishsplash.toonshelf.ui.components.openReadingLink(context, link)
    }

    var asList by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var details by remember { mutableStateOf<Rec?>(null) }
    val sites by vm.readSites.collectAsStateWithLifecycle()
    fun added(r: Rec) = vm.add(r) { t -> Toast.makeText(context, "$t added to $plan", Toast.LENGTH_SHORT).show() }

    val hiddenNow by vm.hiddenKeys.collectAsStateWithLifecycle()
    var showHidden by remember { mutableStateOf(false) }
    if (showHidden) {
        val titles = remember(hiddenNow) { vm.hiddenTitles() }
        val named = hiddenNow.filter { it in titles }.sortedBy { titles[it]!!.lowercase() }
        val unnamed = hiddenNow.size - named.size
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showHidden = false },
            title = { Text("Hidden (${hiddenNow.size})") },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    if (hiddenNow.isEmpty()) item { Text("Nothing hidden.") }
                    items(named.size) { i ->
                        val k = named[i]
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(titles[k]!!, Modifier.weight(1f), maxLines = 2)
                            androidx.compose.material3.TextButton(onClick = { vm.unhide(setOf(k)) }) { Text("Bring back") }
                        }
                    }
                    if (unnamed > 0) item {
                        Text("$unnamed more hidden before names were saved. Bring all back to see them again.",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { showHidden = false }) { Text("Done") } },
            dismissButton = {
                if (hiddenNow.isNotEmpty()) androidx.compose.material3.TextButton(onClick = { vm.unhide(null); showHidden = false }) { Text("Bring all back") }
            },
        )
    }

    Scaffold(containerColor = cs.background, topBar = {
        BackBar(title, onBack) {
            if (hiddenNow.isNotEmpty()) androidx.compose.material3.TextButton(onClick = { showHidden = true }) { Text("Hidden (${hiddenNow.size})") }
            androidx.compose.material3.IconButton(onClick = { asList = !asList }) {
                androidx.compose.material3.Icon(
                    if (asList) com.splishsplash.toonshelf.ui.components.ShelfIcons.Grid else com.splishsplash.toonshelf.ui.components.ShelfIcons.Sets,
                    if (asList) "Show as posters" else "Show as a list",
                )
            }
        }
    }) { pad ->
        LazyVerticalGrid(
            GridCells.Fixed(if (asList) 1 else 2), Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(if (asList) 10.dp else 14.dp),
        ) {
            // Filters.
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Search by name: everything that matches (not on your shelf yet), with the same buttons.
                    var typed by remember { mutableStateOf(f.query) }
                    androidx.compose.material3.OutlinedTextField(
                        typed, { typed = it; vm.setFilters(f.copy(query = it)) }, Modifier.fillMaxWidth(), singleLine = true,
                        shape = androidx.compose.foundation.shape.CircleShape,
                        placeholder = { Text(if (vm.section == Section.READ) "Find a comic by name" else "Find a show, anime or movie") },
                        trailingIcon = { if (typed.isNotEmpty()) TextButton(onClick = { typed = ""; vm.setFilters(f.copy(query = "")) }) { Text("Clear") } },
                    )
                    @Composable fun row(content: @Composable () -> Unit) = LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() } } }
                    row {
                        vm.kinds.forEach { k ->
                            ToonChip(selected = k in f.kinds, onClick = { vm.setFilters(f.copy(kinds = if (k in f.kinds) f.kinds - k else f.kinds + k)) }, label = k.label)
                        }
                    }
                    row {
                        Status.entries.forEach { s ->
                            ToonChip(selected = s in f.statuses, onClick = { vm.setFilters(f.copy(statuses = if (s in f.statuses) f.statuses - s else f.statuses + s)) }, label = s.label)
                        }
                    }
                    row {
                        ToonChip(selected = f.genres.isNotEmpty(), onClick = { genreDialog = true }, label = if (f.genres.isEmpty()) "Genres ▾" else "Genres: ${f.genres.joinToString(", ")} ▾")
                        Sort.entries.forEach { s -> ToonChip(selected = f.sort == s, onClick = { vm.setFilters(f.copy(sort = s)) }, label = s.label) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (f.query.isNotBlank()) "Results for \"${f.query.trim()}\" not on your shelf"
                            else if (!f.any) (if (st.basedOn.isEmpty()) "For you" else "For you, from " + st.basedOn.joinToString(", ")) else "Matching your filters",
                            Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        if (f.any) TextButton(onClick = { vm.setFilters(Filters()) }) { Text("Clear") }
                    }
                    st.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.tertiary) }
                }
            }
            if (st.loading) item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            st.error?.let { e -> item(span = { GridItemSpan(maxLineSpan) }) { Text(e, color = cs.onSurfaceVariant) } }
            items(st.results, key = { it.key }) { r ->
                if (asList) Column {
                    val have = vm.onShelf(r)
                    RecRow(r, plan, have, onOpen = { if (have != null) onOpenEntry(have.id) else details = r }, onAdd = { added(r) }, onHide = { vm.hide(r) })
                    androidx.compose.material3.HorizontalDivider(Modifier.padding(top = 10.dp), color = cs.outlineVariant)
                }
                else vm.onShelf(r).let { have -> RecPoster(r, have, onOpen = { if (have != null) onOpenEntry(have.id) else details = r }, onAdd = { added(r) }, onHide = { vm.hide(r) }) }
            }
            if (st.hasMore && !st.loading) item(span = { GridItemSpan(maxLineSpan) }) {
                LaunchedEffect(st.results.size) { vm.loadMore() }
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    if (st.loadingMore) CircularProgressIndicator() else ToonButton(onClick = vm::loadMore, kind = ButtonKind.OUTLINED, small = true) { Text("More") }
                }
            }
        }
    }

    details?.let { r ->
        RecDetails(
            r, plan, readOn = sites.firstOrNull().takeIf { r.kind.mediaKind == com.splishsplash.toonshelf.data.MediaKind.COMIC },
            onDismiss = { details = null },
            onOpen = { open(it) },
            onAdd = { added(r); details = null },
            onRead = { site ->
                // Reading it now: it goes on your shelf as Reading, then the site opens (in its app when it has one).
                details = null
                if (!site.searchesItself) com.splishsplash.toonshelf.ui.components.copyTitle(context, r.title)
                val host = com.splishsplash.toonshelf.data.ReadSite.host(site.address)
                // Inside ToonShelf's reader (no address bar) unless the site has its own app (Webtoon, Tapas…).
                val inReader = vm.readInApp.value && com.splishsplash.toonshelf.ui.components.appFor(context, host) == null
                vm.add(r, reading = true, added = { id -> if (inReader) onReadIn(id, site.searchUrl(r.title)) }) { t ->
                    Toast.makeText(context, "$t added to Reading", Toast.LENGTH_SHORT).show()
                }
                if (!inReader) com.splishsplash.toonshelf.ui.components.openReadingLink(context, site.searchUrl(r.title), host, r.title)
            },
            onHide = { vm.hide(r); details = null },
            onDone = { vm.alreadyDone(r); details = null; onAddDraft(r.kind.mediaKind) },
        )
    }

    if (genreDialog) {
        var picked by remember { mutableStateOf(f.genres) }
        AlertDialog(
            onDismissRequest = { genreDialog = false },
            title = { Text("Genres") },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    vm.genres.forEach { g -> ToonChip(selected = g in picked, onClick = { picked = if (g in picked) picked - g else picked + g }, label = g) }
                }
            },
            confirmButton = { ToonButton(onClick = { genreDialog = false; vm.setFilters(f.copy(genres = picked)) }, small = true) { Text("Show") } },
            dismissButton = { TextButton(onClick = { picked = emptySet() }) { Text("None") } },
        )
    }
}


/** "8.6★" and "120 ch" / "24 ep" over a picture. */
@Composable
private fun Badges(r: Rec, modifier: Modifier = Modifier) {
    Box(modifier) {
        r.score?.let {
            Text(
                "${"%.1f".format(it / 10.0)}★", Modifier.align(Alignment.TopEnd).padding(6.dp)
                    .background(Color(0xFFFFC83D), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFF1A1A1A),
            )
        }
        r.count?.let { n ->
            Text(
                "$n ${if (r.kind.mediaKind == com.splishsplash.toonshelf.data.MediaKind.COMIC) "ch" else "ep"}",
                Modifier.align(Alignment.BottomStart).padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White,
            )
        }
    }
}

/** A poster: the picture (tap for details) with ✕ (not for me) and + (plan to read / watch) on it, then its title. */
@Composable
private fun RecPoster(r: Rec, have: Comic?, onOpen: () -> Unit, onAdd: () -> Unit, onHide: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onOpen)) {
            CoverImage(r.title, r.cover, Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), initialsSize = 22)
            Badges(r, Modifier.matchParentSize())
            // On your shelf: its status instead of the buttons.
            if (have != null) ShelfTag(have, Modifier.align(Alignment.TopStart).padding(6.dp))
            // ✕ top left, + bottom right: big enough to tap, out of the way of the badges.
            if (have == null) Box(
                Modifier.align(Alignment.TopStart).padding(6.dp).size(30.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f)).clickable(onClick = onHide),
                contentAlignment = Alignment.Center,
            ) { Text("✕", color = Color.White, fontWeight = FontWeight.Bold) }
            if (have == null) Box(
                Modifier.align(Alignment.BottomEnd).padding(6.dp).size(38.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .background(cs.primary).clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { Text("+", color = cs.onPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        }
        Text(r.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** A row: small picture (tap for details), title and one short line, + Plan and ✕. */
@Composable
private fun RecRow(r: Rec, plan: String, have: Comic?, onOpen: () -> Unit, onAdd: () -> Unit, onHide: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onOpen), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(78.dp).clip(RoundedCornerShape(8.dp))) {
            CoverImage(r.title, r.cover, Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp), initialsSize = 16)
            Badges(r, Modifier.matchParentSize())
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(r.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(r.kind.label.removeSuffix("s"), r.status, r.year?.toString()).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1)
            if (have != null) ShelfTag(have)
            else Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                ToonButton(onClick = onAdd, small = true, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("+ $plan", maxLines = 1) }
                TextButton(onClick = onHide) { Text("Not for me") }
            }
        }
    }
}

/** "Reading", "Plan to read", "Completed", "Dropped", "On hold" (Watching… for shows): it's on your shelf. */
@Composable
private fun ShelfTag(c: Comic, modifier: Modifier = Modifier) {
    val color = com.splishsplash.toonshelf.ui.theme.LocalStatusColors.current.of(c.status)
    Text(
        "✓ " + c.status.labelFor(c.kind),
        modifier.background(color, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
    )
}

/** Everything about one suggestion, with what you can do: read it, plan it, wave it away, or see its page. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RecDetails(
    r: Rec, plan: String, readOn: com.splishsplash.toonshelf.data.ReadSite?,
    onDismiss: () -> Unit, onOpen: (String?) -> Unit, onAdd: () -> Unit, onHide: () -> Unit, onRead: (com.splishsplash.toonshelf.data.ReadSite) -> Unit,
    onDone: () -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.width(130.dp).clip(RoundedCornerShape(10.dp))) {
                    CoverImage(r.title, r.cover, Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), initialsSize = 22)
                    Badges(r, Modifier.matchParentSize())
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(r.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    r.altTitles.firstOrNull()?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    Text(listOfNotNull(r.kind.label.removeSuffix("s"), r.status, r.year?.toString()).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                    if (r.genres.isNotEmpty()) Text(r.genres.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
            if (r.because.isNotEmpty()) Text("Because you liked " + r.because.take(3).joinToString(", "), style = MaterialTheme.typography.bodySmall, color = cs.primary)
            // Read it: on your main reading site, searched for its title.
            if (readOn != null) ToonButton(onClick = { onRead(readOn) }, modifier = Modifier.fillMaxWidth()) { Text("Read on ${readOn.name}") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToonButton(onClick = onAdd, modifier = Modifier.weight(1f), kind = if (readOn != null) ButtonKind.OUTLINED else ButtonKind.PRIMARY) { Text("+ $plan") }
                ToonButton(onClick = onHide, modifier = Modifier.weight(1f), kind = ButtonKind.OUTLINED) { Text("Not for me") }
            }
            // Already read / watched: add it as you've had it (status, chapters, score…) on the Add screen.
            ToonButton(onClick = onDone, modifier = Modifier.fillMaxWidth(), kind = ButtonKind.TONAL) {
                Text(if (r.kind.mediaKind == com.splishsplash.toonshelf.data.MediaKind.COMIC) "Already read" else "Already watched")
            }
            r.link?.let { link ->
                TextButton(onClick = { onOpen(link) }) { Text(if (link.contains("anilist.co")) "Open on AniList" else if (link.contains("themoviedb")) "Open on TMDB" else "Open its page") }
            }
            r.overview?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (readOn == null && r.kind.mediaKind == com.splishsplash.toonshelf.data.MediaKind.COMIC) Text(
                "Add the sites you read on in Settings › Where you read to get a Read on … button here.",
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
            )
        }
    }
}
