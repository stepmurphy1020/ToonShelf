package com.splishsplash.toonshelf.ui.collection

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import com.splishsplash.toonshelf.ui.components.BackBar
import com.splishsplash.toonshelf.ui.components.ThemedScaffold as Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.collection.CardResult
import com.splishsplash.toonshelf.collection.GridScan
import com.splishsplash.toonshelf.collection.PendingScan
import com.splishsplash.toonshelf.collection.ScanGuess
import com.splishsplash.toonshelf.collection.ScanLine
import com.splishsplash.toonshelf.collection.ScanReader
import com.splishsplash.toonshelf.collection.lookupPsa
import com.splishsplash.toonshelf.collection.toCard
import com.splishsplash.toonshelf.data.Binder
import com.splishsplash.toonshelf.data.BinderKind
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.Grader
import com.splishsplash.toonshelf.data.formatMoney
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonChip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.concurrent.Executors

/**
 * Point the camera at a card: the text on it (name, number, set code, PSA cert) is read on the
 * phone and looked up. Tap the right printing to add it; afterwards you land back here for the next card.
 * Cards can go straight into a chosen binder (Quick add skips the form), and Grid mode reads a whole
 * table or binder page from one photo.
 */
class ScanViewModel(private val c: AppContainer, startBinder: Long? = null) : ViewModel() {
    sealed interface Phase {
        data object Looking : Phase
        data class Searching(val label: String) : Phase
        data class Results(val guess: ScanGuess.DatabaseCard, val results: List<CardResult>) : Phase
        data class Problem(val message: String, val draft: Card? = null, val query: PendingScan.Query? = null) : Phase
    }

    private val _phase = MutableStateFlow<Phase>(Phase.Looking)
    val phase: StateFlow<Phase> = _phase.asStateFlow()

    private val prefs = c.appContext.getSharedPreferences("cards", 0)
    val games: List<CardGame> get() = c.prefs.gamesShown()
    private val _hint = MutableStateFlow(prefs.getString("scanHint", null)?.let { CardGame.fromName(it) })
    /** The game picked on screen; null = work it out from the card. */
    val hint: StateFlow<CardGame?> = _hint.asStateFlow()
    fun setHint(g: CardGame?) {
        _hint.value = g
        prefs.edit().putString("scanHint", g?.name).apply()
        rescan()
    }

