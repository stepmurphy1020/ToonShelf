@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.splishsplash.toonshelf.ui.importer

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.splishsplash.toonshelf.ui.components.ThemedScaffold as Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.labelFor
import com.splishsplash.toonshelf.data.formatNumber
import com.splishsplash.toonshelf.data.needsLookup
import com.splishsplash.toonshelf.data.formatScore
import com.splishsplash.toonshelf.importer.ImportPlanner
import com.splishsplash.toonshelf.importer.PlanRow
import com.splishsplash.toonshelf.ui.components.ScorePill
import com.splishsplash.toonshelf.ui.components.StatusDot
import com.splishsplash.toonshelf.ui.theme.LocalStatusColors
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.Tag
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonCard
import com.splishsplash.toonshelf.ui.components.ToonChip
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import com.splishsplash.toonshelf.ui.theme.Radii
import kotlinx.coroutines.launch

@Composable
fun ImportScreen(vm: ImportViewModel, onClose: () -> Unit, onDone: () -> Unit) {
    // Shared with the bottom bar, so "Show me" can jump to the rows that need a score.
    val previewList = androidx.compose.foundation.lazy.rememberLazyListState()
    val scrollScope = androidx.compose.runtime.rememberCoroutineScope()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val name = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            }.getOrNull()
            vm.loadFile(name) { context.contentResolver.openInputStream(uri)!!.use { it.readBytes() } }
        }
    }

    LaunchedEffect(ui.done) {
        ui.done?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); onDone() }
    }
    BackHandler(enabled = ui.previewing) { vm.back() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = { if (ui.previewing) vm.back() else onClose() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                title = { Text(if (ui.previewing) "Preview import" else "Import a list") },
            )
        },
        bottomBar = {
            if (ui.previewing) Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                Column(Modifier.navigationBarsPadding().padding(16.dp)) {
                    if (ui.unresolvedScores > 0) Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Pick a score for ${ui.unresolvedScores} merged row${if (ui.unresolvedScores == 1) "" else "s"} first. They're at the top of the list.",
                            Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary,
                        )
                        TextButton(onClick = { scrollScope.launch { previewList.animateScrollToItem(PREVIEW_HEADER_ITEMS) } }) { Text("Show me") }
                    }
                    ToonButton(
                        onClick = vm::runImport,
                        enabled = !ui.busy && ui.toImport > 0 && ui.unresolvedScores == 0,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Text(if (ui.toImport == 0) "Nothing to import" else "Import ${ui.toImport}", fontWeight = FontWeight.SemiBold) }
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            if (!ui.previewing) InputStep(ui, vm, onChooseFile = { picker.launch(arrayOf("*/*")) })
            else PreviewStep(ui, vm, previewList)
            if (ui.busy) CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
    }
}

/** Items above the rows in the preview list (summary, options card, select all). */
private const val PREVIEW_HEADER_ITEMS = 3

/** Above this many characters, a list is summarised instead of shown in the text box. */
private const val LARGE_TEXT = 20_000

