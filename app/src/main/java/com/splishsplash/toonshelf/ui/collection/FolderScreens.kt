package com.splishsplash.toonshelf.ui.collection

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

