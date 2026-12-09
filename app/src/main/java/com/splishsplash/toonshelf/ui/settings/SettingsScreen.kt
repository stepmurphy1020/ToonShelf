@file:OptIn(ExperimentalMaterial3Api::class)

package com.splishsplash.toonshelf.ui.settings

import androidx.compose.material3.AlertDialog
import com.splishsplash.toonshelf.ui.components.ToonChip
import android.net.Uri
import android.provider.DocumentsContract
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.splishsplash.toonshelf.ui.components.BackBar
import com.splishsplash.toonshelf.ui.components.ThemedScaffold as Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.splishsplash.toonshelf.AppContainer
import com.splishsplash.toonshelf.backup.AutoBackup
import com.splishsplash.toonshelf.backup.BackupTarget
import com.splishsplash.toonshelf.backup.TargetState
import com.splishsplash.toonshelf.backup.BackupJson
import com.splishsplash.toonshelf.backup.ListText
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.MetaSource
import com.splishsplash.toonshelf.data.Section
import com.splishsplash.toonshelf.online.MalListImport
import androidx.compose.foundation.layout.PaddingValues
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.splishsplash.toonshelf.data.ReadStatus
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.splishsplash.toonshelf.ui.components.Banner
import com.splishsplash.toonshelf.ui.components.ButtonKind
import com.splishsplash.toonshelf.ui.components.ToonButton
import com.splishsplash.toonshelf.ui.components.ToonCard
import com.splishsplash.toonshelf.ui.components.hardShadow
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import com.splishsplash.toonshelf.ui.theme.ScannerPalette
import com.splishsplash.toonshelf.ui.theme.ToonShelfTheme
import com.splishsplash.toonshelf.ui.theme.ToonTheme
import com.splishsplash.toonshelf.online.MangaDexLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(val c: AppContainer) : ViewModel() {
    val backup = c.autoBackup.state
    val theme = c.prefs.theme
    val disabledSources = c.prefs.disabledSources
    val malClientId = c.prefs.malClientId
    val malUsername = c.prefs.malUsername
    val tmdbKey = c.prefs.tmdbKey

    private val _malBusy = MutableStateFlow(false)
    val malBusy: StateFlow<Boolean> = _malBusy.asStateFlow()
    private val _malError = MutableStateFlow<String?>(null)
    val malError: StateFlow<String?> = _malError.asStateFlow()

    private val _md = MutableStateFlow<String?>(null)
    /** What the MangaDex import is doing right now, or null when idle. */
    val mdProgress: StateFlow<String?> = _md.asStateFlow()
    private val _mdError = MutableStateFlow<String?>(null)
    val mdError: StateFlow<String?> = _mdError.asStateFlow()

    fun importMangaDex(clientId: String, secret: String, user: String, password: String, withProgress: Boolean) = viewModelScope.launch {
        if (!MangaDexLibrary.looksLikeClientId(clientId)) { _mdError.value = "Client IDs start with \"personal-client-\". Copy it from mangadex.org › Settings › API Clients."; return@launch }
        c.prefs.mangaDexClientId = clientId; c.prefs.mangaDexSecret = secret; c.prefs.mangaDexUser = user
        _mdError.value = null; _md.value = "Starting…"
        val r = withContext(Dispatchers.IO) {
            runCatching { MangaDexLibrary.fetch(clientId, secret, user, password, withProgress) { line -> _md.value = line } }
        }
        _md.value = null
        r.onSuccess { result ->
            if (result.drafts.isEmpty()) _mdError.value = "Your MangaDex library is empty."
            else c.offerImport(result)
        }.onFailure { e -> _mdError.value = e.message ?: "Couldn't reach MangaDex." }
    }

    /** Fetches the public list and hands it to the Import screen's preview (which opens by itself). */
    fun importMal(username: String, kind: MediaKind) = viewModelScope.launch {
        val id = c.prefs.malClientId.value
        if (id.isNullOrBlank()) { _malError.value = "Add your MyAnimeList Client ID under Online sources first."; return@launch }
        if (!MalListImport.looksLikeClientId(id)) { _malError.value = MalListImport.BadClientIdException().message; return@launch }
        c.prefs.setMalUsername(username)
        _malBusy.value = true; _malError.value = null
        val r = withContext(Dispatchers.IO) { runCatching { MalListImport.fetch(username, id, kind) } }
        _malBusy.value = false
        r.onSuccess { result ->
            if (result.drafts.isEmpty()) _malError.value = "That list is empty."
            else c.offerImport(result)
        }.onFailure { e -> _malError.value = e.message ?: "Couldn't reach MyAnimeList." }
    }
}

