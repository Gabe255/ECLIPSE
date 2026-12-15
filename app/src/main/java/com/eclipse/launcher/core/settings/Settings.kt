package com.eclipse.launcher.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.eclipse.launcher.core.design.Accent
import com.eclipse.launcher.core.design.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Everything the user can customise, in one immutable snapshot. Dashboards only read this. */
data class EclipseSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: Accent = Accent.NEBULA,
    val reducedMotion: Boolean = false,
    val bootAnimation: Boolean = false,
    /** Home wallpaper: "art" (the game's art), a built-in sky id, or "custom" (a picture the user chose). */
    val wallpaper: String = "art",
    /** Where art and game info come from, in priority order: each source fills only what the ones before it missed. */
    val artSources: List<String> = ART_SOURCES,
    val artSourcesOff: Set<String> = emptySet(),
    /** Apps the user put in or took out of the Android system (ports, games that don't mark themselves). */
    val androidAdded: Set<String> = emptySet(),
    /** Apps pinned to Home's dock, in order. */
    val dockApps: List<String> = emptyList(),
    val showDock: Boolean = true,
    /** The row of button prompts (A Open, B Back...) along the bottom of screens. */
    val showHints: Boolean = true,
    /** Home grid rows, 1 to 5 (L3 cycles). 1 = one-row layout in [oneRowStyle]. */
    val homeRows: Int = 2,
    /** One-row layout: standard, carousel, coverflow or docket. */
    val oneRowStyle: String = "standard",
    /** Home tile shape: square, wide or tall. */
    val tileShape: String = "square",
    val tileNames: Boolean = false,
    /** Frosted, see-through panels over the wallpaper. */
    val glass: Boolean = true,
    /** Slow drift on art wallpapers. */
    val wallMotion: Boolean = true,
    /** UI sound pack (soft, click, chime, retro) and volume 0–100, plus which actions make a sound. */
    val soundPack: String = "soft",
    val soundVolume: Int = 70,
    val soundOff: Set<String> = emptySet(),
    /** Saved Home setups, JSON (see Presets). */
    val presets: String = "",
    /** Use a second screen (AYN Thor) when Android reports one. */
    val dualScreen: Boolean = true,
    /** Home widgets in order (ids from [WIDGETS]); empty hides the widget row. */
    val widgets: List<String> = listOf("recent"),
    /** Play the startup animation every time ECLIPSE is opened, not only when it starts fresh. */
    val bootEvery: Boolean = false,
    /** Skips every splash: the startup animation and the system intros. */
    val fastBoot: Boolean = false,
    /** Short tones with the system intros. */
    val introSounds: Boolean = false,
    /** Nintendo-style buttons: the right face button confirms, the bottom one goes back. */
    val swapAB: Boolean = false,
    /** Look for art on its own after every scan. Off: games have no art until you scrape or pick it. */
    val autoScrape: Boolean = false,
    /** ECLIPSE has asked once to be the device's home app (so it doesn't nag). */
    val askedHome: Boolean = false,
    /** The little guide that shows tips for each screen. */
    val guide: Boolean = true,
    /** Each system's page looks like that console's own menu (Konsoru-style). Off: ECLIPSE's own page. */
    val consolePages: Boolean = true,
    val androidRemoved: Set<String> = emptySet(),
    val systemIntros: Boolean = true,
    /** Default emulator per system: system id -> emulator id ("system|label"). */
    val emulatorChoice: Map<String, String> = emptyMap(),
    val uiSounds: Boolean = true,
    /** The ECLIPSE data folder (a folder-picker URI), or null when the user hasn't chosen one. */
    val dataFolder: String? = null,
    val setupDone: Boolean = false,
    val dashboard: String = "grid",
    val systemOrder: List<String> = emptyList(),
    val hiddenSystems: Set<String> = emptySet(),
    val showEmptySystems: Boolean = false,
    val homeLayout: HomeLayout = HomeLayout.ROW,
    val schemaVersion: Int = SettingsStore.VERSION,
)

enum class HomeLayout { ROW, GRID }

private val Context.store: DataStore<Preferences> by preferencesDataStore("eclipse_settings")

