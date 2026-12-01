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
import com.splishsplash.toonshelf.ui.theme.ToonThemes
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import androidx.compose.runtime.rememberCoroutineScope
import com.splishsplash.toonshelf.ui.collection.BinderScreen
import com.splishsplash.toonshelf.ui.collection.CardDetailScreen
import com.splishsplash.toonshelf.ui.collection.CardEditScreen
import com.splishsplash.toonshelf.ui.collection.CardEditViewModel
import com.splishsplash.toonshelf.ui.collection.CardImportScreen
import com.splishsplash.toonshelf.ui.collection.CardImportViewModel
import com.splishsplash.toonshelf.ui.collection.CollectionViewModel
import com.splishsplash.toonshelf.ui.collection.ScanScreen
import com.splishsplash.toonshelf.ui.collection.DexImportScreen
import com.splishsplash.toonshelf.ui.collection.DexImportViewModel
import com.splishsplash.toonshelf.ui.collection.ScanViewModel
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
import com.splishsplash.toonshelf.ui.collection.ExpansionsScreen
import com.splishsplash.toonshelf.ui.collection.ExpansionsViewModel
import com.splishsplash.toonshelf.ui.collection.SetScreen
import com.splishsplash.toonshelf.ui.collection.SetViewModel
import com.splishsplash.toonshelf.ui.collection.PokedexScreen
import com.splishsplash.toonshelf.ui.collection.PokedexViewModel
import com.splishsplash.toonshelf.ui.collection.CardSearchScreen
import com.splishsplash.toonshelf.ui.collection.CardSearchViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShare(intent)
        val prefs = (application as ToonShelfApp).container.prefs
        setContent {
            val choice by prefs.theme.collectAsStateWithLifecycle()
            val theme = choice.effective(isSystemInDarkTheme())
            // Light status-bar icons on the dark themes, dark icons on the rest.
            LaunchedEffect(theme) {
                val transparent = android.graphics.Color.TRANSPARENT
                val bars = if (ToonThemes.style(theme).isDark) SystemBarStyle.dark(transparent)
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

/**
 * Back, once: a second tap while the screen is already leaving (fast taps, or a theme change
 * redrawing mid-tap) does nothing, and the first screen is never popped, so the app can't be left
 * with no screen at all (a blank page).
 */
/**
 * Opens [route] in place of the page you're on. Hopping from card to card (evolutions, variants)
 * or season to season doesn't pile up pages, so back takes you out to where you came from.
 */
private fun androidx.navigation.NavHostController.swap(route: String) {
    val here = currentBackStackEntry?.destination?.id
    navigate(route) { if (here != null) popUpTo(here) { inclusive = true } }
}

private fun androidx.navigation.NavHostController.back() {
    if (previousBackStackEntry == null) return
    if (currentBackStackEntry?.lifecycle?.currentState != androidx.lifecycle.Lifecycle.State.RESUMED) return
    popBackStack()
}

@Composable
fun ToonShelfNav() {
    val nav = rememberNavController()
    val c = container()
    val shared by c.sharedText.collectAsStateWithLifecycle()
    LaunchedEffect(shared) {
        if (shared != null && nav.currentDestination?.route != "import") nav.navigate("import")
    }
    // A page shared from a browser / reading app: it becomes the link of the title you just looked for,
    // or of one you pick.
    val sharedLink by c.sharedLink.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    LaunchedEffect(sharedLink) {
        val link = sharedLink ?: return@LaunchedEffect
        val target = c.prefs.lookingFor()?.let { c.repository.get(it) }
        if (target != null) {
            val (updated, ch) = com.splishsplash.toonshelf.data.SharedLink.apply(target, link)
            c.repository.update(updated)
            c.prefs.clearLookingFor()
            c.linkHandled()
            android.widget.Toast.makeText(
                ctx, "Saved as the link for ${target.title}" + (ch?.let { " · ${target.kind.unit} ${com.splishsplash.toonshelf.data.formatNumber(it)}" } ?: ""),
                android.widget.Toast.LENGTH_SHORT,
            ).show()
            nav.navigate("detail/${target.id}")
        } else if (nav.currentDestination?.route != "link/pick") nav.navigate("link/pick")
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
                onRecommendations = { sec -> nav.navigate("recs/${sec.name}") },
                onFindNew = { sec, q -> nav.navigate("recs/${sec.name}?q=" + android.net.Uri.encode(q)) },
                onStats = { nav.navigate("stats") },
                friendsVm = containerViewModel { FriendsViewModel(it) },
                onOpenFriend = { owner -> nav.navigate("friend/$owner") },
                collectionVm = containerViewModel("collection-me") { CollectionViewModel(it, null) },
                onOpenBinder = { id -> nav.navigate("binder/${id ?: -1}") },
                onOpenCard = { id -> nav.navigate("card/$id") },
                onAddCard = { nav.navigate("card/edit?id=0") },
                onImportCards = { nav.navigate("cards/import") },
                onScanCards = { nav.navigate("card/scan") },
                onExpansions = { nav.navigate("expansions") },
                onSearchCards = { nav.navigate("cards/search") },
                onAddCardByHand = {
                    // Straight to the details form: an empty card in the game you collect.
                    c.cards.offerScan(com.splishsplash.toonshelf.collection.PendingScan.Draft(
                        com.splishsplash.toonshelf.data.Card(game = c.prefs.gamesShown().first(), name = "")))
                    nav.navigate("card/edit?id=0")
                },
                onPokedex = { nav.navigate("pokedex") },
                onAddFunko = { nav.navigate("funko/scan") },
                profileVm = containerViewModel { com.splishsplash.toonshelf.ui.profile.ProfileViewModel(it) },
                statsVm = containerViewModel("stats-me") { StatsViewModel(it, null) },
            )
        }
        composable("friend/{owner}", arguments = listOf(navArgument("owner") { type = NavType.StringType })) { entry ->
            val owner = entry.arguments!!.getString("owner")!!
            FriendShelfScreen(
                vm = containerViewModel("friend-$owner") { FriendShelfViewModel(it, owner) },
                onBack = { nav.back() },
                onOpenEntry = { id -> nav.navigate("friend/$owner/$id") },
                onStats = { nav.navigate("stats/$owner") },
                collectionVm = containerViewModel("collection-$owner") { CollectionViewModel(it, owner) },
                onOpenBinder = { id -> nav.navigate("friend/$owner/binder/${id ?: -1}") },
                onOpenCard = { id -> nav.navigate("friend/$owner/card/$id") },
            )
        }
        // ------------------------------------------------------------ card collection
        composable("binder/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments!!.getLong("id").takeIf { it >= 0 }
            BinderScreen(
                vm = containerViewModel("collection-binder-$id") { CollectionViewModel(it, null) },
                binderId = id,
                onBack = { nav.back() },
                onOpenCard = { cid -> nav.navigate("card/$cid") },
                onAddCard = { nav.navigate("card/edit?id=0&binder=${id ?: -1}") },
                onOpenBinder = { child -> nav.navigate("binder/${child ?: -1}") },
                onAddWanted = { nav.navigate("card/edit?id=0&binder=${id ?: -1}&wish=true") },
                onAddPicked = { nav.navigate("card/edit?id=0") },
                onPreviewCard = { r -> c.cards.preview = r; nav.navigate("card/preview") },
            )
        }
        composable("recs/{section}?q={q}", arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })) { entry ->
            val sec = com.splishsplash.toonshelf.data.Section.entries.firstOrNull { it.name == entry.arguments?.getString("section") }
                ?: com.splishsplash.toonshelf.data.Section.READ
            com.splishsplash.toonshelf.ui.recs.RecsScreen(
                vm = entry.arguments?.getString("q").orEmpty().let { q ->
                    containerViewModel("recs-${sec.name}-$q") { com.splishsplash.toonshelf.ui.recs.RecsViewModel(it, sec, q) }
                },
                onBack = { nav.back() },
                onAddDraft = { kind -> nav.navigate("edit?id=0&kind=${kind.name}") },
                onOpenEntry = { id -> nav.navigate("detail/$id") },
                onReadIn = { cid, url -> nav.navigate("reader/$cid?url=" + android.net.Uri.encode(url)) },
            )
        }
        composable(
            "reader/{id}?url={url}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }, navArgument("url") { type = NavType.StringType; defaultValue = "" }),
        ) { entry ->
            com.splishsplash.toonshelf.ui.detail.ReaderScreen(
                comicId = entry.arguments?.getLong("id") ?: 0L, url = entry.arguments?.getString("url").orEmpty(), onClose = { nav.back() },
            )
        }
        composable("link/pick") {
            com.splishsplash.toonshelf.ui.detail.LinkPickScreen(
                onBack = { c.linkHandled(); nav.back() },
                onSaved = { id -> nav.back(); nav.navigate("detail/$id") },
                onAddNew = { nav.back(); nav.navigate("edit?id=0&kind=COMIC") },
            )
        }
        composable("card/preview") {
            val r = remember { c.cards.preview }
            if (r == null) { LaunchedEffect(Unit) { nav.back() }; return@composable }
            CardDetailScreen(
                vm = containerViewModel("collection-preview") { CollectionViewModel(it, null) },
                cardId = 0L,
                onBack = { nav.back() },
                onEdit = {},
                onDelete = {},
                onOpenBinder = { bid -> nav.navigate("binder/$bid") },
                onOpenCard = { cid -> nav.swap("card/$cid") },
                onPreviewCard = { r -> c.cards.preview = r; nav.navigate("card/preview") },
                preview = r,
            )
        }
        composable("card/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments!!.getLong("id")
            val scope = rememberCoroutineScope()
            CardDetailScreen(
                vm = containerViewModel("collection-card-$id") { CollectionViewModel(it, null) },
                cardId = id,
                onBack = { nav.back() },
                onEdit = { cid -> nav.navigate("card/edit?id=$cid") },
                onDelete = { card -> scope.launch { c.cards.delete(card) }; nav.back() },
                onOpenBinder = { bid -> nav.navigate("binder/$bid") },
                onOpenCard = { cid -> nav.swap("card/$cid") },
                onPreviewCard = { r -> c.cards.preview = r; nav.navigate("card/preview") },
            )
        }
        composable(
            "card/edit?id={id}&binder={binder}&wish={wish}&scan={scan}",
            arguments = listOf(
                navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                navArgument("binder") { type = NavType.LongType; defaultValue = -1L },
                navArgument("wish") { type = NavType.BoolType; defaultValue = false },
                navArgument("scan") { type = NavType.IntType; defaultValue = 0 },
            ),
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            val binder = entry.arguments?.getLong("binder")?.takeIf { it >= 0 }
            val wish = entry.arguments?.getBoolean("wish") ?: false
            // Each scan opens a fresh form (its own key), and saving goes back to the scanner for the next card.
            val scan = entry.arguments?.getInt("scan") ?: 0
            val context = androidx.compose.ui.platform.LocalContext.current
            CardEditScreen(
                vm = containerViewModel("card-edit-$id-$binder-$wish-$scan") { CardEditViewModel(it, id, binder, wish, null) },
                onClose = { nav.back() },
                onSaved = { saved ->
                    nav.back()
                    if (scan != 0) android.widget.Toast.makeText(context, "Added. Scan the next one.", android.widget.Toast.LENGTH_SHORT).show()
                    else if (id == 0L) nav.navigate("card/$saved")
                },
            )
        }
        composable("card/scan?binder={binder}", arguments = listOf(navArgument("binder") { type = NavType.LongType; defaultValue = -1L })) { entry ->
            val binder = entry.arguments?.getLong("binder") ?: -1L
            ScanScreen(
                vm = containerViewModel { ScanViewModel(it, binder.takeIf { b -> b > 0 }) },
                onBack = { nav.back() },
                onOpenAdd = { into -> nav.navigate("card/edit?id=0&binder=${into ?: -1}&scan=${System.nanoTime().toInt() or 1}") },
                onSettings = { nav.navigate("settings") },
            )
        }
        composable("funko/scan") {
            com.splishsplash.toonshelf.ui.collection.FunkoScanScreen(
                vm = containerViewModel { com.splishsplash.toonshelf.ui.collection.FunkoScanViewModel(it) },
                onBack = { nav.back() },
                onOpenAdd = { nav.navigate("card/edit?id=0&scan=${System.nanoTime().toInt() or 1}") },
                onSettings = { nav.navigate("settings") },
            )
        }
        composable("cards/import") {
            CardImportScreen(vm = containerViewModel { CardImportViewModel(it) }, onClose = { nav.back() }, onDex = { nav.navigate("cards/dex") })
        }
        composable("expansions") {
            ExpansionsScreen(
                vm = containerViewModel { ExpansionsViewModel(it) },
                onBack = { nav.back() },
                onOpenSet = { g, id -> nav.navigate("expansion/${g.name}/${android.net.Uri.encode(id)}") },
            )
        }
        composable(
            "expansion/{game}/{id}",
            arguments = listOf(navArgument("game") { type = NavType.StringType }, navArgument("id") { type = NavType.StringType }),
        ) { entry ->
            val g = com.splishsplash.toonshelf.data.CardGame.fromName(entry.arguments!!.getString("game"))
            val id = entry.arguments!!.getString("id")!!
            SetScreen(
                vm = containerViewModel("set-${g.name}-$id") { SetViewModel(it, g, id) },
                onBack = { nav.back() },
                onOpenCard = { cid -> nav.navigate("card/$cid") },
                onAddPicked = { nav.navigate("card/edit?id=0") },
                onPreviewCard = { r -> c.cards.preview = r; nav.navigate("card/preview") },
            )
        }
        composable("cards/search") {
            CardSearchScreen(
                vm = containerViewModel { CardSearchViewModel(it) },
                onBack = { nav.back() },
                onOpenCard = { cid -> nav.navigate("card/$cid") },
                onAddPicked = { nav.navigate("card/edit?id=0") },
                onPreviewCard = { r -> c.cards.preview = r; nav.navigate("card/preview") },
            )
        }
        composable("pokedex") {
            PokedexScreen(vm = containerViewModel { PokedexViewModel(it) }, onBack = { nav.back() }, onOpenCard = { cid -> nav.navigate("card/$cid") }, onOpenBinder = { bid -> nav.navigate("binder/$bid") })
        }
        composable("cards/dex") {
            DexImportScreen(vm = containerViewModel { DexImportViewModel(it) }, onClose = { nav.popBackStack("library", inclusive = false) })
        }
        composable(
            "friend/{owner}/binder/{id}",
            arguments = listOf(navArgument("owner") { type = NavType.StringType }, navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            val owner = entry.arguments!!.getString("owner")!!
            val id = entry.arguments!!.getLong("id").takeIf { it >= 0 }
            BinderScreen(
                vm = containerViewModel("collection-$owner-binder-$id") { CollectionViewModel(it, owner) },
                binderId = id,
                onBack = { nav.back() },
                onOpenCard = { cid -> nav.navigate("friend/$owner/card/$cid") },
                onAddCard = {},
                onOpenBinder = { child -> nav.navigate("friend/$owner/binder/${child ?: -1}") },
            )
        }
        composable(
            "friend/{owner}/card/{id}",
            arguments = listOf(navArgument("owner") { type = NavType.StringType }, navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            val owner = entry.arguments!!.getString("owner")!!
            val id = entry.arguments!!.getLong("id")
            CardDetailScreen(
                vm = containerViewModel("collection-$owner-card-$id") { CollectionViewModel(it, owner) },
                cardId = id,
                onBack = { nav.back() },
                onEdit = {},
                onDelete = {},
            )
        }
        composable("stats") {
            StatsScreen(
                vm = containerViewModel("stats-me") { StatsViewModel(it, null) },
                onBack = { nav.back() },
                onOpenEntry = { id -> nav.navigate("detail/$id") },
            )
        }
        composable("stats/{owner}", arguments = listOf(navArgument("owner") { type = NavType.StringType })) { entry ->
            val owner = entry.arguments!!.getString("owner")!!
            StatsScreen(
                vm = containerViewModel("stats-$owner") { StatsViewModel(it, owner) },
                onBack = { nav.back() },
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
                onBack = { nav.back() },
                onOpenMine = { mine -> nav.navigate("detail/$mine") },
            )
        }
        composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments!!.getLong("id")
            DetailScreen(
                vm = containerViewModel("detail-$id") { DetailViewModel(it, id) },
                onBack = { nav.back() },
                onEdit = { nav.navigate("edit?id=$it") },
                onFindOnline = { nav.navigate("edit?id=$it&find=true") },
                onReadIn = { cid, url -> nav.navigate("reader/$cid?url=" + android.net.Uri.encode(url)) },
                onOpen = { other -> nav.swap("detail/$other") },
            )
        }
        composable(
            "edit?id={id}&kind={kind}&find={find}",
            arguments = listOf(
                navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                navArgument("kind") { type = NavType.StringType; defaultValue = "COMIC" },
                navArgument("find") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            val kind = MediaKind.fromName(entry.arguments?.getString("kind"))
            val find = entry.arguments?.getBoolean("find") ?: false
            EditScreen(
                vm = containerViewModel("edit-$id-$kind-$find") { EditViewModel(it, id, kind, findOnly = find) },
                onClose = { nav.back() },
                onSaved = { savedId ->
                    nav.back()
                    if (id == 0L || savedId != id) {
                        // New entry, or merged into another one: show that entry's page.
                        if (nav.currentDestination?.route?.startsWith("detail") == true) nav.back()
                        nav.navigate("detail/$savedId")
                    }
                },
                onOpenExisting = { existingId ->
                    nav.back()
                    nav.navigate("detail/$existingId")
                },
            )
        }
        composable("import") {
            ImportScreen(
                vm = containerViewModel { ImportViewModel(it) },
                onClose = { nav.back() },
                onDone = { nav.popBackStack("library", inclusive = false) },
            )
        }
        composable("duplicates") {
            DuplicatesScreen(vm = containerViewModel { DuplicatesViewModel(it) }, onBack = { nav.back() })
        }
        composable("suggestions") {
            SuggestionsScreen(
                vm = containerViewModel { SuggestionsViewModel(it) },
                onBack = { nav.back() },
                onSearchManually = { id -> nav.navigate("edit?id=$id") },
            )
        }
        composable("settings") {
            SettingsScreen(
                vm = containerViewModel { SettingsViewModel(it) },
                onBack = { nav.back() },
                onImport = { nav.navigate("import") },
            )
        }
    }
}