    // ---------------------------------------------------------------- where scanned cards go
    val binders: StateFlow<List<Binder>> = c.cards.binders.map { all -> all.filter { it.kind == BinderKind.BINDER } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val _target = MutableStateFlow(startBinder ?: prefs.getLong("scanBinder", -1L).takeIf { it > 0 })
    /** The binder scanned cards go into; null = no binder. */
    val target: StateFlow<Long?> = _target.asStateFlow()
    fun setTarget(id: Long?) { _target.value = id; prefs.edit().putLong("scanBinder", id ?: -1L).apply() }
    fun newTarget(name: String) = viewModelScope.launch { setTarget(c.cards.addFolder(Binder(name = name, color = (0..7).random()))) }

    private val _quick = MutableStateFlow(prefs.getBoolean("scanQuick", false))
    /** Quick add: tapping a match adds it straight away instead of opening the form. */
    val quick: StateFlow<Boolean> = _quick.asStateFlow()
    fun setQuick(on: Boolean) { _quick.value = on; prefs.edit().putBoolean("scanQuick", on).apply() }

    /** Cards added since this screen opened, newest first. */
    private val sessionStart = System.currentTimeMillis()
    val tray: StateFlow<List<Card>> = c.cards.cards.map { all -> all.filter { it.addedAt >= sessionStart }.sortedByDescending { it.addedAt } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun remove(card: Card) = viewModelScope.launch { c.cards.delete(card) }

    /** A short message to show (added, failed); cleared once shown. */
    val notice = MutableStateFlow<String?>(null)

    private var lastKey: String? = null
    private var resumeAt = 0L

    // ---------------------------------------------------------------- one card at a time
    /** Called for each analysed frame (on the analysis thread); acts once the same thing is read twice in a row. */
    fun onFrame(lines: List<ScanLine>) {
        if (_grid.value || _phase.value != Phase.Looking || System.currentTimeMillis() < resumeAt) return
        val guess = ScanReader.read(lines, _hint.value) ?: run { lastKey = null; return }
        val key = when (guess) {
            is ScanGuess.PsaSlab -> "psa:" + guess.cert
            is ScanGuess.DatabaseCard -> "${guess.game}:${guess.query}:${guess.number}"
            is ScanGuess.Manual -> "m:${guess.name}:${guess.year}"
        }
        if (key != lastKey) { lastKey = key; return }
        lastKey = null
        act(guess)
    }

    private suspend fun lookUp(guess: ScanGuess.DatabaseCard): List<CardResult> {
        if (guess.japanese) {
            val first = c.cards.searchJapanese(ScanReader.query(guess))
            val list = if (first.isEmpty() && guess.number != null) c.cards.searchJapanese(guess.query) else first
            return ScanReader.rank(guess, list)
        }
        val first = c.cards.search(guess.game, ScanReader.query(guess))
        val list = if (first.isEmpty() && ScanReader.query(guess) != guess.query) c.cards.search(guess.game, guess.query) else first
        return ScanReader.rank(guess, list)
    }

    private fun act(guess: ScanGuess) {
        when (guess) {
            is ScanGuess.DatabaseCard -> {
                _phase.value = Phase.Searching("Looking up ${guess.query}…")
                viewModelScope.launch {
                    val r = runCatching { lookUp(guess) }
                    _phase.value = r.fold(
                        { list ->
                            if (list.isEmpty()) Phase.Problem(
                                "Couldn't find \"${guess.query}\"" + (if (guess.japanese) " in Japanese ${guess.game.label} cards." else " in ${guess.game.label}."),
                                query = PendingScan.Query(guess.game, guess.query, guess.japanese),
                            )
                            else Phase.Results(guess, list.take(30))
                        },
                        { e -> Phase.Problem(if (e is IOException) com.splishsplash.toonshelf.online.Http.explain(e) else "Lookup failed.", query = PendingScan.Query(guess.game, guess.query, guess.japanese)) },
                    )
                }
            }
            is ScanGuess.PsaSlab -> {
                val draft = Card(game = _hint.value ?: CardGame.OTHER, name = "", grader = Grader.PSA, grade = guess.gradeHint?.let { Regex("\\d{1,2}(\\.5)?").find(it)?.value }, certNumber = guess.cert)
                if (c.prefs.psaToken.value.isNullOrBlank()) {
                    _phase.value = Phase.Problem("PSA slab, cert ${guess.cert}. Add a PSA API token in Settings › Collection to fill it in automatically.", draft = draft)
                    return
                }
                _phase.value = Phase.Searching("Looking up PSA cert ${guess.cert}…")
                viewModelScope.launch {
                    val r = runCatching { c.lookupPsa(guess.cert) }
                    r.onSuccess { found ->
                        if (found == null) _phase.value = Phase.Problem("PSA has no cert ${guess.cert}. It may have been misread.", draft = draft)
                        else openDraft(found.toCard())
                    }.onFailure { e -> _phase.value = Phase.Problem(e.message ?: "Couldn't reach PSA.", draft = draft) }
                }
            }
            is ScanGuess.Manual -> {
                val game = _hint.value?.takeIf { !it.hasDatabase } ?: CardGame.SPORTS
                openDraft(
                    Card(
                        game = game, name = guess.name.orEmpty(), year = guess.year, setName = guess.brand, number = guess.number,
                        subject = if (game == CardGame.SPORTS) guess.name else null,
                    )
                )
            }
        }
    }

    // ---------------------------------------------------------------- AI photo (Gemini)
    val geminiKey: StateFlow<String?> = c.prefs.geminiKey

    /** A photo of the card for Gemini: it names the card, then the usual lookup runs. */
    fun aiIdentify(jpeg: ByteArray) {
        val key = geminiKey.value ?: return
        _phase.value = Phase.Searching("Asking Gemini…")
        viewModelScope.launch {
            val r = runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.splishsplash.toonshelf.collection.AiScan.ask(jpeg, com.splishsplash.toonshelf.collection.AiScan.CARD_PROMPT, key) }
            }
            r.onSuccess { text ->
                val guess = text?.let { com.splishsplash.toonshelf.collection.AiScan.parseCard(it, _hint.value) }
                if (guess == null) _phase.value = Phase.Problem("Gemini couldn't tell which card that is. Try again with the whole card in frame.")
                else act(guess)
            }.onFailure { e ->
                _phase.value = Phase.Problem(
                    if (e is com.splishsplash.toonshelf.collection.AiScan.KeyException) "Gemini didn't accept your key. Check it in Settings › AI photo scan."
                    else e.message ?: "Couldn't reach Gemini."
                )
            }
        }
    }
    fun aiFailed(text: String) { _phase.value = Phase.Problem(text) }