@Composable
fun SettingsScreen(vm: SettingsViewModel, onBack: () -> Unit, onImport: () -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackBar("Settings", onBack) },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding()) {
            SettingsContent(vm, onImport)
        }
    }
}

/** Every setting, as one column: the Settings screen and the Profile tab both show it. */
@Composable
fun SettingsContent(vm: SettingsViewModel, onImport: () -> Unit) {
    val state by vm.backup.collectAsStateWithLifecycle()
    val choice by vm.theme.collectAsStateWithLifecycle()
    val disabled by vm.disabledSources.collectAsStateWithLifecycle()
    val malId by vm.malClientId.collectAsStateWithLifecycle()
    val malUser by vm.malUsername.collectAsStateWithLifecycle()
    val tmdbKey by vm.tmdbKey.collectAsStateWithLifecycle()
    val malBusy by vm.malBusy.collectAsStateWithLifecycle()
    val autoComplete by vm.c.prefs.autoComplete.collectAsStateWithLifecycle()
    val malError by vm.malError.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auto = vm.c.autoBackup

    LaunchedEffect(Unit) { auto.refresh() }

    fun keep(t: BackupTarget, uri: android.net.Uri?) {
        if (uri != null) runCatching { auto.setTarget(t, uri) }
            .onFailure { Toast.makeText(context, "ToonShelf can't keep writing there. Try another place.", Toast.LENGTH_LONG).show() }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { keep(BackupTarget.FOLDER, it) }
    // Google Drive hands out single files, so the Drive backup is one file ToonShelf overwrites.
    val driveFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { keep(BackupTarget.DRIVE_FILE, it) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val json = vm.c.fullBackupJson()
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)!!.use { it.write(json.toByteArray()) } }.isSuccess
            }
            Toast.makeText(context, if (ok) "Backup saved" else "Couldn't save the backup", Toast.LENGTH_SHORT).show()
        }
    }

    val tips by vm.c.prefs.settingsTips.collectAsStateWithLifecycle()
    androidx.compose.runtime.CompositionLocalProvider(LocalSettingsTips provides tips) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ToonCard {
                SettingRow("Show tips", "The explanations under each setting", tip = false) {
                    Switch(checked = tips, onCheckedChange = vm.c.prefs::setSettingsTips)
                }
            }
            // Appearance
            Text("Appearance", style = MaterialTheme.typography.titleMedium)
            // Three to a row, so each preview stays big enough to judge.
            ToonTheme.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { t -> ThemePreviewCard(t, selected = choice.picked == t, Modifier.weight(1f)) { vm.c.prefs.setTheme(t) } }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            ToonCard {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Match phone light / dark", style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (choice.matchSwitchEnabled) 1f else 0.45f),
                        )
                        Tip(
                            if (choice.matchSwitchEnabled) "Pastel follows your phone's dark mode" else "${choice.picked.label} has one look",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = choice.matchSystem,
                        onCheckedChange = vm.c.prefs::setMatchSystem,
                        enabled = choice.matchSwitchEnabled,
                    )
                }
            }

            // Tracking and alerts
            Spacer(Modifier.height(4.dp))
            Text("Tracking and alerts", style = MaterialTheme.typography.titleMedium)
            ToonCard {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Mark completed automatically", style = MaterialTheme.typography.bodyLarge)
                        Tip(
                            if (autoComplete) "Reaching the last chapter or episode marks it Completed"
                            else "Off: you'll be asked when you reach the last chapter or episode",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = autoComplete, onCheckedChange = vm.c.prefs::setAutoComplete)
                }
            }

            NotificationSettings(vm)

            // Your lists: bringing a list in, and sending one out.
            Spacer(Modifier.height(4.dp))
            Text("Your lists", style = MaterialTheme.typography.titleMedium)
            ToonCard {
                SettingRow(
                    title = "Import a list",
                    subtitle = "Paste or pick a file: your notes list, CSV, JSON backup or a MyAnimeList export",
                    action = { ToonButton(onClick = onImport, small = true) { Text("Import") } },
                )
                Divider()
                SettingRow(
                    title = "Send list to Samsung Notes",
                    subtitle = "Makes a new note with your Read or Watch list",
                    action = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Section.entries.forEach { sec ->
                                ToonButton(
                                    onClick = {
                                        scope.launch {
                                            val list = vm.c.repository.getAll().filter { it.kind.section == sec }
                                            AutoBackup.sendToSamsungNotes(context, ListText.encode(list))
                                        }
                                    },
                                    kind = ButtonKind.OUTLINED, small = true,
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                ) { Text(sec.label) }
                            }
                        }
                    },
                )
                Divider()
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("MyAnimeList account", style = MaterialTheme.typography.bodyLarge)
                    Tip(
                        "Pulls your public MyAnimeList list by username into the import preview, so you can switch over. " +
                            "Needs your Client ID (Online sources below) and your list set to public on MAL.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    var user by remember(malUser) { mutableStateOf(malUser.orEmpty()) }
                    OutlinedTextField(
                        value = user, onValueChange = { user = it.trim() },
                        label = { Text("MyAnimeList username") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ToonButton(
                            onClick = { vm.importMal(user, MediaKind.ANIME) },
                            enabled = user.isNotBlank() && !malBusy, small = true, modifier = Modifier.weight(1f),
                        ) { Text("Import anime") }
                        ToonButton(
                            onClick = { vm.importMal(user, MediaKind.COMIC) },
                            enabled = user.isNotBlank() && !malBusy, small = true, kind = ButtonKind.OUTLINED, modifier = Modifier.weight(1f),
                        ) { Text("Import manga") }
                    }
                    if (malBusy) Text("Fetching your list…", style = MaterialTheme.typography.bodySmall)
                    malError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
                Divider()
                MangaDexImport(vm)
            }

            // Online sources
            Spacer(Modifier.height(4.dp))
            Text("Where you read", style = MaterialTheme.typography.titleMedium)
            ReadSitesCard(vm.c.prefs)
            Text("Online sources", style = MaterialTheme.typography.titleMedium)
            Tip(
                "Used for covers and alternate titles, tried in this order for each kind. Only the title is sent; nothing about your list leaves the phone.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ToonCard {
                MetaSource.entries.forEachIndexed { i, src ->
                    if (i > 0) Divider()
                    val needsKey = src.needsKey && when (src) {
                        MetaSource.MYANIMELIST -> malId.isNullOrBlank()
                        MetaSource.TMDB -> tmdbKey.isNullOrBlank()
                        else -> false
                    }
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(src.label, style = MaterialTheme.typography.bodyLarge)
                            Tip(
                                sourceNote(src, needsKey), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = src !in disabled && !needsKey, enabled = !needsKey, onCheckedChange = { vm.c.prefs.setSourceEnabled(src, it) })
                    }
                    when (src) {
                        MetaSource.MYANIMELIST -> KeyField(
                            saved = malId, label = "MyAnimeList Client ID",
                            help = "Free: on myanimelist.net go to Account Settings › API › Create ID, app type \"other\", for personal use. " +
                                "Then copy the long Client ID it shows (not your username).",
                            onSave = vm.c.prefs::setMalClientId,
                            check = { t ->
                                when {
                                    t.equals(malUser, ignoreCase = true) -> "That's your username. The Client ID is the 32-character code on MAL's API page."
                                    !MalListImport.looksLikeClientId(t) -> "Client IDs are 32 letters and numbers. Check you copied the whole Client ID."
                                    else -> null
                                }
                            },
                        )
                        MetaSource.TMDB -> KeyField(
                            saved = tmdbKey, label = "TMDB API key or read access token",
                            help = "Free for personal use: make a themoviedb.org account, then Settings › API › request a Developer key.",
                            onSave = vm.c.prefs::setTmdbKey,
                        )
                        else -> Unit
                    }
                }
            }

            // Collection
            Spacer(Modifier.height(4.dp))
            Text("Collection", style = MaterialTheme.typography.titleMedium)
            // Games I collect lives on the Profile tab.
            val geminiKey by vm.c.prefs.geminiKey.collectAsStateWithLifecycle()
            Text("AI photo scan", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 4.dp))
            KeyField(
                saved = geminiKey, label = "Google Gemini API key",
                help = "Turns on AI photo scan: Funko Pops out of their box, and cards the text reader can't place. Get a free key at aistudio.google.com " +
                    "(Get API key), paste it here. Only the photo you scan is sent to Google; on the free tier Google may use it to improve its models.",
                onSave = vm.c.prefs::setGeminiKey,
                check = { k -> if (!k.startsWith("AIza") && k.length < 30) "That doesn't look like a Gemini key (they usually start with AIza)." else null },
            )
            val psaToken by vm.c.prefs.psaToken.collectAsStateWithLifecycle()
            KeyField(
                saved = psaToken, label = "PSA API token",
                help = "Optional, for looking graded PSA slabs up by cert number (100 free lookups a day). Sign in at " +
                    "psacard.com/publicapi, generate an access token and paste it here. It stays on this phone.",
                onSave = vm.c.prefs::setPsaToken,
                check = { t -> if (t.length < 20) "That looks too short. Copy the whole access token." else null },
            )

            // Backup
            Spacer(Modifier.height(4.dp))
            Text("Backup", style = MaterialTheme.typography.titleMedium)
            Tip(
                "Keep a copy off this phone so a wipe or a broken phone can't take your shelf. ToonShelf rewrites each place " +
                    "daily and a minute after you change something. Restore on a new phone with Your lists › Import a list.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // No setup needed: a dated file in Downloads every week.
            if (com.splishsplash.toonshelf.backup.WeeklyBackup.supported) {
                var weekly by remember { mutableStateOf(com.splishsplash.toonshelf.backup.WeeklyBackup.enabled(context)) }
                var weeklyLast by remember { mutableStateOf(com.splishsplash.toonshelf.backup.WeeklyBackup.last(context)) }
                ToonCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Weekly backup to Downloads", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "A dated file in Downloads/ToonShelf each week; the last ${com.splishsplash.toonshelf.backup.WeeklyBackup.KEEP} are kept. " +
                                        "It stays on this phone, so also copy one somewhere safe now and then. Last: " +
                                        (if (weeklyLast == 0L) "never" else DateUtils.getRelativeTimeSpanString(weeklyLast).toString()) + ".",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            androidx.compose.material3.Switch(checked = weekly, onCheckedChange = { on ->
                                weekly = on; com.splishsplash.toonshelf.backup.WeeklyBackup.setEnabled(context, on)
                            })
                        }
                        if (weekly) ToonButton(onClick = {
                            scope.launch {
                                val r = com.splishsplash.toonshelf.backup.WeeklyBackup.write(context, vm.c.fullBackupJson())
                                weeklyLast = com.splishsplash.toonshelf.backup.WeeklyBackup.last(context)
                                Toast.makeText(context, r.fold({ "Saved Downloads/ToonShelf/$it" }, { "Couldn't save: ${it.message}" }), Toast.LENGTH_LONG).show()
                            }
                        }, kind = ButtonKind.OUTLINED, small = true) { Text("Back up to Downloads now") }
                    }
                }
            }
            if (state.permissionLost) Banner(
                "ToonShelf lost access to a backup place. Pick it again below to keep backing up.",
                container = MaterialTheme.colorScheme.errorContainer,
                content = MaterialTheme.colorScheme.onErrorContainer,
            )
            ToonCard {
                BackupTargetRow(
                    title = "Backup file in Google Drive",
                    hint = "Recommended. Tap Create, choose Drive in the picker, and save. ToonShelf keeps that one file up to date.",
                    t = state.of(BackupTarget.DRIVE_FILE),
                    pickLabel = "Create",
                    onPick = { driveFilePicker.launch("ToonShelf-backup.json") },
                    onClear = { auto.clearTarget(BackupTarget.DRIVE_FILE) },
                )
                Divider()
                BackupTargetRow(
                    title = "Backup folder",
                    hint = "Writes the backup plus your Read and Watch lists as text. Usually a folder on this phone, so pair it with the Drive file.",
                    t = state.of(BackupTarget.FOLDER),
                    pickLabel = "Pick",
                    onPick = { folderPicker.launch(state.of(BackupTarget.FOLDER).uri) },
                    onClear = { auto.clearTarget(BackupTarget.FOLDER) },
                )
                Divider()
                SettingRow(
                    title = "Back up now",
                    tip = false,
                    subtitle = "Last backup: " + if (state.lastBackup == 0L) "never" else DateUtils.getRelativeDateTimeString(
                        context, state.lastBackup, DateUtils.MINUTE_IN_MILLIS, DateUtils.WEEK_IN_MILLIS, 0,
                    ),
                    action = {
                        ToonButton(
                            onClick = {
                                scope.launch {
                                    val r = auto.backupNow()
                                    Toast.makeText(
                                        context,
                                        if (r.isSuccess) "Backed up" else r.exceptionOrNull()?.message ?: "Backup failed",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            enabled = state.anySet,
                            small = true,
                        ) { Text("Back up") }
                    },
                )
                Divider()
                SettingRow(
                    title = "Google backup",
                    subtitle = "Android also saves ToonShelf to your Google account when Backup is on (phone Settings › Google › Backup), " +
                        "and copies everything when you move to a new phone with Google's transfer. A bonus on top of the file above.",
                    action = {},
                )
                Divider()
                SettingRow(
                    title = "Export backup file",
                    subtitle = "Save ToonShelf-backup.json anywhere; Import restores it",
                    action = {
                        ToonButton(onClick = { exportLauncher.launch("ToonShelf-backup.json") }, kind = ButtonKind.OUTLINED, small = true) { Text("Export") }
                    },
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "Info and covers from MangaDex, AniList, MangaUpdates, Kitsu, MyAnimeList, TMDB and TVmaze. " +
                    "This product uses the TMDB API but is not endorsed or certified by TMDB. " +
                    "TVmaze data is CC BY-SA. Card data and images from Scryfall, the Pokémon TCG API, YGOPRODeck and OPTCG API. " +
                    "Pokémon, Magic: The Gathering, Yu-Gi-Oh! and One Piece are trademarks of their owners; ToonShelf isn't affiliated with them. " +
                    "Covers, posters and card images belong to their creators and publishers.",
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(
                "ToonShelf · SplishSplash Games",
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** False when you've switched off the explanations under each setting. */
val LocalSettingsTips = androidx.compose.runtime.staticCompositionLocalOf { true }

/** An explanation under a setting: hidden when Show tips is off. */
@Composable
private fun Tip(
    text: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodySmall,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    if (LocalSettingsTips.current) Text(text, modifier, style = style, color = color)
}

@Composable
private fun SettingRow(title: String, subtitle: String, tip: Boolean = true, action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (!tip || LocalSettingsTips.current) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        action()
    }
}

@Composable
private fun Divider() {
    val s = LocalToonStyle.current
    HorizontalDivider(thickness = if (s.outline != null) 1.5.dp else 1.dp, color = MaterialTheme.colorScheme.outline)
}

/** A tappable card showing a tiny Library in theme [t], with a check on the current one. */
@Composable
private fun ThemePreviewCard(t: ToonTheme, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val outer = LocalToonStyle.current
    val shape = RoundedCornerShape(18.dp)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Surface(
                onClick = onClick,
                shape = shape,
                border = if (selected) androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.primary.let { if (outer.outline != null) outer.ink else it })
                else outer.outline ?: androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth().aspectRatio(0.62f).hardShadow(shape, outer.smallShadow, outer.shadowColor),
            ) {
                ToonShelfTheme(t) { MiniLibrary() }
            }
            if (selected) Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Check, "Current theme", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary) }
        }
        Spacer(Modifier.height(6.dp))
        Text(t.label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** A tiny picture of the Library, drawn with the theme's own colors and outlines. */
@Composable
private fun MiniLibrary() {
    val s = LocalToonStyle.current
    val cs = MaterialTheme.colorScheme
    val edge = s.fineOutline
    // Field Scanner: the light screen sits in the red casing, as in the app.
    val scanner = s.theme == ToonTheme.SCANNER
    Column(
        Modifier.fillMaxSize()
            .let { m -> if (scanner) m.background(ScannerPalette.Casing).padding(6.dp).clip(RoundedCornerShape(8.dp)).border(3.dp, ScannerPalette.Bezel, RoundedCornerShape(8.dp)) else m }
            .background(cs.background).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.width(38.dp).height(6.dp).clip(CircleShape).background(cs.onBackground))
        Box(
            Modifier.fillMaxWidth().height(12.dp).clip(CircleShape)
                .background(if (edge != null) cs.surface else cs.surfaceVariant)
                .let { m -> edge?.let { m.border(it, CircleShape) } ?: m }
        )
        listOf(ReadStatus.READING, ReadStatus.COMPLETED, ReadStatus.ON_HOLD).forEach { st ->
            val fill = s.rowFill(st, cs.surface, cs.onSurfaceVariant)
            val rowShape = RoundedCornerShape(6.dp)
            Row(
                Modifier.fillMaxWidth().hardShadow(rowShape, if (s.hardShadow > 0.dp) 2.dp else 0.dp, s.shadowColor)
                    .clip(rowShape).background(fill.container)
                    .let { m -> edge?.let { m.border(it, rowShape) } ?: m }
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.width(12.dp).height(18.dp).clip(RoundedCornerShape(3.dp)).background(cs.surfaceVariant)
                        .let { m -> edge?.let { m.border(it, RoundedCornerShape(3.dp)) } ?: m }
                )
                Spacer(Modifier.width(4.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.fillMaxWidth(0.8f).height(4.dp).clip(CircleShape).background(cs.onSurface))
                    Box(Modifier.fillMaxWidth(0.5f).height(3.dp).clip(CircleShape).background(s.status.of(st)))
                }
                Box(Modifier.size(8.dp).clip(CircleShape).background(s.scorePillContainer).let { m -> edge?.let { m.border(it, CircleShape) } ?: m })
            }
        }
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(4.dp)).background(cs.primary)
                .let { m -> edge?.let { m.border(it, RoundedCornerShape(4.dp)) } ?: m }
        )
    }
}

