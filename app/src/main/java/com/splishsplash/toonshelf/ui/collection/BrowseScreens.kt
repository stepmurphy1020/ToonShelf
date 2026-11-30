package com.splishsplash.toonshelf.ui.collection

import android.widget.Toast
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import com.splishsplash.toonshelf.ui.components.BackBar
import com.splishsplash.toonshelf.ui.components.ThemedScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.collection.CardInfoParser
import com.splishsplash.toonshelf.collection.CardResult
import com.splishsplash.toonshelf.collection.DexEntry
import com.splishsplash.toonshelf.collection.Expansion
import com.splishsplash.toonshelf.collection.Expansions
import com.splishsplash.toonshelf.collection.PendingScan
import com.splishsplash.toonshelf.collection.Pokedex
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.formatMoney
import com.splishsplash.toonshelf.ui.components.ProgressTrack
import com.splishsplash.toonshelf.ui.components.SearchPill
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonCard
import com.splishsplash.toonshelf.ui.components.ToonChip
import com.splishsplash.toonshelf.ui.theme.TabularNums
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ============================================================================ expansions

/** Every set of the games you collect, with your completion, newest first. */
class ExpansionsViewModel(private val c: AppContainer) : ViewModel() {
    val games: List<CardGame> = c.prefs.gamesShown().filter { it.hasDatabase }
    private val _game = MutableStateFlow(games.firstOrNull() ?: CardGame.POKEMON)
    val game: StateFlow<CardGame> = _game.asStateFlow()
    private val _sets = MutableStateFlow<List<Expansion>?>(null)
    val sets: StateFlow<List<Expansion>?> = _sets.asStateFlow()
    val cards: StateFlow<List<Card>> = c.cards.cards.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init { load() }

    fun pick(g: CardGame) { _game.value = g; load() }

    private fun load() = viewModelScope.launch {
        _sets.value = null
        _sets.value = c.cards.expansions(_game.value)
    }
}

@Composable
fun ExpansionsScreen(vm: ExpansionsViewModel, onBack: () -> Unit, onOpenSet: (CardGame, String) -> Unit) {
    val game by vm.game.collectAsStateWithLifecycle()
    val sets by vm.sets.collectAsStateWithLifecycle()
    val cards by vm.cards.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var mineOnly by rememberSaveable { mutableStateOf(false) }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { BackBar("Expansions", onBack) }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (vm.games.size > 1) item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(vm.games) { g -> ToonChip(selected = game == g, onClick = { vm.pick(g) }, label = g.label) }
                }
            }
            item { SearchPill(query, { query = it }, "Search ${game.label} sets") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToonChip(selected = !mineOnly, onClick = { mineOnly = false }, label = "All sets")
                    ToonChip(selected = mineOnly, onClick = { mineOnly = true }, label = "Sets I collect")
                }
            }
            val list = sets
            if (list == null) item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else {
                val q = query.trim().lowercase()
                val shown = list.map { it to Expansions.owned(it, cards) }
                    .filter { (e, n) -> (!mineOnly || n > 0) && (q.isEmpty() || e.name.lowercase().contains(q) || e.series?.lowercase()?.contains(q) == true || e.id.lowercase() == q || com.splishsplash.toonshelf.collection.CardWords.matches(com.splishsplash.toonshelf.collection.CardWords.words(q), listOf(e.name, e.series))) }
                if (list.isEmpty()) item { Text("Couldn't load the set list. Check your connection and try again.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                else if (shown.isEmpty()) item { Text(if (mineOnly) "You don't have cards from any ${game.label} set yet." else "No sets match.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(shown, key = { it.first.game.name + it.first.id }) { (e, owned) -> SetRowCard(e, owned) { onOpenSet(e.game, e.id) } }
            }
        }
    }
}

@Composable
private fun SetRowCard(e: Expansion, owned: Int, onClick: () -> Unit) {
    ToonCard(onClick = onClick) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(72.dp).height(40.dp), contentAlignment = Alignment.Center) {
                if (e.logoUrl != null) AsyncImage(model = e.logoUrl, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                else Text(e.id.take(5), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(e.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(e.series, CardInfoParser.date(e.released)).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                e.total?.let { t -> ProgressTrack((owned.toFloat() / t).coerceIn(0f, 1f), gameColor(e.game), height = 5.dp) }
            }
            Spacer(Modifier.width(10.dp))
            Text(if (e.total != null) "$owned/${e.total}" else "$owned", style = MaterialTheme.typography.titleSmall.merge(TabularNums))
        }
    }
}

