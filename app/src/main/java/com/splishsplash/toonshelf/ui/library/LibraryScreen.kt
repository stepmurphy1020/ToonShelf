@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.splishsplash.toonshelf.ui.library

import androidx.compose.ui.draw.shadow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.splishsplash.toonshelf.ui.components.ThemedScaffold as Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.splishsplash.toonshelf.backup.AutoBackup
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.Section
import com.splishsplash.toonshelf.data.labelFor
import com.splishsplash.toonshelf.data.progressFraction
import com.splishsplash.toonshelf.data.progressLabel
import com.splishsplash.toonshelf.ui.components.AddFab
import com.splishsplash.toonshelf.ui.components.Banner
import com.splishsplash.toonshelf.ui.components.BubbleBanner
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.CoverImage
import com.splishsplash.toonshelf.ui.components.FilterIcon
import com.splishsplash.toonshelf.ui.components.ProgressTrack
import com.splishsplash.toonshelf.ui.components.RowCard
import com.splishsplash.toonshelf.ui.components.ScorePill
import com.splishsplash.toonshelf.ui.components.SearchPill
import com.splishsplash.toonshelf.ui.components.ShelfTabs
import com.splishsplash.toonshelf.ui.friends.FriendsPane
import com.splishsplash.toonshelf.ui.collection.CollectionPane
import com.splishsplash.toonshelf.ui.collection.CollectionViewModel
import com.splishsplash.toonshelf.ui.friends.FriendsViewModel
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.splishsplash.toonshelf.ui.components.StatusDot
import com.splishsplash.toonshelf.ui.components.Tag
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonChip
import com.splishsplash.toonshelf.ui.components.hardShadow
import com.splishsplash.toonshelf.ui.components.mainActionBottomPadding
import com.splishsplash.toonshelf.ui.theme.LocalStatusColors
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.splishsplash.toonshelf.ui.components.ShelfBottomBar
import com.splishsplash.toonshelf.ui.components.BottomItem
import com.splishsplash.toonshelf.ui.components.ShelfIcons
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.splishsplash.toonshelf.data.formatScore
import com.splishsplash.toonshelf.ui.components.entryNumber
import com.splishsplash.toonshelf.ui.components.numbersEntries
import com.splishsplash.toonshelf.ui.theme.ToonTheme
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.lazy.itemsIndexed