private fun sourceNote(src: MetaSource, needsKey: Boolean): String = when (src) {
    MetaSource.MANGADEX -> "Comics · best for manhwa and manhua · no key needed"
    MetaSource.ANILIST -> "Comics and anime · no key needed"
    MetaSource.MANGAUPDATES -> "Comics · huge catalogue, many alternate names · no key needed"
    MetaSource.KITSU -> "Comics and anime · no key needed"
    MetaSource.MYANIMELIST -> if (needsKey) "Comics and anime · needs your free Client ID below" else "Comics and anime · official API with your Client ID"
    MetaSource.TMDB -> if (needsKey) "Shows and movies · needs your free key below" else "Shows and movies"
    MetaSource.TVMAZE -> "Shows · no key needed"
}

/** New chapter / episode alerts and card price alerts. Android asks for permission the first time one is switched on. */
@Composable
private fun NotificationSettings(vm: SettingsViewModel) {
    val context = LocalContext.current
    val releases by vm.c.prefs.releaseAlerts.collectAsStateWithLifecycle()
    val prices by vm.c.prefs.priceAlerts.collectAsStateWithLifecycle()
    var pendingSwitch by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val ask = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        pendingSwitch?.invoke(ok)
        pendingSwitch = null
        if (!ok) Toast.makeText(context, "Notifications are off for ToonShelf. You can allow them in Android's app settings.", Toast.LENGTH_LONG).show()
    }
    fun turnOn(set: (Boolean) -> Unit) {
        if (com.splishsplash.toonshelf.Notifier.canNotify(context) || android.os.Build.VERSION.SDK_INT < 33) set(true)
        else { pendingSwitch = set; ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
    }
    ToonCard {
        Column {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("New chapter and episode alerts", style = MaterialTheme.typography.bodyLarge)
                    Tip(
                        "Once a day, checks what you're reading (MangaDex, MangaUpdates) and watching (TVmaze) and tells you what's new. " +
                            "Titles with something new get a \"New\" tag either way. Anime isn't covered.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = releases, onCheckedChange = { on -> if (on) turnOn(vm.c.prefs::setReleaseAlerts) else vm.c.prefs.setReleaseAlerts(false) })
            }
            Row(Modifier.padding(start = 8.dp, bottom = 4.dp)) {
                TextButton(onClick = {
                    com.splishsplash.toonshelf.ReleaseWorker.runNow(context)
                    Toast.makeText(context, "Checking for new chapters and episodes…", Toast.LENGTH_SHORT).show()
                }) { Text("Check now") }
            }
            Divider()
            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Card price alerts", style = MaterialTheme.typography.bodyLarge)
                    Tip(
                        "Notifies you when a card's price crosses the alert you set on it (open a card › Price alert).",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = prices, onCheckedChange = { on -> if (on) turnOn(vm.c.prefs::setPriceAlerts) else vm.c.prefs.setPriceAlerts(false) })
            }
        }
    }
}