// ============================================================================ one set

class SetViewModel(private val c: AppContainer, val game: CardGame, val setId: String) : ViewModel() {
    private val _set = MutableStateFlow<Expansion?>(null)
    val set: StateFlow<Expansion?> = _set.asStateFlow()
    private val _list = MutableStateFlow<List<CardResult>?>(null)
    val list: StateFlow<List<CardResult>?> = _list.asStateFlow()
    val cards: StateFlow<List<Card>> = c.cards.cards.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            val e = c.cards.expansions(game).firstOrNull { it.id == setId }
            _set.value = e
            _list.value = e?.let { runCatching { c.cards.expansionCards(it) }.getOrNull() }.orEmpty()
        }
    }

    fun wish(r: CardResult, done: () -> Unit) = viewModelScope.launch { c.cards.addFromResult(r, wishlist = true); done() }
    /** Opens the Add card form on this printing. */
    fun offerAdd(r: CardResult) = c.cards.offerScan(PendingScan.Pick(r))
}

@Composable
fun SetScreen(vm: SetViewModel, onBack: () -> Unit, onOpenCard: (Long) -> Unit, onAddPicked: () -> Unit, onPreviewCard: (CardResult) -> Unit = {}) {
    val set by vm.set.collectAsStateWithLifecycle()
    val list by vm.list.collectAsStateWithLifecycle()
    val cards by vm.cards.collectAsStateWithLifecycle()
    var show by rememberSaveable { mutableStateOf(0) } // 0 all, 1 owned, 2 missing
    var picked by remember { mutableStateOf<CardResult?>(null) }
    val context = LocalContext.current
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { BackBar(set?.name ?: "Set", onBack) }) { pad ->
        val e = set
        val all = list
        if (all == null || e == null) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                if (all != null) Text("Couldn't load this set.", color = MaterialTheme.colorScheme.onSurfaceVariant) else CircularProgressIndicator()
            }
            return@Scaffold
        }
        val rows = all.map { it to Expansions.ownsResult(it, e, cards) }
        val ownedCount = rows.filter { it.second != null }.mapNotNull { it.first.number }.distinct().size
        val shown = rows.filter { (_, own) -> show == 0 || (show == 1) == (own != null) }
        LazyVerticalGrid(
            GridCells.Fixed(3), Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(3) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    e.logoUrl?.let { AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(70.dp)) }
                    Text(
                        listOfNotNull(e.series, CardInfoParser.date(e.released)).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val total = e.total ?: all.mapNotNull { it.number }.distinct().size
                    Text("$ownedCount of $total collected", style = MaterialTheme.typography.titleMedium.merge(TabularNums))
                    if (total > 0) ProgressTrack((ownedCount.toFloat() / total).coerceIn(0f, 1f), gameColor(e.game), height = 6.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("All ${all.size}", "Owned", "Missing").forEachIndexed { i, l -> ToonChip(selected = show == i, onClick = { show = i }, label = l) }
                    }
                }
            }
            items(shown, key = { it.first.sourceId }) { (r, own) ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { if (own != null) onOpenCard(own.id) else onPreviewCard(r) }) {
                    CardImage(r.name, r.game, r.imageUrl, Modifier.fillMaxWidth(), greyed = own == null)
                    Text(r.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(r.number?.let { "#$it" }, r.priceFor(r.finishes.first())?.let(::formatMoney)).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall.merge(TabularNums), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    )
                }
            }
        }
    }
    picked?.let { r ->
        AlertDialog(
            onDismissRequest = { picked = null },
            title = { Text(r.name) },
            text = { Text("You don't have this one yet." + (r.rarity?.let { " $it." } ?: "")) },
            confirmButton = { ToonButton(onClick = { picked = null; vm.offerAdd(r); onAddPicked() }, small = true) { Text("I have it") } },
            dismissButton = {
                TextButton(onClick = {
                    vm.wish(r) { Toast.makeText(context, "Added to your wishlist", Toast.LENGTH_SHORT).show() }
                    picked = null
                }) { Text("Add to wishlist") }
            },
        )
    }
}

