package com.splishsplash.toonshelf.ui.collection

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.collection.CardDraft
import com.splishsplash.toonshelf.collection.CardResult
import com.splishsplash.toonshelf.collection.DexImport
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.online.Http
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Import from a public Dex profile: the collection page is opened in a hidden-ish web view, scrolled
 * to the end while every card link is noted, then the cards are looked up and previewed.
 */
private const val STALL_STEPS = 20

class DexImportViewModel(private val c: AppContainer) : ViewModel() {
    sealed interface Phase {
        data object Enter : Phase
        /** [stage] says what's being read: the collection, the folder list, or one folder. */
        data class Reading(val name: String, val found: Int, val stage: String = "your collection") : Phase
        data class Resolving(val done: Int, val total: Int) : Phase
        data class Preview(
            val name: String, val drafts: List<CardDraft>, val copies: Int, val matched: Int, val skipped: Int, val entryIds: List<String>,
            val decks: List<Pair<String, List<com.splishsplash.toonshelf.collection.DeckCard>>> = emptyList(),
            /** Cards imported on an earlier run that now belong in a folder's binder: Dex card id to folder. */
            val moves: List<Pair<String, String>> = emptyList(),
            /** Wanted cards here that you now own on Dex: they become owned. */
            val got: List<Pair<com.splishsplash.toonshelf.data.Card, CardDraft>> = emptyList(),
            /** Wanted cards left out because they're already here. */
            val alreadyHave: Int = 0,
        ) : Phase
        data class Problem(val message: String) : Phase
    }

    private val prefs = c.appContext.getSharedPreferences("cards", 0)
    val savedProfile: String = prefs.getString("dexProfile", null).orEmpty()
    private val _phase = MutableStateFlow<Phase>(Phase.Enter)
    val phase: StateFlow<Phase> = _phase.asStateFlow()

    /** What the web view should show and which script to run there. [seq] changes on every new page. */
    enum class Kind { COLLECTION, FOLDER_LIST, FOLDER }
    data class Target(val url: String, val kind: Kind, val seq: Int, val folder: String? = null)
    private val _target = MutableStateFlow<Target?>(null)
    val target: StateFlow<Target?> = _target.asStateFlow()
    private var seq = 0
    private var collectionTiles: List<DexImport.Tile> = emptyList()
    private var folderQueue: ArrayDeque<Pair<String, String>> = ArrayDeque()
    private val folderTypes = HashMap<String, String?>()
    private var folderCount = 0
    private val folderTiles = ArrayList<Triple<String, String?, List<DexImport.Tile>>>()
    private var lastFolders: DexImport.FolderList? = null

    private fun go(url: String, kind: Kind, folder: String? = null) {
        steps = 0; stableAtEnd = 0; lastCount = -1; stalled = 0; lastTiles = emptyList()
        _target.value = Target(url, kind, ++seq, folder)
    }

    private var steps = 0
    private var stableAtEnd = 0
    private var lastCount = -1
    /** Steps in a row with no new cards. Dex's list can keep scrolling past its last card, so this ends the read too. */
    private var stalled = 0
    private var lastTiles: List<DexImport.Tile> = emptyList()

    fun start(input: String) {
        val name = DexImport.profileName(input) ?: run { _phase.value = Phase.Problem("Paste your Dex profile link, like dextcg.com/users/YourName, or just the name."); return }
        prefs.edit().putString("dexProfile", input.trim()).apply()
        collectionTiles = emptyList(); folderQueue = ArrayDeque(); folderTiles.clear(); folderCount = 0; lastFolders = null; folderTypes.clear()
        _phase.value = Phase.Reading(name, 0)
        go(DexImport.collectionUrl(name), Kind.COLLECTION)
    }

    fun reset() { _phase.value = Phase.Enter; _target.value = null }

    /** "Use the cards found so far": stops reading and moves on to the preview. */
    fun finishNow() {
        val reading = _phase.value as? Phase.Reading ?: return
        when (_target.value?.kind) {
            Kind.COLLECTION -> if (lastTiles.isNotEmpty()) { collectionTiles = lastTiles; finishAll(reading.name) }
            Kind.FOLDER -> { if (lastTiles.isNotEmpty()) folderTiles += Triple(_target.value?.folder.orEmpty(), folderTypes[_target.value?.folder.orEmpty()], lastTiles); finishAll(reading.name) }
            else -> finishAll(reading.name)
        }
    }

