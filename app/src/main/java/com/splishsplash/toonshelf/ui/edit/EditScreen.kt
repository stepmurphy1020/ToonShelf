@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.splishsplash.toonshelf.ui.edit

import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.splishsplash.toonshelf.ui.components.ThemedScaffold as Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.labelFor
import com.splishsplash.toonshelf.data.formatNumber
import com.splishsplash.toonshelf.data.formatScore
import com.splishsplash.toonshelf.data.isLinkedOnline
import com.splishsplash.toonshelf.data.linkedSources
import com.splishsplash.toonshelf.online.OnlineResult
import com.splishsplash.toonshelf.ui.components.CoverImage
import com.splishsplash.toonshelf.ui.components.ScorePill
import com.splishsplash.toonshelf.ui.components.StatusDot
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.Tag
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonCard
import com.splishsplash.toonshelf.ui.components.ToonChip
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import com.splishsplash.toonshelf.ui.theme.Radii
import kotlinx.coroutines.launch

@Composable
fun EditScreen(
    vm: EditViewModel,
    onClose: () -> Unit,
    onSaved: (Long) -> Unit,
    onOpenExisting: (Long) -> Unit,
) {
    val form by vm.form.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val matches by vm.shelfMatches.collectAsStateWithLifecycle()
    val search by vm.search.collectAsStateWithLifecycle()
    val collision by vm.collision.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var urlDialog by remember { mutableStateOf(false) }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.pickGallery(uri)
    }

    fun save(force: Boolean = false) = scope.launch {
        when (val r = vm.save(force)) {
            is SaveOutcome.Saved -> onSaved(r.id)
            else -> Unit
        }
    }
    // Find online from a title's page: picking a result saves it; closing the search goes back.
    if (vm.findOnly) {
        val picked by vm.picked.collectAsStateWithLifecycle()
        LaunchedEffect(picked) { if (picked) save(force = true) }
        var opened by remember { mutableStateOf(false) }
        LaunchedEffect(search) { if (search != null) opened = true else if (opened && !picked) onClose() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Close") } },
                title = { Text(if (form.isNew) "Add ${if (form.kind == MediaKind.ANIME) "anime" else "a " + form.kind.label.lowercase()}" else "Edit") },
                actions = {
                    ToonButton(
                        onClick = { save() },
                        enabled = form.title.isNotBlank(),
                        modifier = Modifier.padding(end = 8.dp),
                    ) { Text("Save") }
                },
            )
        },
    ) { pad ->
        if (!loaded) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // What it is: decides the tab, the progress unit and where it's looked up online.
            Section("What is it?") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MediaKind.entries.forEach { k ->
                        ToonChip(selected = form.kind == k, onClick = { vm.setKind(k) }, label = k.label)
                    }
                }
            }
            // Title + live shelf matches + Find online.
            OutlinedTextField(
                value = form.title,
                onValueChange = { v -> vm.update { it.copy(title = v) } },
                label = { Text("Title") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Radii.button),
                singleLine = true,
            )
            if (matches.isNotEmpty()) {
                ToonCard(color = MaterialTheme.colorScheme.secondaryContainer) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Text(
                            "Already on your shelf",
                            Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        matches.forEach { m ->
                            Surface(onClick = { onOpenExisting(m.id) }, color = MaterialTheme.colorScheme.secondaryContainer) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CoverImage(m.title, m.coverUri, width = 30.dp, initialsSize = 10)
                                    Spacer(Modifier.width(10.dp))
                                    Text(m.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Open", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                }
            }
            ToonButton(onClick = vm::openSearch, modifier = Modifier.fillMaxWidth(), kind = ButtonKind.TONAL) {
                Icon(Icons.Default.Search, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                val linked = form.links.linkedSources()
                Text(if (form.links.isLinkedOnline()) "Find online (linked: ${linked.joinToString { it.label }})" else "Find online")
            }

            // Alternate titles.
            Section("Alternate titles") {
                if (form.alts.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    form.alts.forEach { alt ->
                        InputChip(
                            selected = false,
                            onClick = { vm.removeAlt(alt) },
                            label = { Text(alt, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            border = LocalToonStyle.current.outline,
                            trailingIcon = { Icon(Icons.Default.Close, "Remove", Modifier.size(InputChipDefaults.IconSize)) },
                        )
                    }
                }
                var newAlt by remember { mutableStateOf("") }
                OutlinedTextField(
                    value = newAlt,
                    onValueChange = { newAlt = it },
                    label = { Text("Add alternate title") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Radii.button),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { vm.addAlt(newAlt); newAlt = "" }),
                    trailingIcon = { if (newAlt.isNotBlank()) TextButton(onClick = { vm.addAlt(newAlt); newAlt = "" }) { Text("Add") } },
                )
            }

            Section("Status") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadStatus.entries.forEach { s ->
                        ToonChip(
                            selected = form.status == s, onClick = { vm.update { it.copy(status = s) } },
                            label = s.labelFor(form.kind), leading = { StatusDot(s) },
                        )
                    }
                }
            }
            if (form.kind == MediaKind.COMIC) Section("Type") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ComicType.entries.forEach { t ->
                        ToonChip(
                            selected = form.type == t,
                            onClick = { vm.update { it.copy(type = if (it.type == t) null else t) } },
                            label = t.label,
                        )
                    }
                }
            }

            if (form.kind.hasProgress) Section("Progress") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToonButton(onClick = { vm.bumpChapter(-1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(44.dp), kind = ButtonKind.OUTLINED) { Text("−") }
                    OutlinedTextField(
                        value = form.chapter,
                        onValueChange = { v -> vm.update { it.copy(chapter = v.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(7)) } },
                        label = { Text(form.kind.unitLong) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Radii.button),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    ToonButton(onClick = { vm.bumpChapter(+1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(44.dp), kind = ButtonKind.OUTLINED) { Text("+") }
                    OutlinedTextField(
                        value = form.total,
                        onValueChange = { v -> vm.update { it.copy(total = v.filter(Char::isDigit).take(6)) } },
                        label = { Text("Total") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Radii.button),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }

            Section("Score") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ScorePill(form.score)
                    Spacer(Modifier.width(8.dp))
                    Slider(
                        value = (form.score ?: 0.0).toFloat(),
                        onValueChange = { v -> vm.update { it.copy(score = Math.round(v * 2) / 2.0) } },
                        valueRange = 0f..10f,
                        steps = 19,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { vm.update { it.copy(score = null) } }, enabled = form.score != null) { Text("Clear") }
                }
            }

            Section("Cover") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoverImage(form.title.ifBlank { "?" }, form.coverUri, width = 72.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ToonButton( kind = ButtonKind.TONAL,
                            onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        ) { Text("From gallery") }
                        Row {
                            TextButton(onClick = { urlDialog = true }) { Text("Image URL") }
                            if (form.coverUri != null) TextButton(onClick = { vm.setCoverUrl(null) }) { Text("Remove") }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = form.link,
                onValueChange = { v -> vm.update { it.copy(link = v) } },
                label = { Text(if (form.kind.isWatch) "Watch link" else "Reading link") },
                placeholder = { Text("Where you read it") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Radii.button),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            OutlinedTextField(
                value = form.review,
                onValueChange = { v -> vm.update { it.copy(review = v) } },
                label = { Text("My review") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Radii.button),
                minLines = 4,
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    search?.let { s ->
        FindOnlineSheet(s, onSearch = vm::runSearch, onPick = { r, t -> vm.pick(r, t) }, onDismiss = vm::closeSearch)
    }

    if (urlDialog) {
        var url by remember { mutableStateOf(form.coverUri?.takeIf { it.startsWith("http") }.orEmpty()) }
        AlertDialog(
            onDismissRequest = { urlDialog = false },
            title = { Text("Cover image URL") },
            text = {
                OutlinedTextField(
                    value = url, onValueChange = { url = it }, singleLine = true, label = { Text("https://…") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
            },
            confirmButton = { ToonButton(small = true, onClick = { vm.setCoverUrl(url); urlDialog = false }) { Text("Use") } },
            dismissButton = { TextButton(onClick = { urlDialog = false }) { Text("Cancel") } },
        )
    }

    if (collision.isNotEmpty()) {
        CollisionDialog(
            existing = collision,
            onOpen = { vm.dismissCollision(); onOpenExisting(it.id) },
            onMerge = { e -> scope.launch { onSaved(vm.mergeInto(e)) } },
            onSaveAnyway = { save(force = true) },
            onDismiss = vm::dismissCollision,
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun CollisionDialog(
    existing: List<Comic>,
    onOpen: (Comic) -> Unit,
    onMerge: (Comic) -> Unit,
    onSaveAnyway: () -> Unit,
    onDismiss: () -> Unit,
) {
    val first = existing.first()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Already on your shelf") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This looks like the same comic as:")
                existing.forEach { e ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoverImage(e.title, e.coverUri, width = 34.dp, initialsSize = 11)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(e.title, fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(e.chapter?.let { "Ch ${formatNumber(it)}" }, e.score?.let { "★ ${formatScore(it)}" }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                ToonButton(onClick = { onOpen(first) }) { Text("Open existing") }
                TextButton(onClick = { onMerge(first) }) { Text("Merge into existing") }
                TextButton(onClick = onSaveAnyway) { Text("Save anyway") }
            }
        },
    )
}

/** The titles you can keep for [m]: its main title, its other titles, then what you searched. */
private fun titleChoices(m: OnlineResult, typed: String): List<String> =
    (listOf(m.mainTitle) + m.altTitles + listOf(typed.trim()))
        .filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }

@Composable
private fun TitleChoiceDialog(m: OnlineResult, typed: String, onChoose: (String) -> Unit, onDismiss: () -> Unit) {
    val choices = titleChoices(m, typed)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Which title?") },
        text = {
            Column {
                Text(
                    "Pick the name to show on your shelf. The others are kept as alternate titles, so searching still finds it.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(choices) { t ->
                        val note = when {
                            t == m.mainTitle -> "${m.source.label}'s title"
                            t.equals(typed.trim(), ignoreCase = true) && t !in m.altTitles -> "What you searched"
                            else -> null
                        }
                        Column(Modifier.fillMaxWidth().clickable { onChoose(t) }.padding(vertical = 10.dp)) {
                            Text(t, style = MaterialTheme.typography.bodyLarge)
                            note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun FindOnlineSheet(
    s: OnlineSearch,
    onSearch: (String) -> Unit,
    onPick: (OnlineResult, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf(s.query) }
    // A result with other titles (or one that differs from what you typed) asks which title to keep.
    var choosing by remember { mutableStateOf<OnlineResult?>(null) }
    choosing?.let { m ->
        TitleChoiceDialog(m, typed = s.query, onChoose = { t -> choosing = null; onPick(m, t) }, onDismiss = { choosing = null })
    }
    // Drag-to-close is off: swiping through the results kept closing the sheet. Close with the X, back, or a tap outside.
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetGesturesEnabled = false,
    ) {
        Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Find online", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close") }
            }
            Text(
                "Results from MangaDex, AniList, MangaUpdates, Kitsu and MyAnimeList (the ones switched on in Settings)",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
            )
            Spacer(Modifier.height(10.dp))
            when {
                s.loading || s.picking -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                s.error != null && s.results.isEmpty() -> Text(s.error, Modifier.padding(vertical = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!s.loading && s.waiting.isNotEmpty() && s.results.isNotEmpty()) Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(6.dp))
                Text("Still searching ${s.waiting.joinToString()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!s.loading && s.failed.isNotEmpty() && s.results.isNotEmpty()) Text(
                "Couldn't reach ${s.failed.joinToString()}",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(s.results, key = { "${it.source.name}:${it.id}" }) { m ->
                    ToonCard(onClick = { if (titleChoices(m, s.query).size > 1) choosing = m else onPick(m, null) }) {
                        Row(Modifier.padding(10.dp)) {
                            CoverImage(m.mainTitle, m.coverUrl, width = 54.dp, initialsSize = 14)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(m.mainTitle, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (m.altTitles.isNotEmpty()) Text(
                                    m.altTitles.take(3).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    listOfNotNull(m.type.label, m.year?.toString(), m.chapters?.let { "$it ch" }).joinToString(" · "),
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(4.dp))
                                Tag(m.source.label, MaterialTheme.colorScheme.surfaceVariant)
                                s.onShelf["${m.source.name}:${m.id}"]?.let {
                                    Spacer(Modifier.height(4.dp))
                                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                                        Text(
                                            "On your shelf", Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