    /** Bumped when the Add card screen should open (it reads what was offered). */
    val opened = MutableStateFlow(0)

    fun pick(r: CardResult) {
        if (_quick.value) {
            viewModelScope.launch {
                c.cards.add(r.toCard(r.finishes.first()).copy(binderId = _target.value))
                notice.value = "Added ${r.name}" + (binders.value.firstOrNull { it.id == _target.value }?.let { " to ${it.name}" } ?: "")
            }
            pause()
        } else { c.cards.offerScan(PendingScan.Pick(r)); pause(); opened.value++ }
    }
    fun openDraft(card: Card) { c.cards.offerScan(PendingScan.Draft(card)); pause(); opened.value++ }
    fun openSearch(q: PendingScan.Query) { c.cards.offerScan(q); pause(); opened.value++ }

    private fun pause() { _phase.value = Phase.Looking; resumeAt = System.currentTimeMillis() + 1_500 }
    fun rescan() { lastKey = null; _phase.value = Phase.Looking; resumeAt = System.currentTimeMillis() + 400 }

    // ---------------------------------------------------------------- grid: many cards, one photo
    private val _grid = MutableStateFlow(prefs.getBoolean("scanGrid", false))
    val grid: StateFlow<Boolean> = _grid.asStateFlow()
    fun setGrid(on: Boolean) { _grid.value = on; prefs.edit().putBoolean("scanGrid", on).apply(); gridAgain(); rescan() }

    private val _layout = MutableStateFlow(prefs.getInt("scanLayout", 1).coerceIn(0, GridScan.LAYOUTS.lastIndex))
    /** Index into [GridScan.LAYOUTS]. */
    val layout: StateFlow<Int> = _layout.asStateFlow()
    fun setLayout(i: Int) { _layout.value = i; prefs.edit().putInt("scanLayout", i).apply() }

    /** One cell of a grid photo: the matches found for it and which one is picked (null = skip it). */
    data class Cell(val label: String?, val results: List<CardResult>, val chosen: Int?, val note: String? = null) {
        val pick get() = chosen?.let { results.getOrNull(it) }
    }
    sealed interface GridPhase {
        data object Aim : GridPhase
        data class Reading(val done: Int, val total: Int) : GridPhase
        data class Review(val rows: Int, val cols: Int, val cells: List<Cell>) : GridPhase
    }
    private val _gridPhase = MutableStateFlow<GridPhase>(GridPhase.Aim)
    val gridPhase: StateFlow<GridPhase> = _gridPhase.asStateFlow()

    fun gridAgain() { _gridPhase.value = GridPhase.Aim }
    fun gridFailed(message: String) { notice.value = message; _gridPhase.value = GridPhase.Aim }

