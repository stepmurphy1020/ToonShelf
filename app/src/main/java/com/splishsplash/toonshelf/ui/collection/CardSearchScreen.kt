package com.splishsplash.toonshelf.ui.collection

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.splishsplash.toonshelf.ui.components.BackBar
import com.splishsplash.toonshelf.ui.components.ThemedScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.collection.CardResult
import com.splishsplash.toonshelf.collection.PendingScan
import com.splishsplash.toonshelf.collection.sortCards
import com.splishsplash.toonshelf.collection.CardSort
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.formatMoney
import com.splishsplash.toonshelf.online.Http
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonChip
import com.splishsplash.toonshelf.ui.theme.TabularNums
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import kotlinx.coroutines.flow.map
import com.splishsplash.toonshelf.collection.toCard
import androidx.compose.foundation.layout.navigationBarsPadding

/** Card search: your own collection, or the card databases for the games you collect. */
class CardSearchViewModel(private val c: AppContainer) : ViewModel() {
    val games: List<CardGame> = c.prefs.gamesShown().filter { it.hasDatabase }
    val cards: StateFlow<List<Card>> = c.cards.cards.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    data class Online(val query: String = "", val loading: Boolean = false, val results: List<CardResult> = emptyList(), val error: String? = null)
    private val _online = MutableStateFlow(Online())
    val online: StateFlow<Online> = _online.asStateFlow()

    fun search(game: CardGame, q: String, japanese: Boolean = false) {
        if (q.isBlank()) return
        _online.value = Online(q, loading = true)
        val jp = japanese && game == CardGame.POKEMON
        viewModelScope.launch {
            val r = runCatching { if (jp) c.cards.searchJapanese(q.trim()) else c.cards.search(game, q.trim()) }
            _online.value = r.fold(
                { list ->
                    Online(q, results = list, error = when {
                        list.isNotEmpty() -> null
                        jp -> "No Japanese cards match \"$q\". Use the Pokémon's English name, like \"alolan muk\" or \"kangaskhan 192\"."
                        else -> "No ${game.label} cards match \"$q\"."
                    })
                },
                { e -> Online(q, error = if (e is IOException) Http.explain(e, game.label + " search") else "Search failed.") },
            )
        }
    }

    /** Opens the Add card form on this printing (the caller navigates). */
    fun add(r: CardResult) = c.cards.offerScan(PendingScan.Pick(r))

    fun want(r: CardResult, done: () -> Unit) = viewModelScope.launch { c.cards.addFromResult(r, wishlist = true); done() }