/** Your MangaDex library: statuses, follows, ratings and optionally the last chapter read. */
@Composable
private fun MangaDexImport(vm: SettingsViewModel) {
    val progress by vm.mdProgress.collectAsStateWithLifecycle()
    val error by vm.mdError.collectAsStateWithLifecycle()
    var clientId by remember { mutableStateOf(vm.c.prefs.mangaDexClientId) }
    var secret by remember { mutableStateOf(vm.c.prefs.mangaDexSecret) }
    var user by remember { mutableStateOf(vm.c.prefs.mangaDexUser) }
    var password by remember { mutableStateOf("") }
    var withChapters by remember { mutableStateOf(true) }
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("MangaDex library", style = MaterialTheme.typography.bodyLarge)
        Tip(
            "Brings in everything you follow or have a reading status for on MangaDex, with your ratings. You need a free personal " +
                "API client: on mangadex.org go to Settings › API Clients, create one, and once it's approved copy its Client ID and " +
                "Secret here. Your password is only sent to MangaDex to sign in and is never saved.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SecretField(clientId, { clientId = it.trim() }, "Client ID")
        SecretField(secret, { secret = it.trim() }, "Client secret")
        OutlinedTextField(user, { user = it.trim() }, label = { Text("MangaDex username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        SecretField(password, { password = it }, "MangaDex password", password = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Include the last chapter you read", style = MaterialTheme.typography.bodyMedium)
                Tip("Slower: one lookup per title you've read chapters of.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = withChapters, onCheckedChange = { withChapters = it })
        }
        ToonButton(
            onClick = { vm.importMangaDex(clientId, secret, user, password, withChapters); password = "" },
            enabled = progress == null && clientId.isNotBlank() && secret.isNotBlank() && user.isNotBlank() && password.isNotEmpty(),
            small = true,
        ) { Text("Import my MangaDex library") }
        progress?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}

/**
 * A box for a key, secret or password: shown as dots until you tap the eye, so it isn't on screen
 * for anyone looking over your shoulder (or in a screenshot). Tap again to hide it.
 */
@Composable
internal fun SecretField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    isError: Boolean = false,
    supportingText: (@Composable () -> Unit)? = null,
    password: Boolean = false,
    extra: @Composable () -> Unit = {},
) {
    var shown by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) }, singleLine = true,
        isError = isError, supportingText = supportingText, modifier = modifier,
        visualTransformation = if (shown) androidx.compose.ui.text.input.VisualTransformation.None
        else androidx.compose.ui.text.input.PasswordVisualTransformation(),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = if (password) androidx.compose.ui.text.input.KeyboardType.Password else androidx.compose.ui.text.input.KeyboardType.Ascii,
            autoCorrectEnabled = false,
        ),
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                extra()
                if (value.isNotEmpty()) androidx.compose.material3.IconButton(onClick = { shown = !shown }) {
                    androidx.compose.material3.Icon(
                        if (shown) com.splishsplash.toonshelf.ui.components.ShelfIcons.Hide else com.splishsplash.toonshelf.ui.components.ShelfIcons.Show,
                        if (shown) "Hide $label" else "Show $label",
                    )
                }
            }
        },
    )
}

