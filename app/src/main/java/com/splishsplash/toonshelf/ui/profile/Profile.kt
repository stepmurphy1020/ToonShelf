package com.splishsplash.toonshelf.ui.profile

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.collection.DexEntry
import com.splishsplash.toonshelf.data.Avatar
import com.splishsplash.toonshelf.data.Section
import com.splishsplash.toonshelf.ui.collection.CollectionValueCard
import com.splishsplash.toonshelf.ui.collection.CollectionViewModel
import com.splishsplash.toonshelf.ui.components.AvatarColors
import com.splishsplash.toonshelf.ui.components.Banner
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.ProfileAvatar
import com.splishsplash.toonshelf.ui.components.ShelfTabs
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonCard
import com.splishsplash.toonshelf.ui.components.encodeAvatarPhoto
import com.splishsplash.toonshelf.ui.library.LibraryViewModel
import com.splishsplash.toonshelf.ui.settings.SettingsContent
import com.splishsplash.toonshelf.ui.settings.SettingsViewModel
import com.splishsplash.toonshelf.ui.stats.GenresCard
import com.splishsplash.toonshelf.ui.stats.HeadlineTiles
import com.splishsplash.toonshelf.ui.stats.ScoreCard
import com.splishsplash.toonshelf.ui.stats.StatsViewModel
import com.splishsplash.toonshelf.ui.stats.StatusCard
import com.splishsplash.toonshelf.ui.stats.TotalsCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Your name and picture (what friends see on your shared shelf). */
class ProfileViewModel(private val c: AppContainer) : ViewModel() {
    val avatar: StateFlow<Avatar> = c.prefs.avatar
    var name by mutableStateOf(c.prefs.shareName)
        private set

    fun rename(n: String) {
        c.prefs.shareName = n
        name = c.prefs.shareName
        c.autoBackup.scheduleSoon()
    }

    fun setAvatar(a: Avatar) {
        c.prefs.setAvatar(a)
        c.autoBackup.scheduleSoon()
    }

    suspend fun pokedex(): List<DexEntry> = runCatching { c.cards.pokedex() }.getOrDefault(emptyList())
}

/**
 * The Profile tab: you (picture and name), your stats, shelf tools, every setting, and your
 * collection's value at the bottom.
 */
@Composable
fun ProfilePane(
    vm: ProfileViewModel,
    statsVm: StatsViewModel,
    settingsVm: SettingsViewModel,
    collectionVm: CollectionViewModel,
    libraryVm: LibraryViewModel,
    onFillMissing: (Section) -> Unit,
    onDuplicates: () -> Unit,
    onImport: () -> Unit,
    onAllStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val avatar by vm.avatar.collectAsStateWithLifecycle()
    val ui by statsVm.ui.collectAsStateWithLifecycle()
    val enrich by libraryVm.enrich.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editingName by remember { mutableStateOf(false) }
    var editingAvatar by remember { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val section = Section.entries[tab]
    val shownName = vm.name.ifBlank { "You" }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "me") {
            ToonCard {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clip(CircleShape).clickable { editingAvatar = true }) { ProfileAvatar(shownName, avatar, 72.dp) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Row(Modifier.clip(RoundedCornerShape(6.dp)).clickable { editingName = true }, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                vm.name.ifBlank { "Set your name" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Default.Edit, "Change your name", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "Friends see your picture and name on the shelf you share. Tap the picture to change it.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Stats, Read or Watch.
        item(key = "stats-head") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Stats", style = MaterialTheme.typography.titleMedium)
                ShelfTabs(
                    labels = Section.entries.map { "${it.label}  ${ui?.stats?.of(it)?.entries ?: 0}" },
                    selected = tab, onSelect = { tab = it },
                )
            }
        }
        ui?.let { u ->
            val st = u.stats.of(section)
            item(key = "tiles") { HeadlineTiles(st) }
            item(key = "status") { StatusCard(st) }
            item(key = "totals") { TotalsCard(st) }
            item(key = "score") { ScoreCard(st) }
            if (st.topGenres.isNotEmpty()) item(key = "genres") { GenresCard(st) }
            val reviews = u.comics.count { it.kind.section == section && it.review.isNotBlank() }
            if (reviews > 0) item(key = "reviews") {
                TextButton(onClick = onAllStats) { Text("Your reviews ($reviews)") }
            }
        }

        // Tools that used to sit in the ⋮ menu.
        item(key = "tools") {
            ToonCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Shelf tools", style = MaterialTheme.typography.titleMedium)
                    if (enrich.running) Banner(
                        "Looking up covers… ${enrich.done}/${enrich.total} · ${enrich.matched} matched",
                        progress = if (enrich.total > 0) enrich.done.toFloat() / enrich.total else 0f,
                        actionLabel = "Stop", onAction = libraryVm::stopLookup,
                    )
                    ToolRow("Fill missing info online", "Covers, genres and alternate titles for your ${section.label} entries") { onFillMissing(section) }
                    ToolRow("Find duplicates", "Entries that look like the same title") { onDuplicates() }
                    ToolRow("Import a list", "From a file, a backup or pasted text") { onImport() }
                }
            }
        }

        // Every setting, folded away until you open it.
        item(key = "settings-head") {
            ToonCard(onClick = { settingsOpen = !settingsOpen }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Settings", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Theme, alerts, online sources, collection, backup and export",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(if (settingsOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, if (settingsOpen) "Hide settings" else "Show settings")
                }
            }
        }
        if (settingsOpen) item(key = "settings") { SettingsContent(settingsVm, onImport) }

        item(key = "value") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Collection", style = MaterialTheme.typography.titleMedium)
                CollectionValueCard(collectionVm)
            }
        }
    }

    if (editingName) NameDialog(vm.name, onDismiss = { editingName = false }) { vm.rename(it); editingName = false }
    if (editingAvatar) AvatarSheet(vm, shownName, avatar, onDismiss = { editingAvatar = false })
}

