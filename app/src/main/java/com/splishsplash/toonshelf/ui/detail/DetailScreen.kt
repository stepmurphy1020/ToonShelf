@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)

package com.splishsplash.toonshelf.ui.detail

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.labelFor
import com.splishsplash.toonshelf.data.formatNumber
import com.splishsplash.toonshelf.data.linkedSources
import com.splishsplash.toonshelf.data.formatScore
import com.splishsplash.toonshelf.data.progressFraction
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.CoverImage
import com.splishsplash.toonshelf.ui.components.DetailCover
import com.splishsplash.toonshelf.ui.components.SpeechBubble
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonCard
import com.splishsplash.toonshelf.ui.components.hardShadow
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import com.splishsplash.toonshelf.ui.components.ProgressTrack
import com.splishsplash.toonshelf.ui.components.StatusBadge
import com.splishsplash.toonshelf.ui.components.coverModel
import com.splishsplash.toonshelf.ui.library.FinishSheet
import com.splishsplash.toonshelf.ui.theme.LocalStatusColors
import com.splishsplash.toonshelf.ui.theme.Radii
import com.splishsplash.toonshelf.ui.theme.TabularNums
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class DetailViewModel(private val c: AppContainer, val id: Long) : ViewModel() {
    /** null = still loading; Missing = deleted. */
    val comic: StateFlow<DetailState> = c.repository.observe(id)
        .map { if (it == null) DetailState.Missing else DetailState.Loaded(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailState.Loading)

    private val _finish = MutableStateFlow<Comic?>(null)
    val finish: StateFlow<Comic?> = _finish.asStateFlow()

    fun bump(delta: Int) = viewModelScope.launch {
        val before = c.repository.get(id) ?: return@launch
        val after = c.repository.bumpChapter(id, delta) ?: return@launch
        val total = after.totalChapters
        if (delta > 0 && total != null && after.status != ReadStatus.COMPLETED &&
            (before.chapter ?: 0.0) < total && (after.chapter ?: 0.0) >= total
        ) {
            // Settings › "Mark completed automatically": no prompt, just do it.
            if (c.prefs.autoComplete.value) c.repository.setStatus(id, ReadStatus.COMPLETED) else _finish.value = after
        }
    }

    fun addExtra() = viewModelScope.launch { c.repository.get(id)?.let { c.repository.setExtras(id, it.extraChapters + 1) } }
    fun setExtras(n: Int) = viewModelScope.launch { c.repository.setExtras(id, n) }
    fun setStatus(s: ReadStatus) = viewModelScope.launch { c.repository.setStatus(id, s); _finish.value = null }
    fun dismissFinish() { _finish.value = null }
    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        c.repository.get(id)?.let { c.repository.delete(it) }
        c.enricher.resolved(id)
        onDone()
    }
}

sealed interface DetailState {
    data object Loading : DetailState
    data object Missing : DetailState
    data class Loaded(val comic: Comic) : DetailState
}