class SettingsStore(private val context: Context) {
    companion object {
        const val VERSION = 2
        private val THEME = stringPreferencesKey("theme_mode")
        private val ACCENT = stringPreferencesKey("accent")
        private val REDUCED = booleanPreferencesKey("reduced_motion")
        private val BOOT = booleanPreferencesKey("boot_animation_v2")
        private val SOUNDS = booleanPreferencesKey("ui_sounds")
        private val INTROS = booleanPreferencesKey("system_intros_v3")
        private val EMUS = stringPreferencesKey("emulator_choice")
        private val DASH = stringPreferencesKey("dashboard")
        private val ORDER = stringPreferencesKey("system_order")
        private val HIDDEN = stringPreferencesKey("hidden_systems")
        private val EMPTY = booleanPreferencesKey("show_empty_systems")
        private val LAYOUT = stringPreferencesKey("home_layout")
        private val SCHEMA = intPreferencesKey("schema_version")
        private val DATA = stringPreferencesKey("data_folder")
        private val SETUP = booleanPreferencesKey("setup_done")
        private val WALL = stringPreferencesKey("wallpaper")
        private val SOURCES = stringPreferencesKey("art_sources")
        private val SOURCES_OFF = stringPreferencesKey("art_sources_off")
        private val APP_ADD = stringPreferencesKey("android_added")
        private val DOCK_APPS = stringPreferencesKey("dock_apps")
        private val SHOW_DOCK = booleanPreferencesKey("show_dock")
        private val SHOW_HINTS = booleanPreferencesKey("show_hints")
        private val DUAL = booleanPreferencesKey("dual_screen")
        private val WIDGETS_KEY = stringPreferencesKey("widgets")
        private val BOOT_EVERY = booleanPreferencesKey("boot_every")
        private val FAST_BOOT = booleanPreferencesKey("fast_boot")
        private val INTRO_SOUNDS = booleanPreferencesKey("intro_sounds")
        private val SWAP_AB = booleanPreferencesKey("swap_ab")
        private val AUTO_SCRAPE = booleanPreferencesKey("auto_scrape")
        private val ASKED_HOME = booleanPreferencesKey("asked_home_v2")
        private val GUIDE = booleanPreferencesKey("guide")
        private val CONSOLE_PAGES = booleanPreferencesKey("console_pages")
        private val APP_DEL = stringPreferencesKey("android_removed")
        private val ROWS = androidx.datastore.preferences.core.intPreferencesKey("home_rows")
        private val ONE_ROW = stringPreferencesKey("one_row_style")
        private val TILE_SHAPE = stringPreferencesKey("tile_shape")
        private val TILE_NAMES = booleanPreferencesKey("tile_names")
        private val GLASS = booleanPreferencesKey("glass")
        private val WALL_MOTION = booleanPreferencesKey("wall_motion")
        private val SOUND_PACK = stringPreferencesKey("sound_pack")
        private val SOUND_VOL = androidx.datastore.preferences.core.intPreferencesKey("sound_volume")
        private val SOUND_OFF = stringPreferencesKey("sound_off")
        private val PRESETS = stringPreferencesKey("presets")
    }