@Composable
private fun InputStep(ui: ImportUi, vm: ImportViewModel, onChooseFile: () -> Unit) {
    var help by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // A big file (a backup is often close to a megabyte) is never put in the text box: laying out that
        // much text runs the phone out of memory. It's held as-is and summarised instead.
        if (ui.text.length > LARGE_TEXT) {
            ToonCard {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(ui.fileName ?: "Pasted list", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${ui.text.length / 1024} KB loaded. Tap Preview to see what's in it.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { vm.setText("") }, contentPadding = PaddingValues(0.dp)) { Text("Clear") }
                }
            }
        } else {
            OutlinedTextField(
                value = ui.text,
                onValueChange = vm::setText,
                modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp),
                placeholder = { Text("Paste your list here…\n\nEleceed 387 ⁹\n(Review on the next line)\n\nSolo Leveling 179 ⁸") },
                shape = RoundedCornerShape(Radii.card),
            )
            ui.fileName?.let { Text("From $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToonButton(onClick = onChooseFile, modifier = Modifier.weight(1f), kind = ButtonKind.OUTLINED) { Text("Choose file") }
            ToonButton(
                onClick = { vm.preview() }, enabled = ui.text.isNotBlank() && !ui.busy,
                modifier = Modifier.weight(1f),
            ) { Text("Preview") }
        }
        TextButton(onClick = { help = !help }) { Text(if (help) "Hide formats" else "What formats work?") }
        AnimatedVisibility(help) {
            ToonCard(color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(
                    "• Your notes list: “Title 45 ⁸” with the review on the next line in brackets\n" +
                        "• One title per line: “Solo Leveling - ch 179 - 9/10”, with alternates after “|” or “aka”\n" +
                        "• Headings like “## Completed” set the status for the lines below\n" +
                        "• CSV / TSV / Markdown tables with a Title column\n" +
                        "• JSON, including ToonShelf backups\n" +
                        "• MyAnimeList export (.xml or .xml.gz)\n\n" +
                        "Nothing is saved until you tap Import.",
                    Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun PreviewStep(ui: ImportUi, vm: ImportViewModel, listState: androidx.compose.foundation.lazy.LazyListState) {
    var editing by remember { mutableStateOf<PlanRow?>(null) }
    val s = ImportPlanner.summary(ui.rows)
    // Merged rows whose scores differ block the import until you pick one, so they're listed first.
    val needsPick = ui.rows.filter { it.included && it.needsScorePick }
    val rest = ui.rows.filter { !(it.included && it.needsScorePick) }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    buildString {
                        append("Found ${s.found} · ${s.new} new · ${s.updates} update existing · ${s.merged} merged")
                        if (s.unchanged > 0) append(" · ${s.unchanged} already on shelf")
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                ui.format?.let { Text("Detected: ${it.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                ui.notes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        item {
            ToonCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Look up covers & alternate titles online", style = MaterialTheme.typography.bodyLarge)
                            // Rows that already have a cover and most info are skipped.
                            val n = ui.rows.count { r ->
                                r.included && when {
                                    r.isNew -> r.draft.comic.needsLookup()
                                    r.changesExisting -> r.updated?.needsLookup() == true
                                    else -> false
                                }
                            }
                            Text(
                                "Runs in the background · about ${vm.estimateMinutes(n)} min",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = ui.lookupOnline, onCheckedChange = vm::setLookup)
                    }
                    if (ui.kindChoosable) {
                        Text("Import as", style = MaterialTheme.typography.bodyLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MediaKind.entries.forEach { k ->
                                ToonChip(selected = ui.importKind == k, onClick = { vm.setImportKind(k) }, label = k.plural)
                            }
                        }
                    }
                    if (ui.anyWithoutStatus) {
                        Text("Status for rows without one", style = MaterialTheme.typography.bodyLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ReadStatus.entries.forEach { st ->
                                ToonChip(
                                    selected = ui.defaultStatus == st, onClick = { vm.setDefaultStatus(st) },
                                    label = st.labelFor(ui.section), leading = { StatusDot(st) },
                                )
                            }
                        }
                    }
                    val dropped = ui.droppedCandidates
                    if (dropped.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${dropped.size} review${if (dropped.size == 1) "" else "s"} mention dropping it",
                                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                            )
                            ToonButton(onClick = vm::applyDropped, kind = ButtonKind.TONAL) { Text("Mark Dropped") }
                        }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${ui.rows.count { it.included }} of ${ui.rows.size} selected", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = { vm.setAll(true) }) { Text("All") }
                TextButton(onClick = { vm.setAll(false) }) { Text("None") }
            }
        }
        if (needsPick.isNotEmpty()) {
            item(key = "needs-pick") {
                Text(
                    "Needs your pick (${needsPick.size}): these titles were merged and their scores differ",
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary,
                )
            }
            items(needsPick, key = { it.rowId }) { row ->
                PreviewRow(
                    row, ui.defaultStatus,
                    onToggle = { vm.toggle(row.rowId) },
                    onEdit = { editing = row },
                    onPickScore = { vm.pickScore(row.rowId, it) },
                )
            }
            item(key = "everything-else") { Text("Everything else", style = MaterialTheme.typography.titleSmall) }
        }
        items(rest, key = { it.rowId }) { row ->
            PreviewRow(
                row, ui.defaultStatus,
                onToggle = { vm.toggle(row.rowId) },
                onEdit = { editing = row },
                onPickScore = { vm.pickScore(row.rowId, it) },
            )
        }
    }
    editing?.let { r ->
        EditRowDialog(r, onDismiss = { editing = null }) { title, alts, ch, score, status ->
            vm.editRow(r.rowId, title, alts, ch, score, status); editing = null
        }
    }
}

@Composable
private fun PreviewRow(row: PlanRow, defaultStatus: ReadStatus, onToggle: () -> Unit, onEdit: () -> Unit, onPickScore: (Double) -> Unit) {
    val c = row.draft.comic
    val status = if (row.draft.statusSet) c.status else defaultStatus
    ToonCard(onClick = onEdit) {
        Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = row.included, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f)) {
                Text(c.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(status)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        listOfNotNull(
                            if (c.kind.hasProgress) c.chapter?.let { "${c.kind.unit} ${formatNumber(it)}" } ?: "No ${c.kind.unitLong.lowercase()}" else c.kind.label,
                            status.labelFor(c.kind),
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    when {
                        row.existing != null && row.changesExisting -> Tag("Updates “${row.existing.title}”", MaterialTheme.colorScheme.primaryContainer)
                        row.existing != null -> Tag("Already on shelf", MaterialTheme.colorScheme.surfaceVariant)
                        else -> Tag("New", MaterialTheme.colorScheme.tertiaryContainer)
                    }
                    if (row.sourceCount > 1) Tag("Merged ×${row.sourceCount}", MaterialTheme.colorScheme.secondaryContainer)
                    if (row.droppedHint) Tag("Dropped?", LocalStatusColors.current.dropped.copy(alpha = 0.2f))
                }
                if (row.conflictScores.size > 1) {
                    Spacer(Modifier.height(6.dp))
                    Text("Scores differ — pick one:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.conflictScores.forEach { sc ->
                            ToonChip(
                                selected = row.scorePicked && c.score == sc,
                                onClick = { onPickScore(sc) },
                                label = "★ ${formatScore(sc)}",
                            )
                        }
                    }
                }
            }
            if (row.conflictScores.size <= 1) ScorePill(c.score)
        }
    }
}

