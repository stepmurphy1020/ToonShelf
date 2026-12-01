@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.splishsplash.toonshelf.ui.collection

import kotlinx.coroutines.async
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.IntrinsicSize
import com.splishsplash.toonshelf.ui.components.ThemedText
import com.splishsplash.toonshelf.ui.components.BackBar
import com.splishsplash.toonshelf.ui.components.ThemedAction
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
import com.splishsplash.toonshelf.ui.components.ThemedStamp
import com.splishsplash.toonshelf.ui.components.ThemedTitle
import com.splishsplash.toonshelf.ui.components.ThemedKeyLine
import androidx.compose.foundation.layout.offset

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
    onPreviewCard: (CardResult) -> Unit = {},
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
                binder?.kind == BinderKind.SMART -> SmartFolderContents(binder, owned = cards, st = st, vm = vm, onOpenCard = onOpenCard, onAddPicked = onAddPicked, onPreviewCard = onPreviewCard, sel = sel)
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

/**
 * A card's page, laid out like the mock's encyclopedia entry and all on one long scroll: the card
 * and its vitals, what your copies are worth, prices and their history, the evolution line, key
 * info, actions, set progress, then variants, marketplaces, folders, friends and notes. With
 * [preview] it shows a database card you don't have yet, with Add / Want / Add to folder.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CardDetailScreen(
    vm: CollectionViewModel, cardId: Long, onBack: () -> Unit, onEdit: (Long) -> Unit, onDelete: (Card) -> Unit,
    onOpenBinder: (Long) -> Unit = {}, onOpenCard: (Long) -> Unit = {}, preview: CardResult? = null,
    onPreviewCard: (CardResult) -> Unit = {},
) {
    val st by vm.state.collectAsStateWithLifecycle()
    val previewCard = remember(preview) { preview?.let { it.toCard(it.finishes.first()) } }
    val card = previewCard ?: st.cards.firstOrNull { it.id == cardId }
    val isPreview = previewCard != null
    var confirm by remember { mutableStateOf(false) }
    var variantSheet by remember { mutableStateOf(false) }
    var folderPick by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val context = LocalContext.current
    fun toast(s: String) = android.widget.Toast.makeText(context, s, android.widget.Toast.LENGTH_SHORT).show()
    // The database's full entry (variants, marketplace prices, details), which friends own it, its evolution line.
    var info by remember(cardId, preview) { mutableStateOf(preview) }
    var friendsWith by remember(cardId, preview) { mutableStateOf<List<String>?>(null) }
    var evo by remember(cardId, preview) { mutableStateOf<List<List<com.splishsplash.toonshelf.collection.DexEntry>>>(emptyList()) }
    LaunchedEffect(card?.sourceId) { card?.let { c -> vm.details(c)?.let { info = it } } }
    LaunchedEffect(card?.id) { card?.takeIf { !isPreview }?.let { vm.sharperImage(it) } }
    LaunchedEffect(card?.name) { card?.let { friendsWith = vm.friendsOwning(it) } }
    LaunchedEffect(card?.name) { card?.let { evo = vm.evolution(it) } }
    var shownFinish by remember(cardId, preview) { mutableStateOf<CardFinish?>(null) }
    var bigImage by remember { mutableStateOf(false) }
    // Which detail is being edited in place: "finish", "condition", "language", "year", "player", "team", "cert", "notes".
    var editingField by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BackBar("", onBack) {
                if (!st.readOnly && card != null && !isPreview) {
                    IconButton(onClick = { onEdit(card.id) }) { Icon(Icons.Default.Edit, "Edit") }
                    IconButton(onClick = { confirm = true }) { Icon(Icons.Default.Delete, "Delete") }
                }
            }
        },
    ) { pad ->
        val c = card ?: return@Scaffold
        val cs = MaterialTheme.colorScheme
        val finish = shownFinish ?: c.finish
        val variants = (info?.finishes.orEmpty() + c.finish).distinct()
        fun ownedIn(f: CardFinish) = st.cards.filter { !it.wishlist && !it.isGraded && it.finish == f && Trades.key(it) == Trades.key(c) }.sumOf { it.quantity } +
            (if (!isPreview && c.isGraded && !c.wishlist && f == c.finish) c.quantity else 0)
        val owned = ownedIn(finish)
        val ownedAny = variants.sumOf { ownedIn(it) }
        val wanted = !isPreview && c.wishlist
        // Your custom market price, when you've set one, counts instead of the found price.
        val custom = c.manualValue.takeIf { !isPreview && finish == c.finish }
        val market = custom ?: info?.priceFor(finish) ?: c.marketPrice
        val binder = st.binders.firstOrNull { it.id == c.binderId && it.kind == BinderKind.BINDER }.takeIf { !isPreview }
        val smart = st.binders.filter { it.kind == BinderKind.SMART && SmartRule.decode(it.rule).matches(c) }
        val tiles = MarketLinks.tiles(c, info?.info, finish)
        val priced = tiles.filter { it.price != null }
        val history by remember(c.id, isPreview) {
            if (isPreview || c.id == 0L) kotlinx.coroutines.flow.flowOf(emptyList()) else vm.priceHistory(c.id)
        }.collectAsStateWithLifecycle(emptyList())

        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The card, its variants, and its vitals.
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(0.42f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box {
                        CardImage(
                            c.name, c.game, c.imageUri ?: c.imageUrl,
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { bigImage = true }, corner = 10, greyed = ownedAny == 0, full = true,
                        )
                        if (owned > 0) ThemedStamp("×$owned", Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-10).dp))
                    }
                    if (variants.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        variants.take(4).forEach { f ->
                            val on = f == finish
                            Box(
                                Modifier.weight(1f).aspectRatio(63f / 88f).clip(RoundedCornerShape(3.dp))
                                    .then(if (on) Modifier.border(2.dp, cs.primary, RoundedCornerShape(3.dp)) else Modifier)
                                    .clickable { shownFinish = f },
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                CardImage(
                                    c.name, c.game, c.imageUri ?: c.imageUrl,
                                    Modifier.fillMaxSize().then(if (on) Modifier else Modifier.alpha(0.55f)), corner = 3, greyed = ownedIn(f) == 0,
                                )
                                Text(
                                    finishMark(f), Modifier.background(cs.surface.copy(alpha = 0.85f), RoundedCornerShape(3.dp)).padding(horizontal = 3.dp),
                                    style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                Column(Modifier.weight(0.58f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        listOfNotNull(c.number?.let { n -> "No. " + (c.setTotal?.let { "$n/$it" } ?: n) }, c.setName ?: c.game.label).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
                    )
                    ThemedTitle(c.name)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val energy = info?.info?.details?.firstOrNull { it.first == "Energy" }?.second?.substringBefore(',')?.trim()
                        if (energy != null) ThemedPill(energy, energyColor(energy), Color.White) else ThemedPill(c.game.label, gameColor(c.game), Color(0xFF1A1A1A))
                        c.rarity?.let { ThemedPill(it, Color(0xFF4E5A6B), Color.White) }
                        ThemedPill(finish.label + if (variants.size > 1) " ▾" else "", Color(0xFF17C8C2), Color(0xFF05302F)) { if (variants.size > 1) variantSheet = true }
                        if (c.isGraded && !isPreview) ThemedPill("${c.grader?.label} ${c.grade}", cs.primary, cs.onPrimary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemedBox("Owned", when { owned > 0 -> "×$owned"; wanted -> "Wanted"; else -> "–" }, Modifier.weight(1f))
                        ThemedBox(if (custom != null) "Market (custom)" else "Market", market?.let(::formatMoney) ?: "–", Modifier.weight(1f))
                    }
                }
            }

            // What your copies are worth.
            ThemedText("Value", valueLine(owned, wanted, market, c.purchasePrice.takeIf { !isPreview }, c.priceAtAdd.takeIf { !isPreview }), muted = owned == 0)

            // Prices beside their history.
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (priced.isNotEmpty()) ThemedPanel(Modifier.weight(1f).fillMaxHeight()) {
                    ThemedHeading("Prices", finish.label)
                    val top = priced.maxOf { it.price!! }.takeIf { it > 0 } ?: 1.0
                    val colors = listOf(Color(0xFF17C8C2), Color(0xFF2F80ED), Color(0xFFF4B400), Color(0xFF7C6CF0), cs.onSurfaceVariant)
                    priced.forEachIndexed { i, m -> ThemedBar(m.market, (m.price!! / top).toFloat(), colors[i % colors.size], shortMoney(m.currency, m.price)) }
                }
                ThemedPanel(Modifier.weight(1f).fillMaxHeight()) {
                    ThemedHeading("Price history", if (history.size >= 2) "${history.size} days" else null)
                    PriceChart(
                        history.map { it.day to it.price }, Modifier.fillMaxWidth(), height = 56.dp,
                        emptyText = if (isPreview) "Add it to start tracking its price." else "Fills in day by day as prices update.",
                    )
                    if (history.size >= 2) {
                        val d = history.last().price - history.first().price
                        Text(
                            (if (d >= 0) "+" else "−") + formatMoney(kotlin.math.abs(d)) + " since tracking began",
                            style = MaterialTheme.typography.labelSmall.merge(TabularNums), color = cs.onSurfaceVariant,
                        )
                    }
                }
            }

            // The Pokémon's evolution line: your cards of each stage in colour, the rest greyed.
            if (evo.isNotEmpty()) {
                val dex = com.splishsplash.toonshelf.collection.Pokedex
                val caught = remember(st.cards, evo) { dex.caught(st.cards, dex.cached) }
                val me = remember(c.name, evo) { dex.speciesOf(c.name, dex.index(dex.cached))?.number }
                val all = evo.flatten()
                ThemedPanel {
                    ThemedHeading("Evolution line", if (all.size > 1) "you own ${all.count { caught.containsKey(it.number) }} of ${all.size}" else "doesn't evolve")
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                        evo.forEachIndexed { si, stage ->
                            stage.forEachIndexed { j, e ->
                                if (si > 0 || j > 0) Text(if (j == 0) "→" else "/", Modifier.padding(horizontal = 6.dp), color = cs.onSurfaceVariant, fontWeight = FontWeight.Bold)
                                EvolutionStage(e, caught[e.number]?.firstOrNull(), current = e.number == me, onOpen = onOpenCard)
                            }
                        }
                    }
                }
            }

            // Key info: the database's details, then yours.
            ThemedPanel(tilt = 0.6f) {
                ThemedHeading("Key info")
                info?.info?.details?.forEach { (k, v) -> InfoLine(k, v) } ?: run {
                    InfoLine("Number", c.number?.let { n -> c.setTotal?.let { "$n/$it" } ?: n })
                    InfoLine("Rarity", c.rarity)
                }
                InfoLine("Set", c.setName)
                InfoLine("Game", c.game.label)
                if (!isPreview) {
                    // Yours: tap a line to change it.
                    val canEdit = !st.readOnly
                    @Composable fun line(label: String, value: String?, key: String, show: Boolean = true) {
                        if (!show) return
                        if (canEdit) EditLine(label, value) { editingField = key } else InfoLine(label, value)
                    }
                    line("Finish", c.finish.label, "finish")
                    line("Condition", c.condition?.label, "condition")
                    line("Language", c.language, "language")
                    if (c.isGraded) InfoLine("Graded", "${c.grader?.label} ${c.grade}")
                    line("Cert number", c.certNumber, "cert", show = c.isGraded || c.certNumber != null)
                    line("Player", c.subject, "player", show = c.game == CardGame.SPORTS || c.subject != null)
                    line("Team", c.team, "team", show = c.game == CardGame.SPORTS || c.team != null)
                    line("Year", c.year, "year")
                    InfoLine("Folders", (listOfNotNull(binder?.name) + smart.map { it.name + " (smart)" }).joinToString(" · ").ifEmpty { "None yet" })
                }
                if (info == null && c.sourceId != null) Text("More details load when you're online.", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }

            // The same card in Japanese (Pokémon cards that aren't Japanese already).
            if (c.game == CardGame.POKEMON && !c.language.equals("Japanese", true) && c.sourceId?.startsWith("tcgdex-ja:") != true) {
                JapaneseVersions(vm, c, mine = !isPreview && !st.readOnly, onOpen = onPreviewCard) { r ->
                    vm.switchTo(c, r); toast("${c.name} is now the Japanese ${r.setName ?: ""} printing")
                }
            }

            // Actions.
            if (!st.readOnly) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemedAction("+1 Copy", main = true, key = 6, modifier = Modifier.weight(1f)) {
                        val mine = if (isPreview) st.cards.firstOrNull { !it.wishlist && Trades.key(it) == Trades.key(c) } else c
                        if (mine == null) { vm.addOwned(info ?: preview!!, finish); toast("Added ${c.name} to your collection") }
                        else scope.launch { vm.changeCopies(mine, finish, +1, info) }
                    }
                    when {
                        wanted -> ThemedAction("✓ I got it", main = false, key = 7, modifier = Modifier.weight(1f)) { vm.gotIt(c) }
                        isPreview && ownedAny == 0 -> ThemedAction("★ Wishlist", main = false, key = 7, modifier = Modifier.weight(1f)) {
                            vm.want(info ?: preview!!) { toast("${c.name} is on your wishlist") }
                        }
                        else -> ThemedAction("−1 Copy", main = false, key = 7, modifier = Modifier.weight(1f), enabled = owned > 0 && !isPreview) {
                            scope.launch { if (!vm.changeCopies(c, finish, -1, info)) confirm = true }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemedAction("▦ Add to folder", main = false, key = 8, modifier = Modifier.weight(1f)) { folderPick = true }
                    ThemedAction(
                        if (c.forTrade && !isPreview) "⇄ For trade ✓" else "⇄ Trade", main = false, key = 9, modifier = Modifier.weight(1f),
                        enabled = !isPreview && !c.wishlist,
                    ) { vm.setTrade(c, !c.forTrade) }
                }
            }

            // How much of its set you have.
            c.setTotal?.takeIf { it > 0 && c.setName != null }?.let { total ->
                val have = st.cards.filter { !it.wishlist && it.game == c.game && it.setName == c.setName }.mapNotNull { it.number?.lowercase() }.distinct().size
                ThemedPanel {
                    ThemedHeading("Set progress", "$have of $total · ${c.setName}")
                    ThemedBar("Set", have.toFloat() / total, cs.primary, "${(have * 100 / total).coerceAtMost(100)}%")
                }
            }

            // Variants.
            if (variants.size > 1) {
                SectionLabel("Variants")
                variants.forEach { f -> VariantRow(f, f == finish, ownedIn(f), info?.priceFor(f)) { shownFinish = f } }
            }

            // Marketplaces.
            SectionLabel("Marketplaces")
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(tiles) { m -> MarketTile(m) { m.url?.let { u -> runCatching { uri.openUri(u) } } } }
            }
            Text(
                "Market estimates from the card databases. Tiles without a price open a search; eBay shows sold listings.",
                style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant,
            )

            // Your copy: its value, then price alerts.
            if (!isPreview) {
                ToonCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (c.wishlist) "On the wishlist" else "Your copy", style = MaterialTheme.typography.titleSmall)
                        c.marketPrice?.let { ValueRow("Market price (each)", formatMoney(it)) }
                        c.manualValue?.let { ValueRow("Custom market price (each)", formatMoney(it)) }
                        if (c.quantity > 1) ValueRow("Copies", "×${c.quantity}")
                        if (!c.wishlist) ValueRow("Total", formatMoney(c.totalValue))
                        c.purchasePrice?.let { ValueRow("Paid (each)", formatMoney(it)) }
                        c.priceUpdatedAt?.let {
                            Text("Price updated " + DateUtils.getRelativeTimeSpanString(it), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        if (c.isGraded && c.manualValue == null) Text(
                            "Market prices are for raw (ungraded) copies. Set a custom market price for this slab.",
                            style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant,
                        )
                        if (!st.readOnly) YourPrice(vm, c)
                    }
                }
                if (!st.readOnly) PricePanel(vm, c)
            }

            // Folders: its binder, the smart folders it shows up in, decks.
            SectionLabel("Folders")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                binder?.let { Tag(it.name, BinderColors[it.color.mod(BinderColors.size)].copy(alpha = 0.3f)) }
                smart.forEach { Tag("${it.name} (smart)", cs.surfaceVariant) }
                if (binder == null && smart.isEmpty()) Text("Not in any folder yet.", color = cs.onSurfaceVariant)
            }
            if (!st.readOnly) {
                val base = com.splishsplash.toonshelf.collection.CardNames.baseName(c.name)
                TextButton(onClick = { vm.smartFolderFor(c.game, base, onOpenBinder) }) { Text("Smart folder of every $base card") }
            }
            if (!isPreview) {
                val decks = st.binders.filter { it.kind == BinderKind.DECK }
                val inDecks = decks.filter { d -> DeckList.decode(d.rule).let { l -> l.cards.any { e -> l.ownedRows(e, listOf(c.copy(wishlist = false))).isNotEmpty() } } }
                if (inDecks.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    inDecks.forEach { Tag("${it.name} (deck)", cs.surfaceVariant) }
                }
                if (!st.readOnly && decks.isNotEmpty()) Box {
                    var deckMenu by remember { mutableStateOf(false) }
                    ToonButton(onClick = { deckMenu = true }, kind = ButtonKind.OUTLINED, small = true) { Text("+ Add to a deck") }
                    DropdownMenu(expanded = deckMenu, onDismissRequest = { deckMenu = false }) {
                        decks.forEach { d -> DropdownMenuItem(text = { Text(d.name) }, onClick = { deckMenu = false; vm.addToDeck(d, c) }) }
                    }
                }
            }

            // Friends who have it.
            if (!st.readOnly) {
                SectionLabel("Friends")
                Text(
                    when {
                        friendsWith == null -> "Checking your friends' shelves…"
                        friendsWith!!.isEmpty() -> "None of your friends own this card."
                        else -> "Owned by " + friendsWith!!.joinToString(", ")
                    },
                    color = cs.onSurfaceVariant,
                )
            }

            // Notes.
            if (!isPreview) {
                SectionLabel("Notes")
                Text(c.notes.ifBlank { "No notes." }, color = if (c.notes.isBlank()) cs.onSurfaceVariant else cs.onSurface)
                if (!st.readOnly) TextButton(onClick = { editingField = "notes" }, contentPadding = PaddingValues(0.dp)) { Text(if (c.notes.isBlank()) "+ Add a note" else "Edit note") }
            }
        }

        if (variantSheet) androidx.compose.material3.ModalBottomSheet(onDismissRequest = { variantSheet = false }) {
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Variants", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                variants.forEach { f -> VariantRow(f, f == finish, ownedIn(f), info?.priceFor(f)) { shownFinish = f; variantSheet = false } }
            }
        }

        if (folderPick) FolderPickerDialog(
            title = if (isPreview) "Add ${c.name} to…" else "Move ${c.name} to…",
            binders = st.binders.filter { it.kind == BinderKind.BINDER },
            askHave = isPreview && ownedAny == 0,
            onDismiss = { folderPick = false },
            onPick = { id, newName, want ->
                folderPick = false
                if (isPreview) vm.putInFolder(info ?: preview!!, finish, id, newName, want) { toast("Added to $it") }
                else vm.moveToFolder(c, id, newName) { toast("Moved to $it") }
            },
        )
    }
    if (bigImage && card != null) CardImageViewer(card.name, card.game, card.imageUri ?: card.imageUrl) { bigImage = false }

    // In-place edits on your card.
    if (card != null && !isPreview) {
        val done = { editingField = null }
        fun text(label: String, initial: String?, keyboard: KeyboardType = KeyboardType.Text, multiline: Boolean = false, set: (Card, String?) -> Card): @Composable () -> Unit = {
            com.splishsplash.toonshelf.ui.components.TextEditDialog(label, initial, done, keyboard, multiline) { v -> vm.saveCard(set(card, v)); done() }
        }
        when (editingField) {
            "finish" -> com.splishsplash.toonshelf.ui.components.ChoiceDialog(
                "Finish", ((info?.finishes ?: emptyList()) + card.finish).distinct().ifEmpty { CardFinish.entries }.let { if (it.size < 2) CardFinish.entries else it },
                card.finish, { it.label }, done,
            ) { f -> if (f != null) vm.saveCard(card.copy(finish = f, marketPrice = info?.priceFor(f) ?: card.marketPrice)); done() }
            "condition" -> com.splishsplash.toonshelf.ui.components.ChoiceDialog(
                "Condition", CardCondition.entries, card.condition, { it.label }, done, noneLabel = "Not set",
            ) { cnd -> vm.saveCard(card.copy(condition = cnd)); done() }
            "language" -> text("Language", card.language) { k, v -> k.copy(language = v) }()
            "year" -> text("Year", card.year, KeyboardType.Number) { k, v -> k.copy(year = v) }()
            "player" -> text("Player", card.subject) { k, v -> k.copy(subject = v) }()
            "team" -> text("Team", card.team) { k, v -> k.copy(team = v) }()
            "cert" -> text("Cert number", card.certNumber, KeyboardType.Number) { k, v -> k.copy(certNumber = v) }()
            "notes" -> text("Notes", card.notes, multiline = true) { k, v -> k.copy(notes = v.orEmpty()) }()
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

/** The card, as big as the screen allows: pinch to zoom, drag to look around, double-tap to reset, tap outside to close. */
@Composable
private fun CardImageViewer(name: String, game: CardGame, image: String?, onDismiss: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.9f)).clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onDismiss,
            ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.fillMaxWidth().padding(20.dp)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            offset = if (scale == 1f) androidx.compose.ui.geometry.Offset.Zero else offset + pan
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { scale = 1f; offset = androidx.compose.ui.geometry.Offset.Zero })
                    }
                    .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
            ) {
                CardImage(name, game, image, Modifier.fillMaxWidth(), corner = 14, full = true)
            }
        }
    }
}

