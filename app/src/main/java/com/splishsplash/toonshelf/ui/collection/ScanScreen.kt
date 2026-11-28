package com.splishsplash.toonshelf.ui.collection

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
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
import com.splishsplash.toonshelf.collection.PendingScan
import com.splishsplash.toonshelf.collection.ScanGuess
import com.splishsplash.toonshelf.collection.ScanLine
import com.splishsplash.toonshelf.collection.ScanReader
import com.splishsplash.toonshelf.collection.lookupPsa
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.Grader
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonChip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.concurrent.Executors

/**
 * Point the camera at a card: the text on it (name, number, set code, PSA cert) is read on the
 * phone and looked up. Tap the right printing to add it; afterwards you land back here for the next card.
 */
class ScanViewModel(private val c: AppContainer) : ViewModel() {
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

    private var lastKey: String? = null
    private var resumeAt = 0L

    /** Called for each analysed frame (on the analysis thread); acts once the same thing is read twice in a row. */
    fun onFrame(lines: List<ScanLine>) {
        if (_phase.value != Phase.Looking || System.currentTimeMillis() < resumeAt) return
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

    private fun act(guess: ScanGuess) {
        when (guess) {
            is ScanGuess.DatabaseCard -> {
                _phase.value = Phase.Searching("Looking up ${guess.query}…")
                viewModelScope.launch {
                    val r = runCatching {
                        val first = c.cards.search(guess.game, ScanReader.query(guess))
                        val list = if (first.isEmpty() && ScanReader.query(guess) != guess.query) c.cards.search(guess.game, guess.query) else first
                        ScanReader.rank(guess, list)
                    }
                    _phase.value = r.fold(
                        { list ->
                            if (list.isEmpty()) Phase.Problem("Couldn't find \"${guess.query}\" in ${guess.game.label}.", query = PendingScan.Query(guess.game, guess.query))
                            else Phase.Results(guess, list.take(30))
                        },
                        { e -> Phase.Problem(if (e is IOException) com.splishsplash.toonshelf.online.Http.explain(e) else "Lookup failed.", query = PendingScan.Query(guess.game, guess.query)) },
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

    /** Bumped when the Add card screen should open (it reads what was offered). */
    val opened = MutableStateFlow(0)

    fun pick(r: CardResult) { c.cards.offerScan(PendingScan.Pick(r)); pause(); opened.value++ }
    fun openDraft(card: Card) { c.cards.offerScan(PendingScan.Draft(card)); pause(); opened.value++ }
    fun openSearch(q: PendingScan.Query) { c.cards.offerScan(q); pause(); opened.value++ }

    private fun pause() { _phase.value = Phase.Looking; resumeAt = System.currentTimeMillis() + 1_500 }
    fun rescan() { lastKey = null; _phase.value = Phase.Looking; resumeAt = System.currentTimeMillis() + 400 }
}

@Composable
fun ScanScreen(vm: ScanViewModel, onBack: () -> Unit, onOpenAdd: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var asked by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok; asked = true }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }

    val opened by vm.opened.collectAsStateWithLifecycle()
    var seen by remember { mutableStateOf(opened) }
    androidx.compose.runtime.LaunchedEffect(opened) { if (opened != seen) { seen = opened; onOpenAdd() } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackBar("Scan a card", onBack) },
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
            HintChips(vm)
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                CameraPreview(vm, Modifier.fillMaxSize())
                // Frame guide: a card-shaped outline to aim with.
                Box(
                    Modifier.align(Alignment.Center).fillMaxWidth(0.72f).aspectRatio(63f / 88f)
                        .border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(12.dp)),
                )
            }
            ScanPanel(vm)
        }
    }
}

@Composable
private fun HintChips(vm: ScanViewModel) {
    val hint by vm.hint.collectAsStateWithLifecycle()
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { ToonChip(selected = hint == null, onClick = { vm.setHint(null) }, label = "Any") }
        items(vm.games.filter { it != CardGame.OTHER }) { g -> ToonChip(selected = hint == g, onClick = { vm.setHint(g) }, label = g.label) }
    }
}

@Composable
private fun ScanPanel(vm: ScanViewModel) {
    val phase by vm.phase.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (val p = phase) {
            ScanViewModel.Phase.Looking -> Text(
                "Hold the card flat inside the frame, with its name and number in view. Slabs: show the PSA label.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is ScanViewModel.Phase.Searching -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.width(24.dp)); Text(p.label)
            }
            is ScanViewModel.Phase.Results -> {
                Text("Tap the one you have", style = MaterialTheme.typography.titleSmall)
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
                    TextButton(onClick = { vm.openSearch(PendingScan.Query(p.guess.game, p.guess.query)) }) { Text("None of these") }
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
}

/** Camera preview plus a text-reading analyser, about three frames a second. Stops when the screen is left. */
@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraPreview(vm: ScanViewModel, modifier: Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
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
                if (media == null || now - last < 350) { proxy.close(); return@setAnalyzer }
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
                camera = p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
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
