package com.splishsplash.toonshelf

import android.app.Application
import android.content.Context
import com.splishsplash.toonshelf.backup.AutoBackup
import com.splishsplash.toonshelf.backup.BackupJson
import com.splishsplash.toonshelf.collection.CardRepository
import com.splishsplash.toonshelf.backup.FriendStore
import com.splishsplash.toonshelf.backup.ShelfFile
import com.splishsplash.toonshelf.data.ComicRepository
import com.splishsplash.toonshelf.data.ToonDatabase
import com.splishsplash.toonshelf.data.MetaSource
import com.splishsplash.toonshelf.online.AniListSource
import com.splishsplash.toonshelf.online.Enricher
import com.splishsplash.toonshelf.online.KitsuSource
import com.splishsplash.toonshelf.online.MangaDexSource
import com.splishsplash.toonshelf.online.MangaUpdatesSource
import com.splishsplash.toonshelf.online.MyAnimeListSource
import com.splishsplash.toonshelf.online.OnlineLookup
import com.splishsplash.toonshelf.online.TmdbSource
import com.splishsplash.toonshelf.online.TvMazeSource
import com.splishsplash.toonshelf.importer.ParseResult
import com.splishsplash.toonshelf.ui.theme.ThemeChoice
import com.splishsplash.toonshelf.ui.theme.ToonTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ToonShelfApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.autoBackup.scheduleDaily()
        com.splishsplash.toonshelf.backup.WeeklyBackup.schedule(this)
        container.cards.schedulePrices()
        ReleaseWorker.schedule(this)
        container.appScope.launch { container.repository.repairMissingCovers() }
        container.appScope.launch { runCatching { container.cards.repairDexNames() } }
        // Pokédex folders need the species list; it's cached on the phone after the first load.
        container.appScope.launch { runCatching { container.cards.pokedex() } }
    }
}

/** Holds the app's singletons: database, repository, AniList client, enricher, backup. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db = ToonDatabase.create(context)
    /** Everything: comics, cards and binders, for backups and Export. */
    suspend fun fullBackupJson(): String =
        BackupJson.encode(repository.getAll(), cards = cards.getAll(), binders = cards.getBinders())

    val autoBackup: AutoBackup = AutoBackup(context, { repository }, { fullBackupJson() }) {
        // The shared shelf file friends follow: your name and your "include reviews" choice.
        ShelfFile.encode(
            repository.getAll(), prefs.shareName.ifBlank { "My" }, prefs.shelfOwnerId, prefs.shareReviews,
            cards = cards.getAll(), binders = cards.getBinders(), avatar = prefs.avatar.value,
        )
    }
    val repository = ComicRepository(context, db) { autoBackup.scheduleSoon() }
    val cards = CardRepository(context, db, appScope) { autoBackup.scheduleSoon() }
    val prefs = AppPrefs(context)
    val lookup = OnlineLookup(
        listOf(
            MangaDexSource(), AniListSource(), MangaUpdatesSource(), KitsuSource(),
            MyAnimeListSource { prefs.malClientId.value }, TmdbSource { prefs.tmdbKey.value }, TvMazeSource(),
        ),
        enabled = { prefs.activeSources() },
    )
    val enricher = Enricher(repository, lookup, appScope)

    /** Text shared into the app from Notes/Docs, waiting for the Import screen. */
    private val _sharedText = MutableStateFlow<String?>(null)
    val sharedText: StateFlow<String?> = _sharedText.asStateFlow()
    fun offerSharedText(text: String?) {
        if (text.isNullOrBlank()) return
        // One page address (from a browser or the Webtoon app): it's a title's link, not a list to import.
        val link = com.splishsplash.toonshelf.data.SharedLink.of(text)
        if (link != null) { sharedLinkTitle = com.splishsplash.toonshelf.data.SharedLink.titleIn(text, link); _sharedLink.value = link }
        else _sharedText.value = text
    }

    /** An entry to open the Add screen with, filled in ("Already read", a shared page for something new). */
    @Volatile private var draft: com.splishsplash.toonshelf.data.Comic? = null
    fun offerDraft(c: com.splishsplash.toonshelf.data.Comic) { draft = c }
    fun takeDraft(): com.splishsplash.toonshelf.data.Comic? = draft.also { draft = null }

    /** The title a shared page gave ("Solo Leveling | Reader" → "Solo Leveling"), for adding it as new. */
    @Volatile var sharedLinkTitle: String? = null

    /** A page shared to ToonShelf: saved as a title's link (the one you last looked for, or one you pick). */
    private val _sharedLink = MutableStateFlow<String?>(null)
    val sharedLink: StateFlow<String?> = _sharedLink.asStateFlow()
    fun linkHandled() { _sharedLink.value = null }
    fun consumeSharedText(): String? = _sharedText.value.also { _sharedText.value = null }

    /** Friends' shelves sent to this phone. */
    val friends = FriendStore(context)

    /** A friend's shelf that just arrived, for the app to open. */
    private val _openFriend = MutableStateFlow<String?>(null)
    val openFriend: StateFlow<String?> = _openFriend.asStateFlow()
    fun friendOpened() { _openFriend.value = null }

    /** A file opened with ToonShelf: a friend's shelf goes to Friends; anything else to Import. */
    suspend fun openIncomingFile(text: String) {
        if (ShelfFile.isShelf(text)) {
            val shelf = runCatching { friends.add(text) }.getOrNull()
            if (shelf != null) { _openFriend.value = shelf.ownerId; return }
        }
        offerSharedText(text)
    }

    /** A list fetched from MyAnimeList, waiting for the Import screen's preview. */
    private val _pendingImport = MutableStateFlow<ParseResult?>(null)
    val pendingImport: StateFlow<ParseResult?> = _pendingImport.asStateFlow()
    fun offerImport(result: ParseResult) { _pendingImport.value = result }
    fun consumeImport(): ParseResult? = _pendingImport.value.also { _pendingImport.value = null }
}

