package com.splishsplash.toonshelf.ui.collection

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.collection.Funko
import com.splishsplash.toonshelf.collection.PendingScan
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.ui.components.BackBar
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.Executors
import com.splishsplash.toonshelf.ui.components.ThemedScaffold as Scaffold

/** How the Funko scanner reads a Pop. */
enum class FunkoMode(val label: String) { BARCODE("Barcode"), BOX("Box text"), AI("AI photo") }

class FunkoScanViewModel(private val c: AppContainer) : ViewModel() {
    val geminiKey: StateFlow<String?> = c.prefs.geminiKey
    val busy = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    /** Bumps when a draft is ready for the form. */
    val opened = MutableStateFlow(0)
    @Volatile private var lastCode: String? = null

    private fun open(card: Card) {
        c.cards.offerScan(PendingScan.Draft(card))
        opened.value++
    }

    fun typeItIn() = open(Card(game = CardGame.FUNKO, name = ""))

    /** A barcode seen by the camera: looked up once until you scan something else. */
    fun barcode(code: String) {
        if (busy.value || code == lastCode) return
        lastCode = code
        busy.value = true
        message.value = "Looking up $code…"
        viewModelScope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { Funko.lookupUpc(code) } }
            busy.value = false
            r.onSuccess { g ->
                if (g == null) {
                    message.value = "That barcode isn't in the free lookup. Try Box text or AI photo, or type it in."
                    open(Card(game = CardGame.FUNKO, name = "", sourceId = "upc:$code"))
                } else { message.value = null; open(g.toDraft()) }
            }.onFailure { e -> message.value = (e.message ?: "Couldn't reach the barcode lookup.") + " Switch modes to try that barcode again." }
        }
    }

    fun box(lines: List<Funko.BoxLine>) {
        val g = Funko.readBox(lines)
        if (g == null) { message.value = "Couldn't read a name off the box. Fill the frame with the box front and try again."; return }
        message.value = null
        open(g.toDraft())
    }

    fun ai(jpeg: ByteArray) {
        val key = geminiKey.value ?: return
        busy.value = true
        message.value = "Asking Gemini…"
        viewModelScope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { Funko.identify(jpeg, key) } }
            busy.value = false
            r.onSuccess { g ->
                if (g == null) message.value = "Gemini couldn't tell which Pop that is. Try a clearer, closer photo of the figure."
                else { message.value = null; open(g.toDraft()) }
            }.onFailure { e ->
                message.value = when (e) {
                    is com.splishsplash.toonshelf.collection.AiScan.KeyException -> "Gemini didn't accept your key. Check it in Settings › AI photo scan."
                    is IOException -> e.message ?: "Couldn't reach Gemini."
                    else -> "Couldn't reach Gemini."
                }
            }
        }
    }

    fun failed(text: String) { busy.value = false; message.value = text }
    fun resetBarcode() { lastCode = null }
}

/**
 * Add a Funko Pop: scan its barcode (looked up for free), read the text on its box, or, for a Pop
 * out of its box, photograph it and let Gemini identify it (needs your Gemini key). Each opens
 * the form filled in for you to check. Or type it in.
 */
@Composable
fun FunkoScanScreen(vm: FunkoScanViewModel, onBack: () -> Unit, onOpenAdd: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }
    val key by vm.geminiKey.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val opened by vm.opened.collectAsStateWithLifecycle()
    // Remembered per visit, so coming back from the form doesn't open it again.
    var seen by remember { mutableStateOf(opened) }
    LaunchedEffect(opened) { if (opened != seen) { seen = opened; onOpenAdd() } }
    var mode by remember { mutableStateOf(FunkoMode.BARCODE) }
    var locked by remember { mutableStateOf(false) }
    val capture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { BackBar("Add a Funko Pop", onBack) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FunkoMode.entries.forEach { m ->
                    val off = m == FunkoMode.AI && key.isNullOrBlank()
                    Box(Modifier.alpha(if (off) 0.45f else 1f)) {
                        ToonChip(
                            selected = mode == m,
                            onClick = { if (off) locked = true else { mode = m; vm.resetBarcode(); vm.message.value = null } },
                            label = m.label,
                            leading = if (off) ({ Icon(Icons.Default.Lock, null, Modifier.size(14.dp)) }) else null,
                        )
                    }
                }
            }
            Text(
                when (mode) {
                    FunkoMode.BARCODE -> "Point the camera at the barcode on the box. It's looked up for free (about 100 a day)."
                    FunkoMode.BOX -> "Fill the frame with the front of the box, so the name and number show, then tap Read the box."
                    FunkoMode.AI -> "For a Pop out of its box: get the whole figure in frame, then tap Identify. The photo goes to Google Gemini."
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (granted) FunkoCamera(vm, mode, capture, busy, Modifier.fillMaxWidth().aspectRatio(3f / 4f))
            else Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                Text("ToonShelf needs the camera to scan Pops.", textAlign = TextAlign.Center)
                ToonButton(onClick = { ask.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
            }
            if (mode != FunkoMode.BARCODE) ToonButton(
                onClick = { shoot(context, capture, mode, vm) }, enabled = granted && !busy, modifier = Modifier.fillMaxWidth(),
            ) { Text(if (mode == FunkoMode.BOX) "Read the box" else "Identify") }
            if (busy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(message.orEmpty(), style = MaterialTheme.typography.bodyMedium)
            } else message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            ToonButton(onClick = vm::typeItIn, kind = ButtonKind.OUTLINED, modifier = Modifier.fillMaxWidth()) { Text("Type it in instead") }
        }
    }

    if (locked) AlertDialog(
        onDismissRequest = { locked = false },
        icon = { Icon(Icons.Default.Lock, null) },
        title = { Text("Must connect an AI API") },
        text = { Text("AI photo scan uses Google Gemini to identify Pops out of their box. Add your free Gemini API key in Settings › AI photo scan to turn it on.") },
        confirmButton = { ToonButton(onClick = { locked = false; onSettings() }, small = true) { Text("Open Settings") } },
        dismissButton = { TextButton(onClick = { locked = false }) { Text("Not now") } },
    )
}

