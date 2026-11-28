package com.splishsplash.toonshelf

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.splishsplash.toonshelf.importer.SmartParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import com.splishsplash.toonshelf.ui.theme.ToonTheme
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.ui.stats.StatsScreen
import com.splishsplash.toonshelf.ui.stats.StatsViewModel
import com.splishsplash.toonshelf.ui.friends.FriendEntryScreen
import com.splishsplash.toonshelf.ui.friends.FriendEntryViewModel
import com.splishsplash.toonshelf.ui.friends.FriendShelfScreen
import com.splishsplash.toonshelf.ui.friends.FriendShelfViewModel
import com.splishsplash.toonshelf.ui.friends.FriendsViewModel
import com.splishsplash.toonshelf.ui.detail.DetailScreen
import com.splishsplash.toonshelf.ui.detail.DetailViewModel
import com.splishsplash.toonshelf.ui.duplicates.DuplicatesScreen
import com.splishsplash.toonshelf.ui.duplicates.DuplicatesViewModel
import com.splishsplash.toonshelf.ui.edit.EditScreen
import com.splishsplash.toonshelf.ui.edit.EditViewModel
import com.splishsplash.toonshelf.ui.importer.ImportScreen
import com.splishsplash.toonshelf.ui.importer.ImportViewModel
import com.splishsplash.toonshelf.ui.library.LibraryScreen
import com.splishsplash.toonshelf.ui.library.LibraryViewModel
import com.splishsplash.toonshelf.ui.settings.SettingsScreen
import com.splishsplash.toonshelf.ui.settings.SettingsViewModel
import com.splishsplash.toonshelf.ui.suggestions.SuggestionsScreen
import com.splishsplash.toonshelf.ui.suggestions.SuggestionsViewModel
import com.splishsplash.toonshelf.ui.theme.ToonShelfTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShare(intent)
        val prefs = (application as ToonShelfApp).container.prefs
        setContent {
            val choice by prefs.theme.collectAsStateWithLifecycle()
            val theme = choice.effective(isSystemInDarkTheme())
            // Dark icons on Pastel Light and Paper, light icons on Pastel Dark.
            LaunchedEffect(theme) {
                val transparent = android.graphics.Color.TRANSPARENT
                val bars = if (theme == ToonTheme.PASTEL_DARK) SystemBarStyle.dark(transparent)
                else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            ToonShelfTheme(theme) {
                // Window background matches the theme so no other color flashes between screens.
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { ToonShelfNav() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    /**
     * A list shared from Notes or Docs opens straight into the Import screen; a file (a friend's
     * shelf, or a backup) is read and routed by what it turns out to be.
     */
    private fun handleShare(intent: Intent?) {
        val c = (application as ToonShelfApp).container
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            c.offerSharedText(intent.getStringExtra(Intent.EXTRA_TEXT))
            return
        }
        @Suppress("DEPRECATION")
        val uri: Uri? = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> intent.getParcelableExtra(Intent.EXTRA_STREAM)
            else -> null
        }
        if (uri != null) lifecycleScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { SmartParser.decode(contentResolver.openInputStream(uri)!!.use { it.readBytes() }) }.getOrNull()
            }
            if (text == null) {
                Toast.makeText(this@MainActivity, "Couldn't open that file", Toast.LENGTH_SHORT).show()
            } else {
                c.openIncomingFile(text)
            }
        }
    }
}

@Composable
private fun container(): AppContainer = (LocalContext.current.applicationContext as ToonShelfApp).container

@Composable
private inline fun <reified VM : ViewModel> containerViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val c = container()
    return viewModel(key = key, factory = viewModelFactory { initializer { create(c) } })
}