    /** The folder list page's report. Returns true while more steps are wanted. */
    fun onFolders(json: String?): Boolean {
        val reading = _phase.value as? Phase.Reading ?: return false
        steps++
        val list = json?.let { runCatching { DexImport.parseFolders(it) }.getOrNull() }
        if (list != null) lastFolders = list
        val n = list?.folders?.size ?: -1
        stalled = if (n == lastCount) stalled + 1 else 0
        lastCount = n
        val done = list?.empty == true || (n > 0 && stalled >= 6) || (n <= 0 && steps >= 14) || steps >= 200
        if (!done) return true
        folderQueue = ArrayDeque(lastFolders?.folders.orEmpty())
        folderCount = folderQueue.size
        nextFolder(reading)
        return false
    }

    private fun nextFolder(reading: Phase.Reading) {
        val next = folderQueue.removeFirstOrNull()
        if (next == null) { finishAll(reading.name); return }
        val (href, title) = next
        _phase.value = reading.copy(stage = "folder \"$title\" (${folderCount - folderQueue.size} of $folderCount)")
        folderTypes[title] = DexImport.folderType(href)
        go(DexImport.folderUrl(href), Kind.FOLDER, title)
    }

    private fun finishAll(name: String) {
        _target.value = null
        resolve(name, DexImport.planFolders(collectionTiles, folderTiles))
    }

    /** One scroll step's report from the page. Returns true while more steps are wanted. */
    fun onSnapshot(json: String?): Boolean {
        val reading = _phase.value as? Phase.Reading ?: return false
        steps++
        val snap = json?.let { runCatching { DexImport.parseSnapshot(it) }.getOrNull() }
        if (snap == null) return steps < 40
        val target = _target.value ?: return false
        val inFolder = target.kind == Kind.FOLDER
        if (snap.error && !inFolder) { _phase.value = Phase.Problem("Dex couldn't show that collection. Make sure the profile and its collection are set to public in Dex (Dashboard › Edit)."); return false }
        val count = snap.tiles.size
        if (!inFolder) _phase.value = reading.copy(found = count)
        if (count == 0 && (snap.error || steps >= (if (inFolder) 15 else 30))) {
            if (inFolder) { nextFolder(reading); return false }
            _phase.value = Phase.Problem("No cards showed up. Is the collection public and does it have cards?"); return false
        }
        stableAtEnd = if (snap.atEnd && count == lastCount) stableAtEnd + 1 else 0
        stalled = if (count == lastCount) stalled + 1 else 0
        lastCount = count
        lastTiles = snap.tiles
        // Done once the list sits at the bottom with nothing new for a few steps (Dex loads more as you scroll).
        // Done: at the bottom with nothing new for a few steps, or ~15 seconds of scrolling with no new cards.
        val stallLimit = if (inFolder) 10 else STALL_STEPS
        if ((count > 0 && (stableAtEnd >= 4 || stalled >= stallLimit)) || steps >= 3_000) {
            if (inFolder) { folderTiles += Triple(target.folder.orEmpty(), folderTypes[target.folder.orEmpty()], snap.tiles); nextFolder(reading) }
            else {
                // The collection is read; now its folders, which become binders.
                collectionTiles = snap.tiles
                _phase.value = reading.copy(stage = "your folders")
                go(DexImport.folderListUrl(reading.name), Kind.FOLDER_LIST)
            }
            return false
        }
        return true
    }

    private fun seenKey(name: String) = "dexSeen:" + name.lowercase()

