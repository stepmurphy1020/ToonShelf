@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)

package com.splishsplash.toonshelf.ui.detail

import com.splishsplash.toonshelf.data.TitleKeys
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import com.splishsplash.toonshelf.data.Series
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.splishsplash.toonshelf.ui.components.ThemedScaffold as Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.labelFor
import com.splishsplash.toonshelf.data.formatNumber
import com.splishsplash.toonshelf.data.linkedSources
import com.splishsplash.toonshelf.data.formatScore
import com.splishsplash.toonshelf.data.progressFraction
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.CoverImage
import com.splishsplash.toonshelf.ui.components.DetailCover
import com.splishsplash.toonshelf.ui.components.SpeechBubble
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonCard
import com.splishsplash.toonshelf.ui.components.hardShadow
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import com.splishsplash.toonshelf.ui.components.ProgressTrack
import com.splishsplash.toonshelf.ui.components.coverModel
import com.splishsplash.toonshelf.ui.library.FinishSheet
import com.splishsplash.toonshelf.ui.theme.LocalStatusColors
import com.splishsplash.toonshelf.ui.theme.Radii
import com.splishsplash.toonshelf.ui.theme.TabularNums
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import com.splishsplash.toonshelf.ui.components.ThemedPanel
import com.splishsplash.toonshelf.ui.components.ThemedHeading
import com.splishsplash.toonshelf.ui.components.ThemedBar
import com.splishsplash.toonshelf.ui.components.ThemedPill
import com.splishsplash.toonshelf.ui.components.ThemedBox
import com.splishsplash.toonshelf.ui.components.ThemedText
import com.splishsplash.toonshelf.ui.components.ThemedTitle
import com.splishsplash.toonshelf.ui.components.ThemedAction
import com.splishsplash.toonshelf.ui.components.ThemedStamp
import com.splishsplash.toonshelf.ui.components.ThemedKeyLine
import com.splishsplash.toonshelf.ui.components.entryNumber
import com.splishsplash.toonshelf.online.ReleaseCheck
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.text.style.TextOverflow

