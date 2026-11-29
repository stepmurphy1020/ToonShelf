@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.splishsplash.toonshelf.ui.collection

import androidx.compose.ui.graphics.toArgb

import android.net.Uri
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.collection.CardCsv
import com.splishsplash.toonshelf.collection.CardImport
import com.splishsplash.toonshelf.collection.CardResult
import com.splishsplash.toonshelf.collection.CardSort
import com.splishsplash.toonshelf.collection.sortCards
import com.splishsplash.toonshelf.collection.lookupPsa as psaLookup
import com.splishsplash.toonshelf.collection.toCard
import com.splishsplash.toonshelf.data.Binder
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardCondition
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.Grader
import com.splishsplash.toonshelf.data.formatMoney
import com.splishsplash.toonshelf.importer.SmartParser
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonCard
import com.splishsplash.toonshelf.ui.components.ToonChip
import com.splishsplash.toonshelf.ui.theme.TabularNums
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import com.splishsplash.toonshelf.data.BinderKind
import com.splishsplash.toonshelf.collection.Folders
import com.splishsplash.toonshelf.collection.SmartRule
import com.splishsplash.toonshelf.collection.binderSummaries
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import kotlinx.coroutines.flow.map
import com.splishsplash.toonshelf.collection.MarketLinks
import com.splishsplash.toonshelf.collection.MarketPrice
import com.splishsplash.toonshelf.collection.Trades
import androidx.compose.ui.unit.sp
import com.splishsplash.toonshelf.ui.components.Tag
import com.splishsplash.toonshelf.collection.DeckList
import com.splishsplash.toonshelf.ui.components.ProgressTrack
import com.splishsplash.toonshelf.ui.components.ThemedPanel
import com.splishsplash.toonshelf.ui.components.ThemedHeading
import com.splishsplash.toonshelf.ui.components.ThemedBar
import com.splishsplash.toonshelf.ui.components.ThemedPill
import com.splishsplash.toonshelf.ui.components.ThemedBox
import com.splishsplash.toonshelf.ui.components.ScoreStamp
import com.splishsplash.toonshelf.ui.components.BlinkingCursor
import com.splishsplash.toonshelf.ui.theme.ToonTheme
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import androidx.compose.foundation.layout.offset

@Composable
internal fun BackBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        actions = { actions() },
    )
}

// ============================================================================ binder / smart folder / group

/**
 * One folder: a binder's pocket pages (or a plain grid), a smart folder's matching cards, a group's
 * folders, or "Not in a binder" when [binderId] is null.
 */
@Composable
fun BinderScreen(
    vm: CollectionViewModel,
    binderId: Long?,
    onBack: () -> Unit,
    onOpenCard: (Long) -> Unit,
    onAddCard: () -> Unit,
    onOpenBinder: (Long?) -> Unit = {},
    onAddWanted: () -> Unit = {},
    onAddPicked: () -> Unit = {},
) {
    val st by vm.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var newInGroup by remember { mutableStateOf(false) }
    var showPages by rememberSaveable { mutableStateOf(true) }
    val sel = if (st.readOnly) null else rememberSelection()
    val binder = st.binders.firstOrNull { it.id == binderId }
    val cards = if (binder == null) Folders.loose(st.cards, st.binders) else Folders.cardsIn(binder, st.cards, st.binders)
    val wanted = binder?.let { Folders.wantedIn(it, st.cards) }.orEmpty()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BackBar(binder?.name ?: "Not in a binder", onBack) {
                if (!st.readOnly && binder != null) {
                    IconButton(onClick = { editing = true }) { Icon(Icons.Default.Edit, "Edit ${binder.kind.label.lowercase()}") }
                    IconButton(onClick = { deleting = true }) { Icon(Icons.Default.Delete, "Delete ${binder.kind.label.lowercase()}") }
                }
            }
        },
        bottomBar = {
            val gridCards = cards + wanted
            if (sel != null && (binder == null || binder.kind == BinderKind.BINDER || binder.kind == BinderKind.SMART))
                BulkBar(sel, st.cards, gridCards, Modifier.navigationBarsPadding())
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${cards.sumOf { it.quantity }} cards · ${formatMoney(cards.sumOf { it.totalValue })}" + if (wanted.isNotEmpty()) " · ${wanted.size} wanted" else "",
                    style = MaterialTheme.typography.titleSmall.merge(TabularNums),
                )
                if (binder?.kind == BinderKind.SMART) Text(
                    "Fills itself: " + SmartRule.decode(binder.rule).describe(),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (binder?.kind == BinderKind.BINDER && binder.trackProgress) Folders.progress(binder, st.cards)?.let { (got, of) ->
                    if (of > 0) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("$got of $of collected", style = MaterialTheme.typography.labelMedium.merge(TabularNums), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ProgressTrack(got.toFloat() / of, BinderColors[binder.color.mod(BinderColors.size)], height = 5.dp)
                    }
                }
                if (binder?.kind == BinderKind.BINDER) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToonChip(selected = showPages, onClick = { showPages = true; sel?.clear() }, label = "Pages")
                    ToonChip(selected = !showPages, onClick = { showPages = false }, label = "Grid")
                }
            }
            when {
                binder?.kind == BinderKind.GROUP -> GroupContents(st, binder, onOpenBinder, onNewFolder = { newInGroup = true })
                binder?.kind == BinderKind.DECK -> DeckContents(binder, st, vm, onOpenCard)
                binder?.kind == BinderKind.POKEDEX -> PokedexFolderContents(binder, st, vm, onOpenCard)
                binder?.kind == BinderKind.SMART -> SmartFolderContents(binder, owned = cards, st = st, vm = vm, onOpenCard = onOpenCard, onAddPicked = onAddPicked, sel = sel)
                binder?.kind == BinderKind.BINDER && showPages -> BinderPages(binder, cards + wanted, st.readOnly, vm, onOpenCard, onAddCard, onAddWanted)
                else -> CardGrid(cards + wanted, st.readOnly, onOpenCard, onAddCard = if (binder?.kind == BinderKind.SMART || st.readOnly) null else onAddCard, sel = sel)
            }
        }
    }
    if (editing && binder != null) FolderDialog(binder, st.binders, onDismiss = { editing = false }) { b -> vm.updateFolder(b); editing = false }
    if (newInGroup && binder != null) FolderDialog(null, st.binders, onDismiss = { newInGroup = false }, startParent = binder.id) { b ->
        vm.addFolder(if (b.kind == BinderKind.GROUP) b else b.copy(parentId = binder.id)); newInGroup = false
    }
    if (deleting && binder != null) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Delete ${binder.name}?") },
        text = {
            Text(
                when (binder.kind) {
                    BinderKind.BINDER -> "The binder goes away; its cards stay in your collection under \"Not in a binder\"."
                    BinderKind.SMART -> "The smart folder goes away. It doesn't hold cards, so none are removed."
                    BinderKind.GROUP -> "The group goes away; its binders and smart folders move back to the Collection tab."
                    BinderKind.DECK -> "The deck list goes away. It doesn't hold cards, so none are removed."
                    BinderKind.POKEDEX -> "The Pokédex folder goes away. It doesn't hold cards, so none are removed."
                }
            )
        },
        confirmButton = { ToonButton(onClick = { vm.deleteBinder(binder); deleting = false; onBack() }, small = true) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
}