/** "Your 2 copies are worth $24.80. You paid $0.20; that's up $24.60 since you added them." */
internal fun valueLine(owned: Int, wanted: Boolean, market: Double?, paidEach: Double?, atAdd: Double?): String {
    if (owned == 0) return if (wanted) "On your wishlist, greyed out until you get it." else
        "Not in your collection yet" + (market?.let { ". It goes for about ${formatMoney(it)}." } ?: ".")
    val them = if (owned == 1) "it" else "them"
    val head = if (owned == 1) "Your copy is" else "Your $owned copies are"
    if (market == null) return "$head in your collection. No market price yet."
    val total = market * owned
    val tail = when {
        paidEach != null -> {
            val d = total - paidEach * owned
            " You paid ${formatMoney(paidEach * owned)}; that's ${if (d >= 0) "up" else "down"} ${formatMoney(kotlin.math.abs(d))}."
        }
        atAdd != null && atAdd != market -> {
            val d = (market - atAdd) * owned
            " That's ${if (d >= 0) "up" else "down"} ${formatMoney(kotlin.math.abs(d))} since you added $them."
        }
        else -> ""
    }
    return "$head worth ${formatMoney(total)}.$tail"
}

private fun shortMoney(currency: String, v: Double) =
    currency + if (v < 10) String.format(java.util.Locale.US, "%.2f", v) else String.format(java.util.Locale.US, "%,.0f", v)

