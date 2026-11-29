@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.splishsplash.toonshelf.ui.friends

import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.splishsplash.toonshelf.ui.components.ThemedScaffold as Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.backup.FriendStore
import com.splishsplash.toonshelf.backup.FriendSummary
import com.splishsplash.toonshelf.backup.SharedShelf
import com.splishsplash.toonshelf.backup.ShelfFile
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.Section
import com.splishsplash.toonshelf.data.findCollisions
import com.splishsplash.toonshelf.data.formatNumber
import com.splishsplash.toonshelf.data.formatScore
import com.splishsplash.toonshelf.data.labelFor
import com.splishsplash.toonshelf.data.progressLabel
import com.splishsplash.toonshelf.data.sourceKeys
import com.splishsplash.toonshelf.importer.SmartParser
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.CoverImage
import com.splishsplash.toonshelf.ui.components.DetailCover
import com.splishsplash.toonshelf.ui.components.FilterIcon
import com.splishsplash.toonshelf.ui.components.SearchPill
import com.splishsplash.toonshelf.ui.components.SectionTabs
import com.splishsplash.toonshelf.ui.components.SpeechBubble
import com.splishsplash.toonshelf.ui.components.StatusBadge
import com.splishsplash.toonshelf.ui.components.StatusDot
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonCard
import com.splishsplash.toonshelf.ui.components.ToonChip
import com.splishsplash.toonshelf.ui.library.ComicRow
import com.splishsplash.toonshelf.ui.library.FilterSheet
import com.splishsplash.toonshelf.ui.library.LibraryFilter
import com.splishsplash.toonshelf.ui.library.LibraryState
import com.splishsplash.toonshelf.ui.library.computeShelf
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import com.splishsplash.toonshelf.ui.theme.TabularNums
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The entry on your own shelf that is the same title as a friend's, if you have it. */
fun findOnMyShelf(mine: List<Comic>, theirs: Comic): Comic? =
    findCollisions(mine, theirs.title, theirs.altTitles, theirs.sourceKeys(), selfId = -1, kind = theirs.kind).firstOrNull()

/** A copy of a friend's entry for your shelf: what it is and how it looks, none of their progress or opinions. */
fun copyForMyShelf(theirs: Comic): Comic = Comic(
    title = theirs.title,
    kind = theirs.kind,
    altTitles = theirs.altTitles,
    type = theirs.type,
    status = ReadStatus.PLAN_TO_READ,
    totalChapters = theirs.totalChapters,
    coverUri = theirs.coverUri?.takeIf { it.startsWith("http") } ?: theirs.coverUrl,
    coverUrl = theirs.coverUrl ?: theirs.coverUri?.takeIf { it.startsWith("http") },
    genres = theirs.genres,
    link = theirs.link,
    anilistId = theirs.anilistId, mangadexId = theirs.mangadexId, mangaUpdatesId = theirs.mangaUpdatesId,
    kitsuId = theirs.kitsuId, malId = theirs.malId, tmdbId = theirs.tmdbId, tvmazeId = theirs.tvmazeId,
)

// ============================================================================ Friends tab

class FriendsViewModel(private val c: AppContainer) : ViewModel() {
    val friends: StateFlow<List<FriendSummary>> = c.friends.friends
    /** Your auto-updated shared shelf file (Drive), and its status. */
    val backup = c.autoBackup.state

    init {
        viewModelScope.launch {
            c.friends.refresh()
            // Followed friends: pick up their latest shared file.
            c.friends.syncFollowed()
        }
    }

    fun publishTo(uri: android.net.Uri) = c.autoBackup.setTarget(com.splishsplash.toonshelf.backup.BackupTarget.SHELF_FILE, uri)
    fun stopPublishing() = c.autoBackup.clearTarget(com.splishsplash.toonshelf.backup.BackupTarget.SHELF_FILE)

    /** Follows a friend's shared file; returns their owner id, or null if it isn't a shelf. */
    suspend fun follow(uri: android.net.Uri): String? = runCatching { c.friends.follow(uri).ownerId }.getOrNull()

    fun syncNow() = viewModelScope.launch { c.friends.syncFollowed() }

    var shareName: String
        get() = c.prefs.shareName
        set(v) { c.prefs.shareName = v }
    var shareReviews: Boolean
        get() = c.prefs.shareReviews
        set(v) { c.prefs.shareReviews = v }

    suspend fun shelfJson(name: String, includeReviews: Boolean): String =
        ShelfFile.encode(c.repository.getAll(), name, c.prefs.shelfOwnerId, includeReviews, cards = c.cards.getAll(), binders = c.cards.getBinders())