    /** The photo's text, placed on the guide frame: read each cell and look the cards up one by one. */
    fun readGrid(lines: List<GridScan.Line>) {
        val (rows, cols) = GridScan.LAYOUTS[_layout.value]
        val guesses = GridScan.guesses(lines, rows, cols, _hint.value)
        val total = guesses.count { it is ScanGuess.DatabaseCard }
        if (guesses.all { it == null }) { gridFailed("Couldn't read any cards. Fill the frame, keep it flat, and try the light."); return }
        _gridPhase.value = GridPhase.Reading(0, total)
        viewModelScope.launch {
            var done = 0
            val cells = guesses.map { g ->
                when (g) {
                    null -> Cell(null, emptyList(), null, "Nothing read")
                    is ScanGuess.DatabaseCard -> {
                        val r = runCatching { lookUp(g) }
                        done++
                        _gridPhase.value = GridPhase.Reading(done, total)
                        r.fold(
                            { list -> Cell(g.query, list.take(12), if (list.isEmpty()) null else 0, if (list.isEmpty()) "No match for \"${g.query}\"" else null) },
                            { e -> Cell(g.query, emptyList(), null, if (e is IOException) "Lookup failed" else "Lookup failed") },
                        )
                    }
                    is ScanGuess.PsaSlab -> Cell("PSA ${g.cert}", emptyList(), null, "Slab: scan it on its own")
                    is ScanGuess.Manual -> Cell(g.name, emptyList(), null, "Add by hand")
                }
            }
            _gridPhase.value = GridPhase.Review(rows, cols, cells)
        }
    }

    fun choose(cell: Int, pick: Int?) {
        val p = _gridPhase.value as? GridPhase.Review ?: return
        _gridPhase.value = p.copy(cells = p.cells.mapIndexed { i, c -> if (i == cell) c.copy(chosen = pick) else c })
    }

    /** Adds every picked card (owned, or wanted) into the target binder. */
    fun addGrid(wanted: Boolean) {
        val p = _gridPhase.value as? GridPhase.Review ?: return
        val picks = p.cells.mapNotNull { it.pick }
        if (picks.isEmpty()) return
        viewModelScope.launch {
            picks.forEach { r -> c.cards.add(r.toCard(r.finishes.first()).copy(binderId = _target.value, wishlist = wanted)) }
            notice.value = "Added ${picks.size} card${if (picks.size == 1) "" else "s"}" + if (wanted) " to your wishlist" else ""
            _gridPhase.value = GridPhase.Aim
        }
    }
}

@Composable
fun ScanScreen(vm: ScanViewModel, onBack: () -> Unit, onOpenAdd: (binder: Long?) -> Unit, onSettings: () -> Unit = {}) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var asked by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok; asked = true }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }

    val opened by vm.opened.collectAsStateWithLifecycle()
    val target by vm.target.collectAsStateWithLifecycle()
    var seen by remember { mutableStateOf(opened) }
    LaunchedEffect(opened) { if (opened != seen) { seen = opened; onOpenAdd(target) } }
    val notice by vm.notice.collectAsStateWithLifecycle()
    LaunchedEffect(notice) { notice?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show(); vm.notice.value = null } }
    val grid by vm.grid.collectAsStateWithLifecycle()
    val gridPhase by vm.gridPhase.collectAsStateWithLifecycle()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val capture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build() }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackBar(if (grid) "Scan a grid of cards" else "Scan a card", onBack) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (!granted) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ToonShelf needs the camera to read cards. Pictures aren't saved or sent anywhere; only the text it reads is looked up.")
                    if (asked) ToonButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                    }) { Text("Open app settings") }
                    else ToonButton(onClick = { ask.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
                }
                return@Column
            }
            ScanOptions(vm)
            val (rows, cols) = GridScan.LAYOUTS[layout]
            val review = gridPhase as? ScanViewModel.GridPhase.Review
            if (grid && review != null) {
                GridReview(vm, review, Modifier.weight(1f))
            } else Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).onSizeChanged { boxSize = it }) {
                CameraPreview(vm, capture, Modifier.fillMaxSize())
                if (grid) GridGuide(rows, cols, Modifier.fillMaxSize())
                // Frame guide: a card-shaped outline to aim with.
                else Box(
                    Modifier.align(Alignment.Center).fillMaxWidth(0.72f).aspectRatio(63f / 88f)
                        .border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(12.dp)),
                )
                (gridPhase as? ScanViewModel.GridPhase.Reading)?.let { r ->
                    Surface(color = Color.Black.copy(alpha = 0.6f), contentColor = Color.White, shape = RoundedCornerShape(12.dp), modifier = Modifier.align(Alignment.Center)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.width(22.dp), color = Color.White)
                            Text(if (r.total == 0) "Reading the photo…" else "Looking up ${r.done} of ${r.total}…")
                        }
                    }
                }
            }
            if (grid) {
                if (review == null) GridShutter(vm, capture, boxSize, rows, cols, busy = gridPhase is ScanViewModel.GridPhase.Reading)
            } else ScanPanel(vm, capture, onSettings)
            Tray(vm)
        }
    }
}