/** Takes a still: Box text reads it on the phone; AI photo sends a 1024 px JPEG to Gemini. */
private fun shoot(context: android.content.Context, capture: ImageCapture, mode: FunkoMode, vm: FunkoScanViewModel) {
    vm.busy.value = true
    vm.message.value = if (mode == FunkoMode.BOX) "Reading the box…" else "Taking the photo…"
    capture.takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
        override fun onCaptureSuccess(proxy: ImageProxy) {
            val bitmap = runCatching { upright(proxy) }.getOrNull()
            proxy.close()
            if (bitmap == null) { vm.failed("The photo didn't come through. Try again."); return }
            if (mode == FunkoMode.BOX) {
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                recognizer.process(InputImage.fromBitmap(bitmap, 0))
                    .addOnSuccessListener { text ->
                        vm.busy.value = false
                        vm.box(text.textBlocks.flatMap { it.lines }.map { l -> Funko.BoxLine(l.text, l.boundingBox?.height() ?: 0) })
                    }
                    .addOnFailureListener { vm.failed("Couldn't read the box. Try again.") }
                    .addOnCompleteListener { recognizer.close() }
            } else {
                vm.busy.value = false
                vm.ai(jpeg(bitmap))
            }
        }

        override fun onError(exception: ImageCaptureException) { vm.failed("The camera couldn't take the photo. Try again.") }
    })
}

/** The captured frame, turned the right way up. */
internal fun upright(proxy: ImageProxy): Bitmap {
    val raw = proxy.toBitmap()
    val rot = proxy.imageInfo.rotationDegrees
    return if (rot == 0) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(rot.toFloat()) }, true)
}

/** Longest side 1024 px, JPEG: plenty for Gemini, small to send. */
internal fun jpeg(b: Bitmap): ByteArray {
    val scale = 1024f / maxOf(b.width, b.height)
    val small = if (scale < 1f) Bitmap.createScaledBitmap(b, (b.width * scale).toInt(), (b.height * scale).toInt(), true) else b
    return ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
}

/** Preview, plus a barcode reader that runs while Barcode mode is on. */
@OptIn(ExperimentalGetImage::class)
@Composable
private fun FunkoCamera(vm: FunkoScanViewModel, mode: FunkoMode, capture: ImageCapture, busy: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context).apply {
        scaleType = PreviewView.ScaleType.FILL_CENTER
        // Drawn as part of the page (TextureView), so it moves with the page when you come back to it,
        // instead of a SurfaceView that can stay put and cover the chips and text.
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
    } }
    val modeNow by androidx.compose.runtime.rememberUpdatedState(mode)
    val busyNow by androidx.compose.runtime.rememberUpdatedState(busy)
    DisposableEffect(owner) {
        val executor = Executors.newSingleThreadExecutor()
        val scanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_UPC_A, Barcode.FORMAT_EAN_13, Barcode.FORMAT_UPC_E, Barcode.FORMAT_EAN_8).build()
        )
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            val p = future.get().also { provider = it }
            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(executor) { proxy ->
                val media = proxy.image
                if (media == null || modeNow != FunkoMode.BARCODE || busyNow) { proxy.close(); return@setAnalyzer }
                scanner.process(InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees))
                    .addOnSuccessListener { codes -> codes.firstNotNullOfOrNull { it.rawValue?.takeIf { v -> v.all(Char::isDigit) } }?.let(vm::barcode) }
                    .addOnCompleteListener { proxy.close() }
            }
            runCatching {
                p.unbindAll()
                p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis, capture)
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            provider?.unbindAll()
            scanner.close()
            executor.shutdown()
        }
    }
    Box(modifier.background(Color.Black, RoundedCornerShape(16.dp))) {
        AndroidView({ previewView }, Modifier.fillMaxSize())
    }
}