    /** A picked file: a shelf goes to Friends; returns its owner id, or null when it isn't one. */
    suspend fun open(bytes: ByteArray): String? {
        val text = withContext(Dispatchers.IO) { SmartParser.decode(bytes) }
        if (!ShelfFile.isShelf(text)) return null
        return c.friends.add(text).ownerId
    }

    fun remove(ownerId: String) = viewModelScope.launch { c.friends.remove(ownerId) }
}

/** The Friends tab body inside the Library: friends' shelves, open a file, share yours. */
@Composable
fun FriendsPane(vm: FriendsViewModel, onOpenFriend: (String) -> Unit, modifier: Modifier = Modifier) {
    val friends by vm.friends.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var shareDialog by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<FriendSummary?>(null) }
    var liveHelp by remember { mutableStateOf(false) }
    val backup by vm.backup.collectAsStateWithLifecycle()
    val live = backup.of(com.splishsplash.toonshelf.backup.BackupTarget.SHELF_FILE)

    val publishPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching { vm.publishTo(uri) }.onSuccess { liveHelp = true }
            .onFailure { Toast.makeText(context, "ToonShelf can't keep writing there. Try Drive.", Toast.LENGTH_LONG).show() }
    }
    val followPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val id = vm.follow(uri)
            if (id != null) onOpenFriend(id)
            else Toast.makeText(context, "That isn't a ToonShelf shelf file", Toast.LENGTH_LONG).show()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val id = runCatching {
                vm.open(withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { it.readBytes() } })
            }.getOrNull()
            if (id != null) onOpenFriend(id)
            else Toast.makeText(context, "That isn't a ToonShelf shelf file", Toast.LENGTH_LONG).show()
        }
    }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ToonCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Share your shelf", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Sends a file with everything you've read and watched. Your friend opens it with ToonShelf to look through it; " +
                            "it never mixes into their own shelf. Send it again any time to update their copy.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ToonButton(onClick = { shareDialog = true }, modifier = Modifier.weight(1f)) { Text("Share my shelf") }
                        ToonButton(onClick = { picker.launch(arrayOf("*/*")) }, kind = ButtonKind.OUTLINED, modifier = Modifier.weight(1f)) {
                            Text("Open a shelf file")
                        }
                    }
                }
            }
        }
        item {
            ToonCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Live profiles", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "No resending: ToonShelf keeps your shelf file in Google Drive up to date. Share that one Drive file with a " +
                            "friend once; they follow it here and always see your latest list and stats. Following theirs works the same way.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (live.uri != null) Text(
                        when {
                            live.permissionLost -> "Lost access to ${live.name ?: "your shared file"}. Create it again."
                            live.error != null -> "${live.name ?: "Your shared file"} · last update failed: ${live.error}"
                            live.last > 0 -> "Keeping ${live.name ?: "your shared file"} updated · saved " + DateUtils.getRelativeTimeSpanString(live.last)
                            else -> "Keeping ${live.name ?: "your shared file"} updated · first save coming up"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (live.permissionLost || live.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ToonButton(
                            onClick = {
                                val n = vm.shareName.ifBlank { "My" }.filter { it.isLetterOrDigit() || it == ' ' }.trim().replace(' ', '-')
                                publishPicker.launch("ToonShelf-$n.json")
                            },
                            modifier = Modifier.weight(1f), small = true,
                        ) { Text(if (live.uri == null || live.permissionLost) "Keep mine updated" else "Change file") }
                        ToonButton(onClick = { followPicker.launch(arrayOf("*/*")) }, kind = ButtonKind.OUTLINED, modifier = Modifier.weight(1f), small = true) {
                            Text("Follow a friend's")
                        }
                    }
                    Row {
                        TextButton(onClick = { liveHelp = true }) { Text("How it works") }
                        if (live.uri != null) TextButton(onClick = vm::stopPublishing) { Text("Stop updating mine") }
                        if (friends.any { it.live }) TextButton(onClick = vm::syncNow) { Text("Refresh") }
                    }
                }
            }
        }
        if (friends.isEmpty()) item {
            Text(
                "No friends' shelves yet. When someone sends you their ToonShelf file, tap it (or use Open a shelf file) and it shows up here.",
                Modifier.fillMaxWidth().padding(24.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(friends, key = { it.ownerId }) { f ->
            ToonCard(onClick = { onOpenFriend(f.ownerId) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CoverImage(f.name, null, width = 30.dp, initialsSize = 12)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${f.name}'s shelf", style = MaterialTheme.typography.titleMedium)
                            if (f.live) {
                                Spacer(Modifier.width(8.dp))
                                com.splishsplash.toonshelf.ui.components.Tag("Live", MaterialTheme.colorScheme.tertiaryContainer)
                            }
                        }
                        Text(
                            "Read ${f.read} · Watch ${f.watch}" +
                                if (f.exportedAt > 0) (if (f.live) " · updated " else " · sent ") + DateUtils.getRelativeTimeSpanString(f.exportedAt) else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        f.syncError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    }
                    IconButton(onClick = { removing = f }) { Icon(Icons.Default.Delete, "Remove") }
                }
            }
        }
    }

    if (liveHelp) {
        AlertDialog(
            onDismissRequest = { liveHelp = false },
            title = { Text("Live profiles") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sharing yours", style = MaterialTheme.typography.titleSmall)
                    Text("1. Tap Keep mine updated, choose Drive in the picker and save. (Set your name with Share my shelf first.)")
                    Text("2. In the Google Drive app, find that file › ⋮ › Share › add your friend's Google account as Viewer. Only once.")
                    Text("3. ToonShelf rewrites the file daily and a minute after any change.")
                    Spacer(Modifier.height(4.dp))
                    Text("Following theirs", style = MaterialTheme.typography.titleSmall)
                    Text("Tap Follow a friend's, open Drive › Shared with me, and pick their ToonShelf file. Their profile refreshes each time you open it.")
                    Text(
                        "Uses your \"Include my reviews\" choice from Share my shelf. If Drive doesn't list shared files in the picker, " +
                            "add the file to your My Drive first (Drive app › file › Add shortcut / Organise).",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { liveHelp = false }) { Text("Got it") } },
        )
    }

    if (shareDialog) {
        var name by remember { mutableStateOf(vm.shareName) }
        var reviews by remember { mutableStateOf(vm.shareReviews) }
        AlertDialog(
            onDismissRequest = { shareDialog = false },
            title = { Text("Share my shelf") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Your name (shown to your friend)") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Include my reviews", Modifier.weight(1f))
                        Switch(checked = reviews, onCheckedChange = { reviews = it })
                    }
                    Text(
                        "Covers, scores, progress, statuses and genres are included. Cover pictures you picked from your gallery stay on your phone.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                ToonButton(
                    onClick = {
                        val n = name.trim().ifEmpty { "My" }
                        vm.shareName = n; vm.shareReviews = reviews; shareDialog = false
                        scope.launch { FriendStore.shareMine(context, vm.shelfJson(n, reviews), n) }
                    },
                    small = true,
                ) { Text("Share") }
            },
            dismissButton = { TextButton(onClick = { shareDialog = false }) { Text("Cancel") } },
        )
    }

    removing?.let { f ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove ${f.name}'s shelf?") },
            text = { Text("Only your copy of their file is removed. They can send it again any time.") },
            confirmButton = { ToonButton(onClick = { vm.remove(f.ownerId); removing = null }, small = true) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }
}