    private fun resolve(name: String, plan: DexImport.FolderPlan) = viewModelScope.launch {
        val tiles = plan.tiles
        val deckTiles = plan.decks.flatMap { it.second }
        // Copies imported on an earlier run are left out, so reading the profile again only adds new cards.
        val seen = prefs.getStringSet(seenKey(name), emptySet())!!
        val all = DexImport.group(tiles)
        val fresh = all.mapNotNull { e ->
            val left = e.entryIds.filter { it !in seen }
            if (left.isEmpty()) null else e.copy(quantity = left.size, entryIds = left)
        }
        val skipped = all.sumOf { it.quantity } - fresh.sumOf { it.quantity }
        // Already imported, but in a folder this time: move those cards into the folder's binder.
        val moves = all.filter { e -> e.folder != null && !e.wanted && e.entryIds.any { it in seen } }.map { it.cardId to it.folder!! }
        val ids = (fresh.filter { !it.japanese }.map { it.cardId } + deckTiles.map { it.cardId }.filter { !it.startsWith("jpn_") }).distinct()
        val total = ids.size + 1
        _phase.value = Phase.Resolving(0, total)

        val found = HashMap<String, CardResult>()
        var done = 0
        for (chunk in ids.chunked(25)) {
            runCatching { c.cards.lookupIds(CardGame.POKEMON, chunk) }.onSuccess { found.putAll(it) }
            done += chunk.size
            _phase.value = Phase.Resolving(done, total + (fresh.size - found.size))
        }
        // Anything the Pokémon database didn't return (Japanese cards, or it was down) is named from Dex's card page.
        val missing = (fresh.map { it.cardId } + deckTiles.map { it.cardId }).distinct().filter { it !in found }
        val titles = HashMap<String, Pair<String, String?>>()
        val dexPrices = HashMap<String, DexImport.Prices>()
        for ((i, id) in missing.withIndex()) {
            val html = withContext(Dispatchers.IO) { runCatching { Http.fetch("Dex", DexImport.cardPageUrl(id), headers = DexImport.PAGE_HEADERS) }.getOrNull() }
            html?.let(DexImport::parseTitle)?.let { titles[id] = it }
            html?.let(DexImport::parsePrices)?.takeIf { !it.isEmpty }?.let { dexPrices[id] = it }
            _phase.value = Phase.Resolving(done + i + 1, done + missing.size)
            delay(150)
        }
        val now = System.currentTimeMillis()
        // Japanese cards: their price comes off the Dex page read above.
        val priced = DexImport.drafts(fresh, found, titles, binder = "Dex", now = now).map { d ->
            val p = if (d.card.marketPrice == null) DexImport.dexIdOf(d.card)?.let { dexPrices[it] }?.priceFor(d.card.finish) else null
            if (p == null) d else d.copy(card = d.card.copy(marketPrice = p, priceUpdatedAt = now, priceAtAdd = if (d.card.wishlist) null else p))
        }
        val sync = DexImport.sync(priced, c.cards.getAll())
        val drafts = sync.add
        _phase.value = Phase.Preview(
            name, drafts, copies = drafts.sumOf { it.card.quantity } + sync.got.size, matched = fresh.count { it.cardId in found },
            got = sync.got, alreadyHave = sync.alreadyHave,
            skipped = skipped, entryIds = fresh.flatMap { it.entryIds },
            decks = plan.decks.map { (deckName, ts) -> deckName to DexImport.deckCards(ts, found, titles) },
            moves = moves,
        )
    }

    fun import(onDone: (String) -> Unit) = viewModelScope.launch {
        val p = _phase.value as? Phase.Preview ?: return@launch
        val n = c.cards.importDrafts(p.drafts)
        val now = System.currentTimeMillis()
        c.cards.updateMany(p.got.map { (w, d) ->
            w.copy(wishlist = false, quantity = d.card.quantity, finish = d.card.finish, priceAtAdd = d.card.priceAtAdd ?: w.unitValue, addedAt = now)
        })
        val moved = c.cards.moveDexCards(p.moves)
        // Dex decks become deck lists; reading again replaces the list.
        val existing = c.cards.getBinders()
        for ((deckName, list) in p.decks) {
            val rule = com.splishsplash.toonshelf.collection.DeckList(CardGame.POKEMON, list).encode()
            val old = existing.firstOrNull { it.kind == com.splishsplash.toonshelf.data.BinderKind.DECK && it.name.equals(deckName, ignoreCase = true) }
            if (old != null) c.cards.updateBinder(old.copy(rule = rule))
            else c.cards.addFolder(com.splishsplash.toonshelf.data.Binder(name = deckName, kind = com.splishsplash.toonshelf.data.BinderKind.DECK, rule = rule, icon = "bolt"))
        }
        prefs.edit().putStringSet(seenKey(p.name), prefs.getStringSet(seenKey(p.name), emptySet())!! + p.entryIds).apply()
        val binders = p.drafts.mapNotNull { it.binderName }.distinct()
        val deckNote = if (p.decks.isEmpty()) "" else " and ${p.decks.size} deck${if (p.decks.size == 1) "" else "s"}"
        val moveNote = if (moved > 0) " Moved $moved earlier cards into their folder's binder." else ""
        onDone("Imported ${p.copies} cards from Dex into ${if (binders.size == 1) "the \"${binders.single()}\" binder" else "${binders.size} binders"}$deckNote.$moveNote Prices fill in shortly.")
    }
}

@Composable
fun DexImportScreen(vm: DexImportViewModel, onClose: () -> Unit) {
    val phase by vm.phase.collectAsStateWithLifecycle()
    val context = LocalContext.current
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { BackBar("Import from Dex", onClose) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (val p = phase) {
                DexImportViewModel.Phase.Enter, is DexImportViewModel.Phase.Problem -> EnterStep(vm, (p as? DexImportViewModel.Phase.Problem)?.message)
                is DexImportViewModel.Phase.Reading -> ReadingStep(vm, p)
                is DexImportViewModel.Phase.Resolving -> {
                    Text("Looking the cards up…", style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(progress = { if (p.total == 0) 0f else p.done.toFloat() / p.total }, modifier = Modifier.fillMaxWidth())
                    Text("${p.done} of ${p.total}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is DexImportViewModel.Phase.Preview -> PreviewStep(p, onImport = {
                    vm.import { msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show(); onClose() }
                }, onBack = vm::reset)
            }
        }
    }
}

