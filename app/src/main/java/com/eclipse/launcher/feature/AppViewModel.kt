package com.eclipse.launcher.feature

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eclipse.launcher.EclipseApp
import com.eclipse.launcher.core.apps.AppEntry
import com.eclipse.launcher.core.data.GameEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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
    private val games = app.db.games()

    val settings: StateFlow<EclipseSettings?> = app.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val scan: StateFlow<ScanState> = app.library.scan

    val message = MutableStateFlow<String?>(null)

    private data class AppLists(val all: List<AppEntry> = emptyList(), val streaming: List<AppEntry> = emptyList())
    private val appLists = MutableStateFlow(AppLists())

    /** Re-reads installed apps (called on start and whenever ECLIPSE comes back to the front). */
    fun refreshApps() = viewModelScope.launch(Dispatchers.IO) {
        runCatching { val all = app.apps.launchable(); appLists.value = AppLists(all, app.apps.streaming(all)) }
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
        val countMap = counts.associate { it.systemId to it.count }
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

    fun gamesFor(systemId: String) = games.forSystem(systemId)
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
    fun emulatorsFor(systemId: String) = app.launcher.installedFor(systemId)

    fun launchUri(uri: String) = viewModelScope.launch { games.byUri(uri).first()?.let(::launch) }

    fun launchApp(pkg: String) { if (!app.apps.launch(pkg)) message.value = "That app couldn't be opened." }

    fun launch(game: GameEntity) {
        when (val r = app.launcher.launch(game, game.emulatorPackage)) {
            is LaunchResult.Started -> viewModelScope.launch { games.markLaunched(game.uri, System.currentTimeMillis()) }
            is LaunchResult.Failed -> message.value = r.reason
        }
    }
}
