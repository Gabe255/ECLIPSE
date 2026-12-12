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
    companion object { const val ANDROID = "android" }
    private val games = app.db.games()

    val settings: StateFlow<EclipseSettings?> = app.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val scan: StateFlow<ScanState> = app.library.scan

    val message = MutableStateFlow<String?>(null)

    private data class AppLists(val all: List<AppEntry> = emptyList(), val streaming: List<AppEntry> = emptyList(), val games: List<AppEntry> = emptyList())
    private val appLists = MutableStateFlow(AppLists())

    /** Re-reads installed apps (called on start and whenever ECLIPSE comes back to the front). */
    fun refreshApps() = viewModelScope.launch(Dispatchers.IO) {
        runCatching {
            app.emulators.forget()
            val all = app.apps.launchable()
            appLists.value = AppLists(all, app.apps.streaming(all), app.apps.games(all))
        }
    }

    init { refreshApps() }

    val dashboard: StateFlow<DashboardState?> = combine(
        games.systemCounts(),
        games.recentlyPlayed(12),
        games.recentlyAdded(12),
        combine(games.favorites(), app.db.sources().all(), app.settings.settings, app.library.scan) { f, s, st, sc -> Quad(f, s.isNotEmpty(), st, sc) },
        appLists,
    ) { counts, recent, added, q, apps ->
        val settings = q.settings
        val countMap = counts.associate { it.systemId to it.count } + ("android" to apps.games.size)
        val ordered = SystemCatalog.all.sortedBy { s ->
            settings.systemOrder.indexOf(s.id).let { if (it < 0) 1000 + SystemCatalog.all.indexOf(s) else it }
        }
        val tiles = ordered
            .filter { it.id !in settings.hiddenSystems }
            .filter { settings.showEmptySystems || (countMap[it.id] ?: 0) > 0 }
            .map { SystemTile(it, countMap[it.id] ?: 0) }
        DashboardState(
            systems = tiles,
            continuePlaying = recent.firstOrNull(),
            recentlyPlayed = recent,
            recentlyAdded = added,
            favorites = q.favorites,
            settings = settings,
            hasSources = q.hasSources,
            scanning = q.scan is ScanState.Running,
            streamApps = apps.streaming,
            apps = apps.all,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private data class Quad(val favorites: List<GameEntity>, val hasSources: Boolean, val settings: EclipseSettings, val scan: ScanState)

    fun gamesFor(systemId: String): Flow<List<GameEntity>> =
        if (systemId == ANDROID) appLists.map { l -> l.games.map(::androidGame) } else games.forSystem(systemId)

    /** Android games are shown like any other game; their "file" is the app itself. */
    private fun androidGame(a: AppEntry) = GameEntity(
        uri = "app:${a.packageName}", systemId = ANDROID, title = a.label, titleKey = a.label.lowercase(), fileName = a.packageName,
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

    fun launch(game: GameEntity) {
        if (game.systemId == ANDROID) { launchApp(game.fileName); return }
        val emulator = emulatorFor(game)
        if (emulator == null) {
            val sys = SystemCatalog.byId(game.systemId)?.name ?: "this system"
            val ideas = app.emulators.suggestionsFor(game.systemId)
            message.value = if (ideas.isEmpty()) "ECLIPSE doesn't know an Android emulator for $sys yet."
                else "No emulator for $sys is installed. Install one of: ${ideas.joinToString(", ")}."
            return
        }
        when (val r = app.launcher.launch(game, emulator)) {
            is LaunchResult.Started -> viewModelScope.launch { games.markLaunched(game.uri, System.currentTimeMillis()) }
            is LaunchResult.Failed -> message.value = r.reason
        }
    }
}