/** Game, binder, quick add, and one card / grid. */
@Composable
private fun ScanOptions(vm: ScanViewModel) {
    val hint by vm.hint.collectAsStateWithLifecycle()
    val target by vm.target.collectAsStateWithLifecycle()
    val binders by vm.binders.collectAsStateWithLifecycle()
    val quick by vm.quick.collectAsStateWithLifecycle()
    val grid by vm.grid.collectAsStateWithLifecycle()
    val layout by vm.layout.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { ToonChip(selected = !grid, onClick = { vm.setGrid(false) }, label = "One card") }
            item { ToonChip(selected = grid, onClick = { vm.setGrid(true) }, label = "Grid") }
            if (grid) items(GridScan.LAYOUTS.size) { i ->
                val (r, c) = GridScan.LAYOUTS[i]
                ToonChip(selected = layout == i, onClick = { vm.setLayout(i) }, label = "$r × $c")
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                ToonChip(selected = target != null, onClick = { picking = true }, label = "Into: " + (binders.firstOrNull { it.id == target }?.name ?: "no binder"))
            }
            if (!grid) item { ToonChip(selected = quick, onClick = { vm.setQuick(!quick) }, label = "Quick add") }
            item { ToonChip(selected = hint == null, onClick = { vm.setHint(null) }, label = "Any game") }
            items(vm.games.filter { it != CardGame.OTHER && it != CardGame.FUNKO }) { g -> ToonChip(selected = hint == g, onClick = { vm.setHint(g) }, label = g.label) }
        }
    }
    if (picking) BinderTargetDialog(binders, target, onDismiss = { picking = false }, onNone = { vm.setTarget(null); picking = false }) { id, name ->
        picking = false
        if (id != null) vm.setTarget(id) else if (!name.isNullOrBlank()) vm.newTarget(name)
    }
}

@Composable
private fun BinderTargetDialog(binders: List<Binder>, target: Long?, onDismiss: () -> Unit, onNone: () -> Unit, onPick: (Long?, String?) -> Unit) {
    FolderPickerDialog(
        "Scanned cards go into…", binders, askHave = false, onDismiss = onDismiss,
        onNone = if (target != null) onNone else null,
    ) { id, name, _ -> onPick(id, name) }
}

