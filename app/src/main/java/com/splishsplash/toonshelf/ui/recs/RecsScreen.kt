package com.splishsplash.toonshelf.ui.recs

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
class RecsViewModel(private val c: AppContainer, val section: Section) : ViewModel() {
    val kinds: List<Kind> = Kind.entries.filter { it.mediaKind.section == section }

    data class UiState(
        val loading: Boolean = true,
        val results: List<Rec> = emptyList(),
        val basedOn: List<String> = emptyList(),
        val error: String? = null,
        val note: String? = null,
        val hasMore: Boolean = false,
        val loadingMore: Boolean = false,
    )

    private val _filters = MutableStateFlow(Filters())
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

    private fun hidden(): Set<String> = c.prefs.recsHidden.value

    private fun keep(r: Rec, f: Filters): Boolean =
        r.key !in hidden() && shelf?.has(r) != true && Recommendations.matches(r, f.let { if (r.kind == Kind.MOVIE) it.copy(statuses = emptySet()) else it })

    fun load() {
        val f = _filters.value
        page = 1
        _state.value = UiState(loading = true)
        viewModelScope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { fetch(f, firstPage = true) } }
            _state.value = r.fold(
                { (list, more, based, note) ->
                    UiState(
                        loading = false, results = list, basedOn = based, hasMore = more, note = note,
                        error = if (list.isEmpty()) (if (f.any) "Nothing matches those filters. Try fewer." else "No recommendations yet. Rate a few titles you liked, or pick some filters.") else null,
                    )
                },
                { e -> UiState(loading = false, error = if (e is java.io.IOException) Http.explain(e, "the recommendations") else "Couldn't load recommendations.") },
            )
        }
    }

    fun loadMore() {
        if (_state.value.loadingMore || !_state.value.hasMore) return
        val f = _filters.value
        page++
        _state.value = _state.value.copy(loadingMore = true)
        viewModelScope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { fetch(f, firstPage = false) } }
            val s = _state.value
            _state.value = r.fold(
                { (list, more) -> s.copy(results = (s.results + list).distinctBy { it.key }, hasMore = more, loadingMore = false) },
                { s.copy(loadingMore = false, hasMore = false) },
            )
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
            if (firstPage) {
                val seeds = Recommendations.seeds(pool, 12) { it.anilistId }
                if (seeds.isNotEmpty()) {
                    val forYou = runCatching { Recommendations.parseForYou(Recommendations.anilist(Recommendations.forYouQuery(seeds.map { it.anilistId!! })), seeds) }
                        .getOrDefault(emptyList())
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
                if (!next || (t > 0 && kept >= 8)) return@repeat
                if (t > 0) { page++; kotlinx.coroutines.delay(800) }
                val q = Recommendations.discoverQuery(type, f, genres, shelf?.anilist?.toList().orEmpty(), page)
                val (found, hasNext) = Recommendations.parseDiscover(Recommendations.anilist(q))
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
                    Recommendations.parseGenres(Recommendations.tmdb(key, "genre/tv/list").orEmpty()) + Recommendations.parseGenres(Recommendations.tmdb(key, "genre/movie/list").orEmpty())
                }.getOrDefault(emptyMap())
                for (movie in listOf(false, true)) {
                    val kind = if (movie) Kind.MOVIE else Kind.TV
                    if (f.kinds.isNotEmpty() && kind !in f.kinds) continue
                    val mediaKind = if (movie) com.splishsplash.toonshelf.data.MediaKind.MOVIE else com.splishsplash.toonshelf.data.MediaKind.SHOW
                    val path = if (movie) "movie" else "tv"
                    if (firstPage) {
                        val seeds = Recommendations.seeds(mine.filter { it.kind == mediaKind }, 5) { it.tmdbId }
                        seeds.forEach { s ->
                            runCatching { Recommendations.tmdb(key, "$path/${s.tmdbId}/recommendations") }.getOrNull()?.let { json ->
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
                    runCatching { Recommendations.tmdb(key, "discover/$path", params) }.getOrNull()?.let { json ->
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

    fun add(r: Rec, done: (String) -> Unit) = viewModelScope.launch {
        c.repository.add(r.toComic())
        _state.value = _state.value.copy(results = _state.value.results.filter { it.key != r.key })
        done(r.title)
    }

    fun hide(r: Rec) {
        c.prefs.hideRec(r.key)
        _state.value = _state.value.copy(results = _state.value.results.filter { it.key != r.key })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecsScreen(vm: RecsViewModel, onBack: () -> Unit) {
    val f by vm.filters.collectAsStateWithLifecycle()
    val st by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var genreDialog by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val plan = if (vm.section == Section.READ) "Plan to read" else "Plan to watch"
    fun open(link: String?) {
        link ?: return
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
    }

    Scaffold(containerColor = cs.background, topBar = { BackBar("Recommendations", onBack) }) { pad ->
        LazyVerticalGrid(
            GridCells.Fixed(2), Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Filters.
            item(span = { GridItemSpan(2) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            if (!f.any) (if (st.basedOn.isEmpty()) "For you" else "For you, from " + st.basedOn.joinToString(", ")) else "Matching your filters",
                            Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        if (f.any) TextButton(onClick = { vm.setFilters(Filters()) }) { Text("Clear") }
                    }
                    st.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.tertiary) }
                }
            }
            if (st.loading) item(span = { GridItemSpan(2) }) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            st.error?.let { e -> item(span = { GridItemSpan(2) }) { Text(e, color = cs.onSurfaceVariant) } }
            items(st.results, key = { it.key }) { r ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CoverImage(r.title, r.cover, Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { open(r.link) }, shape = RoundedCornerShape(10.dp), initialsSize = 22)
                    Text(r.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(r.kind.label.removeSuffix("s"), r.status, r.year?.toString(), r.score?.let { "${it / 10.0}★" }).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (r.genres.isNotEmpty()) Text(r.genres.take(3).joinToString(", "), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (r.because.isNotEmpty()) Text("Because you liked " + r.because.take(2).joinToString(" & "), style = MaterialTheme.typography.labelSmall, color = cs.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        ToonButton(onClick = { vm.add(r) { t -> Toast.makeText(context, "$t added to $plan", Toast.LENGTH_SHORT).show() } }, small = true, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text("+ $plan", maxLines = 1) }
                        TextButton(onClick = { vm.hide(r) }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Not for me", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
            if (st.hasMore && !st.loading) item(span = { GridItemSpan(2) }) {
                LaunchedEffect(st.results.size) { vm.loadMore() }
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    if (st.loadingMore) CircularProgressIndicator() else ToonButton(onClick = vm::loadMore, kind = ButtonKind.OUTLINED, small = true) { Text("More") }
                }
            }
        }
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