@Composable
private fun EditRowDialog(
    row: PlanRow,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double?, ReadStatus?) -> Unit,
) {
    val c = row.draft.comic
    var title by remember { mutableStateOf(c.title) }
    var alts by remember { mutableStateOf(c.altTitles.joinToString("\n")) }
    var chapter by remember { mutableStateOf(c.chapter?.let(::formatNumber).orEmpty()) }
    var score by remember { mutableStateOf(c.score) }
    var status by remember { mutableStateOf(if (row.draft.statusSet) c.status else null) }
    var statusMenu by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit row") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(alts, { alts = it }, label = { Text("Alternate titles (one per line)") }, minLines = 2)
                OutlinedTextField(
                    chapter, { v -> chapter = v.filter { it.isDigit() || it == '.' } }, label = { Text("Chapter") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ScorePill(score)
                    Slider(
                        value = (score ?: 0.0).toFloat(), onValueChange = { score = Math.round(it * 2) / 2.0 },
                        valueRange = 0f..10f, steps = 19, modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    )
                    TextButton(onClick = { score = null }) { Text("Clear") }
                }
                Box {
                    ToonButton(onClick = { statusMenu = true }, kind = ButtonKind.OUTLINED) {
                        Text("Status: ${status?.labelFor(c.kind) ?: "use default"}")
                    }
                    DropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                        DropdownMenuItem(text = { Text("Use default") }, onClick = { status = null; statusMenu = false })
                        ReadStatus.entries.forEach { st ->
                            DropdownMenuItem(text = { Text(st.labelFor(c.kind)) }, onClick = { status = st; statusMenu = false })
                        }
                    }
                }
            }
        },
        confirmButton = { ToonButton(small = true, onClick = { onSave(title, alts, chapter, score, status) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
