package com.eclipse.launcher.feature

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eclipse.launcher.EclipseApp
import com.eclipse.launcher.core.apps.AppEntry
import com.eclipse.launcher.core.data.GameEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.eclipse.launcher.core.launch.InstalledEmulator
import com.eclipse.launcher.core.launch.LaunchResult
import com.eclipse.launcher.core.library.ScanState
import com.eclipse.launcher.core.library.SystemCatalog
import com.eclipse.launcher.core.settings.EclipseSettings
import com.eclipse.launcher.feature.dashboard.DashboardState
import com.eclipse.launcher.feature.dashboard.SystemTile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** App-wide state shared by every screen and dashboard preset. */
class AppViewModel(private val app: EclipseApp) : ViewModel() {
    companion object { const val ANDROID = "android"; const val REMOTE = "remote"; val APP_SYSTEMS = setOf(ANDROID, REMOTE) }
    private val games = app.db.games()

    val settings: StateFlow<EclipseSettings?> = app.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val scan: StateFlow<ScanState> = app.library.scan

    val message = MutableStateFlow<String?>(null)

    /** PC game apps that run Windows games, and apps that play or stream Steam games. Shown as tiles in those systems. */
    private fun pcApps(all: List<AppEntry>, words: List<String>) = all.filter { a -> val k = (a.packageName + " " + a.label).lowercase(); words.any { it in k } }
    private val windowsWords = listOf("winlator", "winnative", "gamehub", "mobox", "exagear", "box64droid")
    private val steamWords = listOf("gamenative", "steamlink", "steam link", "gamehub")

    private data class AppLists(val all: List<AppEntry> = emptyList(), val streaming: List<AppEntry> = emptyList(), val games: List<AppEntry> = emptyList(), val media: List<com.eclipse.launcher.core.apps.MediaApp> = emptyList())
    private val appLists = MutableStateFlow(AppLists())

    /** Re-reads installed apps (called on start and whenever ECLIPSE comes back to the front). */
    fun refreshApps() = viewModelScope.launch(Dispatchers.IO) {
        runCatching {
            app.emulators.forget()
            val all = app.apps.launchable()
            val streaming = app.apps.streaming(all)
            val emulatorPkgs = app.emulators.knownPackages()
            val st = app.settings.settings.first()
            appLists.value = AppLists(all, streaming, app.apps.games(all, emulatorPkgs + streaming.map { it.packageName }, st.androidAdded, st.androidRemoved), app.apps.media(all))
        }
    }

    val art = app.art.state
    val artService get() = app.art
    val coverCount = games.withCoverCount().stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    val hiddenGames = games.hiddenGames()

    /** Puts an app in or takes it out of the Android system. */
    fun setAndroidGame(pkg: String, game: Boolean) = viewModelScope.launch {
        app.settings.update { st -> if (game) st.copy(androidAdded = st.androidAdded + pkg, androidRemoved = st.androidRemoved - pkg)
            else st.copy(androidRemoved = st.androidRemoved + pkg, androidAdded = st.androidAdded - pkg) }
        refreshApps()
    }
    /** Every launchable app with whether it's currently in the Android system, for Settings → Library. */
    val appPicker = appLists.map { l -> l.all.filter { it.packageName != app.packageName } to l.games.map { it.packageName }.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList<AppEntry>() to emptySet())

    init {
        refreshApps()
        // Art: only on its own when "Find art automatically" is on. Otherwise new games stay plain until you
        // scrape (Settings → Art & data, or a system's menu) or pick art yourself.
        viewModelScope.launch { if (app.settings.settings.first().autoScrape) app.art.fetchMissing() }
        viewModelScope.launch { app.library.scan.collect { if (it is ScanState.Done && app.settings.settings.first().autoScrape) app.art.fetchMissing() } }
    }

    val allGames = games.all()

    /** "Look for art again" for one game: forgets its art and fetches fresh. */
    fun refreshArt(uri: String) = viewModelScope.launch {
        games.clearArt(uri)
        message.value = "Looking for new art…"
        app.art.fetchMissing(uri = uri)
    }

    /** Launch with a specific emulator just this once (the game's saved choice doesn't change). */
    fun launchWith(game: GameEntity, emulatorId: String) {
        val emu = app.emulators.installedFor(game.systemId).firstOrNull { it.id == emulatorId } ?: return
        val emulator = emu
        when (val r = app.launcher.launch(game, emu)) {
            is LaunchResult.Started -> {
                session.edit().putString("uri", game.uri).putLong("start", System.currentTimeMillis()).putString("pkg", emulator.packageName).apply()
                suspended.value = null
                app.dual.nowPlaying.value = game to System.currentTimeMillis()
                viewModelScope.launch { games.markLaunched(game.uri, System.currentTimeMillis()) }
            }
            is LaunchResult.Failed -> message.value = r.reason
        }
    }