@Composable
private fun ScanPanel(vm: ScanViewModel, capture: ImageCapture, onSettings: () -> Unit) {
    val phase by vm.phase.collectAsStateWithLifecycle()
    val quick by vm.quick.collectAsStateWithLifecycle()
    val key by vm.geminiKey.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var locked by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (val p = phase) {
            ScanViewModel.Phase.Looking -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Hold the card flat inside the frame, with its name and number in view. Slabs: show the PSA label.",
                    Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // AI photo: Gemini names the card when the text reader can't. Locked until a key is added.
                val off = key.isNullOrBlank()
                ToonButton(
                    onClick = {
                        if (off) locked = true
                        else capture.takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(proxy: ImageProxy) {
                                val bmp = runCatching { upright(proxy) }.getOrNull()
                                proxy.close()
                                if (bmp == null) vm.aiFailed("The photo didn't come through. Try again.") else vm.aiIdentify(jpeg(bmp))
                            }
                            override fun onError(exception: ImageCaptureException) { vm.aiFailed("The camera couldn't take the photo. Try again.") }
                        })
                    },
                    kind = ButtonKind.OUTLINED, small = true, modifier = Modifier.alpha(if (off) 0.45f else 1f),
                ) {
                    if (off) Icon(Icons.Default.Lock, null, Modifier.size(14.dp))
                    Text(" AI photo")
                }
            }
            is ScanViewModel.Phase.Searching -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.width(24.dp)); Text(p.label)
            }
            is ScanViewModel.Phase.Results -> {
                Text(if (quick) "Tap the one you have to add it" else "Tap the one you have", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(p.results, key = { it.sourceId }) { r ->
                        Column(Modifier.width(96.dp).clickable { vm.pick(r) }) {
                            CardImage(r.name, r.game, r.imageUrl, Modifier.fillMaxWidth())
                            Text(r.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOfNotNull(r.setCode ?: r.setName, r.number?.let { "#$it" }).joinToString(" "),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToonButton(onClick = vm::rescan, kind = ButtonKind.OUTLINED, small = true) { Text("Scan again") }
                    TextButton(onClick = { vm.openSearch(PendingScan.Query(p.guess.game, p.guess.query, p.guess.japanese)) }) { Text("None of these") }
                }
            }
            is ScanViewModel.Phase.Problem -> {
                Text(p.message)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToonButton(onClick = vm::rescan, kind = ButtonKind.OUTLINED, small = true) { Text("Scan again") }
                    p.draft?.let { d -> ToonButton(onClick = { vm.openDraft(d) }, small = true) { Text("Enter it by hand") } }
                    p.query?.let { q -> ToonButton(onClick = { vm.openSearch(q) }, small = true) { Text("Search") } }
                }
            }
        }
    }
    if (locked) AiLockedDialog(onDismiss = { locked = false }, onSettings = onSettings)
}

@Composable
private fun AiLockedDialog(onDismiss: () -> Unit, onSettings: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Default.Lock, null) },
    title = { Text("Must connect an AI API") },
    text = { Text("AI photo scan uses Google Gemini to name cards the text reader can't. Add your free Gemini API key in Settings › AI photo scan to turn it on.") },
    confirmButton = { ToonButton(onClick = { onDismiss(); onSettings() }, small = true) { Text("Open Settings") } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
)

/** What's been added since the scanner opened; tap one to take it back out. */
@Composable
private fun Tray(vm: ScanViewModel) {
    val tray by vm.tray.collectAsStateWithLifecycle()
    var removing by remember { mutableStateOf<Card?>(null) }
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (tray.isEmpty()) return@Column
        Text(
            "This session: ${tray.sumOf { it.quantity }} cards · ${formatMoney(tray.filter { !it.wishlist }.sumOf { it.totalValue })}",
            style = MaterialTheme.typography.labelLarge,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(tray, key = { it.id }) { c -> CardImage(c, Modifier.width(44.dp).clickable { removing = c }, corner = 4) }
        }
    }
    removing?.let { c ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Take ${c.name} back out?") },
            text = { Text("It was added during this scan. Removing it deletes it from your collection.") },
            confirmButton = { ToonButton(onClick = { vm.remove(c); removing = null }, small = true) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Keep") } },
        )
    }
}

/** Where the grid's guide frame sits in the preview box: fitted, with the cards' shape. */
private fun frameRect(box: IntSize, rows: Int, cols: Int): androidx.compose.ui.geometry.Rect {
    val aspect = (cols * 63f) / (rows * 88f)
    val w = minOf(box.width * 0.94f, box.height * 0.94f * aspect)
    val h = w / aspect
    val left = (box.width - w) / 2
    val top = (box.height - h) / 2
    return androidx.compose.ui.geometry.Rect(left, top, left + w, top + h)
}