/** Pokémon energy types, coloured like the cards. */
private fun energyColor(type: String) = when (type.lowercase()) {
    "fire" -> Color(0xFFE2283A)
    "water" -> Color(0xFF2F80ED)
    "grass" -> Color(0xFF2EA84F)
    "lightning" -> Color(0xFFD9A400)
    "psychic" -> Color(0xFF9B59B6)
    "fighting" -> Color(0xFFB5562B)
    "darkness" -> Color(0xFF4B3F72)
    "metal" -> Color(0xFF7D8B99)
    "dragon" -> Color(0xFFA6862A)
    "fairy" -> Color(0xFFD9679F)
    else -> Color(0xFF8A8A8A)
}

@Composable
private fun ValueRow(label: String, value: String) = Row {
    Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.bodyMedium.merge(TabularNums), fontWeight = FontWeight.SemiBold)
}

@Composable
private fun VariantRow(f: CardFinish, shown: Boolean, owned: Int, price: Double?, onClick: () -> Unit) {
    ToonCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(finishMark(f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp))
            Column(Modifier.weight(1f)) {
                Text(f.label + if (shown) "  ·  shown" else "", style = MaterialTheme.typography.titleSmall)
                Text(if (owned > 0) "$owned owned" else "Not owned", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            price?.let { Text(formatMoney(it), style = MaterialTheme.typography.titleSmall.merge(TabularNums)) }
        }
    }
}