    private fun read(p: Preferences) = EclipseSettings(
        themeMode = p[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        accent = p[ACCENT]?.let { runCatching { Accent.valueOf(it) }.getOrNull() } ?: Accent.NEBULA,
        reducedMotion = p[REDUCED] ?: false,
        bootAnimation = p[BOOT] ?: false,
        systemIntros = p[INTROS] ?: true,
        emulatorChoice = p[EMUS]?.split('\n')?.mapNotNull { l -> l.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }?.toMap() ?: emptyMap(),
        uiSounds = p[SOUNDS] ?: true,
        dataFolder = p[DATA]?.takeIf { it.isNotBlank() },
        setupDone = p[SETUP] ?: false,
        wallpaper = p[WALL] ?: "art",
        artSources = p[SOURCES]?.split(',')?.filter { it in ART_SOURCES }?.let { it + ART_SOURCES.filter { s -> s !in it } } ?: ART_SOURCES,
        artSourcesOff = p[SOURCES_OFF]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
        androidAdded = p[APP_ADD]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
        dockApps = p[DOCK_APPS]?.split(',')?.filter { it.isNotBlank() } ?: emptyList(),
        showDock = p[SHOW_DOCK] ?: true,
        showHints = p[SHOW_HINTS] ?: true,
        homeRows = (p[ROWS] ?: 2).coerceIn(1, 5),
        oneRowStyle = p[ONE_ROW] ?: "standard",
        tileShape = p[TILE_SHAPE] ?: "square",
        tileNames = p[TILE_NAMES] ?: false,
        glass = p[GLASS] ?: true,
        wallMotion = p[WALL_MOTION] ?: true,
        soundPack = p[SOUND_PACK] ?: "soft",
        soundVolume = p[SOUND_VOL] ?: 70,
        soundOff = p[SOUND_OFF]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
        presets = p[PRESETS] ?: "",
        dualScreen = p[DUAL] ?: true,
        widgets = p[WIDGETS_KEY]?.split(',')?.filter { it in WIDGETS } ?: listOf("recent"),
        bootEvery = p[BOOT_EVERY] ?: false,
        fastBoot = p[FAST_BOOT] ?: false,
        introSounds = p[INTRO_SOUNDS] ?: false,
        swapAB = p[SWAP_AB] ?: false,
        autoScrape = p[AUTO_SCRAPE] ?: false,
        askedHome = p[ASKED_HOME] ?: false,
        guide = p[GUIDE] ?: true,
        consolePages = p[CONSOLE_PAGES] ?: true,
        androidRemoved = p[APP_DEL]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
        dashboard = p[DASH] ?: "grid",
        systemOrder = p[ORDER]?.split(',')?.filter { it.isNotBlank() } ?: emptyList(),
        hiddenSystems = p[HIDDEN]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
        showEmptySystems = p[EMPTY] ?: false,
        homeLayout = p[LAYOUT]?.let { runCatching { HomeLayout.valueOf(it) }.getOrNull() } ?: HomeLayout.ROW,
        schemaVersion = p[SCHEMA] ?: 0,
    )

    val settings: Flow<EclipseSettings> = context.store.data.map { read(it) }

    suspend fun update(change: (EclipseSettings) -> EclipseSettings) {
        context.store.edit { p ->
            val now = read(p)
            val next = change(now)
            p[THEME] = next.themeMode.name
            p[ACCENT] = next.accent.name
            p[REDUCED] = next.reducedMotion
            p[BOOT] = next.bootAnimation
            p[SOUNDS] = next.uiSounds
            p[INTROS] = next.systemIntros
            p[EMUS] = next.emulatorChoice.entries.joinToString("\n") { "${it.key}=${it.value}" }
            p[DASH] = next.dashboard
            p[ORDER] = next.systemOrder.joinToString(",")
            p[HIDDEN] = next.hiddenSystems.joinToString(",")
            p[EMPTY] = next.showEmptySystems
            p[LAYOUT] = next.homeLayout.name
            p[DATA] = next.dataFolder ?: ""
            p[SETUP] = next.setupDone
            p[WALL] = next.wallpaper
            p[SOURCES] = next.artSources.joinToString(",")
            p[SOURCES_OFF] = next.artSourcesOff.joinToString(",")
            p[APP_ADD] = next.androidAdded.joinToString(",")
            p[DOCK_APPS] = next.dockApps.joinToString(",")
            p[SHOW_DOCK] = next.showDock
            p[SHOW_HINTS] = next.showHints
            p[ROWS] = next.homeRows.coerceIn(1, 5)
            p[ONE_ROW] = next.oneRowStyle
            p[TILE_SHAPE] = next.tileShape
            p[TILE_NAMES] = next.tileNames
            p[GLASS] = next.glass
            p[WALL_MOTION] = next.wallMotion
            p[SOUND_PACK] = next.soundPack
            p[SOUND_VOL] = next.soundVolume.coerceIn(0, 100)
            p[SOUND_OFF] = next.soundOff.joinToString(",")
            p[PRESETS] = next.presets
            p[DUAL] = next.dualScreen
            p[WIDGETS_KEY] = next.widgets.joinToString(",")
            p[BOOT_EVERY] = next.bootEvery
            p[FAST_BOOT] = next.fastBoot
            p[INTRO_SOUNDS] = next.introSounds
            p[SWAP_AB] = next.swapAB
            p[AUTO_SCRAPE] = next.autoScrape
            p[ASKED_HOME] = next.askedHome
            p[GUIDE] = next.guide
            p[CONSOLE_PAGES] = next.consolePages
            p[APP_DEL] = next.androidRemoved.joinToString(",")
            p[SCHEMA] = VERSION
        }
    }

    /** Every stored setting as plain values, for backups. */
    suspend fun snapshot(): Map<String, Any> = context.store.data.first().asMap().mapKeys { it.key.name }.mapValues { it.value as Any }

    /** Puts a backup's settings back. Unknown keys are ignored, so a backup from a newer ECLIPSE can't break this one. */
    suspend fun restore(values: Map<String, Any?>) {
        val known = listOf(THEME, ACCENT, EMUS, DASH, ORDER, HIDDEN, LAYOUT, DOCK_APPS, ONE_ROW, TILE_SHAPE, SOUND_PACK, SOUND_OFF, PRESETS, WIDGETS_KEY, WALL).associateBy { it.name }
        val ints = listOf(ROWS, SOUND_VOL).associateBy { it.name }
        val bools = listOf(REDUCED, BOOT, SOUNDS, INTROS, EMPTY, SHOW_DOCK, SHOW_HINTS, DUAL, BOOT_EVERY, FAST_BOOT, INTRO_SOUNDS, SWAP_AB, AUTO_SCRAPE, GUIDE, CONSOLE_PAGES, TILE_NAMES, GLASS, WALL_MOTION).associateBy { it.name }
        context.store.edit { p ->
            for ((k, v) in values) {
                known[k]?.let { key -> (v as? String)?.let { p[key] = it } }
                bools[k]?.let { key -> (v as? Boolean)?.let { p[key] = it } }
                ints[k]?.let { key -> (v as? Number)?.let { p[key] = it.toInt() } }
            }
        }
    }
}


/** Art and info sources, default order. "folder" = art already in the user's data folder. */
val ART_SOURCES = listOf("folder", "steamgriddb", "screenscraper", "libretro")

/** Widgets Home can show, by id. Every one uses real data from the library or the device. */
val WIDGETS = linkedMapOf(
    "recent" to "Recently played",
    "favorites" to "Favorites",
    "stats" to "Play stats",
    "clock" to "Clock and date",
)
