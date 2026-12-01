@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.splishsplash.toonshelf.ui.collection

import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
import com.splishsplash.toonshelf.collection.BinderSummary
import com.splishsplash.toonshelf.collection.CardSort
import com.splishsplash.toonshelf.collection.CollectionSummary
import com.splishsplash.toonshelf.collection.LinkProgress
import com.splishsplash.toonshelf.collection.SetProgress
import com.splishsplash.toonshelf.collection.binderSummaries
import com.splishsplash.toonshelf.collection.setProgress
import com.splishsplash.toonshelf.collection.sortCards
import com.splishsplash.toonshelf.collection.summarize
import com.splishsplash.toonshelf.data.Binder
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.collection.toCard
import kotlinx.coroutines.flow.first
import com.splishsplash.toonshelf.data.formatMoney
import com.splishsplash.toonshelf.ui.components.Banner
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.ProgressTrack
import com.splishsplash.toonshelf.ui.components.SearchPill
import com.splishsplash.toonshelf.ui.components.Tag
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonCard
import com.splishsplash.toonshelf.ui.components.ToonChip
import com.splishsplash.toonshelf.ui.components.coverModel
import com.splishsplash.toonshelf.ui.components.initialsOf
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import com.splishsplash.toonshelf.ui.theme.TabularNums
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.splishsplash.toonshelf.data.BinderKind
import com.splishsplash.toonshelf.collection.SmartRule
import com.splishsplash.toonshelf.collection.Folders
import com.splishsplash.toonshelf.collection.PriceHistory
import com.splishsplash.toonshelf.collection.Mover
import com.splishsplash.toonshelf.collection.TradeMatches
import com.splishsplash.toonshelf.collection.Trades
import com.splishsplash.toonshelf.data.PricePoint
import com.splishsplash.toonshelf.data.ValuePoint
import kotlinx.coroutines.flow.flowOf
import com.splishsplash.toonshelf.ui.components.ShelfIcons
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.graphicsLayer
import com.splishsplash.toonshelf.collection.CardResult
import com.splishsplash.toonshelf.collection.rarityCounts
import androidx.compose.ui.graphics.vector.ImageVector
import com.splishsplash.toonshelf.collection.DeckList
import com.splishsplash.toonshelf.collection.DeckCard
import com.splishsplash.toonshelf.collection.PokedexFolder
import androidx.compose.foundation.layout.size
import com.splishsplash.toonshelf.collection.Pokedex
import androidx.compose.runtime.LaunchedEffect

/** Binder colours (soft, readable behind white text-free tiles). */
val BinderColors = listOf(
    Color(0xFF7E6BC4), Color(0xFFE38D84), Color(0xFF4FA593), Color(0xFFE8B04B),
    Color(0xFF6FA8DC), Color(0xFFE07A8C), Color(0xFF8C9A5B), Color(0xFF5C4A33),
)

/** A game's accent for image placeholders. */
fun gameColor(g: CardGame) = when (g) {
    CardGame.POKEMON -> Color(0xFFF2C94C)
    CardGame.MAGIC -> Color(0xFF8C7A5B)
    CardGame.YUGIOH -> Color(0xFFB07A3A)
    CardGame.ONE_PIECE -> Color(0xFFD9534F)
    CardGame.NARUTO -> Color(0xFFF0883E)
    CardGame.SPORTS -> Color(0xFF3D8BFF)
    CardGame.FUNKO -> Color(0xFF6C4BD8)
    CardGame.OTHER -> Color(0xFF9E9E9E)
}

data class CollectionState(
    val loaded: Boolean = false,
    val ownerName: String? = null,
    val readOnly: Boolean = false,
    val cards: List<Card> = emptyList(),
    val binders: List<Binder> = emptyList(),
    val summary: CollectionSummary = summarize(emptyList()),
    val binderTiles: List<BinderSummary> = emptyList(),
    val sets: List<SetProgress> = emptyList(),
)

/** Your collection (live) or a friend's (from their shared file, read-only). */
class CollectionViewModel(private val c: AppContainer, val ownerId: String?) : ViewModel() {
    private val friend = MutableStateFlow<Pair<String, Pair<List<Card>, List<Binder>>>?>(null)

    init {
        if (ownerId != null) viewModelScope.launch {
            runCatching { c.friends.syncFollowed(ownerId) }
            runCatching { c.friends.load(ownerId) }.onSuccess { s -> friend.value = s.ownerName to (s.cards to s.binders) }
        }
    }

    private val source: Flow<Triple<String?, List<Card>, List<Binder>>> =
        if (ownerId == null) combine(c.cards.cards, c.cards.binders) { cs, bs -> Triple(null, cs, bs) }
        else friend.filterNotNull().map { (name, cb) -> Triple(name, cb.first, cb.second) }