    fun fetchArt() = viewModelScope.launch { app.art.retryAll() }
    fun scrapeSystem(id: String) = viewModelScope.launch { message.value = "Looking for art…"; app.art.retryAll(id) }

    // ---- SteamGridDB key (encrypted on the device; the screen only ever learns whether one is saved)
    val hasSteamGridKey = MutableStateFlow(app.secrets.has(com.eclipse.launcher.core.settings.Secrets.STEAMGRIDDB))
    /** The saved ScreenScraper user name (the password is never read back to the screen). */
    val screenScraperUser = MutableStateFlow(app.secrets.get(com.eclipse.launcher.core.settings.Secrets.SS_USER))
    /** True when ScreenScraper has a developer login, built in or typed in. */
    val screenScraperReady = MutableStateFlow(com.eclipse.launcher.core.art.screenScraper(app.secrets).usable)
    val screenScraperStatus = MutableStateFlow<String?>(null)
    fun setScreenScraperDev(id: String?, password: String?) {
        app.secrets.put(com.eclipse.launcher.core.settings.Secrets.SS_DEVID, id?.takeIf { it.isNotBlank() })
        app.secrets.put(com.eclipse.launcher.core.settings.Secrets.SS_DEVPASS, password?.takeIf { it.isNotBlank() && !id.isNullOrBlank() })
        screenScraperReady.value = com.eclipse.launcher.core.art.screenScraper(app.secrets).usable
        testScreenScraper()
    }
    fun testScreenScraper() {
        screenScraperStatus.value = "Checking…"
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            screenScraperStatus.value = com.eclipse.launcher.core.art.screenScraper(app.secrets).check()
        }
    }
    fun setScreenScraperLogin(user: String?, password: String?) {
        app.secrets.put(com.eclipse.launcher.core.settings.Secrets.SS_USER, user?.takeIf { it.isNotBlank() })
        app.secrets.put(com.eclipse.launcher.core.settings.Secrets.SS_PASS, password?.takeIf { it.isNotBlank() && !user.isNullOrBlank() })
        screenScraperUser.value = user?.takeIf { it.isNotBlank() }
        if (screenScraperReady.value) testScreenScraper()
        if (!user.isNullOrBlank()) viewModelScope.launch { app.art.retryAll() }
    }
    fun setSteamGridKey(key: String?) {
        app.secrets.put(com.eclipse.launcher.core.settings.Secrets.STEAMGRIDDB, key)
        hasSteamGridKey.value = !key.isNullOrBlank()
    }

    // ---- Data folder
    fun setDataFolder(uri: Uri) = viewModelScope.launch {
        runCatching {
            app.contentResolver.takePersistableUriPermission(uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }.onFailure { message.value = "Couldn't use that folder."; return@launch }
        app.settings.update { it.copy(dataFolder = uri.toString()) }
        message.value = "Data folder set. Art and backups will also be saved there."
        app.art.retryAll()
    }

    /** Brings in covers, screenshots, logos and game info that ES-DE already downloaded. Only fills art a game doesn't have. */
    fun importEsde(uri: Uri) = viewModelScope.launch {
        runCatching { app.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        message.value = "Reading ES-DE folder…"
        runCatching { app.esde.run(uri) { message.value = it } }
            .onSuccess { r ->
                message.value = if (r.matchedGames == 0) "Found ES-DE, but none of its art matched your games. Scan your games in ECLIPSE first."
                else "ES-DE: ${r.art} pictures and info for ${r.info} games added (${r.matchedGames} games, ${r.systems} systems)."
            }
            .onFailure { message.value = it.message ?: "Couldn't read that folder." }
    }

    fun clearDataFolder() = viewModelScope.launch { app.settings.update { it.copy(dataFolder = null) } }

    /** Backup straight into the data folder, no file picker needed. */
    fun backupToDataFolder() = viewModelScope.launch(Dispatchers.IO) {
        val df = app.dataFolder() ?: run { message.value = "Choose a data folder first, or use Back up to file."; return@launch }
        val name = "eclipse-backup-" + java.text.SimpleDateFormat("yyyy-MM-dd-HHmm", java.util.Locale.US).format(java.util.Date()) + ".json"
        val bytes = java.io.ByteArrayOutputStream().also { app.backup.export(it) }.toByteArray()
        message.value = if (df.write("backups", name, "application/json", bytes)) "Backup saved in your data folder: backups/$name" else "Couldn't write to the data folder."
    }

    /** New order for the systems on Home; systems not shown (hidden or empty) keep their place after them. */
    fun reorderSystems(ids: List<String>) = updateSettings { st ->
        val rest = (st.systemOrder + SystemCatalog.all.map { it.id }).distinct().filter { it !in ids }
        st.copy(systemOrder = ids + rest)
    }

    fun finishSetup() = updateSettings { it.copy(setupDone = true) }

    /** Every installed emulator ECLIPSE knows, for the setup screen. */
    fun installedEmulatorNames(): List<String> =
        SystemCatalog.all.flatMap { app.emulators.installedFor(it.id) }.map { it.name }.distinct().sorted()

    val dashboard: StateFlow<DashboardState?> = combine(
        games.systemCounts(),
        games.recentlyPlayed(12),
        games.recentlyAdded(12),
        combine(games.favorites(), app.db.sources().all(), app.settings.settings, app.library.scan, games.systemFaces()) { f, s, st, sc, faces -> Quad(f, s.isNotEmpty(), st, sc, faces.associateBy { it.systemId }) },
        combine(appLists, app.systemArt.version, games.totalPlaySeconds(), games.mostPlayed()) { a, v, t, m -> Extras(a, v, t, m) },
    ) { counts, recent, added, q, ex ->
        val apps = ex.apps; val artVersion = ex.artVersion
        val settings = q.settings
        val scanned = counts.associate { it.systemId to it.count }
        val countMap = scanned + ("android" to apps.games.size) + (REMOTE to apps.streaming.size) +
            ("windows" to (scanned["windows"] ?: 0) + pcApps(apps.all, windowsWords).size) + ("steam" to (scanned["steam"] ?: 0) + pcApps(apps.all, steamWords).size)
        val ordered = SystemCatalog.all.sortedBy { s ->
            settings.systemOrder.indexOf(s.id).let { if (it < 0) 1000 + SystemCatalog.all.indexOf(s) else it }
        }
        val tiles = ordered
            .filter { it.id !in settings.hiddenSystems }
            .filter { settings.showEmptySystems || (countMap[it.id] ?: 0) > 0 }
            .map { SystemTile(it, countMap[it.id] ?: 0, q.faces[it.id], app.systemArt.file(it.id)?.absolutePath, artVersion) }
        DashboardState(
            systems = tiles,
            continuePlaying = recent.firstOrNull(),
            featured = recent.firstOrNull() ?: added.firstOrNull { it.heroPath != null || it.coverPath != null } ?: added.firstOrNull(),
            recentlyPlayed = recent,
            recentlyAdded = added,
            favorites = q.favorites,
            settings = settings,
            hasSources = q.hasSources,
            scanning = q.scan is ScanState.Running,
            streamApps = apps.streaming,
            apps = apps.all,
            media = apps.media,
            totalPlaySeconds = ex.totalPlay,
            mostPlayed = ex.mostPlayed,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private data class Extras(val apps: AppLists, val artVersion: Int, val totalPlay: Long, val mostPlayed: GameEntity?)
    private data class Quad(val favorites: List<GameEntity>, val hasSources: Boolean, val settings: EclipseSettings, val scan: ScanState, val faces: Map<String, GameEntity>)

    fun gamesFor(systemId: String): Flow<List<GameEntity>> =
        when (systemId) {
            ANDROID -> appLists.map { l -> l.games.map { androidGame(it, ANDROID) } }
            REMOTE -> appLists.map { l -> l.streaming.map { androidGame(it, REMOTE) } }
            // Your shortcut files first, then the PC game apps themselves (Winlator, GameNative, GameHub...)
            "windows", "steam" -> combine(games.forSystem(systemId), appLists) { g, l -> g + pcApps(l.all, if (systemId == "windows") windowsWords else steamWords).map { androidGame(it, systemId) } }
            else -> games.forSystem(systemId)
        }

    /** Android games are shown like any other game; their "file" is the app itself. */
    private fun androidGame(a: AppEntry, system: String) = GameEntity(
        uri = "app:${a.packageName}", systemId = system, title = a.label, titleKey = a.label.lowercase(), fileName = a.packageName,
        region = null, sizeBytes = 0, folderUri = "", addedAt = 0, lastSeenAt = 0,
    )
    fun game(uri: String) = games.byUri(uri)
    fun search(q: String) = games.search(q.lowercase().trim())
    fun sources() = app.db.sources().all()

    fun updateSettings(change: (EclipseSettings) -> EclipseSettings) = viewModelScope.launch { app.settings.update(change) }

    fun addSource(uri: Uri) = viewModelScope.launch {
        runCatching { app.library.addSource(uri) }.onFailure { message.value = "Couldn't use that folder: ${it.message}" }
    }

    fun removeSource(uri: String) = viewModelScope.launch { app.library.removeSource(uri) }
    fun rescan() = viewModelScope.launch { app.library.scanAll() }
    fun setFavorite(uri: String, fav: Boolean) = viewModelScope.launch { games.setFavorite(uri, fav) }
    fun setHidden(uri: String, hidden: Boolean) = viewModelScope.launch {
        games.setHidden(uri, hidden)
        if (hidden) message.value = "Game hidden. Unhide it in Settings → Library."
    }

    // ---- Play time: from the moment ECLIPSE opens a game until ECLIPSE is back on screen. Kept on disk so it survives
    // Android closing ECLIPSE in the background while you play.
    private val session = app.getSharedPreferences("play_session", android.content.Context.MODE_PRIVATE)

    /**
     * The game you left running: when you come back to ECLIPSE without quitting, the emulator usually keeps the game
     * paused in the background. Home shows it as a Resume tile; resuming brings that emulator back instead of restarting.
     */
    val suspended = MutableStateFlow<Pair<GameEntity, String>?>(null)

    fun resumeSuspended() {
        val (g, pkg) = suspended.value ?: return
        val i = app.packageManager.getLaunchIntentForPackage(pkg)?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        if (i == null) { suspended.value = null; launch(g); return }
        runCatching { app.startActivity(i) }.onFailure { suspended.value = null; launch(g); return }
        session.edit().putString("uri", g.uri).putLong("start", System.currentTimeMillis()).putString("pkg", pkg).apply()
        app.dual.nowPlaying.value = g to System.currentTimeMillis()
        suspended.value = null
    }

    fun dismissSuspended() { suspended.value = null }

    fun endSession() {
        app.dual.nowPlaying.value = null
        val uri = session.getString("uri", null) ?: return
        session.getString("pkg", null)?.let { pkg -> viewModelScope.launch { games.byUri(uri).first()?.let { suspended.value = it to pkg } } }
        val secs = (System.currentTimeMillis() - session.getLong("start", 0)) / 1000
        session.edit().clear().apply()
        // Ignore nonsense: under 20 s (the game didn't start) or over 16 h (the device slept with the game open).
        if (secs in 20..16 * 3600) viewModelScope.launch { games.addPlayTime(uri, secs) }
    }

    fun backup(uri: Uri) = viewModelScope.launch(Dispatchers.IO) {
        message.value = runCatching { app.contentResolver.openOutputStream(uri)!!.use { app.backup.export(it) }; "Backup saved." }
            .getOrElse { "Backup failed: ${it.message}" }
    }

    fun restore(uri: Uri) = viewModelScope.launch(Dispatchers.IO) {
        message.value = runCatching { val n = app.contentResolver.openInputStream(uri)!!.use { app.backup.restore(it) }; "Backup restored ($n games matched)." }
            .getOrElse { it.message ?: "Restore failed." }
    }

    fun setEmulator(uri: String, pkg: String?) = viewModelScope.launch { games.setEmulator(uri, pkg) }
    fun emulatorsFor(systemId: String) = app.emulators.installedFor(systemId)
    fun emulatorSuggestions(systemId: String) = app.emulators.suggestionsFor(systemId)

    /** The emulator a game will open with: the game's own choice, then the system default, then the first installed. */
    fun emulatorFor(game: GameEntity): InstalledEmulator? {
        val installed = app.emulators.installedFor(game.systemId)
        val wanted = game.emulatorPackage ?: settings.value?.emulatorChoice?.get(game.systemId)
        return installed.firstOrNull { it.id == wanted } ?: installed.firstOrNull()
    }

    fun launchUri(uri: String) = viewModelScope.launch {
        if (uri.startsWith("app:")) launchApp(uri.removePrefix("app:")) else games.byUri(uri).first()?.let(::launch)
    }

    fun launchApp(pkg: String) { if (!app.apps.launch(pkg)) message.value = "That app couldn't be opened." }

    /** Called as a game starts (the activity plays the launch sound). */
    var onLaunch: (() -> Unit)? = null

    fun launch(game: GameEntity) {
        onLaunch?.invoke()
        if (game.systemId in APP_SYSTEMS || game.uri.startsWith("app:")) { launchApp(game.fileName); return }
        val emulator = emulatorFor(game)
        if (emulator == null) {
            val sys = SystemCatalog.byId(game.systemId)?.name ?: "this system"
            val ideas = app.emulators.suggestionsFor(game.systemId)
            message.value = if (ideas.isEmpty()) "ECLIPSE doesn't know an Android emulator for $sys yet."
                else "No emulator for $sys is installed. Install one of: ${ideas.joinToString(", ")}."
            return
        }
        when (val r = app.launcher.launch(game, emulator)) {
            is LaunchResult.Started -> {
                session.edit().putString("uri", game.uri).putLong("start", System.currentTimeMillis()).putString("pkg", emulator.packageName).apply()
                suspended.value = null
                app.dual.nowPlaying.value = game to System.currentTimeMillis()
                viewModelScope.launch { games.markLaunched(game.uri, System.currentTimeMillis()) }
            }
            is LaunchResult.Failed -> message.value = r.reason
        }
    }
}