/** One "label  value" line in the key-info panel; skipped when there's no value. */
/** One of your card's details, tappable to change it (shows "–" when it isn't set). */
@Composable
private fun EditLine(label: String, value: String?, onClick: () -> Unit) {
    ThemedKeyLine(
        label, (value?.takeIf { it.isNotBlank() } ?: "–") + " ✎", labelWidth = 96.dp,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick).padding(vertical = 3.dp),
    )
}

/**
 * The Japanese printings of an English Pokémon card, found on tap: each opens its own page, and on
 * your own card "Mine is this one" turns your card into that printing.
 */
@Composable
private fun JapaneseVersions(vm: CollectionViewModel, card: Card, mine: Boolean, onOpen: (CardResult) -> Unit, onSwitch: (CardResult) -> Unit) {
    val scope = rememberCoroutineScope()
    var state by remember(card.id, card.name) { mutableStateOf<List<CardResult>?>(null) }
    var loading by remember(card.id, card.name) { mutableStateOf(false) }
    var failed by remember(card.id, card.name) { mutableStateOf<String?>(null) }
    val cs = MaterialTheme.colorScheme
    ThemedPanel {
        ThemedHeading("Japanese version", state?.let { "${it.size} found" })
        when {
            state == null && !loading -> {
                Text("Find this card's Japanese printings, with their TCGplayer prices.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                ToonButton(onClick = {
                    loading = true; failed = null
                    scope.launch {
                        runCatching { vm.japaneseVersions(card) }
                            .onSuccess { state = it }.onFailure { failed = com.splishsplash.toonshelf.online.Http.explain(it, "the Japanese card search") }
                        loading = false
                    }
                }, kind = ButtonKind.OUTLINED, small = true) { Text("Find the Japanese version") }
                failed?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.error) }
            }
            loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Text("Looking…", style = MaterialTheme.typography.bodySmall)
            }
            state.isNullOrEmpty() -> Text("No Japanese printing found for ${card.name}.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            else -> Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                state!!.forEach { r ->
                    Column(Modifier.width(104.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        CardImage(r.name, r.game, r.imageUrl, Modifier.fillMaxWidth().clickable { onOpen(r) }, corner = 6)
                        Text(listOfNotNull(r.setName, r.number?.let { "#$it" }).joinToString(" · "), style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        r.priceFor(r.finishes.first())?.let { Text(formatMoney(it), style = MaterialTheme.typography.labelSmall.merge(TabularNums), color = cs.onSurfaceVariant) }
                        if (mine) TextButton(onClick = { onSwitch(r) }, contentPadding = PaddingValues(0.dp)) { Text("Mine is this one", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String?) {
    val v = value?.takeIf { it.isNotBlank() } ?: return
    ThemedKeyLine(label, v, labelWidth = 96.dp, modifier = Modifier.padding(vertical = 1.dp))
}

/** One Pokémon in the evolution line: your card of it, or its artwork greyed when you have none. */
@Composable
private fun EvolutionStage(e: com.splishsplash.toonshelf.collection.DexEntry, mine: Card?, current: Boolean, onOpen: (Long) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.width(78.dp).then(if (mine != null) Modifier.clickable { onOpen(mine.id) } else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val shape = RoundedCornerShape(5.dp)
        Box(
            Modifier.fillMaxWidth().aspectRatio(63f / 88f).clip(shape).background(cs.surfaceVariant)
                .then(if (current) Modifier.border(2.dp, cs.primary, shape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (mine != null) CardImage(mine, Modifier.fillMaxSize(), corner = 5)
            else coil3.compose.AsyncImage(
                model = com.splishsplash.toonshelf.collection.Evolutions.artwork(e.number), contentDescription = e.name,
                modifier = Modifier.fillMaxSize().padding(6.dp).alpha(0.6f),
                colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) }),
            )
        }
        Text(e.name, style = MaterialTheme.typography.labelSmall, fontWeight = if (current) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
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

/** Price alerts for one of your cards. (Its price history and the trade switch are further up the page.) */
/** Type your own price for a card; it's used instead of the market price (and kept through price refreshes). */
@Composable
private fun YourPrice(vm: CollectionViewModel, c: Card) {
    var text by remember(c.id, c.manualValue) { mutableStateOf(c.manualValue?.let { "%.2f".format(it) }.orEmpty()) }
    val typed = text.replace(',', '.').replace("$", "").trim().toDoubleOrNull()?.takeIf { it >= 0 }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            text, { text = it }, Modifier.weight(1f), singleLine = true,
            label = { Text(if (c.marketPrice == null) "Custom market price each (\$) · none found yet" else "Custom market price each (\$)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        if (typed != null && typed != c.manualValue) TextButton(onClick = { vm.setMyValue(c, typed) }) { Text("Save") }
        else if (c.manualValue != null) TextButton(onClick = { text = ""; vm.setMyValue(c, null) }) { Text("Clear") }
    }
}

@Composable
private fun PricePanel(vm: CollectionViewModel, c: Card) {
    var above by remember(c.id, c.alertAbove) { mutableStateOf(c.alertAbove?.let { "%.2f".format(it) }.orEmpty()) }
    var below by remember(c.id, c.alertBelow) { mutableStateOf(c.alertBelow?.let { "%.2f".format(it) }.orEmpty()) }
    ToonCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
    /** Search every game with a card database at once (the default), or just the one picked. */
    private val _allGames = MutableStateFlow(true)
    val allGames: StateFlow<Boolean> = _allGames.asStateFlow()
    /** Pokémon only: search Japanese cards (by their English name). */
    private val _japanese = MutableStateFlow(false)
    val japanese: StateFlow<Boolean> = _japanese.asStateFlow()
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

    /** Opened with a scanned card or Pop: back returns to the scanner instead of the card search. */
    var fromScan = false
        private set

    init {
        if (editId != 0L) viewModelScope.launch {
            c.cards.get(editId)?.let { k -> _form.value = formOf(k) }
        } else when (val p = c.cards.takePendingScan().also { fromScan = it is com.splishsplash.toonshelf.collection.PendingScan.Pick || it is com.splishsplash.toonshelf.collection.PendingScan.Draft }) {
            is com.splishsplash.toonshelf.collection.PendingScan.Pick -> { _form.update { it.copy(game = p.result.game) }; pick(p.result) }
            is com.splishsplash.toonshelf.collection.PendingScan.Draft -> {
                val f = _form.value
                _form.value = formOf(p.card).copy(binderId = f.binderId, wishlist = f.wishlist)
                _editing.value = true
            }
            is com.splishsplash.toonshelf.collection.PendingScan.Query -> { _form.update { it.copy(game = p.game) }; _allGames.value = false; _japanese.value = p.japanese; runSearch(p.text) }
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
        _allGames.value = false
        _form.update { it.copy(game = g) }
        c.appContext.getSharedPreferences("cards", 0).edit().putString("lastGame", g.name).apply()
        _search.value = Search()
        if (!g.hasDatabase) handEntry()
    }

    fun setJapanese(on: Boolean) { _japanese.value = on; _search.value.query.takeIf { it.isNotBlank() }?.let(::runSearch) }

    fun searchAllGames() { _allGames.value = true; _search.value.query.takeIf { it.isNotBlank() }?.let(::runSearch) }

    fun runSearch(q: String) {
        val g = _form.value.game
        val all = _allGames.value
        if (q.isBlank() || (!all && !g.hasDatabase)) return
        _search.value = Search(q, loading = true)
        val jp = _japanese.value && (all || g == CardGame.POKEMON)
        viewModelScope.launch {
            val r = runCatching {
                if (!all) { if (jp) c.cards.searchJapanese(q) else c.cards.search(g, q) }
                else {
                    // Every game with a database, side by side; one that's down doesn't stop the rest.
                    val gamesNow = games.filter { it.hasDatabase }.ifEmpty { listOf(g) }
                    val answers = gamesNow.map { gm ->
                        async { runCatching { if (jp && gm == CardGame.POKEMON) c.cards.searchJapanese(q) else c.cards.search(gm, q) } }
                    }.map { it.await() }
                    if (answers.all { it.isFailure }) throw answers.first().exceptionOrNull()!!
                    com.splishsplash.toonshelf.collection.CardWords.rank(q, answers.flatMap { it.getOrNull().orEmpty() }.distinctBy { it.game.name + it.sourceId }) { it.name }
                }
            }
            _search.value = r.fold(
                { list ->
                    Search(q, results = list, error = when {
                        list.isNotEmpty() -> null
                        jp -> "No Japanese cards match. Use the English name, like \"alolan muk\" or \"kangaskhan 192\", or add it by hand."
                        else -> "Nothing found. Check the spelling, or add it by hand."
                    })
                },
                { e -> Search(q, error = if (e is IOException) com.splishsplash.toonshelf.online.Http.explain(e, g.label + " search") + " Or add it by hand." else "Search failed.") },
            )
        }
    }

    fun pick(r: CardResult) {
        val japanese = r.sourceId.startsWith(com.splishsplash.toonshelf.collection.JapaneseCards.PREFIX)
        _form.update {
            it.copy(
                game = r.game,
                result = r, name = r.name, setName = r.setName.orEmpty(), setCode = r.setCode.orEmpty(), number = r.number.orEmpty(),
                rarity = r.rarity.orEmpty(), year = r.year.orEmpty(), finishes = r.finishes, finish = r.finishes.first(),
                language = if (japanese) "Japanese" else if (it.language.equals("Japanese", true)) "" else it.language,
            )
        }
        _editing.value = true
    }

    /** The Japanese printings of the card being added (by its English name). */
    suspend fun japaneseVersions(): List<CardResult> {
        val f = _form.value
        return c.cards.japaneseVersions(Card(game = f.game, name = f.name))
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
            BackBar(if (f.id != 0L) "Edit card" else if (editing) "Card details" else "Add a card", onBack = { if (editing && f.id == 0L && f.game.hasDatabase && !vm.fromScan) vm.backToSearch() else onClose() }) {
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
    val all by vm.allGames.collectAsStateWithLifecycle()
    var q by rememberSaveable { mutableStateOf(search.query) }
    LazyVerticalGrid(
        GridCells.Fixed(3), modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(3) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val japanese by vm.japanese.collectAsStateWithLifecycle()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToonChip(selected = all, onClick = { vm.searchAllGames() }, label = "All games")
                    (vm.games + f.game).distinct().sortedBy { it.ordinal }.forEach { g -> ToonChip(selected = !all && f.game == g, onClick = { vm.setGame(g) }, label = g.label) }
                    // Japanese Pokémon cards, found by their English name.
                    if (f.game == CardGame.POKEMON || all) ToonChip(selected = japanese, onClick = { vm.setJapanese(!japanese) }, label = "Japanese Pokémon")
                }
                if (f.game.hasDatabase || all) {
                    OutlinedTextField(
                        q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, shape = CircleShape,
                        placeholder = {
                            Text(when (f.game) {
                                CardGame.POKEMON -> if (japanese) "English name, e.g. alolan muk" else "Card name, e.g. Charizard 4/102"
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
                    Text(
                        if (f.game == CardGame.FUNKO) "Funko Pops have no free public database: scan the barcode, the box or a photo from Add → Add a Funko Pop, or fill it in by hand."
                        else "${f.game.label} cards have no free public database, so they're added by hand with your own photo.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (search.loading) Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                search.error?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        items(search.results, key = { it.game.name + "|" + it.sourceId }) { r ->
            Column(Modifier.fillMaxWidth()) {
                Box {
                    CardImage(r.name, r.game, r.imageUrl, Modifier.fillMaxWidth())
                    androidx.compose.material3.Surface(onClick = { vm.pick(r) }, color = Color.Transparent, modifier = Modifier.matchParentSize()) {}
                }
                Text(r.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(r.game.label.takeIf { all }, r.setCode ?: r.setName, r.number?.let { if (r.setTotal != null && it.all(Char::isDigit)) "$it/${r.setTotal}" else it }).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(formatMoney(r.prices.values.filterNotNull().minOrNull()), style = MaterialTheme.typography.labelSmall.merge(TabularNums))
            }
        }
    }
}

/** The Japanese printings of the card on the form; picking one swaps the form to it. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun JapanesePickerSheet(vm: CardEditViewModel, onDismiss: () -> Unit, onPick: (CardResult) -> Unit) {
    var list by remember { mutableStateOf<List<CardResult>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        runCatching { vm.japaneseVersions() }.onSuccess { list = it }.onFailure { error = com.splishsplash.toonshelf.online.Http.explain(it, "the Japanese card search") }
    }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Japanese version", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            when {
                error != null -> Text(error!!, color = MaterialTheme.colorScheme.error)
                list == null -> CircularProgressIndicator()
                list!!.isEmpty() -> Text("No Japanese printing found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> LazyVerticalGrid(GridCells.Fixed(3), Modifier.heightIn(max = 520.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(list!!, key = { it.sourceId }) { r ->
                        Column(Modifier.clickable { onPick(r) }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            CardImage(r.name, r.game, r.imageUrl, Modifier.fillMaxWidth(), corner = 6)
                            Text(listOfNotNull(r.setName, r.number?.let { "#$it" }).joinToString(" · "), style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            r.priceFor(r.finishes.first())?.let { Text(formatMoney(it), style = MaterialTheme.typography.labelSmall.merge(TabularNums)) }
                        }
                    }
                }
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
                // English or Japanese: swap to the Japanese printing of the same card.
                if (f.game == CardGame.POKEMON && f.result != null && f.name.isNotBlank() && !f.language.equals("Japanese", true)) {
                    var jpSheet by remember { mutableStateOf(false) }
                    ToonButton(onClick = { jpSheet = true }, small = true, kind = ButtonKind.OUTLINED) { Text("Japanese version") }
                    if (jpSheet) JapanesePickerSheet(vm, onDismiss = { jpSheet = false }) { r -> jpSheet = false; vm.pick(r) }
                }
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
        val pop = f.game == CardGame.FUNKO
        field(if (pop) "Figure name" else "Card name", f.name) { v -> vm.update { it.copy(name = v) } }
        if (manual && pop) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { field("Series (e.g. Naruto)", f.setName) { v -> vm.update { it.copy(setName = v) } } }
                Box(Modifier.weight(0.6f)) { field("Box #", f.number) { v -> vm.update { it.copy(number = v) } } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { field("Sticker (Chase, Hot Topic Exclusive…)", f.rarity) { v -> vm.update { it.copy(rarity = v) } } }
                Box(Modifier.weight(0.6f)) { field("Year", f.year, KeyboardType.Number) { v -> vm.update { it.copy(year = v) } } }
            }
        } else if (manual) {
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

        if (!pop) {
            Text("Finish", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                f.finishes.ifEmpty { CardFinish.entries }.forEach { fin -> ToonChip(selected = f.finish == fin, onClick = { vm.update { it.copy(finish = fin) } }, label = fin.label) }
            }
        }
        Text(if (pop) "Box condition (optional)" else "Condition (optional)", style = MaterialTheme.typography.titleSmall)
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
            Box(Modifier.weight(1f)) { field("Custom market price each ($)", f.myValue, KeyboardType.Decimal) { v -> vm.update { it.copy(myValue = v) } } }
        }
        Text(
            if (pop) "Pops have no free price source: check eBay sold listings on the Pop's page and put what it's worth here."
            else "A custom market price is used instead of the found one — handy for slabs and sports cards.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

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