    val state: StateFlow<CollectionState> = source.map { (name, cards, binders) ->
        CollectionState(
            loaded = true, ownerName = name, readOnly = ownerId != null, cards = cards, binders = binders,
            summary = summarize(cards), binderTiles = binderSummaries(cards, binders), sets = setProgress(cards),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionState())

    val link: StateFlow<LinkProgress> = if (ownerId == null) c.cards.link else MutableStateFlow(LinkProgress())
    val pricesUpdatedAt: Long get() = c.cards.pricesUpdatedAt

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing
    fun refreshPrices(done: (Int) -> Unit) = viewModelScope.launch {
        _refreshing.value = true
        val n = runCatching { c.cards.refreshPrices() }.getOrDefault(-1)
        _refreshing.value = false
        done(n)
    }

    // ---- prices (your own collection only; a friend's file has no history)
    private val windowStart = PriceHistory.today() - 30
    val valueHistory: StateFlow<List<ValuePoint>> = (if (ownerId == null) c.cards.valueHistory else flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val recentPrices = if (ownerId == null) c.cards.pricesSince(windowStart) else flowOf(emptyList())
    /** Biggest moves over the last 7 and 30 days. */
    val movers: StateFlow<Pair<List<Mover>, List<Mover>>> = combine(state, recentPrices) { st, pts ->
        PriceHistory.movers(st.cards, pts, PriceHistory.today() - 7) to PriceHistory.movers(st.cards, pts, windowStart)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<Mover>() to emptyList())
    fun priceHistory(cardId: Long): Flow<List<PricePoint>> = if (ownerId == null) c.cards.priceHistory(cardId) else flowOf(emptyList())

    /** On a friend's collection: their trade cards you want, and yours they want. */
    val matches: StateFlow<TradeMatches?> = (if (ownerId == null) flowOf(null) else combine(state, c.cards.cards) { st, mine -> Trades.matches(st.cards, mine) })
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    suspend fun details(card: Card): CardResult? = c.cards.details(card)
    /** Your own cards only: a small picture is swapped for TCGplayer's sharp scan. */
    suspend fun sharperImage(card: Card): Card? = if (ownerId == null && card.id != 0L) c.cards.sharperImage(card) else null
    /** false when the last copy of [page] itself would be removed (the screen confirms first). */
    suspend fun changeCopies(page: Card, finish: CardFinish, delta: Int, info: CardResult?): Boolean =
        c.cards.changeCopies(page, state.value.cards, finish, delta, info)
    fun moveToBinder(card: Card, binderId: Long?) = viewModelScope.launch { c.cards.update(card.copy(binderId = binderId, slot = null)) }

    /** Names of friends whose shared collection has this card (not just on their wishlist). */
    suspend fun friendsOwning(card: Card): List<String> {
        if (ownerId != null) return emptyList()
        val key = Trades.key(card)
        return c.friends.friends.value.mapNotNull { f ->
            runCatching { c.friends.load(f.ownerId) }.getOrNull()?.takeIf { s -> s.cards.any { !it.wishlist && Trades.key(it) == key } }?.ownerName
        }
    }

    fun setAlerts(card: Card, above: Double?, below: Double?) = viewModelScope.launch { c.cards.update(card.copy(alertAbove = above, alertBelow = below)) }
    /** Your own price for a card (each); it counts instead of the market price. Null goes back to the market price. */
    fun setMyValue(card: Card, value: Double?) = viewModelScope.launch { c.cards.update(card.copy(manualValue = value)) }
    /** Saves a change made right on the card's page. */
    fun saveCard(card: Card) = viewModelScope.launch { c.cards.update(card) }

    suspend fun japaneseVersions(card: Card): List<CardResult> = c.cards.japaneseVersions(card)

    /** Turns your card into the Japanese printing [r]: its set, number, picture, price and language. */
    fun switchTo(card: Card, r: CardResult) = viewModelScope.launch {
        val price = r.priceFor(card.finish)
        val ownPhoto = card.imageUri != null && card.imageUri != card.imageUrl
        c.cards.update(
            card.copy(
                sourceId = r.sourceId, name = r.name, setName = r.setName, setCode = r.setCode, number = r.number,
                rarity = r.rarity ?: card.rarity, setTotal = r.setTotal ?: card.setTotal, language = "Japanese",
                imageUrl = r.imageUrl, imageUri = if (ownPhoto) card.imageUri else r.imageUrl,
                marketPrice = price ?: card.marketPrice, priceUpdatedAt = if (price != null) System.currentTimeMillis() else card.priceUpdatedAt,
            )
        )
    }

    fun setTrade(card: Card, on: Boolean) = viewModelScope.launch { c.cards.update(card.copy(forTrade = on)) }
    val shareName: String get() = c.prefs.shareName
    /** Your games (empty = all); a friend's collection shows everything. */
    val myGames: StateFlow<Set<CardGame>> = if (ownerId == null) c.prefs.myGames else MutableStateFlow(emptySet())
    fun setMyGames(games: Set<CardGame>) = c.prefs.setMyGames(games)

    /** Opens (making it the first time) a smart folder of every card with this name. */
    fun smartFolderFor(game: CardGame, name: String, open: (Long) -> Unit) = viewModelScope.launch { open(c.cards.smartFolderFor(game, name)) }

    /** Puts every spare copy up for trade, keeping one of each. Reports how many copies. */
    fun tradeSpares(groups: List<com.splishsplash.toonshelf.collection.Spares.Group>, done: (Int) -> Unit) = viewModelScope.launch {
        val n = groups.sumOf { it.extra }
        val (changed, added) = com.splishsplash.toonshelf.collection.Spares.tradeExtras(groups)
        c.cards.updateMany(changed)
        added.forEach { c.cards.add(it) }
        done(n)
    }

    fun addFolder(b: Binder) = viewModelScope.launch { c.cards.addFolder(b) }
    fun updateDeck(deck: Binder, list: DeckList) = viewModelScope.launch { c.cards.updateBinder(deck.copy(rule = list.encode())) }
    /** One more copy of [card] in [deck]'s list. */
    fun addToDeck(deck: Binder, card: Card) = viewModelScope.launch {
        val list = DeckList.decode(deck.rule)
        val image = card.imageUrl ?: card.imageUri?.takeIf { it.startsWith("http") }
        c.cards.updateBinder(deck.copy(rule = list.copy(game = if (list.cards.isEmpty()) card.game else list.game)
            .plus(DeckCard(card.name, 1, card.setName, card.number, card.sourceId, image)).encode()))
    }
    suspend fun loadPokedex() = c.cards.pokedex()

    /** A smart folder's database lookup, kept for this session so reopening the folder is instant. */
    fun cachedMissing(rule: SmartRule): List<com.splishsplash.toonshelf.collection.CardResult>? = missingCache[missingKey(rule)]
    suspend fun lookUpMissing(rule: SmartRule): Result<List<com.splishsplash.toonshelf.collection.CardResult>> {
        // Any game: look the name up in each game you collect that has a database.
        val games = rule.game?.let { listOf(it) } ?: c.prefs.gamesShown().filter { it.hasDatabase }
        val found = games.flatMap { g -> rule.names.map { n -> g to runCatching { c.cards.search(g, n) } } }
        val ok = found.filter { it.second.isSuccess }
        if (ok.isEmpty()) {
            val (g, r) = found.firstOrNull() ?: return Result.success(emptyList())
            val e = r.exceptionOrNull()
            return Result.failure(java.io.IOException(if (e is java.io.IOException) com.splishsplash.toonshelf.online.Http.explain(e, g.label + " lookup") else "Lookup failed."))
        }
        val all = ok.flatMap { it.second.getOrThrow() }.distinctBy { it.game.name + "|" + it.sourceId }
        missingCache[missingKey(rule)] = all
        return Result.success(all)
    }
    private fun missingKey(rule: SmartRule) = (rule.game?.name ?: c.prefs.gamesShown().joinToString(",")) + "|" + rule.names.joinToString(",") { it.lowercase() }
    /** Opens the Add card form on this printing (the caller navigates). */
    fun offerAdd(r: com.splishsplash.toonshelf.collection.CardResult) = c.cards.offerScan(com.splishsplash.toonshelf.collection.PendingScan.Pick(r))
    fun want(r: com.splishsplash.toonshelf.collection.CardResult, done: () -> Unit) = viewModelScope.launch { c.cards.addFromResult(r, wishlist = true); done() }

    private companion object {
        val missingCache = java.util.concurrent.ConcurrentHashMap<String, List<com.splishsplash.toonshelf.collection.CardResult>>()
    }
    fun updateFolder(b: Binder) = viewModelScope.launch { c.cards.updateBinder(b) }
    fun deleteBinder(b: Binder) = viewModelScope.launch { c.cards.deleteBinder(b) }
    fun setCover(b: Binder, card: Card?) = viewModelScope.launch { c.cards.updateBinder(b.copy(coverCardId = card?.id)) }
    /** Saves a binder's pocket arrangement (only cards that moved are written). */
    fun savePockets(pockets: List<Card?>) = viewModelScope.launch { c.cards.saveSlots(Folders.changedSlots(pockets)) }
    fun gotIt(card: Card) = viewModelScope.launch { c.cards.update(card.copy(wishlist = false)) }

    // The card page: evolution line, and cards that aren't in your collection yet (from search, smart folders…).
    suspend fun evolution(card: Card): List<List<com.splishsplash.toonshelf.collection.DexEntry>> =
        if (card.game == CardGame.POKEMON) c.cards.evolutionLine(card.name) else emptyList()
    val preview: com.splishsplash.toonshelf.collection.CardResult? get() = c.cards.preview
    fun addOwned(r: com.splishsplash.toonshelf.collection.CardResult, finish: com.splishsplash.toonshelf.data.CardFinish) =
        viewModelScope.launch { c.cards.add(r.toCard(finish)) }
    private suspend fun binderFor(id: Long?, newName: String?): Pair<Long, String>? = when {
        id != null -> c.cards.binders.first().firstOrNull { it.id == id }?.let { it.id to it.name }
        !newName.isNullOrBlank() -> c.cards.addFolder(Binder(name = newName, color = (0..7).random())) to newName
        else -> null
    }
    fun putInFolder(r: com.splishsplash.toonshelf.collection.CardResult, finish: com.splishsplash.toonshelf.data.CardFinish, id: Long?, newName: String?, wanted: Boolean, done: (String) -> Unit) = viewModelScope.launch {
        val (bid, name) = binderFor(id, newName) ?: return@launch
        // Already yours (this finish first): that copy moves into the binder, instead of a second one being added.
        val yours = c.cards.getAll().filter { it.game == r.game && it.sourceId == r.sourceId }
        val existing = yours.firstOrNull { !it.wishlist && it.finish == finish } ?: yours.firstOrNull { !it.wishlist } ?: yours.firstOrNull { wanted && it.wishlist }
        if (existing != null) c.cards.update(existing.copy(binderId = bid, slot = null))
        else c.cards.add(r.toCard(finish).copy(binderId = bid, wishlist = wanted))
        done(name)
    }
    fun moveToFolder(card: Card, id: Long?, newName: String?, done: (String) -> Unit) = viewModelScope.launch {
        val (bid, name) = binderFor(id, newName) ?: return@launch
        c.cards.update(card.copy(binderId = bid, slot = null)); done(name)
    }
    fun dismissLink() = c.cards.dismissLinkMessage()
}

// ============================================================================ shared pieces

/** A card picture at the real card ratio (63 × 88 mm), with a game-coloured placeholder. */
@Composable
fun CardImage(card: Card, modifier: Modifier = Modifier, corner: Int = 8) =
    CardImage(card.name, card.game, card.imageUri ?: card.imageUrl, modifier, corner, greyed = card.wishlist)

/** Black-and-white, for cards you want but don't have yet. */
private val Greyscale = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) })