@Composable
private fun ToolRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NameDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your name") },
        text = { OutlinedTextField(name, { name = it.take(40) }, label = { Text("Shown to friends") }, singleLine = true) },
        confirmButton = { ToonButton(onClick = { onSave(name) }, small = true) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Change your picture: a photo, a Pokémon, or your initial on a colour. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AvatarSheet(vm: ProfileViewModel, name: String, avatar: Avatar, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choosingPokemon by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val photo = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes() } }.getOrNull()?.let(::encodeAvatarPhoto)
            }
            if (photo == null) Toast.makeText(context, "Couldn't use that picture", Toast.LENGTH_SHORT).show()
            else vm.setAvatar(avatar.copy(photo = photo, dex = null))
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProfileAvatar(name, avatar, 64.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("Profile picture", style = MaterialTheme.typography.titleLarge)
                    Text("Friends see it next to your shelf", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (choosingPokemon) {
                PokemonPicker(vm, onPick = { n -> vm.setAvatar(avatar.copy(photo = null, dex = n)); choosingPokemon = false }, onBack = { choosingPokemon = false })
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToonButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.weight(1f), small = true) { Text("Choose a photo") }
                    ToonButton(onClick = { choosingPokemon = true }, Modifier.weight(1f), kind = ButtonKind.OUTLINED, small = true) { Text("Pick a Pokémon") }
                }
                Text("Or your initial on a colour", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AvatarColors.forEachIndexed { i, _ ->
                        val plain = Avatar(color = i)
                        val on = avatar.photo == null && avatar.dex == null && avatar.color == i
                        Box(
                            Modifier.clip(CircleShape).clickable { vm.setAvatar(plain) }
                                .then(if (on) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
                        ) { ProfileAvatar(name, plain, 44.dp) }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Done") }
                }
            }
        }
    }
}

@Composable
private fun PokemonPicker(vm: ProfileViewModel, onPick: (Int) -> Unit, onBack: () -> Unit) {
    var dex by remember { mutableStateOf<List<DexEntry>?>(null) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { dex = vm.pokedex() }
    OutlinedTextField(
        query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, null) }, placeholder = { Text("Search Pokémon") },
    )
    val list = dex
    when {
        list == null -> Text("Loading the Pokédex…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        list.isEmpty() -> Text("Couldn't load the Pokédex (offline?)", color = MaterialTheme.colorScheme.onSurfaceVariant)
        else -> {
            val q = query.trim().lowercase()
            val shown = (if (q.isEmpty()) list else list.filter { q in it.name.lowercase() || q == it.number.toString() }).take(150)
            LazyVerticalGrid(GridCells.Adaptive(72.dp), Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                items(shown, key = { it.number }) { e ->
                    Column(
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable { onPick(e.number) }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AsyncImage(e.sprite, e.name, Modifier.size(56.dp))
                        Text(e.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(2.dp))
    TextButton(onClick = onBack) { Text("Back") }
}