@Composable
fun LibraryScreen(
    vm: LibraryViewModel,
    onOpen: (Long) -> Unit,
    onAdd: (MediaKind) -> Unit,
    onImport: () -> Unit,
    onDuplicates: () -> Unit,
    onSuggestions: () -> Unit,
    onSettings: () -> Unit,
    onStats: () -> Unit,
    friendsVm: FriendsViewModel,
    onOpenFriend: (String) -> Unit,
    collectionVm: CollectionViewModel,
    onOpenBinder: (Long?) -> Unit,
    onOpenCard: (Long) -> Unit,
    onAddCard: () -> Unit,
    onImportCards: () -> Unit,
    onScanCards: () -> Unit = {},
    onExpansions: () -> Unit = {},
    onPokedex: () -> Unit = {},
    onSearchCards: () -> Unit = {},
    onAddCardByHand: () -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val friends by friendsVm.friends.collectAsStateWithLifecycle()
    // 0 = Read/Watch (by section), 1 = Collection, 2 = Friends.
    var extraTab by rememberSaveable { mutableStateOf(0) }
    val friendsTab = extraTab == 2
    val collectionTab = extraTab == 1
    val collection by collectionVm.state.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val enrich by vm.enrich.collectAsStateWithLifecycle()
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    val notFound by vm.notFound.collectAsStateWithLifecycle()
    val backup by vm.backup.collectAsStateWithLifecycle()
    val finish by vm.finishPrompt.collectAsStateWithLifecycle()
    val autoDone by vm.autoCompleted.collectAsStateWithLifecycle()
    val posters by vm.posterView.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var menuOpen by remember { mutableStateOf(false) }
    var sheetOpen by remember { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var confirmLookup by remember { mutableStateOf<List<Long>?>(null) }
    val section = filter.section

    fun closeSearch() { searchOpen = false; vm.setQuery("") }
    LaunchedEffect(autoDone) {
        autoDone?.let { Toast.makeText(context, "$it marked completed", Toast.LENGTH_SHORT).show(); vm.autoCompletedShown() }
    }
    BackHandler(enabled = searchOpen) { closeSearch() }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val json = vm.backupJson()
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)!!.use { it.write(json.toByteArray()) } }.isSuccess
            }
            Toast.makeText(context, if (ok) "Backup saved" else "Couldn't save the backup", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(Modifier.fillMaxWidth()) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    navigationIcon = {
                        if (searchOpen) IconButton(onClick = ::closeSearch) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close search") }
                    },
                    title = {
                        // The search icon opens a field that slides in over the title.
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
                                SearchPill(
                                    filter.query, vm::setQuery,
                                    if (section == Section.READ) "Search your comics" else "Search what you watch",
                                    Modifier.focusRequester(focus).padding(end = 4.dp),
                                )
                            } else {
                                Text(
                                    when (extraTab) { 1 -> "Collection"; 2 -> "Friends"; else -> if (section == Section.READ) "Reading" else "Watching" },
                                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    },
                    actions = {
                        if (!searchOpen && extraTab == 0) IconButton(onClick = { searchOpen = true }) { Icon(Icons.Default.Search, "Search") }
                        // Collection: search your cards or the card databases, on its own screen.
                        if (collectionTab) IconButton(onClick = onSearchCards) { Icon(Icons.Default.Search, "Search cards") }
                        if (!searchOpen && extraTab == 0) IconButton(onClick = { vm.setPosterView(!posters) }) {
                            Icon(if (posters) ShelfIcons.Sets else ShelfIcons.Grid, if (posters) "Show as a list" else "Show as posters")
                        }
                        if (extraTab == 0) IconButton(onClick = { sheetOpen = true }) {
                            BadgedBox(badge = { if (filter.sheetActive) Badge(containerColor = MaterialTheme.colorScheme.primary) }) {
                                Icon(FilterIcon, "Filter and sort")
                            }
                        }
                        // Add: straight to the form on Read / Watch; a short menu on Collection.
                        if (!searchOpen && !friendsTab && state.loaded) Box {
                            var addMenu by remember { mutableStateOf(false) }
                            AddButton(onClick = { if (collectionTab) addMenu = true else onAdd(filter.addKind) }, label = if (collectionTab) "Add cards" else "Add a title")
                            DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                                DropdownMenuItem(text = { Text("Add by hand") }, leadingIcon = { Icon(ShelfIcons.Plus, null) }, onClick = { addMenu = false; onAddCardByHand() })
                                DropdownMenuItem(text = { Text("Scan cards") }, leadingIcon = { Icon(ShelfIcons.Scan, null) }, onClick = { addMenu = false; onScanCards() })
                                DropdownMenuItem(text = { Text("Import cards") }, leadingIcon = { Icon(ShelfIcons.Import, null) }, onClick = { addMenu = false; onImportCards() })
                            }
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "More") }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                if (extraTab == 0) {
                                    DropdownMenuItem(text = { Text("Fill missing info online") }, onClick = {
                                        menuOpen = false
                                        scope.launch {
                                            val ids = vm.idsNeedingLookup()
                                            if (ids.isEmpty()) Toast.makeText(context, "Everything here already has its info", Toast.LENGTH_SHORT).show()
                                            else confirmLookup = ids
                                        }
                                    })
                                    DropdownMenuItem(text = { Text("Find duplicates") }, onClick = { menuOpen = false; onDuplicates() })
                                    DropdownMenuItem(text = { Text("Send ${section.label} list to Samsung Notes") }, onClick = {
                                        menuOpen = false
                                        scope.launch { AutoBackup.sendToSamsungNotes(context, vm.listText()) }
                                    })
                                }
                                DropdownMenuItem(text = { Text("My stats") }, onClick = { menuOpen = false; onStats() })
                                DropdownMenuItem(text = { Text("Export backup") }, onClick = {
                                    menuOpen = false; exportLauncher.launch("ToonShelf-backup.json")
                                })
                                DropdownMenuItem(
                                    text = { Text("Settings") },
                                    leadingIcon = { Icon(Icons.Default.Settings, null) },
                                    onClick = { menuOpen = false; onSettings() },
                                )
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            ShelfBottomBar(
                items = listOf(
                    BottomItem("Read", ShelfIcons.Read, ShelfIcons.ReadSelected, badge = state.newCounts[Section.READ] ?: 0),
                    BottomItem("Watch", ShelfIcons.Watch, ShelfIcons.WatchSelected, badge = state.newCounts[Section.WATCH] ?: 0),
                    BottomItem("Collection", ShelfIcons.Collection, ShelfIcons.CollectionSelected),
                    BottomItem("Friends", ShelfIcons.Friends, ShelfIcons.FriendsSelected),
                ),
                selected = when (extraTab) { 1 -> 2; 2 -> 3; else -> section.ordinal },
                onSelect = { i ->
                    if (searchOpen) closeSearch()
                    when (i) {
                        2 -> extraTab = 1
                        3 -> extraTab = 2
                        else -> { extraTab = 0; vm.setSection(Section.entries[i]) }
                    }
                },
            )
        },
    ) { pad ->
        if (friendsTab) {
            FriendsPane(friendsVm, onOpenFriend, Modifier.padding(pad))
            return@Scaffold
        }
        if (collectionTab) {
            CollectionPane(collectionVm, Modifier.padding(pad), onOpenBinder, onOpenCard, onAddCard, onImportCards, onScanCards, onExpansions, onPokedex)
            return@Scaffold
        }
        val sectionEmpty = state.loaded && (state.sectionTotals[section] ?: 0) == 0
        if (sectionEmpty) {
            EmptySection(section, Modifier.padding(pad), onAdd = { onAdd(filter.addKind) }, onImport = onImport)
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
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
            if (enrich.running || enrich.message != null) item(key = "enrich") {
                if (enrich.running) Banner(
                    "Looking up covers… ${enrich.done}/${enrich.total} · ${enrich.matched} matched",
                    progress = if (enrich.total > 0) enrich.done.toFloat() / enrich.total else 0f,
                    actionLabel = "Stop", onAction = vm::stopLookup,
                ) else Banner(enrich.message.orEmpty(), actionLabel = "OK", onAction = vm::dismissLookupMessage)
            }
            if (state.duplicateGroups > 0) item(key = "dups") {
                BubbleBanner(
                    "${state.duplicateGroups} possible duplicate${if (state.duplicateGroups == 1) "" else "s"}",
                    actionLabel = "Review", onAction = onDuplicates,
                )
            }
            if (!enrich.running && (suggestions.isNotEmpty() || notFound.isNotEmpty())) item(key = "sugg") {
                Banner(
                    buildString {
                        if (suggestions.isNotEmpty()) append("${suggestions.size} suggested match${if (suggestions.size == 1) "" else "es"}")
                        if (suggestions.isNotEmpty() && notFound.isNotEmpty()) append(" · ")
                        if (notFound.isNotEmpty()) append("${notFound.size} not found online")
                    },
                    container = MaterialTheme.colorScheme.tertiaryContainer,
                    content = MaterialTheme.colorScheme.onTertiaryContainer,
                    actionLabel = "Check", onAction = onSuggestions,
                )
            }
            if (backup.permissionLost) item(key = "backup") {
                Banner(
                    "Auto-backup lost access to its folder",
                    container = MaterialTheme.colorScheme.errorContainer,
                    content = MaterialTheme.colorScheme.onErrorContainer,
                    actionLabel = "Pick again", onAction = onSettings,
                )
            }
            if (state.rows.isEmpty()) item(key = "none") {
                Text(
                    "Nothing matches",
                    Modifier.fillMaxWidth().padding(top = 48.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (posters) {
                items(state.rows.chunked(2), key = { pair -> "p" + pair.first().comic.id }) { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { row ->
                            PosterCard(row, Modifier.weight(1f), onClick = { onOpen(row.comic.id) }, onPlusOne = { vm.plusOne(row.comic) })
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            } else itemsIndexed(state.rows, key = { _, r -> r.comic.id }) { i, row ->
                ComicRow(row, showKind = section == Section.WATCH && filter.watchKinds.isEmpty(),
                    onClick = { onOpen(row.comic.id) }, onPlusOne = { vm.plusOne(row.comic) }, number = i + 1)
            }
        }
    }

    if (sheetOpen) FilterSheet(filter, state.genres, onDismiss = { sheetOpen = false }, onApply = vm::setSheet)

    confirmLookup?.let { ids ->
        AlertDialog(
            onDismissRequest = { confirmLookup = null },
            title = { Text("Fill missing info online?") },
            text = {
                Text(
                    "Looks up ${ids.size} ${if (ids.size == 1) "entry" else "entries"} on ${vm.sourceNames()} for covers and alternate titles. " +
                        "This takes about ${vm.estimateMinutes(ids.size)} min and keeps running if you leave the screen. " +
                        "Entries that already have a cover and most of their info are skipped. " +
                        "Your titles, progress, scores and reviews are never changed."
                )
            },
            confirmButton = { ToonButton(onClick = { vm.startLookup(ids); confirmLookup = null }, small = true) { Text("Start") } },
            dismissButton = { TextButton(onClick = { confirmLookup = null }) { Text("Cancel") } },
        )
    }

    finish?.let { FinishSheet(it, onComplete = { vm.markCompleted(it) }, onDismiss = vm::dismissFinish) }
}

@Composable
fun ComicRow(
    row: LibraryRow,
    onClick: () -> Unit,
    /** null on a friend's shelf: their rows are read-only. */
    onPlusOne: (() -> Unit)?,
    showKind: Boolean = false,
    onYourShelf: Boolean = false,
    /** Position in the list, for themes that number their entries. */
    number: Int? = null,
) {
    val c = row.comic
    val statusColor = LocalStatusColors.current.of(c.status)
    val style = LocalToonStyle.current
    // Green Screen lists like a directory listing.
    if (style.theme == ToonTheme.GREEN_SCREEN) { TerminalRow(row, number, onClick, onPlusOne); return }
    // Screentone tilts each row a little, like panels on a page.
    val tilt = if (style.theme == ToonTheme.SCREENTONE) (if ((number ?: 0) % 2 == 0) 0.5f else -0.5f) else 0f
    Box(Modifier.rotate(tilt)) { RowCard(c.status, onClick = onClick) { fill ->
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            CoverImage(c.title, c.coverUri, width = 58.dp, initialsSize = 16)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    (if (number != null && numbersEntries(style.theme)) entryNumber(number) + "  " else "") + c.title,
                    style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                row.matchedAlt?.let {
                    Text("aka $it", style = MaterialTheme.typography.bodySmall, color = fill.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(c.status)
                    Spacer(Modifier.width(6.dp))
                    Text(c.progressLabel(), style = MaterialTheme.typography.labelMedium, color = fill.secondaryText)
                    if (showKind) {
                        Spacer(Modifier.width(8.dp))
                        Tag(c.kind.label, MaterialTheme.colorScheme.surfaceVariant)
                    }
                    if (onYourShelf) {
                        Spacer(Modifier.width(8.dp))
                        Tag("On your shelf", MaterialTheme.colorScheme.tertiaryContainer)
                    }
                    if (onPlusOne != null && com.splishsplash.toonshelf.online.ReleaseCheck.hasNew(c)) {
                        Spacer(Modifier.width(8.dp))
                        Tag("New " + (c.releaseNote ?: ""), MaterialTheme.colorScheme.secondaryContainer)
                    }
                }
                c.progressFraction()?.let {
                    Spacer(Modifier.height(6.dp))
                    ProgressTrack(it, statusColor, height = 4.dp)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                ScorePill(c.score)
                if (c.kind.hasProgress && onPlusOne != null) {
                    Spacer(Modifier.height(8.dp))
                    val outlined = style.outline != null
                    Surface(
                        onClick = onPlusOne,
                        shape = CircleShape,
                        color = if (outlined) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (outlined) style.onAccentColor else MaterialTheme.colorScheme.onPrimaryContainer,
                        border = style.outline,
                        modifier = Modifier.hardShadow(CircleShape, style.smallShadow, style.shadowColor),
                    ) {
                        Text("+1", Modifier.padding(horizontal = 12.dp, vertical = 5.dp), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    } }
}

/** Green Screen's list row: one line of a directory listing, with a [+1] key. */
@Composable
private fun TerminalRow(row: LibraryRow, number: Int?, onClick: () -> Unit, onPlusOne: (() -> Unit)?) {
    val c = row.comic
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).drawBehind {
            drawLine(cs.onSurface.copy(alpha = 0.4f), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
        }.padding(vertical = 8.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("> " + (number?.let { it.toString().padStart(3, '0') + " " } ?: "") + c.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(c.status.labelFor(c.kind).uppercase(), c.progressLabel().uppercase(),
                    if (com.splishsplash.toonshelf.online.ReleaseCheck.hasNew(c)) "NEW " + (c.releaseNote ?: "") else null).joinToString("  "),
                style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1,
            )
        }
        c.score?.let { Text(formatScore(it), style = MaterialTheme.typography.labelLarge) }
        if (c.kind.hasProgress && onPlusOne != null) Text("[+1]", Modifier.clickable(onClick = onPlusOne).padding(4.dp), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun EmptySection(section: Section, modifier: Modifier, onAdd: () -> Unit, onImport: () -> Unit) {
    val thumb = RoundedCornerShape(LocalToonStyle.current.thumbRadius)
    Column(
        modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Illustration slot: a stack of covers.
        val words = if (section == Section.READ) listOf("Read", "Toon", "Shelf") else listOf("Watch", "Anime", "Show")
        Box(Modifier.height(150.dp).width(180.dp)) {
            CoverImage(words[0], null, Modifier.align(Alignment.CenterStart).padding(top = 18.dp), width = 74.dp, shape = thumb)
            CoverImage(words[1], null, Modifier.align(Alignment.CenterEnd).padding(top = 18.dp), width = 74.dp, shape = thumb)
            CoverImage(words[2], null, Modifier.align(Alignment.TopCenter), width = 90.dp, shape = thumb, initialsSize = 22)
        }
        Spacer(Modifier.height(24.dp))
        Text(if (section == Section.READ) "Your shelf is empty" else "Nothing to watch yet", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            if (section == Section.READ) "Add the comics you've read, or bring in your existing list in one go."
            else "Add anime, shows and movies, or pull in your MyAnimeList anime list from Settings.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        ToonButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("Add a title") }
        Spacer(Modifier.height(12.dp))
        ToonButton(onClick = onImport, kind = ButtonKind.OUTLINED, modifier = Modifier.fillMaxWidth()) { Text("Import a list") }
    }
}

/** Filter and sort: type (Read tab), genres, minimum score and sort. Shared with a friend's shelf. */
@Composable
fun FilterSheet(
    filter: LibraryFilter,
    availableGenres: List<String>,
    onDismiss: () -> Unit,
    onApply: (Set<ComicType>, Set<String>, Float, SortOrder) -> Unit,
) {
    var types by remember { mutableStateOf(filter.types) }
    var genres by remember { mutableStateOf(filter.genres) }
    var minScore by remember { mutableFloatStateOf(filter.minScore) }
    var sort by remember { mutableStateOf(filter.sort) }
    var allGenres by remember { mutableStateOf(false) }
    fun apply() = onApply(types, genres, minScore, sort)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp).verticalScroll(rememberScrollState())) {
            if (filter.section == Section.READ) {
                Text("Type", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ComicType.entries.forEach { t ->
                        ToonChip(selected = t in types, onClick = { types = if (t in types) types - t else types + t; apply() }, label = t.label)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Text("Genres", style = MaterialTheme.typography.titleSmall)
            if (availableGenres.isEmpty()) {
                Text(
                    "No genres yet. Run Fill missing info online (in the ⋮ menu) to fetch them.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                // Most common first; the rest behind "More".
                val shown = if (allGenres) availableGenres else availableGenres.take(16).let { top -> top + genres.filter { it !in top } }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    shown.forEach { g ->
                        ToonChip(selected = g in genres, onClick = { genres = if (g in genres) genres - g else genres + g; apply() }, label = g)
                    }
                    if (availableGenres.size > 16) TextButton(onClick = { allGenres = !allGenres }) {
                        Text(if (allGenres) "Fewer" else "More (${availableGenres.size - 16})")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                if (minScore <= 0f) "Minimum score: any" else "Minimum score: ★ ${"%.1f".format(minScore).removeSuffix(".0")}",
                style = MaterialTheme.typography.titleSmall,
            )
            Slider(value = minScore, onValueChange = { minScore = it; apply() }, valueRange = 0f..10f, steps = 19)
            Spacer(Modifier.height(8.dp))
            Text("Sort", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortOrder.entries.forEach { s -> ToonChip(selected = sort == s, onClick = { sort = s; apply() }, label = s.label) }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { types = emptySet(); genres = emptySet(); minScore = 0f; sort = SortOrder.RECENTLY_UPDATED; apply() }) { Text("Reset") }
                ToonButton(onClick = onDismiss, small = true) { Text("Done") }
            }
        }
    }
}

/** "You've reached the last chapter / episode — mark Completed?" */
@Composable
fun FinishSheet(comic: Comic, onComplete: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 20.dp)) {
            Text("You've reached the last ${comic.kind.unitLong.lowercase()}", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "Mark ${comic.title} Completed? Ongoing series may still add ${if (comic.kind == MediaKind.COMIC) "chapters" else "episodes"}.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToonButton(onClick = onDismiss, Modifier.weight(1f), kind = ButtonKind.OUTLINED) { Text("Not yet") }
                ToonButton(onClick = onComplete, Modifier.weight(1f)) { Text("Mark completed", fontWeight = FontWeight.SemiBold) }
            }
            Spacer(Modifier.size(4.dp))
        }
    }
}


/** The "+" in the top bar: a filled circle so it reads as the main action. */
@Composable
private fun AddButton(onClick: () -> Unit, label: String) {
    val st = LocalToonStyle.current
    // Field Scanner: a glowing teal lens with a cream ring.
    if (st.theme == com.splishsplash.toonshelf.ui.theme.ToonTheme.SCANNER) {
        val teal = androidx.compose.ui.graphics.Color(0xFF17C8C2)
        Surface(
            onClick = onClick, shape = CircleShape, color = androidx.compose.ui.graphics.Color.Transparent,
            contentColor = androidx.compose.ui.graphics.Color(0xFF05302F),
            modifier = Modifier.padding(horizontal = 4.dp).size(42.dp)
                .shadow(10.dp, CircleShape, ambientColor = teal, spotColor = teal)
                .border(3.dp, com.splishsplash.toonshelf.ui.components.Cream, CircleShape),
        ) {
            Box(
                Modifier.fillMaxSize().padding(3.dp).clip(CircleShape)
                    .background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(androidx.compose.ui.graphics.Color(0xFF9BFFF9), teal, androidx.compose.ui.graphics.Color(0xFF0B6E6A)))),
                contentAlignment = Alignment.Center,
            ) { Icon(ShelfIcons.Plus, contentDescription = label) }
        }
        return
    }
    val paper = st.outline != null
    Surface(
        onClick = onClick, shape = CircleShape,
        color = if (paper) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (paper) st.onAccentColor else MaterialTheme.colorScheme.onPrimaryContainer,
        border = st.outline,
        modifier = Modifier.padding(horizontal = 4.dp).size(40.dp).hardShadow(CircleShape, st.smallShadow, st.shadowColor),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(ShelfIcons.Plus, contentDescription = label) }
    }
}


/**
 * Poster view: the cover fills the card and carries everything. Status top-left, score top-right,
 * a "New" banner when a chapter or episode is out, then title, progress, type and +1 along the bottom.
 */
@Composable
fun PosterCard(row: LibraryRow, modifier: Modifier = Modifier, onClick: () -> Unit, onPlusOne: (() -> Unit)?) {
    val c = row.comic
    val s = LocalToonStyle.current
    val statusColor = LocalStatusColors.current.of(c.status)
    val shape = RoundedCornerShape(if (s.outline != null) s.cardRadius.coerceAtMost(10.dp) else 14.dp)
    val tag = RoundedCornerShape(if (s.outline != null) 3.dp else 6.dp)
    Box(
        modifier.aspectRatio(2f / 3f).hardShadow(shape, s.smallShadow, s.shadowColor).clip(shape).clickable(onClick = onClick),
    ) {
        CoverImage(c.title, c.coverUri, Modifier.fillMaxSize(), shape = androidx.compose.ui.graphics.RectangleShape, border = null, initialsSize = 30)
        Box(
            Modifier.matchParentSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.45f), 0.28f to Color.Transparent, 0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.9f),
                )
            )
        )
        Row(
            Modifier.align(Alignment.TopStart).padding(6.dp).background(Color.Black.copy(alpha = 0.6f), tag).padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(statusColor))
            Spacer(Modifier.width(5.dp))
            Text(c.status.labelFor(c.kind), style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
        }
        c.score?.let {
            Text(
                "${formatScore(it)}★", Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color(0xFFFFD54F), tag).padding(horizontal = 6.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFF1A1A1A),
            )
        }
        if (com.splishsplash.toonshelf.online.ReleaseCheck.hasNew(c)) Text(
            "NEW " + (c.releaseNote ?: ""), Modifier.align(Alignment.TopStart).padding(top = 34.dp)
                .hardShadow(androidx.compose.ui.graphics.RectangleShape, 2.dp, s.shadowColor)
                .background(MaterialTheme.colorScheme.secondary).padding(horizontal = 7.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondary,
        )
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                c.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    listOfNotNull(c.progressLabel(), (c.type?.label ?: c.kind.label)).joinToString(" · "),
                    Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (c.kind.hasProgress && onPlusOne != null && c.status != ReadStatus.COMPLETED) {
                    Surface(
                        onClick = onPlusOne, shape = tag,
                        color = MaterialTheme.colorScheme.primary, contentColor = if (s.outline != null) s.onAccentColor else MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.hardShadow(tag, s.smallShadow.coerceAtMost(2.dp), s.shadowColor),
                    ) { Text("+1", Modifier.padding(horizontal = 9.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
                }
            }
            c.progressFraction()?.let { f ->
                Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f))) {
                    Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(statusColor))
                }
            }
        }
        s.outline?.let { Box(Modifier.matchParentSize().border(it, shape)) }
    }
}