@Composable
private fun GridGuide(rows: Int, cols: Int, modifier: Modifier) {
    Canvas(modifier) {
        val r = frameRect(IntSize(size.width.toInt(), size.height.toInt()), rows, cols)
        val white = Color.White.copy(alpha = 0.85f)
        drawRect(white, r.topLeft, Size(r.width, r.height), style = Stroke(2.dp.toPx()))
        for (i in 1 until cols) { val x = r.left + r.width * i / cols; drawLine(white.copy(alpha = 0.6f), Offset(x, r.top), Offset(x, r.bottom), 1.5.dp.toPx()) }
        for (i in 1 until rows) { val y = r.top + r.height * i / rows; drawLine(white.copy(alpha = 0.6f), Offset(r.left, y), Offset(r.right, y), 1.5.dp.toPx()) }
    }
}

/** Takes the photo, reads its text on the phone, and places each line on the guide frame. */
@OptIn(ExperimentalGetImage::class)
@Composable
private fun GridShutter(vm: ScanViewModel, capture: ImageCapture, box: IntSize, rows: Int, cols: Int, busy: Boolean) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Lay the cards out ${rows} rows by ${cols} across (or hold up a binder page), fill the frame, and keep the names readable.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
        )
        ToonButton(onClick = {
            if (busy || box == IntSize.Zero) return@ToonButton
            vm.notice.value = null
            capture.takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(proxy: ImageProxy) {
                    val media = proxy.image
                    if (media == null) { proxy.close(); vm.gridFailed("The photo didn't come through. Try again."); return }
                    val rot = proxy.imageInfo.rotationDegrees
                    val imgW = (if (rot % 180 == 0) proxy.width else proxy.height).toFloat()
                    val imgH = (if (rot % 180 == 0) proxy.height else proxy.width).toFloat()
                    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                    recognizer.process(InputImage.fromMediaImage(media, rot))
                        .addOnSuccessListener { text ->
                            // Photo -> preview (the preview fills its box, cropping the photo's edges) -> guide frame.
                            val scale = maxOf(box.width / imgW, box.height / imgH)
                            val dx = (imgW * scale - box.width) / 2
                            val dy = (imgH * scale - box.height) / 2
                            val f = frameRect(box, rows, cols)
                            val lines = text.textBlocks.flatMap { it.lines }.mapNotNull { l ->
                                val b = l.boundingBox ?: return@mapNotNull null
                                fun fx(x: Int) = ((x * scale - dx) - f.left) / f.width
                                fun fy(y: Int) = ((y * scale - dy) - f.top) / f.height
                                GridScan.Line(l.text, fx(b.left), fy(b.top), fx(b.right), fy(b.bottom))
                            }
                            vm.readGrid(lines)
                        }
                        .addOnFailureListener { vm.gridFailed("Couldn't read the photo. Try again.") }
                        .addOnCompleteListener { proxy.close(); recognizer.close() }
                }
                override fun onError(exception: ImageCaptureException) { vm.gridFailed("The camera couldn't take the photo. Try again.") }
            })
        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Reading…" else "Take photo") }
    }
}

