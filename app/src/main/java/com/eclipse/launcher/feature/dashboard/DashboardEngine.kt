package com.eclipse.launcher.feature.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import com.eclipse.launcher.core.apps.AppEntry
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.library.GameSystem
import com.eclipse.launcher.core.settings.EclipseSettings

/** Everything a dashboard may show. Built once from the shared library + settings; presets never load data themselves. */
@Immutable
data class DashboardState(
    val systems: List<SystemTile>,
    val continuePlaying: GameEntity?,
    /** The hero's game: the last one played, or else something new with art, so Home has a picture from the start. */
    val featured: GameEntity? = continuePlaying,
    val recentlyPlayed: List<GameEntity>,
    val recentlyAdded: List<GameEntity>,
    val favorites: List<GameEntity>,
    val settings: EclipseSettings,
    val hasSources: Boolean,
    val scanning: Boolean,
    val streamApps: List<AppEntry> = emptyList(),
    val apps: List<AppEntry> = emptyList(),
    val media: List<com.eclipse.launcher.core.apps.MediaApp> = emptyList(),
    val totalPlaySeconds: Long = 0,
    val mostPlayed: GameEntity? = null,
)

@Immutable
/** [art] is the system's own picture (wallpaper pack or the user's), [artVersion] changes when it's replaced. */
data class SystemTile(val system: GameSystem, val gameCount: Int, val face: GameEntity? = null, val art: String? = null, val artVersion: Int = 0)

/** What a dashboard can ask the app to do. Same actions for every preset. */
interface DashboardActions {
    fun openSystem(id: String)
    fun openGame(uri: String)
    fun launchGame(uri: String)
    fun openSettings()
    fun openThemeStudio()
    fun addGameFolder()
    fun openSearch()
    fun launchApp(packageName: String)
    /** Pins an app to Home's dock, or unpins it. */
    fun toggleDockApp(packageName: String) {}
    /** Opens the screen for picking which apps sit in the dock. */
    fun openPinApps() {}
    /** Pods: little apps inside ECLIPSE (Log). */
    fun openPods() {}
    fun openSystemArt() {}
    /** One system's games, A–Z, for layouts that preview a system's library. */
    fun gamesFor(systemId: String): kotlinx.coroutines.flow.Flow<List<GameEntity>> = kotlinx.coroutines.flow.emptyFlow()
    fun hideSystem(id: String) {}
    fun scrapeSystem(id: String) {}
    fun openLibrary() {}
    fun openStream() {}
    fun openEntertainment() {}
    fun toggleFavorite(uri: String, favorite: Boolean) {}
    /** Saves a new order for the systems shown on Home (ids in display order). */
    fun reorderSystems(ids: List<String>) {}
    /** Changes a setting from Home (rows, layout). Saved like any other setting. */
    fun updateSettings(change: (com.eclipse.launcher.core.settings.EclipseSettings) -> com.eclipse.launcher.core.settings.EclipseSettings) {}
    /** The game left running in its emulator, if any (Home's Resume tile). */
    fun suspendedGame(): kotlinx.coroutines.flow.StateFlow<GameEntity?> = kotlinx.coroutines.flow.MutableStateFlow(null)
    fun resumeSuspended() {}
    fun dismissSuspended() {}
}

/**
 * A home-screen experience. Presets are pure presentation: they receive [DashboardState] and
 * [DashboardActions], so switching presets never touches the library, settings or launch code.
 * To add a preset: implement this and register it in [Dashboards].
 */
interface DashboardPreset {
    val id: String
    val name: String
    val description: String
    @Composable fun Render(state: DashboardState, actions: DashboardActions)
}

object Dashboards {
    val all: List<DashboardPreset> = listOf(EclipseOriginalDashboard, GridDashboard, CinemaDashboard, BlocksDashboard, SimpleDashboard, PocketDashboard)
    fun byId(id: String): DashboardPreset = all.firstOrNull { it.id == id } ?: EclipseOriginalDashboard
}