@Composable
fun CardImage(name: String, game: CardGame, image: String?, modifier: Modifier = Modifier, corner: Int = 8, greyed: Boolean = false, full: Boolean = false) {
    val s = LocalToonStyle.current
    val shape = RoundedCornerShape(corner.dp)
    val tint = gameColor(game)
    Box(
        modifier.aspectRatio(63f / 88f).clip(shape)
            .background(lerp(tint, if (s.isDark) Color(0xFF27222C) else Color.White, 0.7f))
            .let { m -> s.fineOutline?.let { m.border(it, shape) } ?: m },
        contentAlignment = Alignment.Center,
    ) {
        // Initials until the picture arrives (they'd show through a greyed, see-through picture otherwise).
        var loaded by remember(image) { mutableStateOf(false) }
        if (!loaded) Text(initialsOf(name), color = lerp(tint, Color.Black, 0.35f), fontWeight = FontWeight.Bold)
        coverModel(image, full)?.let {
            AsyncImage(
                model = it, contentDescription = name, contentScale = ContentScale.Crop,
                onSuccess = { loaded = true },
                colorFilter = if (greyed) Greyscale else s.imageFilter,
                filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                modifier = Modifier.fillMaxSize().let { m -> if (greyed) m.graphicsLayer { alpha = 0.45f } else m },
            )
        }
    }
}

/** "PSA 10", "Foil", "NM", "×3" chips for a card. */
@Composable
fun CardBadges(card: Card) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (card.isGraded) Tag("${card.grader?.label} ${card.grade}", MaterialTheme.colorScheme.secondaryContainer)
        if (card.finish != CardFinish.NORMAL) Tag(card.finish.label, MaterialTheme.colorScheme.primaryContainer)
        card.condition?.let { Tag(it.short, MaterialTheme.colorScheme.surfaceVariant) }
        if (card.quantity > 1) Tag("×${card.quantity}", MaterialTheme.colorScheme.tertiaryContainer)
        if (card.forTrade && !card.wishlist) Tag("For trade", MaterialTheme.colorScheme.secondaryContainer)
    }
}

@Composable
fun CardRow(
    card: Card, onClick: () -> Unit,
    /** Picking cards: [sel] makes taps pick while selecting, and a long-press start it. */
    sel: CardSelection? = null,
    trailing: @Composable () -> Unit = {},
) {
    val picked = sel != null && card.id in sel
    ToonCard(
        onClick = if (sel == null) onClick else ({ sel.tap(card.id, onClick) }),
        onLongClick = sel?.let { { it.toggle(card.id) } },
        color = if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            CardImage(card, Modifier.width(52.dp), corner = 5)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(card.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(card.game.label, card.setLine).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                CardBadges(card)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(formatMoney(card.unitValue?.let { it * card.quantity }), style = MaterialTheme.typography.titleSmall.merge(TabularNums))
                if (card.quantity > 1 && card.unitValue != null) Text(
                    "${formatMoney(card.unitValue)} each", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                trailing()
            }
        }
    }
}

// ============================================================================ the tab

enum class CollectionView(val label: String) {
    OVERVIEW("Overview"), BINDERS("Folders"), CARDS("All cards"), SETS("Sets"), RARITIES("Rarities"), MOVERS("Price moves"), TRADE("Trade"), WISHLIST("Wishlist")
}

/**
 * The Collection tab (and a friend's collection, read-only): value header, then binders / all cards /
 * set completion / wishlist.
 */