class DetailViewModel(private val c: AppContainer, val id: Long) : ViewModel() {
    /** null = still loading; Missing = deleted. */
    val comic: StateFlow<DetailState> = c.repository.observe(id)
        .map { if (it == null) DetailState.Missing else DetailState.Loaded(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailState.Loading)

    /** The entry's number on your shelf and how far through its tab you are. */
    val place: StateFlow<ShelfPlace?> = c.repository.comics.map { all ->
        val me = all.firstOrNull { it.id == id } ?: return@map null
        val tab = all.filter { it.kind.section == me.kind.section }.sortedWith(compareBy({ it.addedAt }, { it.id }))
        ShelfPlace(tab.indexOfFirst { it.id == id } + 1, tab.count { it.status == ReadStatus.COMPLETED }, tab.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Every season of this series on your shelf (this one included), with its shelf number. */
    val seasons: StateFlow<List<Pair<Comic, Int>>> = c.repository.comics.map { all ->
        val me = all.firstOrNull { it.id == id } ?: return@map emptyList()
        val tab = all.filter { it.kind.section == me.kind.section }.sortedWith(compareBy({ it.addedAt }, { it.id }))
        val number = tab.withIndex().associate { (i, x) -> x.id to i + 1 }
        Series.seasonsOf(me, tab).map { it to (number[it.id] ?: 0) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _finish = MutableStateFlow<Comic?>(null)
    val finish: StateFlow<Comic?> = _finish.asStateFlow()

    fun bump(delta: Int) = viewModelScope.launch {
        val before = c.repository.get(id) ?: return@launch
        val after = c.repository.bumpChapter(id, delta) ?: return@launch
        val total = after.totalChapters
        if (delta > 0 && total != null && after.status != ReadStatus.COMPLETED &&
            (before.chapter ?: 0.0) < total && (after.chapter ?: 0.0) >= total
        ) {
            // Settings › "Mark completed automatically": no prompt, just do it.
            if (c.prefs.autoComplete.value) c.repository.setStatus(id, ReadStatus.COMPLETED) else _finish.value = after
        }
    }

    fun addExtra() = viewModelScope.launch { c.repository.get(id)?.let { c.repository.setExtras(id, it.extraChapters + 1) } }
    fun setExtras(n: Int) = viewModelScope.launch { c.repository.setExtras(id, n) }
    fun setStatus(s: ReadStatus) = viewModelScope.launch { c.repository.setStatus(id, s); _finish.value = null }
    fun dismissFinish() { _finish.value = null }

    val readInApp = c.prefs.readInApp
    val firefoxApp = c.prefs.firefoxApp

    /** The sites you read on (Settings › Where you read). */
    val readSites = c.prefs.readSites

    /** You're about to look for it on a reading site: a page you share back to ToonShelf soon after is its link. */
    fun lookingFor() = c.prefs.noteLookingFor(id)

    /**
     * A TV show's seasons (TVmaze): episodes aired per season, for "S3 · E5". Loaded once per visit;
     * the total is kept up to date with what's aired, so Completed fills to the last episode out.
     */
    private val _seasons = MutableStateFlow<com.splishsplash.toonshelf.online.TvSeasons.Seasons?>(null)
    val tvSeasons: StateFlow<com.splishsplash.toonshelf.online.TvSeasons.Seasons?> = _seasons.asStateFlow()
    fun loadSeasons(comic: Comic) {
        val id = comic.tvmazeId ?: return
        if (comic.kind != MediaKind.SHOW || _seasons.value != null) return
        viewModelScope.launch {
            val s = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.splishsplash.toonshelf.online.TvSeasons.fetch(id) } }.getOrNull() ?: return@launch
            _seasons.value = s
            val now = c.repository.get(this@DetailViewModel.id) ?: return@launch
            if (s.aired > 0 && now.totalChapters != s.aired) c.repository.update(now.copy(totalChapters = s.aired), touch = false)
        }
    }

    /** Jump to the start of [season] (episodes before it watched). */
    fun jumpToSeason(season: Int) {
        val s = _seasons.value ?: return
        edit { it.copy(chapter = s.before(season).toDouble()) }
    }

    /** Reading it now: Plan to read becomes Reading (and gets its Started date). */
    fun startReading() = viewModelScope.launch {
        val now = c.repository.get(id) ?: return@launch
        if (now.status == ReadStatus.PLAN_TO_READ) c.repository.setStatus(id, ReadStatus.READING)
    }

    /** Changes one thing about the entry, right from its page. */
    fun edit(change: (Comic) -> Comic) = viewModelScope.launch { c.repository.get(id)?.let { c.repository.update(change(it)) } }

    /** A cover picked from your gallery, copied into the app. */
    fun setCoverFrom(uri: android.net.Uri) = viewModelScope.launch {
        val path = c.repository.copyCover(uri) ?: return@launch
        edit { it.copy(coverUri = path) }
    }
    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        c.repository.get(id)?.let { c.repository.delete(it) }
        c.enricher.resolved(id)
        onDone()
    }
}

sealed interface DetailState {
    data object Loading : DetailState
    data object Missing : DetailState
    data class Loaded(val comic: Comic) : DetailState
}

@Composable
fun DetailScreen(vm: DetailViewModel, onBack: () -> Unit, onEdit: (Long) -> Unit, onOpen: (Long) -> Unit = {}, onFindOnline: (Long) -> Unit = onEdit, onReadIn: (Long, String) -> Unit = { _, _ -> }) {
    val state by vm.comic.collectAsStateWithLifecycle()
    val finish by vm.finish.collectAsStateWithLifecycle()
    val place by vm.place.collectAsStateWithLifecycle()
    val seasons by vm.seasons.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state) { if (state is DetailState.Missing) onBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {},
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Delete") }
                },
            )
        },
    ) { pad ->
        val comic = (state as? DetailState.Loaded)?.comic ?: return@Scaffold
        DetailBody(comic, place, seasons, vm, onOpen, { onFindOnline(vm.id) }, onReadIn, Modifier.padding(top = pad.calculateTopPadding()))
    }

    if (confirmDelete) {
        val title = (state as? DetailState.Loaded)?.comic?.title.orEmpty()
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this entry?") },
            text = { Text("$title and its review will be removed from your shelf.") },
            confirmButton = {
                ToonButton(onClick = { confirmDelete = false; vm.delete(onBack) }, small = true) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    finish?.let { FinishSheet(it, onComplete = { vm.setStatus(ReadStatus.COMPLETED) }, onDismiss = vm::dismissFinish) }
}

/** Where an entry sits on your shelf: its number (in the order you added things) and the tab's completion. */
data class ShelfPlace(val number: Int, val completed: Int, val total: Int)

/**
 * The entry page, laid out like an encyclopedia entry: cover and vitals up top, your review, tabs
 * (Overview, Progress, Titles, Info), actions, and how far through your shelf you are. Each theme
 * draws the pieces in its own style (see Themed.kt).
 */
@Composable
private fun DetailBody(comic: Comic, place: ShelfPlace?, seasons: List<Pair<Comic, Int>>, vm: DetailViewModel, onOpen: (Long) -> Unit, onFindOnline: () -> Unit, onReadIn: (Long, String) -> Unit, modifier: Modifier) {
    val gallery = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setCoverFrom(uri)
    }
    val context = LocalContext.current
    var statusMenu by remember { mutableStateOf(false) }
    var extrasDialog by remember { mutableStateOf(false) }
    // Which piece is being edited in place: "title", "progress", "score", "review", "type", "link", "started", "completed".
    var editing by remember { mutableStateOf<String?>(null) }
    var editingAlt by remember { mutableStateOf<String?>(null) }
    val statusColor = LocalStatusColors.current.of(comic.status)
    val style = LocalToonStyle.current
    val cs = MaterialTheme.colorScheme
    val df = DateFormat.getDateInstance(DateFormat.MEDIUM)
    val typeLabel = comic.type?.label ?: comic.kind.label
    val latest = comic.latestRelease?.takeIf { it > (comic.chapter ?: 0.0) }
    val max = (comic.totalChapters?.toDouble() ?: latest ?: comic.chapter)?.takeIf { it > 0 } ?: 1.0
    val sites by vm.readSites.collectAsStateWithLifecycle()
    val tv by vm.tvSeasons.collectAsStateWithLifecycle()
    LaunchedEffect(comic.id, comic.tvmazeId) { vm.loadSeasons(comic) }
    // Shows with seasons: "S3 · E5" instead of a running episode count.
    val se = tv?.let { s -> s.place((comic.chapter ?: 0.0).toInt()) }
    // In the site's own app when there is one (installed to the home screen, Webtoon…), else the browser.
    val inApp by vm.readInApp.collectAsStateWithLifecycle()
    val ffApp by vm.firefoxApp.collectAsStateWithLifecycle()
    // Comics without their own app: the Firefox home-screen app if asked, else ToonShelf's reader.
    fun readIn(url: String) {
        if (ffApp && com.splishsplash.toonshelf.ui.components.openFirefoxWebApp(context, url)) return
        onReadIn(comic.id, url)
    }
    fun browse(link: String) {
        // Comics: inside ToonShelf, full screen (Settings › Where you read).
        // Sites with their own app installed (Webtoon, Tapas…) open in that app instead.
        if (inApp && comic.kind == MediaKind.COMIC && com.splishsplash.toonshelf.ui.components.appFor(context, com.splishsplash.toonshelf.data.ReadSite.host(link)) == null) {
            readIn(if (link.contains("://")) link else "https://$link"); return
        }
        if (!com.splishsplash.toonshelf.ui.components.openReadingLink(context, link)) Toast.makeText(context, "Couldn't open that link", Toast.LENGTH_SHORT).show()
    }
    // Comics without a reading link (none, or just its AniList / MangaUpdates info page): search your main reading site.
    val readingLink = comic.link?.takeIf { comic.kind != MediaKind.COMIC || com.splishsplash.toonshelf.data.ReadSite.isReadingLink(it, sites) }
    val searchSite = sites.firstOrNull().takeIf { comic.kind == MediaKind.COMIC && readingLink == null }
    var askStart by remember { mutableStateOf<com.splishsplash.toonshelf.data.ReadSite?>(null) }
    // A reading site, searched for this title: in the site's own app when it has one.
    fun onSite(site: com.splishsplash.toonshelf.data.ReadSite) {
        // Your saved page is on this site (or on its old address, name.to → name.ws): straight back to it there.
        com.splishsplash.toonshelf.data.ReadSite.sameSitePage(comic.link, site.address)?.let { browse(it); return }
        if (!site.searchesItself) com.splishsplash.toonshelf.ui.components.copyTitle(context, comic.title)
        if (inApp && comic.kind == MediaKind.COMIC && com.splishsplash.toonshelf.ui.components.appFor(context, com.splishsplash.toonshelf.data.ReadSite.host(site.address)) == null) {
            readIn(site.searchUrl(comic.title)); return
        }
        if (!com.splishsplash.toonshelf.ui.components.openReadingLink(context, site.searchUrl(comic.title), com.splishsplash.toonshelf.data.ReadSite.host(site.address), comic.title))
            Toast.makeText(context, "Couldn't open that link", Toast.LENGTH_SHORT).show()
    }
    // Searching a site: remember it, so a page shared back from there becomes this title's link.
    // On Plan to read, ask whether you're starting it (or just looking).
    fun search(site: com.splishsplash.toonshelf.data.ReadSite) {
        vm.lookingFor()
        if (comic.status == ReadStatus.PLAN_TO_READ) askStart = site else onSite(site)
    }
    val open: () -> Unit = {
        // Your progress is ahead of the saved page (you updated it by hand): open the next chapter instead.
        val saved = readingLink?.takeIf { it.isNotBlank() }
        val savedCh = com.splishsplash.toonshelf.data.SharedLink.chapterIn(saved)
        val mine = comic.chapter ?: 0.0
        val link = if (saved != null && savedCh != null && mine > savedCh)
            com.splishsplash.toonshelf.data.SharedLink.withChapter(saved, kotlin.math.floor(mine) + 1) ?: saved else saved
        if (link != null) { vm.startReading(); browse(link) } else searchSite?.let { search(it) }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Cover and vitals.
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(0.42f)) {
                CoverImage(
                    comic.title, comic.coverUri,
                    Modifier.fillMaxWidth().hardShadow(RoundedCornerShape(style.thumbRadius), style.coverShadow, style.shadowColor)
                        .clip(RoundedCornerShape(style.thumbRadius)).clickable { editing = "cover" },
                    shape = RoundedCornerShape(style.thumbRadius), border = style.coverOutline, initialsSize = 30,
                )
                if (comic.score != null) ThemedStamp("${formatScore(comic.score)}!", Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-10).dp))
            }
            Column(Modifier.weight(0.58f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    listOfNotNull(place?.let { entryNumber(it.number) }, typeLabel).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
                )
                Box(Modifier.clip(RoundedCornerShape(6.dp)).clickable { editing = "title" }) { ThemedTitle(comic.title, overflow = TextOverflow.Ellipsis) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box {
                        ThemedPill(comic.status.labelFor(comic.kind) + " ▾", statusColor, style.onStatus(comic.status)) { statusMenu = true }
                        DropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                            ReadStatus.entries.forEach { s ->
                                DropdownMenuItem(text = { Text(s.labelFor(comic.kind)) }, onClick = { statusMenu = false; vm.setStatus(s) })
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (comic.kind.hasProgress) ThemedBox(
                        comic.kind.unitLong + " ✎",
                        se?.let { (sn, ep) -> "S$sn · E$ep" } ?: ((comic.chapter?.let(::formatNumber) ?: "–") + (comic.totalChapters?.let { " / $it" } ?: "")),
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { editing = "progress" },
                    )
                    ThemedBox("Score ✎", comic.score?.let { formatScore(it) + " ★" } ?: "–", Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { editing = "score" })
                }
                if (ReleaseCheck.hasNew(comic)) Text(
                    "NEW " + (comic.releaseNote ?: ""),
                    Modifier.background(cs.secondary, RoundedCornerShape(3.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = cs.onSecondary,
                )
            }
        }

        // Read / watch it: right under the chapter and score.
        val mainLabel = when {
            // Shows and movies: Watch now only once there's a link to watch it on.
            comic.kind.isWatch && readingLink.isNullOrBlank() -> null
            comic.kind.isWatch -> "Watch now"
            readingLink.isNullOrBlank() && searchSite != null -> "Find on ${searchSite.name}"
            else -> "Read now"
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mainLabel != null) ThemedAction(
                mainLabel, main = true, key = 6, modifier = Modifier.weight(1f),
                enabled = !readingLink.isNullOrBlank() || searchSite != null, onClick = open,
            )
            if (!comic.kind.hasProgress && comic.status != ReadStatus.COMPLETED) {
                ThemedAction("Mark watched", main = mainLabel == null, key = 7, modifier = Modifier.weight(1f)) { vm.setStatus(ReadStatus.COMPLETED) }
            }
        }
        // Your other reading sites, to try another one.
        val others = if (comic.kind == MediaKind.COMIC) sites.filter { readingLink != null || it != searchSite } else emptyList()
        if (others.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (readingLink != null) "Find on" else "Or on", Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            others.forEach { s -> ThemedPill(s.name, cs.secondaryContainer, cs.onSecondaryContainer) { search(s) } }
        }
        if (comic.kind == MediaKind.COMIC && sites.isEmpty() && readingLink == null) Text(
            "Add the sites you read on in Settings › Where you read, and Read now will search them for this title.",
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
        )

        // Progress: where you are, what's out, and the counter, in one place.
        if (comic.kind.hasProgress) ThemedPanel {
            ThemedHeading(comic.kind.unitLong + "s", comic.progressFraction()?.let { "${(it * 100).toInt()}%" } ?: "ongoing")
            val ch = comic.chapter?.let(::formatNumber) ?: "–"
            if (se != null && tv != null) {
                val (sn, ep) = se
                Text(
                    "Season $sn · Episode $ep of ${tv!!.counts[sn - 1]}",
                    Modifier.clip(RoundedCornerShape(6.dp)).clickable { editing = "progress" },
                    style = MaterialTheme.typography.titleMedium.merge(TabularNums),
                )
                Text(
                    "${formatNumber(comic.chapter ?: 0.0)} of ${tv!!.aired} episodes" + if (tv!!.ended) "" else " aired so far",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                )
                // Seasons: tap one to jump to its start.
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tv!!.counts.forEachIndexed { i, n ->
                        val season = i + 1
                        ThemedPill(
                            "S$season · $n", if (season == sn) statusColor else cs.secondaryContainer,
                            if (season == sn) style.onStatus(comic.status) else cs.onSecondaryContainer,
                        ) { vm.jumpToSeason(season) }
                    }
                }
            } else Text(
                "${comic.kind.unitLong} $ch" + (comic.totalChapters?.let { " of $it" } ?: "") +
                    (if (comic.extraChapters > 0) "  + ${comic.extraChapters} extra${if (comic.extraChapters == 1) "" else "s"}" else ""),
                Modifier.clip(RoundedCornerShape(6.dp)).clickable { editing = "progress" },
                style = MaterialTheme.typography.titleMedium.merge(TabularNums),
            )
            ThemedBar("Done", ((comic.chapter ?: 0.0) / max).toFloat(), statusColor, comic.progressFraction()?.let { "${(it * 100).toInt()}%" } ?: ch)
            latest?.let {
                Text(
                    "Latest out: ${formatNumber(it)} · ${formatNumber(it - (comic.chapter ?: 0.0))} behind",
                    style = MaterialTheme.typography.bodySmall, color = cs.tertiary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemedAction("−1", main = false, key = 2, modifier = Modifier.weight(1f)) { vm.bump(-1) }
                ThemedAction("+1", main = true, key = 3, modifier = Modifier.weight(1f)) { vm.bump(+1) }
            }
            if (comic.kind == MediaKind.COMIC || comic.kind == MediaKind.ANIME) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemedAction("+ Extra", main = false, key = 4, modifier = Modifier.weight(1f)) { vm.addExtra() }
                ThemedAction("Set extras", main = false, key = 5, modifier = Modifier.weight(1f)) { extrasDialog = true }
            }
        }

        Box(Modifier.clip(RoundedCornerShape(12.dp)).clickable { editing = "review" }) {
            ThemedText("Review ✎", comic.review.ifBlank { "No review yet. Tap here to write one." }, muted = comic.review.isBlank())
        }

        // The series: every season of it on your shelf, in order.
        if (seasons.size > 1) ThemedPanel {
            ThemedHeading(if (comic.kind.isWatch) "Seasons" else "Series", "${seasons.size} on your shelf")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.Top) {
                seasons.forEachIndexed { j, (s, number) ->
                    if (j > 0) Text("→", Modifier.padding(horizontal = 6.dp).padding(top = 44.dp), color = cs.onSurfaceVariant, fontWeight = FontWeight.Bold)
                    val me = s.id == comic.id
                    Column(
                        Modifier.width(84.dp).clip(RoundedCornerShape(6.dp)).then(if (me) Modifier else Modifier.clickable { onOpen(s.id) }),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        CoverImage(
                            s.title, s.coverUri,
                            Modifier.fillMaxWidth().then(if (me) Modifier.border(2.dp, cs.primary, RoundedCornerShape(style.thumbRadius)) else Modifier),
                            shape = RoundedCornerShape(style.thumbRadius), border = style.coverOutline, initialsSize = 16,
                        )
                        Text(s.title, style = MaterialTheme.typography.labelSmall, fontWeight = if (me) FontWeight.Bold else FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        Text(entryNumber(number) + " · " + s.status.labelFor(s.kind), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Details: the facts not shown above.
        ThemedPanel(tilt = 0.6f) {
            ThemedHeading("Details")
            ThemedKeyLine("Type", "$typeLabel ✎", modifier = Modifier.clickable { editing = if (comic.kind == MediaKind.COMIC) "type" else "kind" })
            if (comic.kind.hasProgress) ThemedKeyLine(
                "Total", (comic.totalChapters?.let { "$it ${comic.kind.unit.lowercase()}" } ?: "–") + " ✎",
                modifier = Modifier.clickable { editing = "progress" },
            )
            ThemedKeyLine("Started", (comic.startedAt?.let { df.format(Date(it)) } ?: "–") + " ✎", modifier = Modifier.clickable { editing = "started" })
            ThemedKeyLine("Completed", (comic.completedAt?.let { df.format(Date(it)) } ?: "–") + " ✎", modifier = Modifier.clickable { editing = "completed" })
            ThemedKeyLine("Added", df.format(Date(comic.addedAt)))
            ThemedKeyLine("Updated", df.format(Date(comic.updatedAt)))
            comic.linkedSources().takeIf { it.isNotEmpty() }?.let { s -> ThemedKeyLine("Info from", s.joinToString(" · ") { it.label }) }
        }

        // Titles and genres: tap to change; Find online links it to the databases and fills in what's missing.
        ThemedPanel {
            ThemedHeading("Titles", "${comic.altTitles.size + 1}")
            ThemedKeyLine("Title", comic.title + " ✎", modifier = Modifier.clickable { editing = "title" })
            comic.altTitles.forEach { alt -> ThemedKeyLine("Also", "$alt ✎", modifier = Modifier.clickable { editingAlt = alt }) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { editing = "alt" }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("+ Another title") }
                TextButton(onClick = onFindOnline, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Find online") }
            }
            Box(Modifier.clip(RoundedCornerShape(6.dp)).clickable { editing = "genres" }) { ThemedHeading("Genres ✎") }
            if (comic.genres.isEmpty()) Text("None yet. Tap Genres to add some.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                comic.genres.forEach { ThemedPill(it, cs.secondaryContainer, cs.onSecondaryContainer) { editing = "genres" } }
            }
        }

        // Links: where you read or watch it, and its info page.
        ThemedPanel {
            ThemedHeading("Links")
            val infoOnly = !comic.link.isNullOrBlank() && comic.kind == MediaKind.COMIC && !com.splishsplash.toonshelf.data.ReadSite.isReadingLink(comic.link, sites)
            ThemedKeyLine(
                "Link", (comic.link?.takeIf { it.isNotBlank() && !infoOnly } ?: "Tap to add where you read or watch it") + " ✎",
                modifier = Modifier.clickable { editing = "link" },
            )
            if (infoOnly) ThemedKeyLine("Info page", comic.link!!, modifier = Modifier.clickable { browse(comic.link!!) })
            comic.releaseNote?.let { ThemedKeyLine("Latest", it) }
        }

    }

    if (extrasDialog) ExtrasDialog(comic.extraChapters, onDismiss = { extrasDialog = false }) { vm.setExtras(it); extrasDialog = false }

    editingAlt?.let { alt ->
        AlertDialog(
            onDismissRequest = { editingAlt = null },
            title = { Text(alt) },
            text = { Text("Use it as the main title, or remove it.") },
            confirmButton = {
                ToonButton(onClick = {
                    vm.edit { it.copy(title = alt, altTitles = TitleKeys.dedupe(listOf(it.title) + it.altTitles - alt, alt)) }; editingAlt = null
                }, small = true) { Text("Make main title") }
            },
            dismissButton = { TextButton(onClick = { vm.edit { it.copy(altTitles = it.altTitles - alt) }; editingAlt = null }) { Text("Remove") } },
        )
    }

    askStart?.let { site ->
        AlertDialog(
            onDismissRequest = { askStart = null },
            title = { Text("Start reading ${comic.title}?") },
            text = { Text("It moves from Plan to read to Reading, with today as Started.") },
            confirmButton = { ToonButton(onClick = { vm.startReading(); askStart = null; onSite(site) }, small = true) { Text("Yes, start") } },
            dismissButton = { TextButton(onClick = { askStart = null; onSite(site) }) { Text("Just looking") } },
        )
    }

    // In-place edits.
    val close = { editing = null }
    when (editing) {
        "title" -> com.splishsplash.toonshelf.ui.components.TextEditDialog("Title", comic.title, close) { t ->
            if (t != null) vm.edit { it.copy(title = t) }; close()
        }
        "review" -> com.splishsplash.toonshelf.ui.components.TextEditDialog("Your review", comic.review, close, multiline = true) { t ->
            vm.edit { it.copy(review = t.orEmpty()) }; close()
        }
        "link" -> LinkDialog(comic.link, onDismiss = close) { t -> vm.edit { it.copy(link = t) }; close() }
        "score" -> com.splishsplash.toonshelf.ui.components.TextEditDialog("Score (0–10)", comic.score?.let(::formatScore), close, KeyboardType.Decimal, hint = "Leave empty for no score.") { t ->
            val v = t?.replace(',', '.')?.toDoubleOrNull()?.coerceIn(0.0, 10.0)
            vm.edit { it.copy(score = v) }; close()
        }
        "progress" -> ProgressDialog(comic, onDismiss = close) { ch, total -> vm.edit { it.copy(chapter = ch, totalChapters = total) }; close() }
        "type" -> com.splishsplash.toonshelf.ui.components.ChoiceDialog(
            "Type", com.splishsplash.toonshelf.data.ComicType.entries, comic.type, { it.label }, close, noneLabel = "None",
        ) { t -> vm.edit { it.copy(type = t) }; close() }
        "started" -> com.splishsplash.toonshelf.ui.components.DateEditDialog(comic.startedAt, close) { d -> vm.edit { it.copy(startedAt = d) }; close() }
        "alt" -> com.splishsplash.toonshelf.ui.components.TextEditDialog("Another title", null, close) { t ->
            if (t != null) vm.edit { it.copy(altTitles = TitleKeys.dedupe(it.altTitles + t, it.title)) }; close()
        }
        "genres" -> GenresDialog(comic.genres, onDismiss = close) { g -> vm.edit { it.copy(genres = g) }; close() }
        "kind" -> com.splishsplash.toonshelf.ui.components.ChoiceDialog(
            "What is it?", MediaKind.entries.filter { it.section == comic.kind.section }, comic.kind, { it.label }, close,
        ) { k ->
            // Switching what it is drops the online links, since each site's ids belong to one kind.
            if (k != null && k != comic.kind) vm.edit {
                it.copy(kind = k, type = null, anilistId = null, mangadexId = null, mangaUpdatesId = null, kitsuId = null, malId = null, tmdbId = null, tvmazeId = null)
            }
            close()
        }
        "cover" -> AlertDialog(
            onDismissRequest = close,
            title = { Text("Cover") },
            text = { Text("Pick a picture from your phone, paste a picture link, or remove it.") },
            confirmButton = {
                ToonButton(onClick = { close(); gallery.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) }, small = true) { Text("From gallery") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { editing = "coverUrl" }) { Text("Picture link") }
                    if (comic.coverUri != null) TextButton(onClick = { vm.edit { it.copy(coverUri = null) }; close() }) { Text("Remove") }
                }
            },
        )
        "coverUrl" -> com.splishsplash.toonshelf.ui.components.TextEditDialog("Picture link", null, close, KeyboardType.Uri) { t ->
            if (t != null) vm.edit { it.copy(coverUri = t, coverUrl = t) }; close()
        }
        "completed" -> com.splishsplash.toonshelf.ui.components.DateEditDialog(comic.completedAt, close) { d -> vm.edit { it.copy(completedAt = d) }; close() }
    }
}

/** Genres: tap one to drop it, type to add one. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun GenresDialog(current: List<String>, onDismiss: () -> Unit, onSave: (List<String>) -> Unit) {
    var list by remember { mutableStateOf(current) }
    var typed by remember { mutableStateOf("") }
    val common = listOf("Action", "Adventure", "Comedy", "Drama", "Fantasy", "Romance", "Isekai", "Martial Arts", "Slice of Life", "Mystery", "Horror", "Sci-Fi", "Sports", "Supernatural", "Thriller")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Genres") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (list + common.filter { it !in list }).forEach { g ->
                        com.splishsplash.toonshelf.ui.components.ToonChip(selected = g in list, onClick = { list = if (g in list) list - g else list + g }, label = g)
                    }
                }
                OutlinedTextField(
                    typed, { typed = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Another genre") },
                    trailingIcon = { if (typed.isNotBlank()) TextButton(onClick = { list = (list + typed.trim()).distinct(); typed = "" }) { Text("Add") } },
                )
            }
        },
        confirmButton = { ToonButton(onClick = { onSave(list) }, small = true) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The page you read or watch it on, typed or pasted (after finding it with "Find on…"). */
@Composable
private fun LinkDialog(initial: String?, onDismiss: () -> Unit, onSave: (String?) -> Unit) {
    var text by remember { mutableStateOf(initial.orEmpty()) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Link") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(text, { text = it.trim() }, Modifier.fillMaxWidth(), singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Uri))
                TextButton(onClick = { clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let { text = it } }, contentPadding = PaddingValues(0.dp)) { Text("Paste") }
                Text("Found it with Find on…? Share the page to ToonShelf from your browser or reading app and it's saved here, or copy its address and Paste. Read now opens it from then on.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { ToonButton(onClick = { onSave(text.ifEmpty { null }) }, small = true) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Where you are and how many there are, typed in. */
@Composable
private fun ProgressDialog(comic: Comic, onDismiss: () -> Unit, onSave: (Double?, Int?) -> Unit) {
    var ch by remember { mutableStateOf(comic.chapter?.let(::formatNumber).orEmpty()) }
    var total by remember { mutableStateOf(comic.totalChapters?.toString().orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(comic.kind.unitLong + "s") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(ch, { ch = it }, label = { Text("${comic.kind.unitLong} you're on") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(total, { total = it }, label = { Text("Total (empty if ongoing)") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        },
        confirmButton = {
            ToonButton(onClick = {
                onSave(ch.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0), total.trim().toIntOrNull()?.takeIf { it > 0 })
            }, small = true) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ExtrasDialog(current: Int, onDismiss: () -> Unit, onSet: (Int) -> Unit) {
    var text by remember { mutableStateOf(current.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Extra chapters") },
        text = {
            Column {
                Text("Side stories, bonus and epilogue chapters you've read.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text, onValueChange = { v -> text = v.filter(Char::isDigit).take(4) },
                    singleLine = true, label = { Text("Extras read") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = { ToonButton(onClick = { onSet(text.toIntOrNull() ?: 0) }, small = true) { Text("Set") } },
        dismissButton = {
            Row {
                TextButton(onClick = { onSet(0) }) { Text("Reset") }
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
