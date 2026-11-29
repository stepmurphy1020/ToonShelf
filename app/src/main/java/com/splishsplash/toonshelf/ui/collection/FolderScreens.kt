package com.splishsplash.toonshelf.ui.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.splishsplash.toonshelf.collection.DeckCard
import com.splishsplash.toonshelf.collection.DeckList
import com.splishsplash.toonshelf.collection.Pokedex
import com.splishsplash.toonshelf.collection.PokedexFolder
import com.splishsplash.toonshelf.data.Binder
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.ui.components.ProgressTrack
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonCard
import com.splishsplash.toonshelf.ui.theme.TabularNums
import com.splishsplash.toonshelf.collection.SmartRule
import com.splishsplash.toonshelf.collection.Folders
import com.splishsplash.toonshelf.collection.CardResult

// ============================================================================ deck

/**
 * A deck: every card with how many the deck runs and how many you own, the size rule for its game,
 * and a test hand. Cards are added from a card's page (Add to a deck); − and + change the counts.
 */
@Composable
fun DeckContents(binder: Binder, st: CollectionState, vm: CollectionViewModel, onOpenCard: (Long) -> Unit) {
    val deck = DeckList.decode(binder.rule)
    var hand by remember { mutableStateOf<List<DeckCard>?>(null) }
    val (have, size) = deck.progress(st.cards)
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${deck.game.label} deck · $size cards · you own $have", style = MaterialTheme.typography.titleSmall.merge(TabularNums))
                if (size > 0) ProgressTrack(have.toFloat() / size, gameColor(deck.game), height = 6.dp)
                deck.sizeNote()?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToonButton(onClick = { hand = deck.drawHand() }, enabled = size >= deck.handSize, small = true) { Text("Draw a test hand") }
                }
                if (deck.cards.isEmpty()) Text(
                    "No cards yet. Open any card and use Add to a deck, or import a deck from Dex.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(deck.cards, key = { it.sourceId ?: (it.name + it.number) }) { e ->
            val mine = deck.ownedRows(e, st.cards)
            val owned = mine.sumOf { it.quantity }
            ToonCard(onClick = { mine.firstOrNull()?.let { onOpenCard(it.id) } }) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CardImage(e.name, deck.game, e.image, Modifier.width(44.dp), corner = 4, greyed = owned == 0)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(e.setName, e.number?.let { "#$it" }).joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                        )
                        Text(
                            when { owned >= e.count -> "Own all $owned"; owned > 0 -> "Own $owned of ${e.count}"; else -> "Missing" },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (owned >= e.count) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                        )
                    }
                    if (!st.readOnly) {
                        TextButton(onClick = { vm.updateDeck(binder, deck.minus(e)) }) { Text("−") }
                    }
                    Text("×${e.count}", style = MaterialTheme.typography.titleMedium.merge(TabularNums), fontWeight = FontWeight.Bold)
                    if (!st.readOnly) TextButton(onClick = { vm.updateDeck(binder, deck.plus(e)) }) { Text("+") }
                }
            }
        }
    }
    hand?.let { h ->
        AlertDialog(
            onDismissRequest = { hand = null },
            title = { Text("Opening hand") },
            text = {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(h.size) { i ->
                        val e = h[i]
                        Column(Modifier.width(96.dp)) {
                            CardImage(e.name, deck.game, e.image, Modifier.fillMaxWidth())
                            Text(e.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = { ToonButton(onClick = { hand = deck.drawHand() }, small = true) { Text("Draw again") } },
            dismissButton = { TextButton(onClick = { hand = null }) { Text("Close") } },
        )
    }
}

// ============================================================================ Pokédex folder

private val Silhouette = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** One slot per Pokémon in the folder's range: your best card of it, or the Pokémon greyed out. */
@Composable
fun PokedexFolderContents(binder: Binder, st: CollectionState, vm: CollectionViewModel, onOpenCard: (Long) -> Unit) {
    val spec = PokedexFolder.decode(binder.rule)
    var dex by remember { mutableStateOf(Pokedex.cached) }
    LaunchedEffect(Unit) { if (dex.isEmpty()) dex = vm.loadPokedex() }
    if (dex.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val filled = spec.filled(st.cards, dex)
    val entries = dex.filter { it.number in spec.range }
    LazyVerticalGrid(
        GridCells.Fixed(3), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(3) }) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${filled.size} of ${spec.size} caught · #${spec.from}–#${spec.to}", style = MaterialTheme.typography.titleSmall.merge(TabularNums))
                if (spec.size > 0) ProgressTrack(filled.size.toFloat() / spec.size, gameColor(CardGame.POKEMON), height = 6.dp)
            }
        }
        items(entries.size, key = { entries[it].number }) { i ->
            val d = entries[i]
            val card = filled[d.number]
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(enabled = card != null) { card?.let { onOpenCard(it.id) } },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (card != null) CardImage(card, Modifier.fillMaxWidth())
                else Box(Modifier.fillMaxWidth().aspectRatio(63f / 88f).clip(RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                    AsyncImage(
                        model = d.sprite, contentDescription = d.name, contentScale = ContentScale.Fit, colorFilter = Silhouette,
                        modifier = Modifier.fillMaxWidth(0.8f).aspectRatio(1f).graphicsLayer { alpha = 0.35f },
                    )
                }
                Text("#${d.number} ${d.name}", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
    }
}

/**
 * A smart folder: the cards you have that match, then (when the rules name a game and a card) the
 * printings you don't have yet, looked up in the card database and greyed out. Tap a missing one to
 * add it to your collection or wishlist.
 */
@Composable
fun SmartFolderContents(
    binder: Binder,
    owned: List<com.splishsplash.toonshelf.data.Card>, st: CollectionState, vm: CollectionViewModel,
    onOpenCard: (Long) -> Unit, onAddPicked: () -> Unit, onPreviewCard: (CardResult) -> Unit = {},
    sel: CardSelection? = null,
) {
    val rule = SmartRule.decode(binder.rule)
    val lookUp = rule.looksUpMissing && !st.readOnly
    var results by remember(binder.rule) { mutableStateOf(if (lookUp) vm.cachedMissing(rule) else null) }
    var error by remember(binder.rule) { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<Int?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(binder.rule) {
        if (lookUp && results == null) vm.lookUpMissing(rule).fold({ results = it }, { error = it.message })
    }
    val missing = results?.let { Folders.missing(rule, it, st.cards) }.orEmpty()
    val sorted = com.splishsplash.toonshelf.collection.sortCards(owned, com.splishsplash.toonshelf.collection.CardSort.SET)
    LazyVerticalGrid(
        GridCells.Fixed(3), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (lookUp && results != null) item(span = { GridItemSpan(3) }) {
            val all = sorted.size + missing.size
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${sorted.size} of $all collected", style = MaterialTheme.typography.labelMedium.merge(TabularNums), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (all > 0) ProgressTrack(sorted.size.toFloat() / all, BinderColors[binder.color.mod(BinderColors.size)], height = 5.dp)
            }
        }
        items(sorted.size, key = { "own-" + sorted[it].id }) { i ->
            val c = sorted[i]
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.selectableTile(sel, c.id) { onOpenCard(c.id) }) {
                    CardImage(c, Modifier.fillMaxWidth())
                    SelectedMark(sel != null && c.id in sel)
                }
                Text(c.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(c.setCode ?: c.setName, c.number?.let { "#$it" }).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (lookUp) item(span = { GridItemSpan(3) }) {
            when {
                error != null -> Text("Couldn't look up the cards you're missing. $error", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                results == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(Modifier.padding(4.dp), strokeWidth = 2.dp)
                    Text("Looking up every " + rule.names.joinToString(" and ") + " card…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                missing.isEmpty() -> Text(if (sorted.isEmpty()) "No cards match these rules." else "You have every one. Nice.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> Text("Not collected yet · ${missing.size}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
            }
        } else if (sorted.isEmpty()) item(span = { GridItemSpan(3) }) {
            Text(
                "None of your cards match yet." + if (!rule.wishlist && !st.readOnly) " Fill in a card name in the rules to see the ones you're missing too." else "",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(missing.size, key = { "miss-" + missing[it].first.sourceId }) { i ->
            val (r, wish) = missing[i]
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { picked = i }) {
                Box {
                    CardImage(r.name, r.game, r.imageUrl, Modifier.fillMaxWidth(), greyed = true)
                    if (wish != null) com.splishsplash.toonshelf.ui.components.Tag("Wanted", MaterialTheme.colorScheme.secondaryContainer, Modifier.align(Alignment.TopEnd).padding(4.dp))
                }
                Text(r.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(listOfNotNull(r.setCode ?: r.setName, r.number?.let { "#$it" }).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    picked?.let { start ->
        MissingCardViewer(
            missing, start, onDismiss = { picked = null },
            onHave = { r -> picked = null; vm.offerAdd(r); onAddPicked() },
            onWant = { r -> vm.want(r) { android.widget.Toast.makeText(context, "${r.name} is on your wishlist", android.widget.Toast.LENGTH_SHORT).show() } },
            onOpen = { card -> picked = null; onOpenCard(card.id) },
            onInfo = { r -> picked = null; onPreviewCard(r) },
        )
    }
}

/**
 * A missing card, full screen: the big picture, what it is, and I have it / Add to wishlist.
 * Swipe sideways for the other cards you're missing.
 */
@Composable
fun MissingCardViewer(
    cards: List<Pair<CardResult, com.splishsplash.toonshelf.data.Card?>>, start: Int,
    onDismiss: () -> Unit, onHave: (CardResult) -> Unit, onWant: (CardResult) -> Unit, onOpen: (com.splishsplash.toonshelf.data.Card) -> Unit,
    onInfo: (CardResult) -> Unit = {},
) {
    if (cards.isEmpty()) return
    val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = start.coerceIn(0, cards.lastIndex)) { cards.size }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.92f)).clickable(onClick = onDismiss)) {
            Column(Modifier.fillMaxSize().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                androidx.compose.foundation.pager.HorizontalPager(
                    pager, Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 36.dp), pageSpacing = 16.dp,
                ) { page ->
                    val r = cards[page].first
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        // Full colour here, so you can see the card you're after.
                        CardImage(r.name, r.game, r.imageUrl, Modifier.fillMaxWidth().clickable(enabled = false) {}, corner = 14)
                    }
                }
                val (r, wish) = cards[pager.currentPage]
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface).clickable(enabled = false) {}.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(r.name, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        listOfNotNull(r.setName, r.number?.let { "#$it" }, r.rarity).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    r.priceFor(r.finishes.first())?.let {
                        Text("About " + com.splishsplash.toonshelf.data.formatMoney(it), style = MaterialTheme.typography.titleSmall.merge(TabularNums))
                    }
                    Text(
                        if (wish != null) "It's on your wishlist." else "You don't have this one yet." +
                            if (cards.size > 1) "  ${pager.currentPage + 1} of ${cards.size} · swipe for more" else "",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (wish != null) TextButton(onClick = { onOpen(wish) }) { Text("Open it") }
                        else TextButton(onClick = { onWant(r) }) { Text("Add to wishlist") }
                        TextButton(onClick = { onInfo(r) }) { Text("Full info") }
                        Spacer(Modifier.weight(1f))
                        ToonButton(onClick = { onHave(r) }) { Text("I have it") }
                    }
                }
            }
        }
    }
}