/**
 * The sites you read comics on. A comic with no link gets "Read now" searched on the first one, and
 * "Find on…" for the rest. Add a site by its address (jumps to its first match) or its search link.
 */
@Composable
private fun ReadSitesCard(prefs: com.splishsplash.toonshelf.AppPrefs) {
    val sites by prefs.readSites.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    ToonCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Tip(
                "Read now on a comic with no link opens your first site, already searched for its title. Add a site by its search page " +
                    "(search it for any title and paste the results page: it searches the site itself) or just its address (it opens the site with the title copied, ready to paste).",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            sites.forEachIndexed { i, s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name + if (i == 0) "  · main" else "", style = MaterialTheme.typography.bodyLarge)
                        Text(s.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    if (i > 0) TextButton(onClick = { prefs.setReadSites(listOf(s) + (sites - s)) }) { Text("Make main") }
                    TextButton(onClick = { prefs.setReadSites(sites - s) }) { Text("Remove") }
                }
            }
            val missing = com.splishsplash.toonshelf.data.ReadSite.PRESETS.filter { p -> sites.none { it.address == p.address } }
            if (missing.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                missing.forEach { p -> ToonChip(selected = false, onClick = { prefs.setReadSites(sites + p) }, label = "+ ${p.name}") }
            }
            ToonButton(onClick = { adding = true }, small = true, kind = ButtonKind.OUTLINED) { Text("Add a site") }
            val inApp by prefs.readInApp.collectAsStateWithLifecycle()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Read inside ToonShelf", style = MaterialTheme.typography.bodyLarge)
                    Tip("Full screen, no address bar. The page you're on is saved as the link, and chapter pages update your progress.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = inApp, onCheckedChange = prefs::setReadInApp)
            }
            val ff by prefs.firefoxApp.collectAsStateWithLifecycle()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Use my Firefox home-screen app", style = MaterialTheme.typography.bodyLarge)
                    Tip("If you added the site to your home screen with Firefox, try opening it there first. Firefox doesn't officially support this, so if it misbehaves, switch it off.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = ff, onCheckedChange = prefs::setFirefoxApp)
            }
        }
    }
    if (adding) {
        var address by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Add a site") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(address, { address = it.trim() }, label = { Text("Site address or search link") }, singleLine = true,
                        placeholder = { Text("example.com") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri))
                    OutlinedTextField(name, { name = it }, label = { Text("Name (optional)") }, singleLine = true)
                    Text("Best: search the site for any title, copy the address of the results page, and paste it here. ToonShelf then searches the site itself for each title. Adding a site you already have replaces it.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                ToonButton(onClick = {
                    val a = com.splishsplash.toonshelf.data.ReadSite.searchTemplate(address)
                    val n = name.trim().ifEmpty { com.splishsplash.toonshelf.data.ReadSite.nameFor(a) }
                    // The same site again (now with its search link): replaces the old one, in its place.
                    val h = com.splishsplash.toonshelf.data.ReadSite.host(a)
                    val i = sites.indexOfFirst { com.splishsplash.toonshelf.data.ReadSite.host(it.address) == h }
                    val site = com.splishsplash.toonshelf.data.ReadSite(n, a)
                    prefs.setReadSites(if (i >= 0) sites.toMutableList().also { it[i] = site } else sites + site)
                    adding = false
                }, enabled = address.contains('.'), small = true) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Cancel") } },
        )
    }
}