/** A group: its binders and smart folders as tiles. */
@Composable
private fun GroupContents(st: CollectionState, group: Binder, onOpenBinder: (Long?) -> Unit, onNewFolder: () -> Unit) {
    val tiles = binderSummaries(st.cards, st.binders, shown = Folders.childrenOf(group, st.binders), withLoose = false)
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (tiles.isEmpty()) item {
            Text(
                "Nothing in this group yet. Add a binder or smart folder here, or edit an existing one and pick this group.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(tiles.chunked(2)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { t -> BinderTile(t, Modifier.weight(1f)) { onOpenBinder(t.binder?.id) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (!st.readOnly) item {
            ToonButton(onClick = onNewFolder, kind = ButtonKind.OUTLINED, modifier = Modifier.fillMaxWidth()) { Text("+ New folder in this group") }
        }
    }
}

/** Every card in a three-column grid, sortable. */
@Composable
private fun CardGrid(cards: List<Card>, readOnly: Boolean, onOpenCard: (Long) -> Unit, onAddCard: (() -> Unit)?, sel: CardSelection? = null) {
    var sort by rememberSaveable { mutableStateOf(CardSort.SET) }
    val sorted = sortCards(cards, sort)
    LazyVerticalGrid(
        GridCells.Fixed(3), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(3) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CardSort.entries) { s -> ToonChip(selected = sort == s, onClick = { sort = s }, label = s.label) }
                }
                if (!readOnly && onAddCard != null) ToonButton(onClick = onAddCard, small = true, kind = ButtonKind.OUTLINED) { Text("+ Add a card here") }
            }
        }
        items(sorted, key = { it.id }) { c ->
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.selectableTile(sel, c.id) { onOpenCard(c.id) }) {
                    Box(Modifier.fillMaxWidth()) { CardImage(c, Modifier.fillMaxWidth()) }
                    PocketTags(c)
                    SelectedMark(sel != null && c.id in sel)
                }
                Text(c.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatMoney(c.unitValue), style = MaterialTheme.typography.labelSmall.merge(TabularNums), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.PocketTags(c: Card) {
    if (c.quantity > 1) com.splishsplash.toonshelf.ui.components.Tag(
        "×${c.quantity}", MaterialTheme.colorScheme.tertiaryContainer, Modifier.align(Alignment.TopEnd).padding(4.dp),
    )
    if (c.isGraded) com.splishsplash.toonshelf.ui.components.Tag(
        "${c.grader?.label} ${c.grade}", MaterialTheme.colorScheme.secondaryContainer, Modifier.align(Alignment.BottomStart).padding(4.dp),
    )
}

/**
 * A binder as real pages of pockets you swipe through. In Arrange mode, tap a card and then the
 * pocket it should go to (cards swap places); "Use as cover" puts the picked card on the binder's tile.
 */
@Composable
private fun BinderPages(binder: Binder, cards: List<Card>, readOnly: Boolean, vm: CollectionViewModel, onOpenCard: (Long) -> Unit, onAddCard: () -> Unit, onAddWanted: () -> Unit) {
    val per = binder.pocketsPerPage
    var pockets by remember(cards, per, binder.pageCount, binder.skipFirstPage) { mutableStateOf(Folders.binderPockets(binder, cards)) }
    var arranging by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<Int?>(null) }
    val pageCount = (pockets.size / per).coerceAtLeast(1)
    val pager = androidx.compose.foundation.pager.rememberPagerState { pageCount }
    val colour = BinderColors[binder.color.mod(BinderColors.size)]
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (binder.skipFirstPage && pager.currentPage == 0) "Inside cover · page 1 of $pageCount" else "Page ${pager.currentPage + 1} of $pageCount", Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!readOnly) {
                val pickedCard = picked?.let { pockets.getOrNull(it) }
                if (arranging && pickedCard != null) TextButton(onClick = { vm.setCover(binder, pickedCard); picked = null }) {
                    Text(if (binder.coverCardId == pickedCard.id) "It's the cover" else "Use as cover")
                }
                TextButton(onClick = { arranging = !arranging; picked = null }) { Text(if (arranging) "Done" else "Arrange") }
            }
            if (!arranging) {
                val shareContext = LocalContext.current
                val shareScope = rememberCoroutineScope()
                var sharing by remember { mutableStateOf(false) }
                TextButton(enabled = !sharing, onClick = {
                    sharing = true
                    shareScope.launch {
                        val page = pager.currentPage
                        val on = pockets.drop(page * per).take(per)
                        val label = if (binder.skipFirstPage && page == 0) "Inside cover" else "Page ${page + 1} of $pageCount"
                        val have = on.count { it != null && !it.wishlist }
                        runCatching {
                            BinderShare.render(shareContext, binder.name, "$label · $have of ${on.size} pockets filled", on, binder.columns, colour.toArgb())
                        }.onSuccess { BinderShare.share(shareContext, it, binder.name) }
                            .onFailure { android.widget.Toast.makeText(shareContext, "Couldn't make the picture", android.widget.Toast.LENGTH_SHORT).show() }
                        sharing = false
                    }
                }) { Text(if (sharing) "Drawing…" else "Share page") }
            }
        }
        if (arranging) Text(
            if (picked == null) "Tap a card, then tap the pocket to move it to. Swipe for other pages."
            else "Now tap the pocket to move it to (a card there swaps places).",
            Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary,
        )
        androidx.compose.foundation.pager.HorizontalPager(
            pager, Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp), pageSpacing = 12.dp,
        ) { page ->
            Box(Modifier.fillMaxSize().padding(vertical = 8.dp), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .aspectRatio(binder.columns * 63f / (binder.rows * 88f), matchHeightConstraintsFirst = false)
                        .clip(RoundedCornerShape(14.dp))
                        .background(lerp(colour, MaterialTheme.colorScheme.surface, 0.82f))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (r in 0 until binder.rows) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (col in 0 until binder.columns) {
                            val i = page * per + r * binder.columns + col
                            val card = pockets.getOrNull(i)
                            val isPicked = picked == i
                            Box(
                                Modifier.weight(1f).fillMaxHeight()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                                    .border(if (isPicked) 3.dp else 1.dp, if (isPicked) MaterialTheme.colorScheme.primary else colour.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                    .clickable {
                                        when {
                                            !arranging -> card?.let { onOpenCard(it.id) }
                                            picked == null -> if (card != null) picked = i
                                            else -> {
                                                pockets = Folders.move(pockets, picked!!, i)
                                                vm.savePockets(pockets)
                                                picked = null
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (card != null) {
                                    CardImage(card, Modifier.fillMaxSize().padding(2.dp), corner = 5)
                                    PocketTags(card)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!readOnly && !arranging) Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToonButton(onClick = onAddCard, small = true, kind = ButtonKind.OUTLINED, modifier = Modifier.weight(1f)) { Text("+ Add a card") }
            ToonButton(onClick = onAddWanted, small = true, kind = ButtonKind.TONAL, modifier = Modifier.weight(1f)) { Text("+ Add one I want") }
        }
    }
}

// ============================================================================ card detail

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CardDetailScreen(vm: CollectionViewModel, cardId: Long, onBack: () -> Unit, onEdit: (Long) -> Unit, onDelete: (Card) -> Unit, onOpenBinder: (Long) -> Unit = {}) {
    val st by vm.state.collectAsStateWithLifecycle()
    val card = st.cards.firstOrNull { it.id == cardId }
    var confirm by remember { mutableStateOf(false) }
    var variantSheet by remember { mutableStateOf(false) }
    var binderMenu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    // The database's full entry (variants, marketplace prices, details), and which friends own it.
    var info by remember(cardId) { mutableStateOf<CardResult?>(null) }
    var friendsWith by remember(cardId) { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(card?.sourceId) { card?.let { info = vm.details(it) } }
    LaunchedEffect(card?.id) { card?.let { friendsWith = vm.friendsOwning(it) } }
    var shownFinish by remember(cardId) { mutableStateOf<CardFinish?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BackBar("", onBack) {
                if (!st.readOnly && card != null) {
                    IconButton(onClick = { onEdit(card.id) }) { Icon(Icons.Default.Edit, "Edit") }
                    IconButton(onClick = { confirm = true }) { Icon(Icons.Default.Delete, "Delete") }
                }
            }
        },
    ) { pad ->
        val c = card ?: return@Scaffold
        val finish = shownFinish ?: c.finish
        val variants = (info?.finishes.orEmpty() + c.finish).distinct()
        fun ownedIn(f: CardFinish) = st.cards.filter { !it.wishlist && !it.isGraded && it.finish == f && Trades.key(it) == Trades.key(c) }.sumOf { it.quantity } +
            (if (c.isGraded && !c.wishlist && f == c.finish) c.quantity else 0)
        val owned = ownedIn(finish)
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // The card and its vitals, laid out like an encyclopedia entry.
            val cs = MaterialTheme.colorScheme
            val skin = LocalToonStyle.current.theme
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(0.42f)) {
                    CardImage(c, Modifier.fillMaxWidth(), corner = 10)
                    if (skin == ToonTheme.SCREENTONE && owned > 0) ScoreStamp("×$owned", Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-10).dp))
                }
                Column(Modifier.weight(0.58f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        listOfNotNull(c.number?.let { n -> "No. " + (c.setTotal?.let { "$n/$it" } ?: n) }, c.setName ?: c.game.label).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text((if (skin == ToonTheme.GREEN_SCREEN) "> " else "") + c.name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.headlineSmall, maxLines = 4)
                        if (skin == ToonTheme.GREEN_SCREEN) BlinkingCursor()
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemedPill(c.game.label, gameColor(c.game), Color(0xFF1A1A1A))
                        c.rarity?.let { ThemedPill(it, cs.secondaryContainer, cs.onSecondaryContainer) }
                        ThemedPill(finish.label + if (variants.size > 1) " ▾" else "", cs.tertiaryContainer, cs.onTertiaryContainer) { if (variants.size > 1) variantSheet = true }
                        if (c.isGraded) ThemedPill("${c.grader?.label} ${c.grade}", cs.primary, cs.onPrimary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemedBox("Owned", when { owned > 0 -> "×$owned"; c.wishlist -> "Wanted"; else -> "–" }, Modifier.weight(1f))
                        ThemedBox("Market", (info?.priceFor(finish) ?: c.marketPrice)?.let(::formatMoney) ?: "–", Modifier.weight(1f))
                    }
                }
            }

            // Variant and copies.
            ToonCard(onClick = { if (variants.size > 1) variantSheet = true }) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(finishMark(finish), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Variant", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(finish.label, style = MaterialTheme.typography.titleMedium)
                    }
                    if (variants.size > 1) Text("${variants.size} variants ›", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (!st.readOnly) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                ToonButton(onClick = {
                    scope.launch { if (!vm.changeCopies(c, finish, -1, info)) confirm = true }
                }, kind = ButtonKind.OUTLINED, enabled = owned > 0, modifier = Modifier.width(64.dp)) { Text("−") }
                ToonCard(Modifier.weight(1f)) {
                    Text(
                        when { owned > 0 -> "$owned owned"; c.wishlist && finish == c.finish -> "Wanted"; else -> "Not owned" },
                        Modifier.fillMaxWidth().padding(vertical = 13.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium,
                    )
                }
                ToonButton(onClick = { scope.launch { vm.changeCopies(c, finish, +1, info) } }, modifier = Modifier.width(64.dp)) { Text("+") }
            }

            // Prices: the databases' prices for this variant, then links to search the marketplaces.
            val tiles = MarketLinks.tiles(c, info?.info, finish)
            val priced = tiles.filter { it.price != null }
            if (priced.isNotEmpty()) ThemedPanel {
                ThemedHeading("Prices", finish.label)
                val top = priced.maxOf { it.price!! }.takeIf { it > 0 } ?: 1.0
                val colors = listOf(cs.tertiary, cs.primary, cs.secondary, cs.error, cs.onSurfaceVariant)
                priced.forEachIndexed { i, m ->
                    ThemedBar(m.market, (m.price!! / top).toFloat(), colors[i % colors.size],
                        if (m.currency == "$") formatMoney(m.price) else m.currency + String.format(java.util.Locale.US, "%,.2f", m.price))
                }
            }
            SectionLabel("Marketplaces")
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(tiles) { m -> MarketTile(m) { m.url?.let { u -> runCatching { uri.openUri(u) } } } }
            }
            Text(
                "Market estimates from the card databases. Tiles without a price open a search; eBay shows sold listings.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Your value.
            ToonCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (c.wishlist) "On the wishlist" else "Your copy", style = MaterialTheme.typography.titleSmall)
                    if (c.wishlist && !st.readOnly) ToonButton(onClick = { vm.gotIt(c) }, small = true, modifier = Modifier.fillMaxWidth()) {
                        Text("I got it: add it to my collection")
                    }
                    @Composable fun line(label: String, value: String) = Row {
                        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, style = MaterialTheme.typography.bodyMedium.merge(TabularNums), fontWeight = FontWeight.SemiBold)
                    }
                    c.marketPrice?.let { line("Market price (each)", formatMoney(it)) }
                    c.manualValue?.let { line("Your value (each)", formatMoney(it)) }
                    if (c.quantity > 1) line("Copies", "×${c.quantity}")
                    if (!c.wishlist) line("Total", formatMoney(c.totalValue))
                    c.purchasePrice?.let { line("Paid (each)", formatMoney(it)) }
                    if (c.marketPrice != null && c.priceAtAdd != null && c.marketPrice != c.priceAtAdd) {
                        val d = (c.marketPrice - c.priceAtAdd) * c.quantity
                        line("Since added", (if (d > 0) "+" else "−") + formatMoney(kotlin.math.abs(d)))
                    }
                    c.priceUpdatedAt?.let {
                        Text("Price updated " + DateUtils.getRelativeTimeSpanString(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (c.isGraded && c.manualValue == null) Text(
                        "Market prices are for raw (ungraded) copies. Set \"Your value\" for this slab.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!st.readOnly) PricePanel(vm, c)

            // Folders: its binder, and the smart folders it shows up in.
            SectionLabel("Folders")
            val binder = st.binders.firstOrNull { it.id == c.binderId && it.kind == BinderKind.BINDER }
            val smart = st.binders.filter { it.kind == BinderKind.SMART && SmartRule.decode(it.rule).matches(c) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                binder?.let { Tag(it.name, BinderColors[it.color.mod(BinderColors.size)].copy(alpha = 0.3f)) }
                smart.forEach { Tag("${it.name} (smart)", MaterialTheme.colorScheme.surfaceVariant) }
                if (binder == null && smart.isEmpty()) Text("Not in any folder yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!st.readOnly) {
                val base = com.splishsplash.toonshelf.collection.CardNames.baseName(c.name)
                TextButton(onClick = { vm.smartFolderFor(c.game, base, onOpenBinder) }) { Text("Smart folder of every $base card") }
            }
            val decks = st.binders.filter { it.kind == BinderKind.DECK }
            val inDecks = decks.filter { d -> DeckList.decode(d.rule).let { l -> l.cards.any { e -> l.ownedRows(e, listOf(c.copy(wishlist = false))).isNotEmpty() } } }
            if (inDecks.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                inDecks.forEach { Tag("${it.name} (deck)", MaterialTheme.colorScheme.surfaceVariant) }
            }
            if (!st.readOnly && decks.isNotEmpty()) Box {
                var deckMenu by remember { mutableStateOf(false) }
                ToonButton(onClick = { deckMenu = true }, kind = ButtonKind.OUTLINED, small = true) { Text("+ Add to a deck") }
                DropdownMenu(expanded = deckMenu, onDismissRequest = { deckMenu = false }) {
                    decks.forEach { d -> DropdownMenuItem(text = { Text(d.name) }, onClick = { deckMenu = false; vm.addToDeck(d, c) }) }
                }
            }
            if (!st.readOnly) Box {
                ToonButton(onClick = { binderMenu = true }, kind = ButtonKind.OUTLINED, small = true) { Text(if (binder == null) "+ Add to a binder" else "Move to another binder") }
                DropdownMenu(expanded = binderMenu, onDismissRequest = { binderMenu = false }) {
                    if (binder != null) DropdownMenuItem(text = { Text("Take it out of ${binder.name}") }, onClick = { binderMenu = false; vm.moveToBinder(c, null) })
                    st.binders.filter { it.kind == BinderKind.BINDER && it.id != c.binderId }.forEach { b ->
                        DropdownMenuItem(text = { Text(b.name) }, onClick = { binderMenu = false; vm.moveToBinder(c, b.id) })
                    }
                }
            }

            // Friends who have it.
            if (!st.readOnly) {
                SectionLabel("Friends")
                Text(
                    when {
                        friendsWith == null -> "Checking your friends' shelves…"
                        friendsWith!!.isEmpty() -> "A rare find: none of your friends own this card."
                        else -> "Owned by " + friendsWith!!.joinToString(", ")
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Notes.
            SectionLabel("Notes")
            Text(c.notes.ifBlank { "No notes." }, color = if (c.notes.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            if (!st.readOnly) TextButton(onClick = { onEdit(c.id) }, contentPadding = PaddingValues(0.dp)) { Text(if (c.notes.isBlank()) "+ Add a note" else "Edit note") }

            // Details: the database's, then yours.
            SectionLabel("Details")
            ToonCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    @Composable fun line(label: String, value: String?) = value?.takeIf { it.isNotBlank() }?.let {
                        Row {
                            Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(it, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                        }
                    }
                    line("Game", c.game.label)
                    line("Set", c.setName)
                    info?.info?.details?.forEach { (k, v) -> line(k, v) } ?: run {
                        line("Number", c.number)
                        line("Rarity", c.rarity)
                    }
                    line("Finish", c.finish.label)
                    line("Condition", c.condition?.label)
                    line("Language", c.language)
                    if (c.isGraded) line("Graded", "${c.grader?.label} ${c.grade}")
                    line("Cert number", c.certNumber)
                    line("Player / character", c.subject)
                    line("Team", c.team)
                    line("Year", c.year)
                    if (info == null && c.sourceId != null) Text(
                        "More details load when you're online.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (variantSheet) androidx.compose.material3.ModalBottomSheet(onDismissRequest = { variantSheet = false }) {
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Variants", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                variants.forEach { f ->
                    ToonCard(onClick = { shownFinish = f; variantSheet = false }) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(finishMark(f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp))
                            Column(Modifier.weight(1f)) {
                                Text(f.label, style = MaterialTheme.typography.titleMedium)
                                val n = ownedIn(f)
                                Text(if (n > 0) "$n owned" else "Not owned", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            info?.priceFor(f)?.let { Text(formatMoney(it), style = MaterialTheme.typography.titleSmall.merge(TabularNums)) }
                        }
                    }
                }
                Text(
                    "Pick a variant to see its prices and how many you own. + and − add or remove copies of the variant shown.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (confirm && card != null) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete this card?") },
        text = { Text("${card.name} (${card.quantity} ${if (card.quantity == 1) "copy" else "copies"}) is removed from your collection.") },
        confirmButton = { ToonButton(onClick = { confirm = false; onDelete(card) }, small = true) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
}

/** "N", "H", "R★"… the short mark shown next to a variant. */
private fun finishMark(f: CardFinish): String = when (f) {
    CardFinish.NORMAL -> "N"
    CardFinish.HOLO -> "H"
    CardFinish.REVERSE_HOLO -> "R★"
    CardFinish.FIRST_EDITION -> "1st"
    CardFinish.FOIL -> "F"
    CardFinish.ETCHED -> "E"
    CardFinish.PARALLEL -> "P"
    CardFinish.OTHER -> "•"
}

/** Section headings take the theme's heading style ("> PRICES", arcade capitals, a speech bubble…). */
@Composable
private fun SectionLabel(text: String) = ThemedHeading(text)

/** One marketplace: its name and price (or "Search"), opening its page. */
@Composable
private fun MarketTile(m: MarketPrice, onClick: () -> Unit) {
    ToonCard(Modifier.width(140.dp), onClick = onClick) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(m.market, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(
                m.price?.let { p -> if (m.currency == "$") formatMoney(p) else m.currency + String.format(java.util.Locale.US, "%,.2f", p) } ?: "Search ›",
                style = MaterialTheme.typography.titleLarge.merge(TabularNums), fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Price history, the up-for-trade switch and price alerts for one of your cards. */
@Composable
private fun PricePanel(vm: CollectionViewModel, c: Card) {
    val history by remember(c.id) { vm.priceHistory(c.id) }.collectAsStateWithLifecycle(emptyList())
    var above by remember(c.id, c.alertAbove) { mutableStateOf(c.alertAbove?.let { "%.2f".format(it) }.orEmpty()) }
    var below by remember(c.id, c.alertBelow) { mutableStateOf(c.alertBelow?.let { "%.2f".format(it) }.orEmpty()) }
    ToonCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Price history", style = MaterialTheme.typography.titleSmall)
            PriceChart(history.map { it.day to it.price }, Modifier.fillMaxWidth())
            if (!c.wishlist) Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Up for trade", style = MaterialTheme.typography.bodyLarge)
                    Text("Shows in your trade list and to friends", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = c.forTrade, onCheckedChange = { vm.setTrade(c, it) })
            }
            Text("Price alert", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    above, { above = it }, Modifier.weight(1f), label = { Text("Rises to $") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    below, { below = it }, Modifier.weight(1f), label = { Text("Falls to $") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
            val a = above.replace(',', '.').toDoubleOrNull()
            val b = below.replace(',', '.').toDoubleOrNull()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (c.alertAbove == null && c.alertBelow == null) "Get a notification when the market price crosses either."
                    else "Alert set. You're notified when the daily price crosses it.",
                    Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (a != c.alertAbove || b != c.alertBelow) TextButton(onClick = { vm.setAlerts(c, a, b) }) { Text("Save") }
            }
        }
    }
}

// ============================================================================ add / edit

data class CardForm(
    val id: Long = 0,
    val game: CardGame = CardGame.POKEMON,
    val name: String = "",
    val setName: String = "",
    val setCode: String = "",
    val number: String = "",
    val rarity: String = "",
    val year: String = "",
    val subject: String = "",
    val team: String = "",
    val finish: CardFinish = CardFinish.NORMAL,
    /** Finishes the chosen printing comes in (empty for hand-entered cards: all are offered). */
    val finishes: List<CardFinish> = emptyList(),
    val condition: CardCondition? = null,
    val language: String = "",
    val quantity: Int = 1,
    val paid: String = "",
    val myValue: String = "",
    val graded: Boolean = false,
    val grader: Grader = Grader.PSA,
    val grade: String = "",
    val cert: String = "",
    val binderId: Long? = null,
    val wishlist: Boolean = false,
    val notes: String = "",
    /** The printing picked from the database (null when entered by hand). */
    val result: CardResult? = null,
    val photo: String? = null,
    val base: Card? = null,
)

class CardEditViewModel(private val c: AppContainer, private val editId: Long, binder: Long?, wish: Boolean, game: CardGame?) : ViewModel() {
    private val _form = MutableStateFlow(CardForm(binderId = binder, wishlist = wish, game = game ?: CardGame.fromName(lastGame())))
    val form: StateFlow<CardForm> = _form.asStateFlow()
    val binders = c.cards.binders.map { all -> all.filter { it.kind == BinderKind.BINDER } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Search state: null = not searching; results otherwise. */
    data class Search(val query: String = "", val loading: Boolean = false, val results: List<CardResult> = emptyList(), val error: String? = null)
    private val _search = MutableStateFlow(Search())
    val search: StateFlow<Search> = _search.asStateFlow()

    /** True once a printing is picked or "add by hand" chosen (shows the details form). */
    private val _editing = MutableStateFlow(editId != 0L)
    val editing: StateFlow<Boolean> = _editing.asStateFlow()
    private var copiedPhoto: String? = null
    private var saved = false

    private fun lastGame(): String? = c.appContext.getSharedPreferences("cards", 0).getString("lastGame", null)
        ?.takeIf { n -> c.prefs.myGames.value.isEmpty() || c.prefs.myGames.value.any { it.name == n } }
        ?: c.prefs.myGames.value.minByOrNull { it.ordinal }?.name
    /** The games offered in the chips: yours, or all. */
    val games: List<CardGame> get() = c.prefs.gamesShown()

    private fun formOf(k: Card) = CardForm(
        id = k.id, game = k.game, name = k.name, setName = k.setName.orEmpty(), setCode = k.setCode.orEmpty(),
        number = k.number.orEmpty(), rarity = k.rarity.orEmpty(), year = k.year.orEmpty(), subject = k.subject.orEmpty(),
        team = k.team.orEmpty(), finish = k.finish, condition = k.condition, language = k.language.orEmpty(),
        quantity = k.quantity, paid = k.purchasePrice?.let { "%.2f".format(it) }.orEmpty(),
        myValue = k.manualValue?.let { "%.2f".format(it) }.orEmpty(), graded = k.grader != null,
        grader = k.grader ?: Grader.PSA, grade = k.grade.orEmpty(), cert = k.certNumber.orEmpty(),
        binderId = k.binderId, wishlist = k.wishlist, notes = k.notes, base = k,
    )

    init {
        if (editId != 0L) viewModelScope.launch {
            c.cards.get(editId)?.let { k -> _form.value = formOf(k) }
        } else when (val p = c.cards.takePendingScan()) {
            is com.splishsplash.toonshelf.collection.PendingScan.Pick -> { _form.update { it.copy(game = p.result.game) }; pick(p.result) }
            is com.splishsplash.toonshelf.collection.PendingScan.Draft -> {
                val f = _form.value
                _form.value = formOf(p.card).copy(binderId = f.binderId, wishlist = f.wishlist)
                _editing.value = true
            }
            is com.splishsplash.toonshelf.collection.PendingScan.Query -> { _form.update { it.copy(game = p.game) }; runSearch(p.text) }
            null -> Unit
        }
    }

    /** PSA cert lookup from the details form: fills in what PSA knows, keeps what you typed elsewhere. */
    data class Psa(val busy: Boolean = false, val message: String? = null)
    private val _psa = MutableStateFlow(Psa())
    val psa: StateFlow<Psa> = _psa.asStateFlow()
    val hasPsaToken: Boolean get() = !c.prefs.psaToken.value.isNullOrBlank()

    fun lookupPsa() {
        val cert = _form.value.cert
        _psa.value = Psa(busy = true)
        viewModelScope.launch {
            val r = runCatching { c.psaLookup(cert) }
            r.onSuccess { found ->
                if (found == null) { _psa.value = Psa(message = "PSA has no cert $cert. Check the number on the label."); return@onSuccess }
                val k = found.toCard()
                _form.update { f ->
                    f.copy(
                        game = if (f.result == null) k.game else f.game,
                        name = if (f.result == null || f.name.isBlank()) k.name else f.name,
                        setName = f.setName.ifBlank { k.setName.orEmpty() }, number = f.number.ifBlank { k.number.orEmpty() },
                        year = f.year.ifBlank { k.year.orEmpty() }, subject = f.subject.ifBlank { k.subject.orEmpty() },
                        graded = true, grader = Grader.PSA, grade = k.grade.orEmpty(), cert = found.cert,
                        notes = f.notes.ifBlank { k.notes },
                        // Keeps PSA's photo when the card wasn't picked from a database.
                        base = f.base ?: if (f.result == null) k else null,
                    )
                }
                _psa.value = Psa(message = "Filled in from PSA · ${(100 - c.prefs.psaCallsToday()).coerceAtLeast(0)} lookups left today")
            }.onFailure { e -> _psa.value = Psa(message = e.message ?: "Couldn't reach PSA.") }
        }
    }

    fun setGame(g: CardGame) {
        _form.update { it.copy(game = g) }
        c.appContext.getSharedPreferences("cards", 0).edit().putString("lastGame", g.name).apply()
        _search.value = Search()
        if (!g.hasDatabase) handEntry()
    }

    fun runSearch(q: String) {
        val g = _form.value.game
        if (q.isBlank() || !g.hasDatabase) return
        _search.value = Search(q, loading = true)
        viewModelScope.launch {
            val r = runCatching { c.cards.search(g, q) }
            _search.value = r.fold(
                { list -> Search(q, results = list, error = if (list.isEmpty()) "Nothing found. Check the spelling, or add it by hand." else null) },
                { e -> Search(q, error = if (e is IOException) com.splishsplash.toonshelf.online.Http.explain(e, g.label + " search") + " Or add it by hand." else "Search failed.") },
            )
        }
    }

    fun pick(r: CardResult) {
        _form.update {
            it.copy(
                result = r, name = r.name, setName = r.setName.orEmpty(), setCode = r.setCode.orEmpty(), number = r.number.orEmpty(),
                rarity = r.rarity.orEmpty(), year = r.year.orEmpty(), finishes = r.finishes, finish = r.finishes.first(),
            )
        }
        _editing.value = true
    }

    fun handEntry() { _form.update { it.copy(result = null, finishes = emptyList()) }; _editing.value = true }
    fun backToSearch() { if (editId == 0L) _editing.value = false }
    fun update(f: (CardForm) -> CardForm) = _form.update(f)

    fun setPhoto(uri: Uri) = viewModelScope.launch {
        c.cards.copyPhoto(uri)?.let { p -> copiedPhoto?.let(c.cards::discardPhoto); copiedPhoto = p; _form.update { it.copy(photo = p) } }
    }

    /** Saves; returns the card id. */
    suspend fun save(): Long? {
        val f = _form.value
        if (f.name.isBlank()) return null
        val now = System.currentTimeMillis()
        val fromDb = f.result?.toCard(f.finish, now)
        val base = f.base ?: fromDb ?: Card(game = f.game, name = f.name, addedAt = now)
        val card = base.copy(
            game = f.game, name = f.name.trim(),
            setName = f.setName.trim().ifEmpty { null }, setCode = f.setCode.trim().ifEmpty { null }?.uppercase(),
            number = f.number.trim().ifEmpty { null }, rarity = f.rarity.trim().ifEmpty { null },
            year = f.year.trim().ifEmpty { null }, subject = f.subject.trim().ifEmpty { null }, team = f.team.trim().ifEmpty { null },
            finish = f.finish, condition = f.condition, language = f.language.trim().ifEmpty { null }, quantity = f.quantity.coerceAtLeast(1),
            purchasePrice = CardCsv.money(f.paid), manualValue = CardCsv.money(f.myValue),
            grader = if (f.graded) f.grader else null, grade = if (f.graded) f.grade.trim().ifEmpty { null } else null,
            certNumber = if (f.graded) f.cert.trim().ifEmpty { null } else null,
            binderId = f.binderId, wishlist = f.wishlist, notes = f.notes.trim(),
            // Moved to another binder: it takes the next free pocket there.
            slot = if (f.binderId == base.binderId) base.slot else null,
            imageUri = f.photo ?: base.imageUri,
            // A different finish on an existing card: its market price follows the finish.
            marketPrice = if (f.base != null && f.base.finish != f.finish) null else base.marketPrice,
        )
        saved = true
        return if (f.id == 0L) c.cards.add(card) else { c.cards.update(card); f.id }
    }

    suspend fun delete(card: Card) = c.cards.delete(card)

    override fun onCleared() { if (!saved) copiedPhoto?.let(c.cards::discardPhoto) }
}

/**
 * Add a card: pick the game, search its database and tap the printing — or add it by hand (Naruto,
 * sports, anything else) with your own photo. Then copies, finish, condition, grade, binder.
 */
@Composable
fun CardEditScreen(vm: CardEditViewModel, onClose: () -> Unit, onSaved: (Long) -> Unit) {
    val f by vm.form.collectAsStateWithLifecycle()
    val editing by vm.editing.collectAsStateWithLifecycle()
    val search by vm.search.collectAsStateWithLifecycle()
    val binders by vm.binders.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BackBar(if (f.id != 0L) "Edit card" else if (editing) "Card details" else "Add a card", onBack = { if (editing && f.id == 0L) vm.backToSearch() else onClose() }) {
                if (editing) ToonButton(
                    onClick = { scope.launch { vm.save()?.let(onSaved) } }, enabled = f.name.isNotBlank(), small = true,
                    modifier = Modifier.padding(end = 8.dp),
                ) { Text("Save") }
            }
        },
    ) { pad ->
        if (!editing) SearchStep(f, search, vm, Modifier.padding(pad))
        else DetailsForm(f, binders, vm, Modifier.padding(pad))
    }
}

@Composable
private fun SearchStep(f: CardForm, search: CardEditViewModel.Search, vm: CardEditViewModel, modifier: Modifier) {
    var q by rememberSaveable { mutableStateOf(search.query) }
    LazyVerticalGrid(
        GridCells.Fixed(3), modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(3) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (vm.games + f.game).distinct().sortedBy { it.ordinal }.forEach { g -> ToonChip(selected = f.game == g, onClick = { vm.setGame(g) }, label = g.label) }
                }
                if (f.game.hasDatabase) {
                    OutlinedTextField(
                        q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, shape = CircleShape,
                        placeholder = {
                            Text(when (f.game) {
                                CardGame.POKEMON -> "Card name, e.g. Charizard 4/102"
                                CardGame.ONE_PIECE -> "Card name or number, e.g. OP01-001"
                                else -> "Card name"
                            })
                        },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { vm.runSearch(q) }),
                    )
                    val names = rememberKnownNames(f.game)
                    if (q != search.query) NameSuggestions(f.game, q, names, onPick = { n -> q = n; vm.runSearch(n) })
                    TextButton(onClick = vm::handEntry) { Text("Can't find it? Add by hand") }
                } else {
                    Text("${f.game.label} cards have no free public database, so they're added by hand with your own photo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (search.loading) Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                search.error?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        items(search.results, key = { it.sourceId }) { r ->
            Column(Modifier.fillMaxWidth()) {
                Box {
                    CardImage(r.name, r.game, r.imageUrl, Modifier.fillMaxWidth())
                    androidx.compose.material3.Surface(onClick = { vm.pick(r) }, color = Color.Transparent, modifier = Modifier.matchParentSize()) {}
                }
                Text(r.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(r.setCode ?: r.setName, r.number?.let { if (r.setTotal != null && it.all(Char::isDigit)) "$it/${r.setTotal}" else it }).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(formatMoney(r.prices.values.filterNotNull().minOrNull()), style = MaterialTheme.typography.labelSmall.merge(TabularNums))
            }
        }
    }
}

@Composable
private fun DetailsForm(f: CardForm, binders: List<Binder>, vm: CardEditViewModel, modifier: Modifier) {
    val context = LocalContext.current
    var binderMenu by remember { mutableStateOf(false) }
    var cameraFile by remember { mutableStateOf<Pair<java.io.File, Uri>?>(null) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(vm::setPhoto) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val t = cameraFile
        if (ok && t != null) vm.setPhoto(t.second)
    }
    val manual = f.result == null
    Column(
        modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            CardImage(f.name.ifBlank { "?" }, f.game, f.photo ?: f.result?.imageUrl ?: f.base?.imageUri, Modifier.width(110.dp))
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(f.game.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                f.result?.let { r -> r.prices[f.finish]?.let { Text("Market ${formatMoney(it)}", style = MaterialTheme.typography.titleSmall.merge(TabularNums)) } }
                ToonButton(onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, small = true, kind = ButtonKind.OUTLINED) {
                    Text(if (manual) "Photo from gallery" else "Use my photo")
                }
                ToonButton(onClick = {
                    val target = (context.applicationContext as com.splishsplash.toonshelf.ToonShelfApp).container.cards.newPhotoTarget()
                    cameraFile = target
                    runCatching { camera.launch(target.second) }.onFailure { Toast.makeText(context, "No camera app found", Toast.LENGTH_SHORT).show() }
                }, small = true, kind = ButtonKind.OUTLINED) { Text("Take a photo") }
            }
        }
        @Composable fun field(label: String, value: String, keyboard: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) =
            OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = keyboard))
        field("Card name", f.name) { v -> vm.update { it.copy(name = v) } }
        if (manual) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { field("Set", f.setName) { v -> vm.update { it.copy(setName = v) } } }
                Box(Modifier.weight(0.6f)) { field("Number", f.number) { v -> vm.update { it.copy(number = v) } } }
            }
            if (f.game == CardGame.SPORTS || f.game == CardGame.OTHER || f.game == CardGame.NARUTO) {
                field(if (f.game == CardGame.SPORTS) "Player" else "Character", f.subject) { v -> vm.update { it.copy(subject = v) } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(0.6f)) { field("Year", f.year, KeyboardType.Number) { v -> vm.update { it.copy(year = v) } } }
                    if (f.game == CardGame.SPORTS) Box(Modifier.weight(1f)) { field("Team", f.team) { v -> vm.update { it.copy(team = v) } } }
                }
            }
            field("Rarity / parallel", f.rarity) { v -> vm.update { it.copy(rarity = v) } }
        } else {
            Text(listOfNotNull(f.setName.ifBlank { null }, f.number.ifBlank { null }, f.rarity.ifBlank { null }).joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Text("Finish", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            f.finishes.ifEmpty { CardFinish.entries }.forEach { fin -> ToonChip(selected = f.finish == fin, onClick = { vm.update { it.copy(finish = fin) } }, label = fin.label) }
        }
        Text("Condition (optional)", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CardCondition.entries.forEach { cnd ->
                ToonChip(selected = f.condition == cnd, onClick = { vm.update { it.copy(condition = if (it.condition == cnd) null else cnd) } }, label = cnd.short)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Copies", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            ToonButton(onClick = { vm.update { it.copy(quantity = (it.quantity - 1).coerceAtLeast(1)) } }, small = true, kind = ButtonKind.OUTLINED, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("−") }
            Text("${f.quantity}", style = MaterialTheme.typography.titleMedium.merge(TabularNums))
            ToonButton(onClick = { vm.update { it.copy(quantity = it.quantity + 1) } }, small = true, kind = ButtonKind.OUTLINED, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("+") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { field("Paid each ($)", f.paid, KeyboardType.Decimal) { v -> vm.update { it.copy(paid = v) } } }
            Box(Modifier.weight(1f)) { field("Your value each ($)", f.myValue, KeyboardType.Decimal) { v -> vm.update { it.copy(myValue = v) } } }
        }
        Text("\"Your value\" overrides the market price — handy for slabs and sports cards.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Graded (PSA, BGS, CGC…)", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Switch(checked = f.graded, onCheckedChange = { on -> vm.update { it.copy(graded = on) } })
        }
        if (f.graded) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Grader.entries.forEach { g -> ToonChip(selected = f.grader == g, onClick = { vm.update { it.copy(grader = g) } }, label = g.label) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(0.6f)) { field("Grade", f.grade, KeyboardType.Decimal) { v -> vm.update { it.copy(grade = v) } } }
                Box(Modifier.weight(1f)) { field("Cert number", f.cert, KeyboardType.Number) { v -> vm.update { it.copy(cert = v) } } }
            }
            if (f.grader == Grader.PSA) {
                val psa by vm.psa.collectAsStateWithLifecycle()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        psa.message ?: if (vm.hasPsaToken) "Fill this card in from PSA's records." else "Add a PSA API token in Settings › Collection to look slabs up.",
                        Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = vm::lookupPsa,
                        enabled = !psa.busy && vm.hasPsaToken && com.splishsplash.toonshelf.collection.PsaClient.cleanCert(f.cert) != null,
                    ) { Text(if (psa.busy) "Looking up…" else "Look up") }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("On my wishlist (don't own it yet)", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Switch(checked = f.wishlist, onCheckedChange = { on -> vm.update { it.copy(wishlist = on) } })
        }
        if (f.wishlist && f.binderId != null) Text(
            "It sits in the binder greyed out until you get it.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box {
            ToonButton(onClick = { binderMenu = true }, kind = ButtonKind.OUTLINED, small = true) {
                Text("Binder: " + (binders.firstOrNull { it.id == f.binderId }?.name ?: "none"))
            }
            DropdownMenu(expanded = binderMenu, onDismissRequest = { binderMenu = false }) {
                DropdownMenuItem(text = { Text("No binder") }, onClick = { vm.update { it.copy(binderId = null) }; binderMenu = false })
                binders.forEach { b -> DropdownMenuItem(text = { Text(b.name) }, onClick = { vm.update { it.copy(binderId = b.id) }; binderMenu = false }) }
            }
        }
        field("Language", f.language) { v -> vm.update { it.copy(language = v) } }
        OutlinedTextField(f.notes, { v -> vm.update { it.copy(notes = v) } }, Modifier.fillMaxWidth(), label = { Text("Notes") }, minLines = 2)
        Spacer(Modifier.height(24.dp))
    }
}

// ============================================================================ import

class CardImportViewModel(private val c: AppContainer) : ViewModel() {
    data class Ui(val result: CardImport? = null, val game: CardGame = CardGame.POKEMON, val busy: Boolean = false, val done: String? = null, val error: String? = null)
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()
    private var text: String = ""

    fun load(read: () -> ByteArray) = viewModelScope.launch {
        _ui.update { it.copy(busy = true, error = null) }
        val t = withContext(Dispatchers.IO) { runCatching { SmartParser.decode(read()) }.getOrNull() }
        if (t == null) { _ui.update { it.copy(busy = false, error = "Couldn't read that file") }; return@launch }
        text = t
        reparse()
    }

    fun setGame(g: CardGame) { _ui.update { it.copy(game = g) }; if (text.isNotEmpty()) reparse() }

    private fun reparse() = viewModelScope.launch {
        val r = withContext(Dispatchers.Default) { CardCsv.parse(text, _ui.value.game) }
        _ui.update { it.copy(busy = false, result = r, error = if (r.drafts.isEmpty()) r.notes.firstOrNull() ?: "No cards found in that file." else null) }
    }

    fun import() = viewModelScope.launch {
        val r = _ui.value.result ?: return@launch
        _ui.update { it.copy(busy = true) }
        val n = c.cards.importDrafts(r.drafts)
        _ui.update { it.copy(busy = false, done = "Imported $n cards. Matching them to the card databases in the background.") }
    }
}

@Composable
fun CardImportScreen(vm: CardImportViewModel, onClose: () -> Unit, onDex: () -> Unit = {}) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.load { context.contentResolver.openInputStream(uri)!!.use { it.readBytes() } }
    }
    LaunchedEffect(ui.done) { ui.done?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); onClose() } }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { BackBar("Import cards", onClose) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                ToonCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("From another app", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Export your collection as a CSV file from ManaBox, Collectr, CollX, TCGplayer, Dragon Shield or a spreadsheet, then pick it here. " +
                                "Columns are matched by name; binders, lists and portfolios become binders.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ToonButton(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Choose CSV file") }
                    }
                }
            }
            item {
                ToonCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("From a Dex profile", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "No export needed: paste your public Dex profile link and ToonShelf reads the collection off it.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ToonButton(onClick = onDex, kind = ButtonKind.OUTLINED, small = true) { Text("Import from Dex") }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Game for rows that don't say", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CardGame.entries.forEach { g -> ToonChip(selected = ui.game == g, onClick = { vm.setGame(g) }, label = g.label) }
                    }
                }
            }
            if (ui.busy) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            ui.error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error) } }
            ui.result?.takeIf { it.drafts.isNotEmpty() }?.let { r ->
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val binders = r.drafts.mapNotNull { it.binderName }.distinct()
                        Text("${r.drafts.sumOf { it.card.quantity }} cards (${r.drafts.size} lines) · looks like ${r.app}", style = MaterialTheme.typography.titleSmall)
                        if (binders.isNotEmpty()) Text("Binders: ${binders.take(8).joinToString()}${if (binders.size > 8) "…" else ""}", style = MaterialTheme.typography.bodySmall)
                        r.notes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                items(r.drafts.take(60)) { d -> CardRow(d.card, onClick = {}) }
                if (r.drafts.size > 60) item { Text("…and ${r.drafts.size - 60} more", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                item {
                    ToonButton(onClick = vm::import, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) { Text("Import ${r.drafts.sumOf { it.card.quantity }} cards") }
                }
            }
        }
    }
}