// ============================================================================ A friend's shelf

class FriendShelfViewModel(private val c: AppContainer, private val ownerId: String) : ViewModel() {
    private val _shelf = MutableStateFlow<SharedShelf?>(null)
    val shelf: StateFlow<SharedShelf?> = _shelf.asStateFlow()
    private val _filter = MutableStateFlow(LibraryFilter())
    val filter: StateFlow<LibraryFilter> = _filter.asStateFlow()
    private val _error = MutableStateFlow(false)
    val error: StateFlow<Boolean> = _error.asStateFlow()

    init {
        viewModelScope.launch {
            // A followed friend: re-read their shared file first, so this is their latest list.
            runCatching { c.friends.syncFollowed(ownerId) }
            runCatching { c.friends.load(ownerId) }.onSuccess { _shelf.value = it }.onFailure { _error.value = true }
        }
    }

    val state: StateFlow<LibraryState> = combine(_shelf.filterNotNull(), _filter) { s, f -> computeShelf(s.comics, f) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState())

    /** Ids of their entries you also have, for the "On your shelf" tag. */
    val onMyShelf: StateFlow<Set<Long>> = combine(_shelf.filterNotNull(), c.repository.comics) { s, mine ->
        s.comics.filter { findOnMyShelf(mine, it) != null }.mapTo(HashSet()) { it.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun setSection(s: Section) = _filter.update { it.copy(section = s, status = null, watchKinds = emptySet(), types = emptySet(), genres = emptySet()) }
    fun toggleWatchKind(k: MediaKind?) = _filter.update { f ->
        f.copy(watchKinds = if (k == null) emptySet() else if (f.watchKinds == setOf(k)) emptySet() else setOf(k))
    }
    fun setQuery(q: String) = _filter.update { it.copy(query = q) }
    fun setStatus(s: ReadStatus?) = _filter.update { it.copy(status = s) }
    fun setSheet(types: Set<com.splishsplash.toonshelf.data.ComicType>, genres: Set<String>, minScore: Float, sort: com.splishsplash.toonshelf.ui.library.SortOrder) =
        _filter.update { it.copy(types = types, genres = genres, minScore = minScore, sort = sort) }
}

@Composable
fun FriendShelfScreen(
    vm: FriendShelfViewModel,
    onBack: () -> Unit,
    onOpenEntry: (Long) -> Unit,
    onStats: () -> Unit,
    collectionVm: com.splishsplash.toonshelf.ui.collection.CollectionViewModel,
    onOpenBinder: (Long?) -> Unit,
    onOpenCard: (Long) -> Unit,
) {
    var cardsTab by rememberSaveable { mutableStateOf(false) }
    val theirCards by collectionVm.state.collectAsStateWithLifecycle()
    val shelf by vm.shelf.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val mine by vm.onMyShelf.collectAsStateWithLifecycle()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var sheetOpen by remember { mutableStateOf(false) }
    val section = filter.section

    fun closeSearch() { searchOpen = false; vm.setQuery("") }
    BackHandler(enabled = searchOpen) { closeSearch() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(Modifier.fillMaxWidth()) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    navigationIcon = {
                        IconButton(onClick = { if (searchOpen) closeSearch() else onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                    },
                    title = {
                        AnimatedContent(
                            targetState = searchOpen,
                            transitionSpec = {
                                (fadeIn() + expandHorizontally(expandFrom = Alignment.End)) togetherWith
                                    (fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End))
                            },
                            label = "search",
                        ) { open ->
                            if (open) {
                                val focus = remember { FocusRequester() }
                                LaunchedEffect(Unit) { focus.requestFocus() }
                                SearchPill(filter.query, vm::setQuery, "Search ${shelf?.ownerName ?: "their"}'s shelf", Modifier.focusRequester(focus).padding(end = 4.dp))
                            } else {
                                Column {
                                    Text("${shelf?.ownerName ?: "Friend"}'s shelf", style = MaterialTheme.typography.titleLarge)
                                    shelf?.takeIf { it.exportedAt > 0 }?.let {
                                        Text(
                                            "Sent " + DateUtils.getRelativeTimeSpanString(it.exportedAt),
                                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        if (!searchOpen) {
                            TextButton(onClick = onStats) { Text("Stats", color = MaterialTheme.colorScheme.onSurface) }
                            IconButton(onClick = { searchOpen = true }) { Icon(Icons.Default.Search, "Search") }
                        }
                        IconButton(onClick = { sheetOpen = true }) {
                            BadgedBox(badge = { if (filter.sheetActive) Badge(containerColor = MaterialTheme.colorScheme.primary) }) {
                                Icon(FilterIcon, "Filter and sort")
                            }
                        }
                    },
                )
                com.splishsplash.toonshelf.ui.components.ShelfTabs(
                    labels = Section.entries.map { "${it.label} ${state.sectionTotals[it] ?: 0}" } + "Collection ${theirCards.summary.copies}",
                    selected = if (cardsTab) Section.entries.size else section.ordinal,
                    onSelect = { i -> if (i == Section.entries.size) cardsTab = true else { cardsTab = false; vm.setSection(Section.entries[i]) } },
                    modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp),
                )
            }
        },
    ) { pad ->
        if (error) {
            Text("Couldn't open this shelf file.", Modifier.padding(pad).padding(32.dp))
            return@Scaffold
        }
        if (cardsTab) {
            com.splishsplash.toonshelf.ui.collection.CollectionPane(collectionVm, Modifier.padding(pad), onOpenBinder, onOpenCard)
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (section == Section.WATCH) item(key = "kinds") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val options: List<MediaKind?> = listOf(null) + Section.WATCH.kinds
                    items(options) { k ->
                        ToonChip(
                            selected = if (k == null) filter.watchKinds.isEmpty() else filter.watchKinds == setOf(k),
                            onClick = { vm.toggleWatchKind(k) },
                            label = "${k?.plural ?: "Everything"}  ${state.kindCounts[k] ?: 0}",
                        )
                    }
                }
            }
            item(key = "chips") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val options: List<ReadStatus?> = listOf(null) + ReadStatus.entries
                    items(options) { s ->
                        ToonChip(
                            selected = filter.status == s,
                            onClick = { vm.setStatus(s) },
                            label = "${s?.labelFor(section) ?: "All"}  ${state.statusCounts[s] ?: 0}",
                            leading = s?.let { { StatusDot(it) } },
                        )
                    }
                }
            }
            if (state.loaded && state.rows.isEmpty()) item(key = "none") {
                Text("Nothing matches", Modifier.fillMaxWidth().padding(top = 48.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(state.rows, key = { it.comic.id }) { row ->
                ComicRow(
                    row,
                    onClick = { onOpenEntry(row.comic.id) },
                    onPlusOne = null,
                    showKind = section == Section.WATCH && filter.watchKinds.isEmpty(),
                    onYourShelf = row.comic.id in mine,
                )
            }
        }
    }

    if (sheetOpen) FilterSheet(filter, state.genres, onDismiss = { sheetOpen = false }, onApply = vm::setSheet)
}

// ============================================================================ One of their entries

class FriendEntryViewModel(private val c: AppContainer, ownerId: String, private val entryId: Long) : ViewModel() {
    private val _shelf = MutableStateFlow<SharedShelf?>(null)
    val shelf: StateFlow<SharedShelf?> = _shelf.asStateFlow()
    init { viewModelScope.launch { runCatching { c.friends.load(ownerId) }.onSuccess { _shelf.value = it } } }

    val entry: StateFlow<Comic?> = combine(_shelf.filterNotNull(), MutableStateFlow(entryId)) { s, id -> s.comics.firstOrNull { it.id == id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val mineCopy: StateFlow<Comic?> = combine(entry.filterNotNull(), c.repository.comics) { e, mine -> findOnMyShelf(mine, e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Adds it to your shelf as Plan to read / Plan to watch; returns the new entry's id. */
    suspend fun addToMine(): Long? = entry.value?.let { c.repository.add(copyForMyShelf(it)) }
}

@Composable
fun FriendEntryScreen(vm: FriendEntryViewModel, onBack: () -> Unit, onOpenMine: (Long) -> Unit) {
    val shelf by vm.shelf.collectAsStateWithLifecycle()
    val comic by vm.entry.collectAsStateWithLifecycle()
    val mine by vm.mineCopy.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val style = LocalToonStyle.current
    val who = shelf?.ownerName ?: "Friend"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("$who's shelf", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        val c = comic ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            DetailCover(c.title, c.coverUri ?: c.coverUrl, c.type?.label ?: c.kind.takeIf { it.isWatch }?.label)
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val score = c.score?.let { "★ ${formatScore(it)} / 10" } ?: "Not rated"
                    SpeechBubble(fallback = {
                        Text("$who: $score", style = MaterialTheme.typography.headlineSmall.merge(TabularNums), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }) { Text("$who: $score", style = MaterialTheme.typography.headlineSmall.merge(TabularNums)) }
                }
                Text(c.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(c.status, label = c.status.labelFor(c.kind))
                    Text(c.progressLabel(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (c.genres.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    c.genres.forEach { g ->
                        AssistChip(onClick = {}, label = { Text(g) }, shape = CircleShape, border = style.outline,
                            colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceVariant))
                    }
                }
                // Your copy, or a button to add it.
                ToonCard(color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val m = mine
                        if (m != null) {
                            Text("On your shelf", style = MaterialTheme.typography.titleSmall)
                            Text(
                                listOfNotNull(
                                    "You: " + (m.score?.let { "★ ${formatScore(it)}" } ?: "not rated"),
                                    m.status.labelFor(m.kind),
                                    m.chapter?.let { "${m.kind.unit} ${formatNumber(it)}" },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            ToonButton(onClick = { onOpenMine(m.id) }, small = true, kind = ButtonKind.OUTLINED) { Text("Open my entry") }
                        } else {
                            Text("Not on your shelf yet", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Adds it as ${ReadStatus.PLAN_TO_READ.labelFor(c.kind)}, with its cover and genres. $who's score, progress and review stay theirs.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            ToonButton(onClick = { scope.launch { vm.addToMine()?.let(onOpenMine) } }, small = true) { Text("Add to my shelf") }
                        }
                    }
                }
                ToonCard {
                    Column(Modifier.padding(16.dp).fillMaxWidth()) {
                        Text("$who's review", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            c.review.ifBlank { "No review." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (c.review.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (c.altTitles.isNotEmpty()) Text(
                    "Also known as " + c.altTitles.take(4).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