class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("app", Context.MODE_PRIVATE)
    private val _dismissedGroups = MutableStateFlow(prefs.getStringSet("dismissedGroups", emptySet())!!.toSet())
    val dismissedGroups: StateFlow<Set<String>> = _dismissedGroups.asStateFlow()

    private val _theme = MutableStateFlow(
        ThemeChoice(ToonTheme.fromName(prefs.getString("theme", null)), prefs.getBoolean("matchSystem", true))
    )
    /** Theme choice; changes apply immediately and are remembered across launches. */
    val theme: StateFlow<ThemeChoice> = _theme.asStateFlow()

    fun setTheme(picked: ToonTheme) = saveTheme(_theme.value.copy(picked = picked))
    fun setMatchSystem(on: Boolean) = saveTheme(_theme.value.copy(matchSystem = on))

    private fun saveTheme(choice: ThemeChoice) {
        prefs.edit().putString("theme", choice.picked.name).putBoolean("matchSystem", choice.matchSystem).apply()
        _theme.value = choice
    }

    /** Sources switched off in Settings; all are on by default (MyAnimeList also needs a Client ID). */
    private val _disabledSources = MutableStateFlow(
        prefs.getStringSet("disabledSources", emptySet())!!.mapNotNull { MetaSource.fromName(it) }.toSet()
    )
    val disabledSources: StateFlow<Set<MetaSource>> = _disabledSources.asStateFlow()

    private val _malClientId = MutableStateFlow(prefs.getString("malClientId", null))
    val malClientId: StateFlow<String?> = _malClientId.asStateFlow()

    private val _malUsername = MutableStateFlow(prefs.getString("malUsername", null))
    val malUsername: StateFlow<String?> = _malUsername.asStateFlow()

    private val _tmdbKey = MutableStateFlow(prefs.getString("tmdbKey", null))
    val tmdbKey: StateFlow<String?> = _tmdbKey.asStateFlow()

    fun setMalUsername(name: String?) {
        val v = name?.trim()?.ifEmpty { null }
        prefs.edit().putString("malUsername", v).apply()
        _malUsername.value = v
    }

    fun setTmdbKey(key: String?) {
        val v = key?.trim()?.ifEmpty { null }
        prefs.edit().putString("tmdbKey", v).apply()
        _tmdbKey.value = v
    }

    /** MangaDex personal API client and username for importing your library. The password is never stored. */
    var mangaDexClientId: String
        get() = prefs.getString("mdClientId", null).orEmpty()
        set(v) { prefs.edit().putString("mdClientId", v.trim()).apply() }
    var mangaDexSecret: String
        get() = prefs.getString("mdSecret", null).orEmpty()
        set(v) { prefs.edit().putString("mdSecret", v.trim()).apply() }
    var mangaDexUser: String
        get() = prefs.getString("mdUser", null).orEmpty()
        set(v) { prefs.edit().putString("mdUser", v.trim()).apply() }

    /** Your PSA Public API token (psacard.com/publicapi), for looking slabs up by cert number. */
    private val _psaToken = MutableStateFlow(prefs.getString("psaToken", null))
    val psaToken: StateFlow<String?> = _psaToken.asStateFlow()
    fun setPsaToken(token: String?) {
        val v = token?.trim()?.removePrefix("bearer ")?.removePrefix("Bearer ")?.trim()?.ifEmpty { null }
        prefs.edit().putString("psaToken", v).apply()
        _psaToken.value = v
    }

    /** PSA's free tier allows 100 calls a day; counted here so the scanner can say how many are left. */
    fun psaCallsToday(): Int =
        if (prefs.getString("psaDay", null) == today()) prefs.getInt("psaCalls", 0) else 0
    fun countPsaCalls(n: Int) {
        prefs.edit().putString("psaDay", today()).putInt("psaCalls", psaCallsToday() + n).apply()
    }
    private fun today(): String = java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString()

    fun hasKey(source: MetaSource): Boolean = when (source) {
        MetaSource.MYANIMELIST -> !_malClientId.value.isNullOrBlank()
        MetaSource.TMDB -> !_tmdbKey.value.isNullOrBlank()
        else -> true
    }

    /** On: reaching the known last chapter / episode marks the entry Completed. Off: ask each time. */
    private val _autoComplete = MutableStateFlow(prefs.getBoolean("autoComplete", false))
    val autoComplete: StateFlow<Boolean> = _autoComplete.asStateFlow()
    fun setAutoComplete(on: Boolean) {
        prefs.edit().putBoolean("autoComplete", on).apply()
        _autoComplete.value = on
    }

    /** This install's id on shared shelves, so a friend's copy is replaced (not duplicated) when you send again. */
    val shelfOwnerId: String
        get() = prefs.getString("shelfOwnerId", null) ?: java.util.UUID.randomUUID().toString().also {
            prefs.edit().putString("shelfOwnerId", it).apply()
        }

    var shareName: String
        get() = prefs.getString("shareName", null).orEmpty()
        set(v) { prefs.edit().putString("shareName", v.trim()).apply() }

    /** Your Google Gemini API key, for the AI photo scan of out-of-box Pops. Null until you add one. */
    private val _geminiKey = MutableStateFlow(prefs.getString("geminiKey", null))
    val geminiKey: StateFlow<String?> = _geminiKey.asStateFlow()
    fun setGeminiKey(key: String?) {
        val v = key?.trim()?.ifEmpty { null }
        prefs.edit().putString("geminiKey", v).apply()
        _geminiKey.value = v
    }

    /** Settings shows the explanation under each setting unless you switch tips off. */
    /** When you last cleared each tab's bottom-bar "new" count (section name → time). */
    private val _badgeSeen = MutableStateFlow(
        com.splishsplash.toonshelf.data.Section.entries.associate { it.name to prefs.getLong("badgeSeen_" + it.name, 0L) }
    )
    val badgeSeen: StateFlow<Map<String, Long>> = _badgeSeen.asStateFlow()
    fun clearBadge(section: com.splishsplash.toonshelf.data.Section, now: Long = System.currentTimeMillis()) {
        prefs.edit().putLong("badgeSeen_" + section.name, now).apply()
        _badgeSeen.value = _badgeSeen.value + (section.name to now)
    }

    private val _settingsTips = MutableStateFlow(prefs.getBoolean("settingsTips", true))
    val settingsTips: StateFlow<Boolean> = _settingsTips.asStateFlow()
    fun setSettingsTips(on: Boolean) {
        prefs.edit().putBoolean("settingsTips", on).apply()
        _settingsTips.value = on
    }

    /** The Profile tab's boxes, top to bottom (keys from ProfileBox); empty = the standard order. */
    var profileOrder: List<String>
        get() = prefs.getString("profileOrder", null).orEmpty().split(',').filter { it.isNotBlank() }
        set(v) { prefs.edit().putString("profileOrder", v.joinToString(",")).apply() }

    /** Your profile picture: a photo, a Pokémon or a coloured initial. Travels on your shared shelf. */
    private val _avatar = MutableStateFlow(
        com.splishsplash.toonshelf.data.Avatar(
            photo = prefs.getString("avatarPhoto", null),
            dex = prefs.getInt("avatarDex", 0).takeIf { it > 0 },
            color = prefs.getInt("avatarColor", 0),
        )
    )
    val avatar: StateFlow<com.splishsplash.toonshelf.data.Avatar> = _avatar.asStateFlow()
    fun setAvatar(a: com.splishsplash.toonshelf.data.Avatar) {
        prefs.edit().putString("avatarPhoto", a.photo).putInt("avatarDex", a.dex ?: 0).putInt("avatarColor", a.color).apply()
        _avatar.value = a
    }

    /** The card games you collect; empty = all of them. Narrows Add card, the scanner, Expansions and the Collection tab's sections. */
    private val _myGames = MutableStateFlow(
        prefs.getStringSet("myGames", emptySet())!!.mapNotNull { n -> com.splishsplash.toonshelf.data.CardGame.entries.firstOrNull { it.name == n } }.toSet()
    )
    val myGames: StateFlow<Set<com.splishsplash.toonshelf.data.CardGame>> = _myGames.asStateFlow()
    fun setMyGames(games: Set<com.splishsplash.toonshelf.data.CardGame>) {
        prefs.edit().putStringSet("myGames", games.map { it.name }.toSet()).apply()
        _myGames.value = games
    }
    /** The games to offer: yours, or every game when none are picked. */
    fun gamesShown(): List<com.splishsplash.toonshelf.data.CardGame> =
        _myGames.value.takeIf { it.isNotEmpty() }?.let { mine -> com.splishsplash.toonshelf.data.CardGame.entries.filter { it in mine } }
            ?: com.splishsplash.toonshelf.data.CardGame.entries

    /** Read / Watch as covers in a grid (true) or as rows (false). */
    private val _posterView = MutableStateFlow(prefs.getBoolean("posterView", false))
    val posterView: StateFlow<Boolean> = _posterView.asStateFlow()
    fun setPosterView(on: Boolean) { prefs.edit().putBoolean("posterView", on).apply(); _posterView.value = on }

    /** Notify about new chapters and episodes (the daily check runs either way, for the "new" badges). */
    private val _releaseAlerts = MutableStateFlow(prefs.getBoolean("releaseAlerts", false))
    val releaseAlerts: StateFlow<Boolean> = _releaseAlerts.asStateFlow()
    fun setReleaseAlerts(on: Boolean) { prefs.edit().putBoolean("releaseAlerts", on).apply(); _releaseAlerts.value = on }

    /** Notify when a card's price crosses an alert you set on it. */
    private val _priceAlerts = MutableStateFlow(prefs.getBoolean("priceAlerts", true))
    val priceAlerts: StateFlow<Boolean> = _priceAlerts.asStateFlow()
    fun setPriceAlerts(on: Boolean) { prefs.edit().putBoolean("priceAlerts", on).apply(); _priceAlerts.value = on }

    var shareReviews: Boolean
        get() = prefs.getBoolean("shareReviews", true)
        set(v) { prefs.edit().putBoolean("shareReviews", v).apply() }

    /** The last Read/Watch tab, so the app reopens where you left it. */
    var lastSection: String?
        get() = prefs.getString("lastSection", null)
        set(v) { prefs.edit().putString("lastSection", v).apply() }

    fun setSourceEnabled(source: MetaSource, on: Boolean) {
        val next = if (on) _disabledSources.value - source else _disabledSources.value + source
        prefs.edit().putStringSet("disabledSources", next.map { it.name }.toSet()).apply()
        _disabledSources.value = next
    }

    fun setMalClientId(id: String?) {
        val v = id?.trim()?.ifEmpty { null }
        prefs.edit().putString("malClientId", v).apply()
        _malClientId.value = v
    }

    /** Lookup order (MangaDex, AniList, MangaUpdates, Kitsu, MyAnimeList, TMDB, TVmaze) minus the ones switched off or missing a key. */
    fun activeSources(): List<MetaSource> = MetaSource.entries.filter { s -> s !in _disabledSources.value && hasKey(s) }

    /** Comics open inside ToonShelf (full screen, no address bar), not in the browser. */
    private val _readInApp = MutableStateFlow(prefs.getBoolean("readInApp", true))
    val readInApp: StateFlow<Boolean> = _readInApp.asStateFlow()
    fun setReadInApp(on: Boolean) { prefs.edit().putBoolean("readInApp", on).apply(); _readInApp.value = on }

    /** Try the site's Firefox home-screen app first (Firefox's web-app mode). */
    private val _firefoxApp = MutableStateFlow(prefs.getBoolean("firefoxApp", true))
    val firefoxApp: StateFlow<Boolean> = _firefoxApp.asStateFlow()
    fun setFirefoxApp(on: Boolean) { prefs.edit().putBoolean("firefoxApp", on).apply(); _firefoxApp.value = on }

    /** The sites you read on, main one first: Read now searches them for a comic with no link. */
    private val _readSites = MutableStateFlow(com.splishsplash.toonshelf.data.ReadSite.decode(prefs.getString("readSites", null)))
    val readSites: StateFlow<List<com.splishsplash.toonshelf.data.ReadSite>> = _readSites.asStateFlow()
    fun setReadSites(list: List<com.splishsplash.toonshelf.data.ReadSite>) {
        prefs.edit().putString("readSites", com.splishsplash.toonshelf.data.ReadSite.encode(list)).apply()
        _readSites.value = list
    }

    /** The title you last searched a reading site for, and when: a page shared soon after is its link. */
    fun noteLookingFor(id: Long) { prefs.edit().putLong("lookingFor", id).putLong("lookingForAt", System.currentTimeMillis()).apply() }
    fun lookingFor(now: Long = System.currentTimeMillis()): Long? {
        val id = prefs.getLong("lookingFor", 0L).takeIf { it > 0 } ?: return null
        return id.takeIf { now - prefs.getLong("lookingForAt", 0L) < com.splishsplash.toonshelf.data.SharedLink.FRESH_MS }
    }
    fun clearLookingFor() { prefs.edit().remove("lookingFor").remove("lookingForAt").apply() }

    /** Recommendations you said "Not for me" to ("anilist:123", "tmdb-tv:45"). */
    private val _recsHidden = MutableStateFlow(prefs.getStringSet("recsHidden", emptySet())!!.toSet())
    val recsHidden: StateFlow<Set<String>> = _recsHidden.asStateFlow()
    /** Their titles, for the Hidden list (key → title; ones hidden before 1.32.9 have none). */
    fun recHiddenTitles(): Map<String, String> = runCatching {
        val o = org.json.JSONObject(prefs.getString("recsHiddenTitles", null) ?: "{}")
        o.keys().asSequence().associateWith { o.optString(it) }
    }.getOrDefault(emptyMap())
    fun hideRec(key: String, title: String? = null) {
        val next = _recsHidden.value + key
        val titles = org.json.JSONObject(recHiddenTitles()).apply { if (!title.isNullOrBlank()) put(key, title) }
        prefs.edit().putStringSet("recsHidden", next).putString("recsHiddenTitles", titles.toString()).apply()
        _recsHidden.value = next
    }
    /** Brings hidden recommendations back ([keys]; all of them when null). */
    fun unhideRecs(keys: Set<String>? = null) {
        val next = if (keys == null) emptySet() else _recsHidden.value - keys
        val titles = org.json.JSONObject(recHiddenTitles().filterKeys { it in next })
        prefs.edit().putStringSet("recsHidden", next).putString("recsHiddenTitles", titles.toString()).apply()
        _recsHidden.value = next
    }

    fun dismissGroup(signature: String) {
        val next = _dismissedGroups.value + signature
        prefs.edit().putStringSet("dismissedGroups", next).apply()
        _dismissedGroups.value = next
    }
}