@Composable
fun DetailScreen(vm: DetailViewModel, onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val state by vm.comic.collectAsStateWithLifecycle()
    val finish by vm.finish.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state) { if (state is DetailState.Missing) onBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {},
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { onEdit(vm.id) }) { Icon(Icons.Default.Edit, "Edit") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Delete") }
                },
            )
        },
    ) { pad ->
        val comic = (state as? DetailState.Loaded)?.comic ?: return@Scaffold
        DetailBody(comic, vm, Modifier.padding(top = pad.calculateTopPadding()))
    }

    if (confirmDelete) {
        val title = (state as? DetailState.Loaded)?.comic?.title.orEmpty()
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this entry?") },
            text = { Text("$title and its review will be removed from your shelf.") },
            confirmButton = {
                ToonButton(onClick = { confirmDelete = false; vm.delete(onBack) }, small = true) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    finish?.let { FinishSheet(it, onComplete = { vm.setStatus(ReadStatus.COMPLETED) }, onDismiss = vm::dismissFinish) }
}

@Composable
private fun DetailBody(comic: Comic, vm: DetailViewModel, modifier: Modifier) {
    val context = LocalContext.current
    var statusMenu by remember { mutableStateOf(false) }
    var extrasDialog by remember { mutableStateOf(false) }
    val statusColor = LocalStatusColors.current.of(comic.status)
    val style = LocalToonStyle.current

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        // 1. Cover (blurred glow in pastel; paper circle and type sticker in Paper & Ink).
        DetailCover(comic.title, comic.coverUri, comic.type?.label ?: comic.kind.takeIf { it.isWatch }?.label)

        Column(Modifier.padding(horizontal = 20.dp)) {
            // 2. Score (a speech bubble in Paper & Ink).
            val scoreText = if (comic.score == null) AnnotatedNotRated() else buildAnnotatedString {
                withStyle(SpanStyle(color = style.scoreStar)) { append("★ ") }
                append(formatScore(comic.score))
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Normal)) { append(" / 10") }
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                SpeechBubble(fallback = {
                    Text(
                        scoreText, style = MaterialTheme.typography.headlineMedium.merge(TabularNums),
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                    )
                }) {
                    Text(scoreText, style = MaterialTheme.typography.headlineMedium.merge(TabularNums))
                }
            }
            Spacer(Modifier.height(10.dp))

            // 3. Title and alternates.
            Text(comic.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            if (comic.altTitles.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("Also known as", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    comic.altTitles.forEach { alt ->
                        AssistChip(
                            onClick = {}, label = { Text(alt) }, shape = CircleShape, border = style.outline,
                            colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        )
                    }
                }
            }
            if (comic.genres.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    comic.genres.forEach { g ->
                        AssistChip(
                            onClick = {}, label = { Text(g) }, shape = CircleShape, border = style.outline,
                            colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            // 4. Status and type, progress card.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Surface(onClick = { statusMenu = true }, shape = CircleShape, color = Color.Transparent) { StatusBadge(comic.status, label = comic.status.labelFor(comic.kind)) }
                    DropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                        ReadStatus.entries.forEach { s ->
                            DropdownMenuItem(text = { Text(s.labelFor(comic.kind)) }, onClick = { statusMenu = false; vm.setStatus(s) })
                        }
                    }
                }
                (comic.type?.label ?: comic.kind.takeIf { it.isWatch }?.label)?.let { typeLabel ->
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, border = style.outline) {
                        Text(typeLabel, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            // Movies have no episode counter: their status chip says whether they are watched.
            if (comic.kind.hasProgress) ToonCard(color = style.progressCard ?: MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(16.dp)) {
                    val ch = comic.chapter?.let(::formatNumber) ?: "–"
                    Text(
                        buildString {
                            append("${comic.kind.unitLong} $ch")
                            comic.totalChapters?.let { append(" of $it") }
                        },
                        style = MaterialTheme.typography.titleMedium.merge(TabularNums),
                    )
                    if (comic.extraChapters > 0) {
                        Text(
                            "${comic.kind.unit} $ch + ${comic.extraChapters} extra${if (comic.extraChapters == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    comic.progressFraction()?.let {
                        Spacer(Modifier.height(10.dp))
                        ProgressTrack(it, statusColor, height = 6.dp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundCounterButton("−1", tonal = false) { vm.bump(-1) }
                        RoundCounterButton("+1", tonal = true) { vm.bump(+1) }
                        Spacer(Modifier.weight(1f))
                        // "+ Extra" (side stories, OVAs, specials); long-press to set or reset the counter.
                        if (comic.kind == MediaKind.COMIC || comic.kind == MediaKind.ANIME) Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            border = style.outline,
                            modifier = Modifier.hardShadow(CircleShape, style.smallShadow, style.shadowColor).clip(CircleShape).combinedClickable(
                                onClick = { vm.addExtra() },
                                onLongClick = { extrasDialog = true },
                            ),
                        ) {
                            Text(
                                if (comic.extraChapters > 0) "+ Extra · ${comic.extraChapters}" else "+ Extra",
                                Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }

            // 5. Continue reading.
            comic.link?.takeIf { it.isNotBlank() }?.let { link ->
                Spacer(Modifier.height(12.dp))
                ToonButton(
                    onClick = {
                        val uri = Uri.parse(if (link.contains("://")) link else "https://$link")
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                            .onFailure { Toast.makeText(context, "Couldn't open that link", Toast.LENGTH_SHORT).show() }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    kind = ButtonKind.ACCENT,
                ) { Text(if (comic.kind.isWatch) "Continue watching" else "Continue reading", fontWeight = FontWeight.SemiBold) }
            }

            // 6. Review and dates.
            Spacer(Modifier.height(12.dp))
            ToonCard {
                Column(Modifier.padding(16.dp).fillMaxWidth()) {
                    Text("My review", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        comic.review.ifBlank { "No review yet." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (comic.review.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            val sources = comic.linkedSources()
            if (sources.isNotEmpty()) Text(
                "Info from ${sources.joinToString(" · ") { it.label }}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                textAlign = TextAlign.Center,
            )
            val df = DateFormat.getDateInstance(DateFormat.MEDIUM)
            Text(
                "Added ${df.format(Date(comic.addedAt))} · Updated ${df.format(Date(comic.updatedAt))}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (extrasDialog) ExtrasDialog(comic.extraChapters, onDismiss = { extrasDialog = false }) { vm.setExtras(it); extrasDialog = false }
}

@Composable
private fun AnnotatedNotRated() = buildAnnotatedString {
    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Normal)) { append("Not rated") }
}

@Composable
private fun RoundCounterButton(label: String, tonal: Boolean, onClick: () -> Unit) {
    val s = LocalToonStyle.current
    val outlined = s.outline != null
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = when {
            tonal && outlined -> MaterialTheme.colorScheme.primary
            tonal -> MaterialTheme.colorScheme.primaryContainer
            outlined -> MaterialTheme.colorScheme.surface
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        contentColor = if (tonal && !outlined) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        border = s.outline,
        modifier = Modifier.hardShadow(CircleShape, s.smallShadow, s.shadowColor),
    ) {
        Text(label, Modifier.padding(horizontal = 18.dp, vertical = 9.dp), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ExtrasDialog(current: Int, onDismiss: () -> Unit, onSet: (Int) -> Unit) {
    var text by remember { mutableStateOf(current.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Extra chapters") },
        text = {
            Column {
                Text("Side stories, bonus and epilogue chapters you've read.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text, onValueChange = { v -> text = v.filter(Char::isDigit).take(4) },
                    singleLine = true, label = { Text("Extras read") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = { ToonButton(onClick = { onSet(text.toIntOrNull() ?: 0) }, small = true) { Text("Set") } },
        dismissButton = {
            Row {
                TextButton(onClick = { onSet(0) }) { Text("Reset") }
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