@Composable
private fun EnterStep(vm: DexImportViewModel, problem: String?) {
    var text by rememberSaveable { mutableStateOf(vm.savedProfile) }
    Text(
        "Dex has no free export, but a public profile shows your collection. Paste your profile link and ToonShelf reads " +
            "the cards off that page, then shows you what it found before anything is added.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
        text, { text = it }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text("Dex profile link or name") }, placeholder = { Text("dextcg.com/users/YourName") },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { vm.start(text) }),
        isError = problem != null, supportingText = problem?.let { m -> { Text(m) } },
    )
    ToonButton(onClick = { vm.start(text) }, enabled = text.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Read collection") }
    Text(
        "In Dex, set your profile and collection to public (Dashboard › Edit). Reading again later syncs: only new cards come in, and wanted cards you've since got switch to owned.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Shows the Dex page while it's read, so you can see it scrolling through your cards. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ReadingStep(vm: DexImportViewModel, p: DexImportViewModel.Phase.Reading) {
    val context = LocalContext.current
    val target by vm.target.collectAsStateWithLifecycle()
    var loaded by remember { mutableStateOf(false) }
    val web = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) { loaded = true }
            }
        }
    }
    LaunchedEffect(target?.seq) { target?.let { loaded = false; web.loadUrl(it.url) } }
    LaunchedEffect(loaded, target?.seq) {
        val t = target ?: return@LaunchedEffect
        if (!loaded) return@LaunchedEffect
        delay(2_500) // let the app draw its first cards
        var more = true
        while (more) {
            val result = kotlinx.coroutines.CompletableDeferred<String?>()
            web.evaluateJavascript(if (t.kind == DexImportViewModel.Kind.FOLDER_LIST) DexImport.FOLDERS_SCRIPT else DexImport.STEP_SCRIPT) { result.complete(it) }
            more = if (t.kind == DexImportViewModel.Kind.FOLDER_LIST) vm.onFolders(result.await()) else vm.onSnapshot(result.await())
            delay(700)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(Modifier.height(24.dp))
        Column {
            Text("Reading ${p.stage}…", style = MaterialTheme.typography.titleMedium)
            Text("${p.found} cards in ${p.name}'s collection. Each folder becomes a binder. Big collections take a few minutes.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (p.found > 0) androidx.compose.material3.TextButton(onClick = vm::finishNow) { Text("Skip the rest: continue with ${p.found} cards") }
    AndroidView({ web }, Modifier.fillMaxWidth().height(420.dp).clip(RoundedCornerShape(16.dp)))
}

@Composable
private fun PreviewStep(p: DexImportViewModel.Phase.Preview, onImport: () -> Unit, onBack: () -> Unit) {
    ToonCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (p.copies == 0 && p.decks.isEmpty() && p.moves.isEmpty()) "Nothing new" else "${p.copies} new or changed cards", style = MaterialTheme.typography.titleMedium)
            Text(
                buildString {
                    append("${p.drafts.size} different · ${p.matched} found in the Pokémon database")
                    val byName = p.drafts.size - p.matched
                    if (byName > 0) append(" · $byName named from Dex (Japanese cards, or the database was busy; they're matched again in the background)")
                    if (p.skipped > 0) append(" · ${p.skipped} already imported earlier, skipped")
                    val wanted = p.drafts.filter { it.card.wishlist }.sumOf { it.card.quantity }
                    if (wanted > 0) append(" · $wanted cards your Dex folders list that you don't own yet come in as wanted (greyed out in their binder)")
                    p.decks.forEach { (n, list) -> append(" · deck \"$n\" with ${list.sumOf { it.count }} cards") }
                    if (p.moves.isNotEmpty()) append(" · ${p.moves.size} cards you imported before move into their folder's binder")
                    if (p.got.isNotEmpty()) append(" · ${p.got.size} cards on your wishlist that you now own on Dex switch to owned (no second copy)")
                    if (p.alreadyHave > 0) append(" · ${p.alreadyHave} wanted cards already here, left out")
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToonButton(onClick = onImport, enabled = p.drafts.isNotEmpty() || p.decks.isNotEmpty() || p.moves.isNotEmpty() || p.got.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("Import") }
            }
            androidx.compose.material3.TextButton(onClick = onBack) { Text("Start over") }
        }
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(p.drafts) { d -> CardRow(d.card, onClick = {}) }
    }
}
