package com.splishsplash.toonshelf.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.ui.components.ToonChip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    private val _order = MutableStateFlow(ProfileBox.ordered(c.prefs.profileOrder))
    val order: StateFlow<List<ProfileBox>> = _order.asStateFlow()
    fun setOrder(list: List<ProfileBox>) {
        _order.value = list
        c.prefs.profileOrder = list.map { it.key }
    }
    fun move(index: Int, by: Int) {
        val list = _order.value.toMutableList()
        val to = index + by
        if (index !in list.indices || to !in list.indices) return
        list.add(to, list.removeAt(index))
        setOrder(list)
    }

    val myGames: StateFlow<Set<CardGame>> = c.prefs.myGames
    fun setMyGames(games: Set<CardGame>) = c.prefs.setMyGames(games)
}

/** The Profile tab's movable boxes, in their standard order. Your card always stays on top. */
enum class ProfileBox(val key: String, val label: String) {
    STATS("stats", "Stats"),
    STATUS("status", "Status"),
    TOTALS("totals", "Totals"),
    SCORE("score", "Scores"),
    GENRES("genres", "Genres"),
    REVIEWS("reviews", "Reviews"),
    GAMES("games", "Games I collect"),
    VALUE("value", "Collection value");

    companion object {
        /** Your saved order, with any box it doesn't mention (new ones) added at the end. */
        fun ordered(keys: List<String>): List<ProfileBox> {
            val saved = keys.mapNotNull { k -> entries.firstOrNull { it.key == k } }.distinct()
            return saved + entries.filter { it !in saved }
        }
    }
}

/**
 * The Profile tab: your card (picture and name) on top, then your boxes in the order you set:
 * stats, the games you collect, and your collection's value. [editing] shows them as a list to
 * reorder; [toolsOpen] shows the shelf tools. Settings is its own screen, from the gear.
 */
@Composable
fun ProfilePane(
    vm: ProfileViewModel,
    statsVm: StatsViewModel,
    collectionVm: CollectionViewModel,
    libraryVm: LibraryViewModel,
    editing: Boolean,
    onDoneEditing: () -> Unit,
    toolsOpen: Boolean,
    onToolsClosed: () -> Unit,
    onFillMissing: (Section) -> Unit,
    onDuplicates: () -> Unit,
    onImport: () -> Unit,
    onAllStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val avatar by vm.avatar.collectAsStateWithLifecycle()
    val ui by statsVm.ui.collectAsStateWithLifecycle()
    val order by vm.order.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editingName by remember { mutableStateOf(false) }
    var editingAvatar by remember { mutableStateOf(false) }
    var viewingAvatar by remember { mutableStateOf(false) }
    val section = Section.entries[tab]
    val shownName = vm.name.ifBlank { "You" }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "me") {
            ToonCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clip(CircleShape).clickable { viewingAvatar = true }) { ProfileAvatar(shownName, avatar, 72.dp) }
                    Spacer(Modifier.width(14.dp))
                    Row(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).clickable { editingName = true }, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            vm.name.ifBlank { "Set your name" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Default.Edit, "Change your name", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (editing) {
            item(key = "edit-head") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Move the boxes with the arrows", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { vm.setOrder(ProfileBox.entries) }) { Text("Reset") }
                    ToonButton(onClick = onDoneEditing, small = true) { Text("Done") }
                }
            }
            itemsIndexed(order, key = { _, b -> "edit-" + b.key }) { i, b ->
                ToonCard(Modifier.animateItem()) {
                    Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(b.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        IconButton(onClick = { vm.move(i, -1) }, enabled = i > 0) { Icon(Icons.Default.KeyboardArrowUp, "Move ${b.label} up") }
                        IconButton(onClick = { vm.move(i, +1) }, enabled = i < order.size - 1) { Icon(Icons.Default.KeyboardArrowDown, "Move ${b.label} down") }
                    }
                }
            }
        } else {
            order.forEach { b ->
                when (b) {
                    ProfileBox.STATS -> item(key = b.key) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Stats", style = MaterialTheme.typography.titleMedium)
                            ShelfTabs(
                                labels = Section.entries.map { "${it.label}  ${ui?.stats?.of(it)?.entries ?: 0}" },
                                selected = tab, onSelect = { tab = it },
                            )
                            ui?.let { HeadlineTiles(it.stats.of(section)) }
                        }
                    }
                    ProfileBox.STATUS -> ui?.let { u -> item(key = b.key) { StatusCard(u.stats.of(section)) } }
                    ProfileBox.TOTALS -> ui?.let { u -> item(key = b.key) { TotalsCard(u.stats.of(section)) } }
                    ProfileBox.SCORE -> ui?.let { u -> item(key = b.key) { ScoreCard(u.stats.of(section)) } }
                    ProfileBox.GENRES -> ui?.let { u -> if (u.stats.of(section).topGenres.isNotEmpty()) item(key = b.key) { GenresCard(u.stats.of(section)) } }
                    ProfileBox.REVIEWS -> ui?.let { u ->
                        val reviews = u.comics.count { it.kind.section == section && it.review.isNotBlank() }
                        if (reviews > 0) item(key = b.key) {
                            ToonCard(onClick = onAllStats) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Your ${section.label} reviews", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                    Text("$reviews", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                    ProfileBox.GAMES -> item(key = b.key) { GamesCard(vm) }
                    ProfileBox.VALUE -> item(key = b.key) { CollectionValueCard(collectionVm) }
                }
            }
        }
    }

    if (editingName) NameDialog(vm.name, onDismiss = { editingName = false }) { vm.rename(it); editingName = false }
    if (viewingAvatar) AvatarViewer(shownName, avatar, onDismiss = { viewingAvatar = false }, onChange = { viewingAvatar = false; editingAvatar = true })
    if (editingAvatar) AvatarSheet(vm, shownName, avatar, onDismiss = { editingAvatar = false })
    if (toolsOpen) ToolsSheet(libraryVm, onFillMissing, onDuplicates, onImport, onDismiss = onToolsClosed)
}