@Composable
fun CollectionPane(
    vm: CollectionViewModel,
    modifier: Modifier = Modifier,
    onOpenBinder: (Long?) -> Unit,
    onOpenCard: (Long) -> Unit,
    onScan: () -> Unit = {},
    onExpansions: () -> Unit = {},
    onPokedex: () -> Unit = {},
) {
    val st by vm.state.collectAsStateWithLifecycle()
    val link by vm.link.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var view by rememberSaveable { mutableIntStateOf(0) }
    var game by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var newBinder by remember { mutableStateOf(false) }
    var month by rememberSaveable { mutableStateOf(false) }
    var openRarity by rememberSaveable { mutableStateOf<String?>(null) }
    var pickGames by remember { mutableStateOf(false) }
    val myGames by vm.myGames.collectAsStateWithLifecycle()
    val moves by vm.movers.collectAsStateWithLifecycle()
    val matches by vm.matches.collectAsStateWithLifecycle()
    val history by vm.valueHistory.collectAsStateWithLifecycle()
    val selectedGame = game?.let { CardGame.fromName(it) }
    val shownCards = st.cards.filter { selectedGame == null || it.game == selectedGame }
    // Long-press a card in All cards, Trade or Wishlist to pick several and act on them at once.
    val sel = if (st.readOnly) null else rememberSelection()
    val pickable = when (CollectionView.entries[view]) {
        CollectionView.CARDS -> shownCards.filter { !it.wishlist }
        CollectionView.TRADE -> shownCards.filter { it.forTrade && !it.wishlist }
        CollectionView.WISHLIST -> shownCards.filter { it.wishlist }
        else -> emptyList()
    }
    LaunchedEffect(view, game) { sel?.clear() }

    Box(modifier.fillMaxSize()) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = if (sel?.active == true) 140.dp else 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Your own value lives on the Profile tab; a friend's collection still opens with theirs.
        if (st.readOnly) item(key = "header") { ValueHeader(st, vm, history, refreshing, onRefresh = {
            vm.refreshPrices { n ->
                Toast.makeText(context, if (n < 0) "Couldn't refresh prices (offline?)" else "Updated $n prices", Toast.LENGTH_SHORT).show()
            }
        }) }
        if (link.running || link.message != null) item(key = "link") {
            if (link.running) Banner(
                "Matching imported cards… ${link.done}/${link.total} · ${link.matched} matched",
                progress = if (link.total > 0) link.done.toFloat() / link.total else 0f,
            ) else Banner(link.message.orEmpty(), actionLabel = "OK", onAction = vm::dismissLink)
        }
        if (st.loaded && st.cards.isEmpty()) {
            item(key = "empty") {
                Text(
                    if (st.readOnly) "${st.ownerName ?: "They"} haven't added any cards yet."
                    else "No cards yet. Add one by searching Pokémon, Magic, Yu-Gi-Oh! or One Piece, add Naruto, sports or anything else by hand, or import from ManaBox, Collectr, CollX or TCGplayer.",
                    Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@LazyColumn
        }
        item(key = "views") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CollectionView.entries.filter { it != CollectionView.MOVERS || !st.readOnly }) { v ->
                    ToonChip(
                        selected = view == v.ordinal, onClick = { view = v.ordinal },
                        label = when (v) {
                            CollectionView.WISHLIST -> "${v.label}  ${st.summary.wishlist}"
                            CollectionView.TRADE -> "${v.label}  ${st.cards.filter { it.forTrade && !it.wishlist }.sumOf { it.quantity }}"
                            else -> v.label
                        },
                    )
                }
            }
        }
        if (st.readOnly) matches?.takeIf { !it.isEmpty }?.let { m -> item(key = "matches") { MatchesCard(m, st.ownerName, onOpenCard) } }
        // Switch between games: the ones you collect (or every game), plus any you have cards from.
        val switchable = CardGame.entries.filter { g ->
            g in st.summary.games || (if (myGames.isEmpty()) !st.readOnly else g in myGames)
        }
        if (switchable.isNotEmpty() && view != CollectionView.BINDERS.ordinal && view != CollectionView.MOVERS.ordinal) item(key = "games") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { ToonChip(selected = game == null, onClick = { game = null }, label = "All games") }
                items(switchable) { g -> ToonChip(selected = selectedGame == g, onClick = { game = g.name }, label = g.label) }
                if (!st.readOnly) item { ToonChip(selected = false, onClick = { pickGames = true }, label = "Edit games") }
            }
        }
        when (CollectionView.entries[view]) {
            CollectionView.OVERVIEW -> {
                fun open(v: CollectionView, s: CardSort? = null) { view = v.ordinal; s?.let { sort = it.ordinal } }
                // Places the view chips above don't lead to. (Folders, Trade, Wishlist, Sets, Rarities and
                // Price moves are the chips; Import is under the + button.)
                if (!st.readOnly) item(key = "actions") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item { QuickAction(ShelfIcons.Scan, "Scan", onScan) }
                        item { QuickAction(ShelfIcons.Sets, "Expansions", onExpansions) }
                        if ((myGames.isEmpty() || CardGame.POKEMON in myGames) && (selectedGame == null || selectedGame == CardGame.POKEMON)) item { QuickAction(ShelfIcons.Grid, "Pokédex", onPokedex) }
                    }
                }
                val owned = shownCards.filter { !it.wishlist }
                if (selectedGame != null) item(key = "gameTotal") {
                    Text(
                        "${selectedGame.label}: ${owned.sumOf { it.quantity }} cards · ${formatMoney(owned.sumOf { it.totalValue })}",
                        style = MaterialTheme.typography.titleSmall.merge(TabularNums),
                    )
                }
                if (selectedGame != null && shownCards.isEmpty()) item(key = "gameEmpty") {
                    Text("No ${selectedGame.label} cards yet. Search or scan to add some.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // One row per game when you collect more than one (and haven't picked one).
                val gamesHere = st.summary.games.filter { myGames.isEmpty() || it in myGames }
                if (selectedGame == null && gamesHere.size > 1) gamesHere.forEach { g ->
                    val mine = owned.filter { it.game == g }
                    if (mine.isNotEmpty()) item(key = "game-${g.name}") {
                        Shelf(ShelfIcons.Collection, "${g.label} · ${formatMoney(mine.sumOf { it.totalValue })}", onViewAll = { game = g.name; open(CollectionView.CARDS, CardSort.RECENT) }) {
                            items(sortCards(mine, CardSort.RECENT).take(15), key = { "g" + it.id }) { c -> CardThumb(c) { onOpenCard(c.id) } }
                        }
                    }
                }
                item(key = "recent") {
                    Shelf(ShelfIcons.Collection, "Recently added", onViewAll = { open(CollectionView.CARDS, CardSort.RECENT) }) {
                        items(sortCards(owned, CardSort.RECENT).take(15), key = { "r" + it.id }) { c -> CardThumb(c) { onOpenCard(c.id) } }
                    }
                }
                item(key = "binderShelf") {
                    Shelf(ShelfIcons.Binder, "Folders", onViewAll = { open(CollectionView.BINDERS) }) {
                        items(st.binderTiles, key = { "b" + (it.binder?.id ?: -1) }) { t -> BinderTile(t, Modifier.width(176.dp)) { onOpenBinder(t.binder?.id) } }
                        if (!st.readOnly) item(key = "newBinderTile") {
                            ToonButton(onClick = { newBinder = true }, kind = ButtonKind.OUTLINED, modifier = Modifier.width(150.dp).height(96.dp)) { Text("+ New") }
                        }
                    }
                }
                item(key = "valuable") {
                    Shelf(ShelfIcons.Trend, "Most valuable", onViewAll = { open(CollectionView.CARDS, CardSort.VALUE) }) {
                        items(sortCards(owned, CardSort.VALUE).take(15), key = { "v" + it.id }) { c -> CardThumb(c) { onOpenCard(c.id) } }
                    }
                }
                if (moves.first.isNotEmpty()) item(key = "moves") {
                    Shelf(ShelfIcons.Trend, "Price moves this week", onViewAll = { open(CollectionView.MOVERS) }) {
                        items(moves.first.take(15), key = { "p" + it.card.id }) { m ->
                            val up = m.change > 0
                            CardThumb(m.card, caption = (if (up) "+" else "−") + formatMoney(kotlin.math.abs(m.change)), captionColor = if (up) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error) { onOpenCard(m.card.id) }
                        }
                    }
                }
                val trade = owned.filter { it.forTrade }
                if (trade.isNotEmpty()) item(key = "tradeShelf") {
                    Shelf(ShelfIcons.Trade, "Up for trade", onViewAll = { open(CollectionView.TRADE) }) {
                        items(sortCards(trade, CardSort.VALUE).take(15), key = { "t" + it.id }) { c -> CardThumb(c) { onOpenCard(c.id) } }
                    }
                }
                val wish = shownCards.filter { it.wishlist }
                if (wish.isNotEmpty()) item(key = "wishShelf") {
                    Shelf(ShelfIcons.Heart, "Wishlist", onViewAll = { open(CollectionView.WISHLIST) }) {
                        items(sortCards(wish, CardSort.VALUE).take(15), key = { "w" + it.id }) { c -> CardThumb(c) { onOpenCard(c.id) } }
                    }
                }
            }
            CollectionView.BINDERS -> {
                items(st.binderTiles.chunked(2), key = { row -> row.joinToString { (it.binder?.id ?: -1).toString() } }) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { t -> BinderTile(t, Modifier.weight(1f)) { onOpenBinder(t.binder?.id) } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (!st.readOnly) item(key = "newBinder") {
                    ToonButton(onClick = { newBinder = true }, kind = ButtonKind.OUTLINED, modifier = Modifier.fillMaxWidth()) { Text("+ New folder: binder, deck, Pokédex, smart or group") }
                }
            }
            CollectionView.CARDS -> {
                item(key = "search") { SearchPill(query, { query = it }, "Search cards, sets, players") }
                item(key = "sort") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CardSort.entries) { s -> ToonChip(selected = sort == s.ordinal, onClick = { sort = s.ordinal }, label = s.label) }
                    }
                }
                val q = query.trim().lowercase()
                val list = sortCards(
                    shownCards.filter { !it.wishlist }.filter { c ->
                        q.isEmpty() || listOfNotNull(c.name, c.setName, c.setCode, c.number, c.subject, c.team, c.year).any { it.lowercase().contains(q) } ||
                            com.splishsplash.toonshelf.collection.CardWords.matches(com.splishsplash.toonshelf.collection.CardWords.words(q), listOf(c.name, c.setName, c.setCode, c.number, c.subject, c.team, c.year))
                    },
                    CardSort.entries[sort],
                )
                items(list, key = { it.id }) { c -> CardRow(c, onClick = { onOpenCard(c.id) }, sel = sel) }
            }
            CollectionView.SETS -> {
                val sets = st.sets.filter { selectedGame == null || it.game == selectedGame }
                if (sets.isEmpty()) item { Text("Cards with a set show their progress here.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(sets, key = { it.game.name + it.setKey }) { s -> SetRow(s) }
            }
            CollectionView.RARITIES -> {
                val counts = rarityCounts(shownCards)
                if (counts.isEmpty()) item { Text("Cards with a rarity show up here.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                counts.forEach { (g, list) ->
                    item(key = "rh-${g.name}") {
                        Text("${g.label} · ${list.sumOf { it.second }} cards", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(list, key = { "r-${g.name}-${it.first}" }) { (rarity, n) ->
                        val key = g.name + "|" + rarity
                        ToonCard(onClick = { openRarity = if (openRarity == key) null else key }) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(rarity, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                    Text("$n", style = MaterialTheme.typography.titleMedium.merge(TabularNums), fontWeight = FontWeight.Bold)
                                }
                                ProgressTrack(n.toFloat() / list.maxOf { it.second }, gameColor(g), height = 5.dp)
                                if (openRarity == key) LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(sortCards(shownCards.filter { !it.wishlist && it.game == g && (it.rarity?.trim()?.ifEmpty { null } ?: "Unknown") == rarity }, CardSort.VALUE), key = { "rc" + it.id }) { c ->
                                        CardThumb(c) { onOpenCard(c.id) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            CollectionView.MOVERS -> {
                item(key = "moversWindow") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToonChip(selected = !month, onClick = { month = false }, label = "7 days")
                        ToonChip(selected = month, onClick = { month = true }, label = "30 days")
                    }
                }
                val list = if (month) moves.second else moves.first
                if (list.isEmpty()) item {
                    Text(
                        "No price moves recorded yet. Prices are saved once a day, so moves show up after a day or two.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(list, key = { "m" + it.card.id }) { m ->
                    CardRow(m.card, onClick = { onOpenCard(m.card.id) }) {
                        val up = m.change > 0
                        Text(
                            (if (up) "+" else "−") + formatMoney(kotlin.math.abs(m.change)) + " (" + (if (up) "+" else "−") + "%.0f".format(kotlin.math.abs(m.percent)) + "%)",
                            style = MaterialTheme.typography.labelMedium.merge(TabularNums),
                            color = if (up) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            CollectionView.TRADE -> {
                val trade = sortCards(shownCards.filter { it.forTrade && !it.wishlist }, CardSort.VALUE)
                if (!st.readOnly && trade.isNotEmpty()) item(key = "shareTrade") {
                    ToonButton(onClick = {
                        val text = Trades.listText(trade, vm.shareName.ifBlank { null })
                        context.startActivity(android.content.Intent.createChooser(
                            android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text),
                            "Share trade list",
                        ))
                    }, kind = ButtonKind.OUTLINED, modifier = Modifier.fillMaxWidth()) { Text("Share trade list") }
                }
                if (trade.isEmpty()) item {
                    Text(
                        if (st.readOnly) "${st.ownerName ?: "They"} haven't marked any cards for trade."
                        else "No cards up for trade. Open a card and switch on \"Up for trade\". Friends see your trade cards, and which of them are on their wishlist.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Spares: cards you have more than one of, offered for trade (one copy of each is kept).
                val spares = com.splishsplash.toonshelf.collection.Spares.find(shownCards)
                val extra = spares.sumOf { it.extra }
                if (!st.readOnly && extra > 0) item(key = "spares") {
                    var open by rememberSaveable { mutableStateOf(false) }
                    ToonCard {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Spares: $extra extra ${if (extra == 1) "copy" else "copies"} of ${spares.count { it.extra > 0 }} cards", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Cards you have two or more of (same printing and finish) that aren't up for trade yet. One copy of each stays in your collection.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ToonButton(onClick = {
                                    vm.tradeSpares(spares) { n -> Toast.makeText(context, "$n spare ${if (n == 1) "copy is" else "copies are"} up for trade", Toast.LENGTH_SHORT).show() }
                                }, small = true) { Text("Put the extras up for trade") }
                                ToonButton(onClick = { open = !open }, small = true, kind = ButtonKind.OUTLINED) { Text(if (open) "Hide" else "See them") }
                            }
                            if (open) LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(spares.filter { it.extra > 0 }, key = { "sp" + it.card.id }) { g ->
                                    CardThumb(g.card, caption = "×${g.total} · ${g.extra} spare") { onOpenCard(g.card.id) }
                                }
                            }
                        }
                    }
                }
                items(trade, key = { "t" + it.id }) { c -> CardRow(c, onClick = { onOpenCard(c.id) }, sel = sel) }
            }
            CollectionView.WISHLIST -> {
                val wish = sortCards(shownCards.filter { it.wishlist }, CardSort.VALUE)
                if (wish.isEmpty()) item {
                    Text("Nothing on the wishlist. When adding a card, switch on \"On my wishlist\".", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(wish, key = { it.id }) { c ->
                    CardRow(c, onClick = { onOpenCard(c.id) }, sel = sel) {
                        if (!st.readOnly && sel?.active != true) TextButton(onClick = { vm.gotIt(c) }) { Text("Got it") }
                    }
                }
            }
        }
    }
    if (sel != null) BulkBar(sel, st.cards, pickable, Modifier.align(Alignment.BottomCenter))
    }

    if (newBinder) FolderDialog(null, st.binders, onDismiss = { newBinder = false }) { b -> vm.addFolder(b); newBinder = false }
    if (pickGames) androidx.compose.material3.AlertDialog(
        onDismissRequest = { pickGames = false },
        title = { Text("Games I collect") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "These show up here, in Add card, the scanner and Expansions. Pick none to see every game.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CardGame.entries.forEach { g ->
                        ToonChip(selected = g in myGames, onClick = { vm.setMyGames(if (g in myGames) myGames - g else myGames + g) }, label = g.label)
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { pickGames = false }) { Text("Done") } },
    )
}

/** Your collection's value, chart and price refresh: the bottom of the Profile tab. */
@Composable
fun CollectionValueCard(vm: CollectionViewModel) {
    val st by vm.state.collectAsStateWithLifecycle()
    val history by vm.valueHistory.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val context = LocalContext.current
    ValueHeader(st, vm, history, refreshing, onRefresh = {
        vm.refreshPrices { n ->
            Toast.makeText(context, if (n < 0) "Couldn't refresh prices (offline?)" else "Updated $n prices", Toast.LENGTH_SHORT).show()
        }
    })
}

@Composable
private fun ValueHeader(st: CollectionState, vm: CollectionViewModel, history: List<ValuePoint>, refreshing: Boolean, onRefresh: () -> Unit) {
    val s = st.summary
    ToonCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (st.readOnly) "${st.ownerName ?: "Their"} collection" else "Collection value", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatMoney(s.value), style = MaterialTheme.typography.headlineMedium.merge(TabularNums))
            Text(
                buildString {
                    append("${s.copies} card${if (s.copies == 1) "" else "s"}")
                    if (s.paid > 0) append(" · paid ${formatMoney(s.paid)}")
                    if (s.change != 0.0) append(" · ${if (s.change > 0) "+" else "−"}${formatMoney(kotlin.math.abs(s.change))} since added")
                },
                style = MaterialTheme.typography.bodySmall.merge(TabularNums), color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (history.size >= 2) PriceChart(history.map { it.day to it.value }, Modifier.fillMaxWidth().padding(vertical = 4.dp), height = 72.dp)
            if (s.byGame.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                s.byGame.entries.sortedByDescending { it.value }.forEach { (g, v) ->
                    Text("${g.label} ${formatMoney(v)}", style = MaterialTheme.typography.labelMedium.merge(TabularNums))
                }
            }
            if (!st.readOnly) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Prices " + if (vm.pricesUpdatedAt > 0) "updated " + DateUtils.getRelativeTimeSpanString(vm.pricesUpdatedAt) else "update daily",
                        Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = onRefresh, enabled = !refreshing) { Text(if (refreshing) "Refreshing…" else "Refresh now") }
                }
            }
        }
    }
}

@Composable
fun BinderTile(t: BinderSummary, modifier: Modifier, onClick: () -> Unit) {
    val s = LocalToonStyle.current
    val color = t.binder?.let { BinderColors[it.color.mod(BinderColors.size)] } ?: MaterialTheme.colorScheme.surfaceVariant
    ToonCard(modifier, onClick = onClick) {
        Box(Modifier.fillMaxWidth().height(10.dp).background(color))
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                t.cover?.let { CardImage(it, Modifier.width(44.dp), corner = 4) } ?: Box(
                    Modifier.width(44.dp).aspectRatio(63f / 88f).clip(RoundedCornerShape(4.dp)).background(color.copy(alpha = 0.25f))
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        folderIcon(t.binder?.icon)?.let { Icon(it, null, tint = color, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)) }
                        Text(t.binder?.name ?: "Not in a binder", style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    val kindLine = when (t.binder?.kind) {
                        BinderKind.GROUP -> "Group · ${t.folders} folder${if (t.folders == 1) "" else "s"} · "
                        BinderKind.SMART -> "Smart · "
                        BinderKind.DECK -> "Deck · "
                        BinderKind.POKEDEX -> "Pokédex · "
                        else -> ""
                    }
                    Text(
                        "$kindLine${t.cards} card${if (t.cards == 1) "" else "s"}" + if (t.wanted > 0) " · ${t.wanted} wanted" else "",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(formatMoney(t.value), style = MaterialTheme.typography.labelLarge.merge(TabularNums))
                    t.progress?.let { (got, of) ->
                        if (of > 0) {
                            Text("$got of $of", style = MaterialTheme.typography.labelSmall.merge(TabularNums), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            ProgressTrack(got.toFloat() / of, color, height = 4.dp)
                        }
                    }
                }
            }
        }
        if (s.outline != null) Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun SetRow(s: SetProgress) {
    ToonCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.setName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(s.game.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    if (s.total != null) "${s.owned}/${s.total}" else "${s.owned} cards",
                    style = MaterialTheme.typography.titleSmall.merge(TabularNums),
                )
            }
            s.fraction?.let { ProgressTrack(it, gameColor(s.game), height = 6.dp) }
        }
    }
}