// ============================================================================ Pokédex

class PokedexViewModel(private val c: AppContainer) : ViewModel() {
    private val _entries = MutableStateFlow<List<DexEntry>?>(null)
    val entries: StateFlow<List<DexEntry>?> = _entries.asStateFlow()
    val cards: StateFlow<List<Card>> = c.cards.cards.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    init { viewModelScope.launch { _entries.value = c.cards.pokedex() } }
    fun smartFolderFor(name: String, open: (Long) -> Unit) = viewModelScope.launch { open(c.cards.smartFolderFor(com.splishsplash.toonshelf.data.CardGame.POKEMON, name)) }
}

private val Silhouette = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** Every Pokémon in National Pokédex order: the ones you have a card of in colour, the rest greyed out. */
@Composable
fun PokedexScreen(vm: PokedexViewModel, onBack: () -> Unit, onOpenCard: (Long) -> Unit, onOpenBinder: (Long) -> Unit = {}) {
    val entries by vm.entries.collectAsStateWithLifecycle()
    val cards by vm.cards.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var caughtOnly by rememberSaveable { mutableStateOf(false) }
    var open by remember { mutableStateOf<DexEntry?>(null) }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { BackBar("Pokédex", onBack) }) { pad ->
        val list = entries
        if (list == null) { Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return@Scaffold }
        if (list.isEmpty()) { Text("Couldn't load the Pokédex. Check your connection and try again.", Modifier.padding(pad).padding(24.dp)); return@Scaffold }
        val caught = remember(cards, list) { Pokedex.caught(cards, list) }
        val q = query.trim().lowercase()
        val shown = list.filter { (!caughtOnly || it.number in caught) && (q.isEmpty() || it.name.lowercase().contains(q) || it.number.toString() == q || com.splishsplash.toonshelf.collection.CardWords.matches(com.splishsplash.toonshelf.collection.CardWords.words(q), listOf(it.name))) }
        LazyVerticalGrid(
            GridCells.Fixed(4), Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(4) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${caught.size} / ${list.size} caught", style = MaterialTheme.typography.titleLarge.merge(TabularNums), fontWeight = FontWeight.Bold)
                    ProgressTrack(caught.size.toFloat() / list.size, gameColor(CardGame.POKEMON), height = 6.dp)
                    Text(
                        "A Pokémon counts as caught when you own a card of it (matched by the card's name).",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SearchPill(query, { query = it }, "Search by name or number")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToonChip(selected = !caughtOnly, onClick = { caughtOnly = false }, label = "All")
                        ToonChip(selected = caughtOnly, onClick = { caughtOnly = true }, label = "Caught")
                    }
                }
            }
            items(shown, key = { it.number }) { d ->
                val have = caught[d.number]
                ToonCard(onClick = { open = d }) {
                    Column(Modifier.fillMaxWidth().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        AsyncImage(
                            model = d.sprite, contentDescription = d.name, contentScale = ContentScale.Fit,
                            colorFilter = if (have == null) Silhouette else null,
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer { if (have == null) alpha = 0.35f },
                        )
                        Text("#${d.number}", style = MaterialTheme.typography.labelSmall.merge(TabularNums), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(d.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        if (have != null) Text("${have.sumOf { it.quantity }} card${if (have.sumOf { it.quantity } == 1) "" else "s"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
    open?.let { d ->
        val mine = Pokedex.caught(cards, entries.orEmpty())[d.number].orEmpty()
        AlertDialog(
            onDismissRequest = { open = null },
            title = { Text("#${d.number} ${d.name}") },
            text = {
                if (mine.isEmpty()) Text("You don't have a ${d.name} card yet. A smart folder shows every one, greyed out until you get it.")
                else LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(mine, key = { it.id }) { c ->
                        Column(Modifier.width(110.dp).clickable { open = null; onOpenCard(c.id) }) {
                            CardImage(c, Modifier.fillMaxWidth())
                            Text(c.setName ?: c.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = null; vm.smartFolderFor(d.name, onOpenBinder) }) { Text("Smart folder") } },
            dismissButton = { TextButton(onClick = { open = null }) { Text("Close") } },
        )
    }
}