/** A key / Client ID box with its own Save button and a line on where to get one. */
@Composable
private fun KeyField(
    saved: String?,
    label: String,
    help: String,
    onSave: (String?) -> Unit,
    /** Returns a warning when the text doesn't look like this kind of key. */
    check: (String) -> String? = { null },
) {
    var text by remember(saved) { mutableStateOf(saved.orEmpty()) }
    val warning = text.takeIf { it.isNotBlank() }?.let(check)
    SecretField(
        text, { text = it.trim() }, label,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        isError = warning != null,
        supportingText = warning?.let { w -> { Text(w) } },
        extra = { if (text != saved.orEmpty()) TextButton(onClick = { onSave(text) }) { Text("Save") } },
    )
    Tip(
        help,
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
    )
}

/** One backup place: where it writes, when it last did, and Pick / Change / Stop. */
@Composable
private fun BackupTargetRow(title: String, hint: String, t: TargetState, pickLabel: String, onPick: () -> Unit, onClear: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (t.uri != null || LocalSettingsTips.current) Text(
                    when {
                        t.uri == null -> hint
                        t.permissionLost -> "Lost access to ${t.name ?: "it"}. Pick it again."
                        t.error != null -> "${t.name ?: "Set"} · last try failed: ${t.error}"
                        t.last > 0 -> "${t.name ?: "Set"} · saved " + DateUtils.getRelativeTimeSpanString(t.last)
                        else -> "${t.name ?: "Set"} · first save coming up"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (t.permissionLost || t.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            ToonButton(onClick = onPick, small = true, kind = if (t.uri == null) ButtonKind.PRIMARY else ButtonKind.OUTLINED) {
                Text(if (t.uri == null || t.permissionLost) pickLabel else "Change")
            }
        }
        if (t.uri != null) TextButton(onClick = onClear, contentPadding = PaddingValues(0.dp)) { Text("Stop using this") }
    }
}

private fun folderLabel(uri: Uri): String =
    runCatching { DocumentsContract.getTreeDocumentId(uri).substringAfter(':').ifEmpty { "Root" } }.getOrDefault(uri.toString())