/** Pocket layouts offered for binders: columns × rows. */
val PocketLayouts = listOf(2 to 2, 3 to 3, 4 to 3)

/** Album sizes offered for binders; null = grows as you add cards. */
private val PageCounts = listOf<Int?>(null, 5, 10, 20, 30, 50)

/** The icons a folder can have, by the name stored on it. */
val FolderIcons: List<Pair<String, ImageVector>> = listOf(
    "cards" to ShelfIcons.Collection, "binder" to ShelfIcons.Binder, "star" to ShelfIcons.Star, "flame" to ShelfIcons.Flame,
    "bolt" to ShelfIcons.Bolt, "trophy" to ShelfIcons.Trophy, "gem" to ShelfIcons.Gem, "heart" to ShelfIcons.Heart,
    "trade" to ShelfIcons.Trade, "grid" to ShelfIcons.Grid,
)
fun folderIcon(name: String?): ImageVector? = FolderIcons.firstOrNull { it.first == name }?.second

/** What each kind of folder is for, shown when creating one. */
private fun kindNote(k: BinderKind) = when (k) {
    BinderKind.BINDER -> "Holds the cards you put in it, on pocket pages you can arrange. Wanted cards wait greyed out in their pocket."
    BinderKind.SMART -> "Fills itself with every card that matches the rules below, wherever the card is kept."
    BinderKind.GROUP -> "Holds other folders, like a shelf or a box."
    BinderKind.DECK -> "A deck list with copy counts. It checks each card against your collection, shows what's missing and deals test hands."
    BinderKind.POKEDEX -> "One slot per Pokémon, filled with your best card of each. Empty slots show who you still need."
}

