package com.splishsplash.toonshelf.ui.collection

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import kotlinx.coroutines.async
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

    /**
     * Searches [game]'s database, or every game you collect at once ([game] null): results from all of
     * them together, closest names first, each labelled with its game. A database that's down
     * doesn't stop the others.
     */
    fun search(game: CardGame?, q: String, japanese: Boolean = false) {
        if (q.isBlank()) return
        _online.value = Online(q, loading = true)
        val gamesNow = if (game == null) games else listOf(game)
        viewModelScope.launch {
            val answers = gamesNow.map { gm ->
                async {
                    gm to runCatching { if (japanese && gm == CardGame.POKEMON) c.cards.searchJapanese(q.trim()) else c.cards.search(gm, q.trim()) }
                }
            }.map { it.await() }
            val found = answers.flatMap { it.second.getOrNull().orEmpty() }.distinctBy { it.game.name + it.sourceId }
            val list = if (gamesNow.size > 1) com.splishsplash.toonshelf.collection.CardWords.rank(q, found) { it.name } else found
            val failed = answers.filter { it.second.isFailure }
            _online.value = Online(q, results = list, error = when {
                list.isNotEmpty() && failed.isNotEmpty() -> "Couldn't reach ${failed.joinToString { it.first.label }} right now; showing the rest."
                list.isNotEmpty() -> null
                failed.size == gamesNow.size -> failed.first().second.exceptionOrNull().let { e -> if (e is IOException) Http.explain(e, failed.first().first.label + " search") else "Search failed." }
                japanese && gamesNow == listOf(CardGame.POKEMON) -> "No Japanese cards match \"$q\". Use the Pokémon's English name, like \"alolan muk\" or \"kangaskhan 192\"."
                game == null -> "No cards match \"$q\" in any of your games."
                else -> "No ${game.label} cards match \"$q\"."
            })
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
        // Already yours: that copy moves into the binder, instead of a second one being added.
        val yours = c.cards.getAll().filter { it.game == r.game && it.sourceId == r.sourceId }
        val existing = yours.firstOrNull { !it.wishlist } ?: yours.firstOrNull { wanted && it.wishlist }
        if (existing != null) c.cards.update(existing.copy(binderId = bid, slot = null))
        else c.cards.add(r.toCard(r.finishes.first()).copy(binderId = bid, wishlist = wanted))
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
    val cs = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var game by rememberSaveable { mutableStateOf(vm.games.firstOrNull()?.name ?: CardGame.POKEMON.name) }
    // Every game at once unless you pick one.
    var allGames by rememberSaveable { mutableStateOf(vm.games.size > 1) }
    var japanese by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val binders by vm.binders.collectAsStateWithLifecycle()
    var folderFor by remember { mutableStateOf<CardResult?>(null) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val g = CardGame.fromName(game)
    val target: CardGame? = if (allGames) null else g
    val pokemonIn = target == CardGame.POKEMON || (allGames && CardGame.POKEMON in vm.games)

    // One search: the card databases (once you stop typing) and your own cards, together.
    LaunchedEffect(query, allGames, game, japanese) {
        if (query.isBlank()) return@LaunchedEffect
        kotlinx.coroutines.delay(700)
        vm.search(target, query, japanese)
    }
    val q0 = query.trim().lowercase()
    val yours = if (q0.isEmpty()) emptyList() else sortCards(
        cards.filter { c ->
            (target == null || c.game == target) && run {
                val fields = listOf(c.name, c.setName, c.setCode, c.number, c.subject, c.team, c.year, c.rarity)
                fields.any { it?.lowercase()?.contains(q0) == true } || com.splishsplash.toonshelf.collection.CardWords.matches(com.splishsplash.toonshelf.collection.CardWords.words(q0), fields)
            }
        },
        CardSort.NAME,
    )
    // Your cards the databases didn't bring back (sports, hand-entered, other printings): shown too.
    val shownIds = online.results.map { it.sourceId }.toSet()
    val onlyYours = if (online.query.trim().lowercase() == q0) yours.filter { it.sourceId == null || it.sourceId !in shownIds } else yours

    Scaffold(containerColor = cs.background, topBar = { BackBar("Search cards", onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (vm.games.size > 1 || g == CardGame.POKEMON) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vm.games.size > 1) item { ToonChip(selected = allGames, onClick = { allGames = true }, label = "All games") }
                if (vm.games.size > 1) items(vm.games) { x -> ToonChip(selected = !allGames && g == x, onClick = { allGames = false; game = x.name }, label = x.label) }
                // Japanese Pokémon cards: search by the English name; shown with TCGplayer's English names and prices.
                if (pokemonIn) item { ToonChip(selected = japanese, onClick = { japanese = !japanese }, label = "Japanese Pokémon") }
            }
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true, shape = CircleShape,
                placeholder = { Text(if (japanese && target == CardGame.POKEMON) "English name, e.g. alolan muk" else if (allGames) "Card name or number, any game" else "${g.label} card name or number") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) androidx.compose.material3.TextButton(onClick = { query = "" }) { Text("Clear") } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank()) vm.search(target, query, japanese) }),
            )
            if (query != online.query) NameSuggestions(
                if (!allGames) g else null, query, if (!allGames) rememberKnownNames(g) else remember(cards) { com.splishsplash.toonshelf.collection.CardNames.ownNames(cards, null).toList() },
                onPick = { n -> query = n; vm.search(target, n, japanese) },
            )
            if (online.loading) Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            if (online.query.isNotBlank() && online.query.trim().lowercase() == q0) online.error?.let { if (onlyYours.isEmpty()) Text(it, color = cs.onSurfaceVariant) }
            LazyVerticalGrid(
                GridCells.Fixed(3), Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (q0.isEmpty()) item(span = { GridItemSpan(3) }) {
                    Text(
                        if (allGames) "Search your cards and every card game you collect at once. Cards you have say In collection." else "Search your ${g.label} cards and the ${g.label} database.",
                        color = cs.onSurfaceVariant,
                    )
                }
                // Your own cards the databases didn't return.
                items(onlyYours, key = { "own|" + it.id }) { c ->
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        CardImage(c, Modifier.fillMaxWidth().clickable { onOpenCard(c.id) })
                        Text(c.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(c.game.label.takeIf { allGames }, c.setCode ?: c.setName, c.number?.let { "#$it" }).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall.merge(TabularNums), color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        CollectionTag(owned = if (c.wishlist) 0 else c.quantity, wanted = c.wishlist)
                    }
                }
                // The databases' cards, tagged when you have them.
                items(online.results, key = { it.game.name + "|" + it.sourceId }) { r ->
                    val mine = cards.filter { it.sourceId == r.sourceId }
                    val owned = mine.filter { !it.wishlist }.sumOf { it.quantity }
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        CardImage(r.name, r.game, r.imageUrl, Modifier.fillMaxWidth().clickable { mine.firstOrNull { !it.wishlist }?.let { onOpenCard(it.id) } ?: onPreviewCard(r) })
                        Text(r.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(r.game.label.takeIf { allGames }, r.setCode ?: r.setName, r.number?.let { "#$it" }, r.priceFor(r.finishes.first())?.let(::formatMoney)).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall.merge(TabularNums), color = cs.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        CollectionTag(owned = owned, wanted = owned == 0 && mine.any { it.wishlist })
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            ToonButton(onClick = { vm.add(r); onAddPicked() }, small = true, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text(if (owned > 0) "+1" else "Add") }
                            if (owned == 0 && mine.none { it.wishlist }) ToonButton(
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
    folderFor?.let { r ->
        FolderPickerDialog("Put ${r.name} in a binder", binders, askHave = true, onDismiss = { folderFor = null }) { id, name, wanted ->
            folderFor = null
            vm.putInFolder(r, id, name, wanted) { b -> Toast.makeText(context, "${r.name} is in $b" + if (wanted) " (wanted)" else "", Toast.LENGTH_SHORT).show() }
        }
    }
}

/** "In collection ×2", "Wanted", or "Not in collection". */
@Composable
private fun CollectionTag(owned: Int, wanted: Boolean) {
    val cs = MaterialTheme.colorScheme
    val (text, bg, fg) = when {
        owned > 0 -> Triple("In collection" + if (owned > 1) " ×$owned" else "", cs.tertiaryContainer, cs.onTertiaryContainer)
        wanted -> Triple("Wanted", cs.secondaryContainer, cs.onSecondaryContainer)
        else -> Triple("Not in collection", cs.surfaceVariant, cs.onSurfaceVariant)
    }
    Text(
        text, Modifier.background(bg, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1,
    )
}