/** The card games you collect: narrows Add card, the scanner, Expansions and the Collection tab. */
@Composable
private fun GamesCard(vm: ProfileViewModel) {
    val mine by vm.myGames.collectAsStateWithLifecycle()
    ToonCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Games I collect", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CardGame.entries.forEach { g ->
                    ToonChip(selected = g in mine, onClick = { vm.setMyGames(if (g in mine) mine - g else mine + g) }, label = g.label)
                }
            }
        }
    }
}

/** Shelf tools, from the wrench at the top. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolsSheet(
    libraryVm: LibraryViewModel,
    onFillMissing: (Section) -> Unit, onDuplicates: () -> Unit, onImport: () -> Unit, onDismiss: () -> Unit,
) {
    val enrich by libraryVm.enrich.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Tools", style = MaterialTheme.typography.titleLarge)
            if (enrich.running) Banner(
                "Looking up covers… ${enrich.done}/${enrich.total} · ${enrich.matched} matched",
                progress = if (enrich.total > 0) enrich.done.toFloat() / enrich.total else 0f,
                actionLabel = "Stop", onAction = libraryVm::stopLookup,
            )
            Section.entries.forEach { s ->
                ToolRow("Fill missing info: ${s.label}", "Covers, genres and alternate titles") { onDismiss(); onFillMissing(s) }
            }
            ToolRow("Find duplicates", "Entries that look like the same title") { onDismiss(); onDuplicates() }
            ToolRow("Import a list", "From a file, a backup or pasted text") { onDismiss(); onImport() }
        }
    }
}

/** Your picture, big: pinch to zoom, drag to look around, double-tap to reset. */
@Composable
private fun AvatarViewer(name: String, avatar: Avatar, onDismiss: () -> Unit, onChange: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.88f)).clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss,
            ),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).padding(24.dp)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            offset = if (scale == 1f) Offset.Zero else offset + pan
                        }
                    }
                    .pointerInput(Unit) { detectTapGestures(onDoubleTap = { scale = 1f; offset = Offset.Zero }) }
                    .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
                contentAlignment = Alignment.Center,
            ) {
                BoxWithConstraints { ProfileAvatar(name, avatar, maxWidth) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToonButton(onClick = onChange, small = true) { Text("Change picture") }
                ToonButton(onClick = onDismiss, kind = ButtonKind.OUTLINED, small = true) { Text("Close") }
            }
        }
    }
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
                    ToonButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.weight(1f), small = true) { Text("Photo") }
                    ToonButton(onClick = { choosingPokemon = true }, Modifier.weight(1f), kind = ButtonKind.OUTLINED, small = true) { Text("Pokémon") }
                    ToonButton(onClick = { vm.setAvatar(Avatar(color = avatar.color)) }, Modifier.weight(1f), kind = ButtonKind.OUTLINED, small = true) { Text("Initial") }
                }
                if (avatar.photo == null) {
                    // Changes only the colour: your Pokémon (or initial) stays.
                    Text("Background colour", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AvatarColors.forEachIndexed { i, _ ->
                            val look = avatar.copy(color = i)
                            Box(
                                Modifier.clip(CircleShape).clickable { vm.setAvatar(look) }
                                    .then(if (avatar.color == i) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
                            ) { ProfileAvatar(name, look, 44.dp) }
                        }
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