/**
 * Create or edit any folder: name, icon, colour, group and privacy, plus what its kind needs:
 * a binder's pages and progress options, a smart folder's rules, a deck's game, a Pokédex's range.
 * The kind is fixed once created.
 */
@Composable
fun FolderDialog(
    folder: Binder?,
    groups: List<Binder>,
    onDismiss: () -> Unit,
    startKind: BinderKind = BinderKind.BINDER,
    startParent: Long? = null,
    onSave: (Binder) -> Unit,
) {
    var kind by remember { mutableStateOf(folder?.kind ?: startKind) }
    var name by remember { mutableStateOf(folder?.name.orEmpty()) }
    var color by remember { mutableIntStateOf(folder?.color ?: 0) }
    var icon by remember { mutableStateOf(folder?.icon) }
    var parent by remember { mutableStateOf(folder?.parentId ?: startParent) }
    var layout by remember { mutableStateOf((folder?.columns ?: 3) to (folder?.rows ?: 3)) }
    var rule by remember { mutableStateOf(SmartRule.decode(folder?.rule)) }
    var minText by remember { mutableStateOf(rule.minValue?.let { "%.2f".format(it) }.orEmpty()) }
    var maxText by remember { mutableStateOf(rule.maxValue?.let { "%.2f".format(it) }.orEmpty()) }
    var trackProgress by remember { mutableStateOf(folder?.trackProgress ?: true) }
    var trackVariants by remember { mutableStateOf(folder?.trackVariants ?: false) }
    var pageCount by remember { mutableStateOf(folder?.pageCount) }
    var skipFirst by remember { mutableStateOf(folder?.skipFirstPage ?: false) }
    var private by remember { mutableStateOf(folder?.isPrivate ?: false) }
    val deck = remember { DeckList.decode(folder?.rule.takeIf { folder?.kind == BinderKind.DECK }) }
    var deckGame by remember { mutableStateOf(deck.game) }
    val dex = remember { PokedexFolder.decode(folder?.rule.takeIf { folder?.kind == BinderKind.POKEDEX }) }
    var dexFrom by remember { mutableStateOf(dex.from.toString()) }
    var dexTo by remember { mutableStateOf(dex.to.toString()) }
    val choosableGroups = groups.filter { it.kind == BinderKind.GROUP && it.id != folder?.id }

    @Composable
    fun switchRow(title: String, note: String, on: Boolean, set: (Boolean) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        androidx.compose.material3.Switch(checked = on, onCheckedChange = set)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (folder == null) "New ${kind.label.lowercase()}" else "Edit ${kind.label.lowercase()}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (folder == null) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BinderKind.entries.forEach { k -> ToonChip(selected = kind == k, onClick = { kind = k }, label = k.label) }
                }
                Text(kindNote(kind), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    name, { name = it }, label = { Text("Name") }, singleLine = true,
                    placeholder = {
                        Text(
                            when (kind) {
                                BinderKind.BINDER -> "e.g. Trade binder"
                                BinderKind.SMART -> "e.g. All my Charizards"
                                BinderKind.GROUP -> "e.g. Pokémon"
                                BinderKind.DECK -> "e.g. Kangaskhan deck"
                                BinderKind.POKEDEX -> "e.g. Kanto 151"
                            }
                        )
                    },
                )
                Text("Icon", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToonChip(selected = icon == null, onClick = { icon = null }, label = "Cover card")
                    FolderIcons.forEach { (key, vec) ->
                        Surface(
                            onClick = { icon = key }, shape = RoundedCornerShape(8.dp),
                            color = if (icon == key) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (icon == key) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp),
                        ) { Box(contentAlignment = Alignment.Center) { Icon(vec, key) } }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BinderColors.forEachIndexed { i, c ->
                        Surface(
                            onClick = { color = i }, shape = CircleShape, color = c,
                            modifier = Modifier.width(26.dp).aspectRatio(1f).let { m ->
                                if (color == i) m.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else m
                            },
                        ) {}
                    }
                }
                if (kind != BinderKind.GROUP && choosableGroups.isNotEmpty()) {
                    Text("In group", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ToonChip(selected = parent == null, onClick = { parent = null }, label = "None")
                        choosableGroups.forEach { g -> ToonChip(selected = parent == g.id, onClick = { parent = g.id }, label = g.name) }
                    }
                }
                when (kind) {
                    BinderKind.BINDER -> {
                        Text("Page size", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PocketLayouts.forEach { l ->
                                ToonChip(selected = layout == l, onClick = { layout = l }, label = "${l.first * l.second} pockets (${l.first}×${l.second})")
                            }
                        }
                        Text("Pages", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PageCounts.forEach { n -> ToonChip(selected = pageCount == n, onClick = { pageCount = n }, label = n?.let { "$it pages" } ?: "Grows as you add") }
                        }
                        switchRow("Track progress", "Show how many of its pockets you've filled, counting wanted cards.", trackProgress) { trackProgress = it }
                        switchRow(
                            "Track variants",
                            "A wanted card only counts once you own that exact variant (e.g. only the Holo), not just the card.",
                            trackVariants,
                        ) { trackVariants = it }
                        switchRow("Skip first page", "Leave page 1 empty, like an album's first page facing the cover.", skipFirst) { skipFirst = it }
                    }
                    BinderKind.SMART -> SmartRuleFields(rule, { rule = it }, minText, { minText = it }, maxText, { maxText = it })
                    BinderKind.DECK -> {
                        Text("Game", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CardGame.entries.filter { it.hasDatabase }.forEach { g -> ToonChip(selected = deckGame == g, onClick = { deckGame = g }, label = g.label) }
                        }
                        switchRow("Track progress", "Show how many of the deck's cards you own.", trackProgress) { trackProgress = it }
                    }
                    BinderKind.POKEDEX -> {
                        Text("Which Pokémon", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PokedexFolder.REGIONS.forEach { (label, r) ->
                                ToonChip(
                                    selected = dexFrom == r.first.toString() && dexTo == r.last.toString(),
                                    onClick = { dexFrom = r.first.toString(); dexTo = r.last.toString() },
                                    label = label,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(dexFrom, { dexFrom = it.filter(Char::isDigit) }, Modifier.weight(1f), label = { Text("From #") }, singleLine = true)
                            OutlinedTextField(dexTo, { dexTo = it.filter(Char::isDigit) }, Modifier.weight(1f), label = { Text("To #") }, singleLine = true)
                        }
                    }
                    BinderKind.GROUP -> Unit
                }
                switchRow("Private", "Friends can't see this folder or its cards on your shared shelf.", private) { private = it }
            }
        },
        confirmButton = {
            ToonButton(
                onClick = {
                    val r = rule.copy(minValue = minText.replace(',', '.').toDoubleOrNull(), maxValue = maxText.replace(',', '.').toDoubleOrNull())
                    val from = dexFrom.toIntOrNull()?.coerceIn(1, 2000) ?: 1
                    val base = folder ?: Binder(name = name)
                    onSave(
                        base.copy(
                            name = name.trim(), color = color, kind = kind, icon = icon,
                            parentId = if (kind == BinderKind.GROUP) null else parent,
                            rule = when (kind) {
                                BinderKind.SMART -> r.encode()
                                BinderKind.DECK -> deck.copy(game = deckGame).encode()
                                BinderKind.POKEDEX -> PokedexFolder(from, (dexTo.toIntOrNull() ?: from).coerceAtLeast(from)).encode()
                                else -> null
                            },
                            columns = layout.first, rows = layout.second,
                            trackProgress = trackProgress, trackVariants = trackVariants, pageCount = pageCount,
                            skipFirstPage = skipFirst, isPrivate = private,
                        )
                    )
                },
                enabled = name.isNotBlank(), small = true,
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** A smart folder's rules; any left blank match everything. */
@Composable
private fun SmartRuleFields(
    rule: SmartRule, onRule: (SmartRule) -> Unit,
    minText: String, onMin: (String) -> Unit, maxText: String, onMax: (String) -> Unit,
) {
    Text("Rules", style = MaterialTheme.typography.titleSmall)
    Text(
        "Leave a rule empty to match everything. Text matches anywhere, so \"char\" finds Charizard.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ToonChip(selected = rule.game == null, onClick = { onRule(rule.copy(game = null)) }, label = "Any game")
        CardGame.entries.forEach { g -> ToonChip(selected = rule.game == g, onClick = { onRule(rule.copy(game = g)) }, label = g.label) }
    }
    OutlinedTextField(
        rule.name, { onRule(rule.copy(name = it)) }, label = { Text("Name or player has") }, singleLine = true,
        supportingText = { Text("Part of a name works (\"scrag\"). Several? Split them with commas: Scraggy, Scrafty") },
    )
    SmartNameHelp(rule.game, rule.name) { onRule(rule.copy(name = it)) }
    OutlinedTextField(rule.set, { onRule(rule.copy(set = it)) }, label = { Text("Set name or code has") }, singleLine = true)
    OutlinedTextField(rule.rarity, { onRule(rule.copy(rarity = it)) }, label = { Text("Rarity has") }, singleLine = true)
    OutlinedTextField(rule.language, { onRule(rule.copy(language = it)) }, label = { Text("Language") }, singleLine = true, placeholder = { Text("e.g. Japanese") })
    Text("Finish", style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ToonChip(selected = rule.finish == null, onClick = { onRule(rule.copy(finish = null)) }, label = "Any")
        CardFinish.entries.forEach { f -> ToonChip(selected = rule.finish == f, onClick = { onRule(rule.copy(finish = f)) }, label = f.label) }
    }
    Text("Graded", style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(null to "Either", true to "Graded only", false to "Raw only").forEach { (v, l) ->
            ToonChip(selected = rule.graded == v, onClick = { onRule(rule.copy(graded = v)) }, label = l)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            minText, onMin, Modifier.weight(1f), label = { Text("Worth over $") }, singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
        )
        OutlinedTextField(
            maxText, onMax, Modifier.weight(1f), label = { Text("Under $") }, singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Wishlist cards instead of owned", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        androidx.compose.material3.Switch(checked = rule.wishlist, onCheckedChange = { onRule(rule.copy(wishlist = it)) })
    }
    if (!rule.wishlist) Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Show cards I don't have yet", style = MaterialTheme.typography.bodyMedium)
            Text(
                when {
                    rule.names.isEmpty() -> "Greyed out, from the card database. Fill in a name to use this."
                    rule.game == null -> "Greyed out, looked up in the card databases for your games."
                    rule.game.hasDatabase -> "Greyed out, looked up in the ${rule.game.label} card database."
                    else -> "${rule.game.label} has no card database, so this only shows cards you've added."
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        androidx.compose.material3.Switch(checked = rule.showMissing, onCheckedChange = { onRule(rule.copy(showMissing = it)) })
    }
}

/** On a friend's collection: what you could trade with them. */
@Composable
private fun MatchesCard(m: TradeMatches, owner: String?, onOpenCard: (Long) -> Unit) {
    val who = owner ?: "They"
    ToonCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Trade matches", style = MaterialTheme.typography.titleMedium)
            if (m.theyHaveYouWant.isNotEmpty()) {
                Text("$who ${if (owner == null) "have" else "has"} ${m.theyHaveYouWant.size} up for trade from your wishlist", style = MaterialTheme.typography.titleSmall)
                m.theyHaveYouWant.forEach { c -> CardRow(c, onClick = { onOpenCard(c.id) }) }
            }
            if (m.youHaveTheyWant.isNotEmpty()) {
                Text("You have ${m.youHaveTheyWant.size} up for trade that ${if (owner == null) "they want" else "$owner wants"}", style = MaterialTheme.typography.titleSmall)
                m.youHaveTheyWant.forEach { c -> CardRow(c, onClick = {}) }
            }
        }
    }
}

/** A quick action on the Collection overview: icon and label in a rounded tile. */
@Composable
private fun QuickAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    ToonCard(onClick = onClick) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** A titled row that scrolls sideways, with "View all" on the right. */
@Composable
private fun Shelf(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onViewAll: () -> Unit,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            TextButton(onClick = onViewAll) { Text("View all ›") }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

/** A card in a sideways row: the picture, its name and its value (or a [caption]). */
@Composable
private fun CardThumb(card: Card, caption: String? = null, captionColor: Color? = null, onClick: () -> Unit) {
    Column(Modifier.width(118.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)) {
        Box {
            CardImage(card, Modifier.fillMaxWidth(), corner = 10)
            if (card.quantity > 1) Tag("×${card.quantity}", MaterialTheme.colorScheme.tertiaryContainer, Modifier.align(Alignment.TopEnd).padding(4.dp))
            if (card.isGraded) Tag("${card.grader?.label} ${card.grade}", MaterialTheme.colorScheme.secondaryContainer, Modifier.align(Alignment.BottomStart).padding(4.dp))
        }
        Text(card.name, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            caption ?: formatMoney(card.unitValue),
            style = MaterialTheme.typography.labelSmall.merge(TabularNums),
            color = captionColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