/** The grid photo's matches, cell by cell: tap a cell to pick another printing or skip it. */
@Composable
private fun GridReview(vm: ScanViewModel, p: ScanViewModel.GridPhase.Review, modifier: Modifier) {
    var open by remember { mutableStateOf<Int?>(null) }
    val picked = p.cells.count { it.pick != null }
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$picked of ${p.cells.size} found. Tap a card to change it or leave it out.", style = MaterialTheme.typography.titleSmall)
        LazyVerticalGrid(
            GridCells.Fixed(p.cols), Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(p.cells.size) { i ->
                val cell = p.cells[i]
                val r = cell.pick
                Column(Modifier.fillMaxWidth().clickable(enabled = cell.results.isNotEmpty()) { open = i }) {
                    if (r != null) CardImage(r.name, r.game, r.imageUrl, Modifier.fillMaxWidth())
                    else Box(
                        Modifier.fillMaxWidth().aspectRatio(63f / 88f).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (cell.results.isNotEmpty()) "Left out" else cell.note ?: "Nothing read",
                            Modifier.padding(6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(r?.name ?: cell.label.orEmpty(), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (r != null) Text(
                        listOfNotNull(r.setCode ?: r.setName, r.number?.let { "#$it" }).joinToString(" "),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToonButton(onClick = { vm.addGrid(wanted = false) }, enabled = picked > 0, modifier = Modifier.weight(1f)) { Text("Add $picked") }
            ToonButton(onClick = { vm.addGrid(wanted = true) }, enabled = picked > 0, kind = ButtonKind.OUTLINED) { Text("Want them") }
            ToonButton(onClick = vm::gridAgain, kind = ButtonKind.OUTLINED) { Text("Retake") }
        }
    }
    open?.let { i ->
        val cell = p.cells[i]
        AlertDialog(
            onDismissRequest = { open = null },
            title = { Text(cell.label ?: "Pick the card") },
            text = {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(cell.results.size) { j ->
                        val r = cell.results[j]
                        Column(Modifier.width(96.dp).clickable { vm.choose(i, j); open = null }) {
                            Box {
                                CardImage(r.name, r.game, r.imageUrl, Modifier.fillMaxWidth())
                                if (cell.chosen == j) Box(Modifier.matchParentSize().border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)))
                            }
                            Text(r.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOfNotNull(r.setCode ?: r.setName, r.number?.let { "#$it" }).joinToString(" "), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { vm.choose(i, null); open = null }) { Text("Leave it out") } },
            dismissButton = { TextButton(onClick = { open = null }) { Text("Close") } },
        )
    }
}

/** Camera preview plus a text-reading analyser, about three frames a second, and the still-photo capture. Stops when the screen is left. */
@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraPreview(vm: ScanViewModel, capture: ImageCapture, modifier: Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context).apply {
        scaleType = PreviewView.ScaleType.FILL_CENTER
        // Drawn as part of the page (TextureView), so it moves with the page when you come back to it,
        // instead of a SurfaceView that can stay put and cover the chips and text.
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
    } }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torch by remember { mutableStateOf(false) }

    DisposableEffect(owner) {
        val executor = Executors.newSingleThreadExecutor()
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val future = ProcessCameraProvider.getInstance(context)
        var last = 0L
        var provider: ProcessCameraProvider? = null
        future.addListener({
            val p = future.get().also { provider = it }
            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(executor) { proxy ->
                val media = proxy.image
                val now = System.currentTimeMillis()
                if (media == null || now - last < 350 || vm.grid.value) { proxy.close(); return@setAnalyzer }
                last = now
                val image = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                recognizer.process(image)
                    .addOnSuccessListener { text ->
                        val raw = text.textBlocks.flatMap { b -> b.lines }.mapNotNull { l -> l.boundingBox?.let { box -> l.text to box } }
                        if (raw.isEmpty()) return@addOnSuccessListener
                        // Positions relative to the text's own extent, so they're roughly card-relative.
                        val top = raw.minOf { it.second.top }.toFloat()
                        val span = (raw.maxOf { it.second.bottom } - top).coerceAtLeast(1f)
                        vm.onFrame(raw.map { (t, box) -> ScanLine(t, (box.top - top) / span, box.height() / span) })
                    }
                    .addOnCompleteListener { proxy.close() }
            }
            runCatching {
                p.unbindAll()
                camera = p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis, capture)
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            provider?.unbindAll()
            recognizer.close()
            executor.shutdown()
        }
    }

    Box(modifier.background(Color.Black, RoundedCornerShape(16.dp))) {
        AndroidView({ previewView }, Modifier.fillMaxSize())
        if (camera?.cameraInfo?.hasFlashUnit() == true) Surface(
            onClick = { torch = !torch; camera?.cameraControl?.enableTorch(torch) },
            color = Color.Black.copy(alpha = 0.55f), contentColor = Color.White, shape = RoundedCornerShape(50),
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
        ) { Text(if (torch) "Light on" else "Light", Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium) }
    }
}