    val binders: StateFlow<List<com.splishsplash.toonshelf.data.Binder>> = c.cards.binders
        .map { all -> all.filter { it.kind == com.splishsplash.toonshelf.data.BinderKind.BINDER } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private suspend fun binderFor(id: Long?, newName: String?): Pair<Long, String>? = when {
        id != null -> binders.value.firstOrNull { it.id == id }?.let { it.id to it.name }
        !newName.isNullOrBlank() -> c.cards.addFolder(com.splishsplash.toonshelf.data.Binder(name = newName, color = (0..7).random())) to newName
        else -> null
    }

    /** A database card into a binder (new or existing), owned or wanted. */
    fun putInFolder(r: CardResult, id: Long?, newName: String?, wanted: Boolean, done: (String) -> Unit) = viewModelScope.launch {
        val (bid, name) = binderFor(id, newName) ?: return@launch
        c.cards.add(r.toCard(r.finishes.first()).copy(binderId = bid, wishlist = wanted))
        done(name)
    }

    /** One of your cards into a binder (new or existing). */
    fun moveToFolder(card: Card, id: Long?, newName: String?, done: (String) -> Unit) = viewModelScope.launch {
        val (bid, name) = binderFor(id, newName) ?: return@launch
        c.cards.update(card.copy(binderId = bid))
        done(name)
    }
}

@Composable
fun CardSearchScreen(vm: CardSearchViewModel, onBack: () -> Unit, onOpenCard: (Long) -> Unit, onAddPicked: () -> Unit, onPreviewCard: (CardResult) -> Unit = {}) {
    val cards by vm.cards.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var online1 by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var game by rememberSaveable { mutableStateOf(vm.games.firstOrNull()?.name ?: CardGame.POKEMON.name) }
    var japanese by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val binders by vm.binders.collectAsStateWithLifecycle()
    var folderFor by remember { mutableStateOf<CardResult?>(null) }
    var moving by remember { mutableStateOf<Card?>(null) }
    val sel = rememberSelection()
    val ownNames = remember(cards) { com.splishsplash.toonshelf.collection.CardNames.ownNames(cards, null).toList() }
    val gameNames = rememberKnownNames(CardGame.fromName(game))
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val g = CardGame.fromName(game)

    val q0 = query.trim().lowercase()
    val found = if (online1 || q0.isEmpty()) emptyList() else sortCards(
        cards.filter { c ->
            val fields = listOf(c.name, c.setName, c.setCode, c.number, c.subject, c.team, c.year, c.rarity)
            fields.any { it?.lowercase()?.contains(q0) == true } || com.splishsplash.toonshelf.collection.CardWords.matches(com.splishsplash.toonshelf.collection.CardWords.words(q0), fields)
        },
        CardSort.NAME,
    )
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background, topBar = { BackBar("Search cards", onBack) },
        bottomBar = { if (!online1) BulkBar(sel, cards, found, Modifier.navigationBarsPadding()) },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToonChip(selected = !online1, onClick = { online1 = false }, label = "My collection")
                ToonChip(selected = online1, onClick = { online1 = true }, label = "Find cards")
            }
            if (online1 && (vm.games.size > 1 || g == CardGame.POKEMON)) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vm.games.size > 1) items(vm.games) { x -> ToonChip(selected = g == x, onClick = { game = x.name; if (query.isNotBlank()) vm.search(x, query, japanese) }, label = x.label) }
                // Japanese Pokémon cards: search by the English name; shown with TCGplayer's English names and prices.
                if (g == CardGame.POKEMON) item {
                    ToonChip(selected = japanese, onClick = { japanese = !japanese; if (query.isNotBlank()) vm.search(g, query, japanese) }, label = "Japanese")
                }
            }
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true, shape = CircleShape,
                placeholder = { Text(if (online1 && japanese && g == CardGame.POKEMON) "English name, e.g. alolan muk" else if (online1) "${g.label} card name or number" else "Name, set, number, player…") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (online1) vm.search(g, query, japanese) }),
            )
            // Autocomplete: your own cards' names, or every card name for the game you're searching.
            if (!online1 || query != online.query) NameSuggestions(
                if (online1) g else null, query, if (online1) gameNames else ownNames,
                onPick = { n -> query = n; if (online1) vm.search(g, n, japanese) },
            )
            if (!online1) {
                if (q0.isEmpty()) Text("Type to search everything you own and want.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else if (found.isEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nothing in your collection matches \"$query\".", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ToonButton(onClick = { online1 = true; vm.search(g, query) }, kind = ButtonKind.OUTLINED, small = true) { Text("Find \"$query\" in the card databases") }
                }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(found, key = { it.id }) { c ->
                        CardRow(c, onClick = { onOpenCard(c.id) }, sel = sel) {
                            if (!c.wishlist && !sel.active) androidx.compose.material3.IconButton(onClick = { moving = c }) {
                                Icon(com.splishsplash.toonshelf.ui.components.ShelfIcons.Binder, "Put in a binder")
                            }
                        }
                    }
                }
            } else {
                if (online.loading) Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                online.error?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                LazyVerticalGrid(
                    GridCells.Fixed(3), Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (online.results.isEmpty() && !online.loading && online.error == null) item(span = { GridItemSpan(3) }) {
                        Text("Search the ${g.label} database, then Add a card or put it on your wishlist.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(online.results, key = { it.sourceId }) { r ->
                        val mine = cards.filter { it.sourceId == r.sourceId }
                        val owned = mine.filter { !it.wishlist }.sumOf { it.quantity }
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            CardImage(r.name, r.game, r.imageUrl, Modifier.fillMaxWidth().clickable { mine.firstOrNull { !it.wishlist }?.let { onOpenCard(it.id) } ?: onPreviewCard(r) })
                            Text(r.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOfNotNull(r.setCode ?: r.setName, r.number?.let { "#$it" }, r.priceFor(r.finishes.first())?.let(::formatMoney)).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall.merge(TabularNums), color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            if (owned > 0) Text("Owned ×$owned", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                            else if (mine.any { it.wishlist }) Text("On wishlist", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                ToonButton(onClick = { vm.add(r); onAddPicked() }, small = true, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Add") }
                                ToonButton(
                                    onClick = { vm.want(r) { Toast.makeText(context, "${r.name} is on your wishlist", Toast.LENGTH_SHORT).show() } },
                                    kind = ButtonKind.OUTLINED, small = true, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp),
                                ) { Text("Want") }
                            }
                            androidx.compose.material3.TextButton(onClick = { folderFor = r }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                                Text("+ Folder", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
    folderFor?.let { r ->
        FolderPickerDialog("Put ${r.name} in a binder", binders, askHave = true, onDismiss = { folderFor = null }) { id, name, wanted ->
            folderFor = null
            vm.putInFolder(r, id, name, wanted) { b -> Toast.makeText(context, "${r.name} is in $b" + if (wanted) " (wanted)" else "", Toast.LENGTH_SHORT).show() }
        }
    }
    moving?.let { card ->
        FolderPickerDialog("Move ${card.name} to a binder", binders, askHave = false, onDismiss = { moving = null }) { id, name, _ ->
            moving = null
            vm.moveToFolder(card, id, name) { b -> Toast.makeText(context, "${card.name} moved to $b", Toast.LENGTH_SHORT).show() }
        }
    }
}
