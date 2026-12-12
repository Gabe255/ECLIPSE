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
import kotlinx.coroutines.flow.map

/** Everything the user can customise, in one immutable snapshot. Dashboards only read this. */
data class EclipseSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: Accent = Accent.NEBULA,
    val reducedMotion: Boolean = false,
    val bootAnimation: Boolean = false,
    val systemIntros: Boolean = true,
    /** Default emulator per system: system id -> emulator id ("system|label"). */
    val emulatorChoice: Map<String, String> = emptyMap(),
    val uiSounds: Boolean = true,
    val dashboard: String = "eclipse",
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
        const val VERSION = 1
        private val THEME = stringPreferencesKey("theme_mode")
        private val ACCENT = stringPreferencesKey("accent")
        private val REDUCED = booleanPreferencesKey("reduced_motion")
        private val BOOT = booleanPreferencesKey("boot_animation")
        private val SOUNDS = booleanPreferencesKey("ui_sounds")
        private val INTROS = booleanPreferencesKey("system_intros")
        private val EMUS = stringPreferencesKey("emulator_choice")
        private val DASH = stringPreferencesKey("dashboard")
        private val ORDER = stringPreferencesKey("system_order")
        private val HIDDEN = stringPreferencesKey("hidden_systems")
        private val EMPTY = booleanPreferencesKey("show_empty_systems")
        private val LAYOUT = stringPreferencesKey("home_layout")
        private val SCHEMA = intPreferencesKey("schema_version")
    }

    private fun read(p: Preferences) = EclipseSettings(
        themeMode = p[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        accent = p[ACCENT]?.let { runCatching { Accent.valueOf(it) }.getOrNull() } ?: Accent.NEBULA,
        reducedMotion = p[REDUCED] ?: false,
        bootAnimation = p[BOOT] ?: false,
        systemIntros = p[INTROS] ?: true,
        emulatorChoice = p[EMUS]?.split('\n')?.mapNotNull { l -> l.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }?.toMap() ?: emptyMap(),
        uiSounds = p[SOUNDS] ?: true,
        dashboard = p[DASH] ?: "eclipse",
        systemOrder = p[ORDER]?.split(',')?.filter { it.isNotBlank() } ?: emptyList(),
        hiddenSystems = p[HIDDEN]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
        showEmptySystems = p[EMPTY] ?: false,
        homeLayout = p[LAYOUT]?.let { runCatching { HomeLayout.valueOf(it) }.getOrNull() } ?: HomeLayout.ROW,
        schemaVersion = p[SCHEMA] ?: VERSION,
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
            p[SCHEMA] = VERSION
        }
    }
}