@Composable
fun ToonShelfNav() {
    val nav = rememberNavController()
    val c = container()
    val shared by c.sharedText.collectAsStateWithLifecycle()
    LaunchedEffect(shared) {
        if (shared != null && nav.currentDestination?.route != "import") nav.navigate("import")
    }
    // A list pulled from MyAnimeList in Settings opens straight into the import preview.
    val pending by c.pendingImport.collectAsStateWithLifecycle()
    LaunchedEffect(pending) {
        if (pending != null && nav.currentDestination?.route != "import") nav.navigate("import")
    }
    // A friend's shelf file opened from Messages / Drive / Files: show their shelf.
    val friend by c.openFriend.collectAsStateWithLifecycle()
    LaunchedEffect(friend) {
        friend?.let { nav.navigate("friend/$it"); c.friendOpened() }
    }

    NavHost(navController = nav, startDestination = "library") {
        composable("library") {
            LibraryScreen(
                vm = containerViewModel { LibraryViewModel(it) },
                onOpen = { id -> nav.navigate("detail/$id") },
                onAdd = { kind -> nav.navigate("edit?id=0&kind=${kind.name}") },
                onImport = { nav.navigate("import") },
                onDuplicates = { nav.navigate("duplicates") },
                onSuggestions = { nav.navigate("suggestions") },
                onSettings = { nav.navigate("settings") },
                onStats = { nav.navigate("stats") },
                friendsVm = containerViewModel { FriendsViewModel(it) },
                onOpenFriend = { owner -> nav.navigate("friend/$owner") },
            )
        }
        composable("friend/{owner}", arguments = listOf(navArgument("owner") { type = NavType.StringType })) { entry ->
            val owner = entry.arguments!!.getString("owner")!!
            FriendShelfScreen(
                vm = containerViewModel("friend-$owner") { FriendShelfViewModel(it, owner) },
                onBack = { nav.popBackStack() },
                onOpenEntry = { id -> nav.navigate("friend/$owner/$id") },
                onStats = { nav.navigate("stats/$owner") },
            )
        }
        composable("stats") {
            StatsScreen(
                vm = containerViewModel("stats-me") { StatsViewModel(it, null) },
                onBack = { nav.popBackStack() },
                onOpenEntry = { id -> nav.navigate("detail/$id") },
            )
        }
        composable("stats/{owner}", arguments = listOf(navArgument("owner") { type = NavType.StringType })) { entry ->
            val owner = entry.arguments!!.getString("owner")!!
            StatsScreen(
                vm = containerViewModel("stats-$owner") { StatsViewModel(it, owner) },
                onBack = { nav.popBackStack() },
                onOpenEntry = { id -> nav.navigate("friend/$owner/$id") },
            )
        }
        composable(
            "friend/{owner}/{entry}",
            arguments = listOf(navArgument("owner") { type = NavType.StringType }, navArgument("entry") { type = NavType.LongType }),
        ) { entry ->
            val owner = entry.arguments!!.getString("owner")!!
            val id = entry.arguments!!.getLong("entry")
            FriendEntryScreen(
                vm = containerViewModel("friend-$owner-$id") { FriendEntryViewModel(it, owner, id) },
                onBack = { nav.popBackStack() },
                onOpenMine = { mine -> nav.navigate("detail/$mine") },
            )
        }
        composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments!!.getLong("id")
            DetailScreen(
                vm = containerViewModel("detail-$id") { DetailViewModel(it, id) },
                onBack = { nav.popBackStack() },
                onEdit = { nav.navigate("edit?id=$it") },
            )
        }
        composable(
            "edit?id={id}&kind={kind}",
            arguments = listOf(
                navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                navArgument("kind") { type = NavType.StringType; defaultValue = "COMIC" },
            ),
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            val kind = MediaKind.fromName(entry.arguments?.getString("kind"))
            EditScreen(
                vm = containerViewModel("edit-$id-$kind") { EditViewModel(it, id, kind) },
                onClose = { nav.popBackStack() },
                onSaved = { savedId ->
                    nav.popBackStack()
                    if (id == 0L || savedId != id) {
                        // New entry, or merged into another one: show that entry's page.
                        if (nav.currentDestination?.route?.startsWith("detail") == true) nav.popBackStack()
                        nav.navigate("detail/$savedId")
                    }
                },
                onOpenExisting = { existingId ->
                    nav.popBackStack()
                    nav.navigate("detail/$existingId")
                },
            )
        }
        composable("import") {
            ImportScreen(
                vm = containerViewModel { ImportViewModel(it) },
                onClose = { nav.popBackStack() },
                onDone = { nav.popBackStack("library", inclusive = false) },
            )
        }
        composable("duplicates") {
            DuplicatesScreen(vm = containerViewModel { DuplicatesViewModel(it) }, onBack = { nav.popBackStack() })
        }
        composable("suggestions") {
            SuggestionsScreen(
                vm = containerViewModel { SuggestionsViewModel(it) },
                onBack = { nav.popBackStack() },
                onSearchManually = { id -> nav.navigate("edit?id=$id") },
            )
        }
        composable("settings") {
            SettingsScreen(
                vm = containerViewModel { SettingsViewModel(it) },
                onBack = { nav.popBackStack() },
                onImport = { nav.navigate("import") },
            )
        }
    }
}
