package com.eclipse.launcher.core.settings

import org.json.JSONArray
import org.json.JSONObject

/**
 * Saved Home setups (Cocoon's presets): home style, rows, one-row style, tiles, widgets, dock, wallpaper,
 * colours, sounds and system order. Stored as JSON inside settings, so backups include them.
 */
object Presets {
    data class Preset(val name: String, val savedAt: Long, val data: JSONObject)

    fun list(s: EclipseSettings): List<Preset> = runCatching {
        val a = JSONArray(s.presets)
        (0 until a.length()).map { a.getJSONObject(it) }.map { Preset(it.getString("name"), it.optLong("at"), it.getJSONObject("data")) }
    }.getOrDefault(emptyList())

    private fun write(s: EclipseSettings, list: List<Preset>) = s.copy(presets = JSONArray(list.map {
        JSONObject().put("name", it.name).put("at", it.savedAt).put("data", it.data)
    }).toString())

    fun capture(s: EclipseSettings): JSONObject = JSONObject()
        .put("dashboard", s.dashboard).put("homeRows", s.homeRows).put("oneRowStyle", s.oneRowStyle)
        .put("tileShape", s.tileShape).put("tileNames", s.tileNames).put("glass", s.glass).put("wallMotion", s.wallMotion)
        .put("widgets", JSONArray(s.widgets)).put("dockApps", JSONArray(s.dockApps)).put("showDock", s.showDock)
        .put("wallpaper", s.wallpaper).put("accent", s.accent.name).put("themeMode", s.themeMode.name)
        .put("soundPack", s.soundPack).put("systemOrder", JSONArray(s.systemOrder)).put("hiddenSystems", JSONArray(s.hiddenSystems.toList()))

    fun save(s: EclipseSettings, name: String): EclipseSettings = write(s, list(s).filter { it.name != name } + Preset(name, System.currentTimeMillis(), capture(s)))

    fun delete(s: EclipseSettings, name: String): EclipseSettings = write(s, list(s).filter { it.name != name })

    fun apply(s: EclipseSettings, p: Preset): EclipseSettings {
        val d = p.data
        fun strings(k: String) = d.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getString(it) } }
        return s.copy(
            dashboard = d.optString("dashboard", s.dashboard), homeRows = d.optInt("homeRows", s.homeRows),
            oneRowStyle = d.optString("oneRowStyle", s.oneRowStyle), tileShape = d.optString("tileShape", s.tileShape),
            tileNames = d.optBoolean("tileNames", s.tileNames), glass = d.optBoolean("glass", s.glass), wallMotion = d.optBoolean("wallMotion", s.wallMotion),
            widgets = strings("widgets") ?: s.widgets, dockApps = strings("dockApps") ?: s.dockApps, showDock = d.optBoolean("showDock", s.showDock),
            wallpaper = d.optString("wallpaper", s.wallpaper),
            accent = runCatching { com.eclipse.launcher.core.design.Accent.valueOf(d.getString("accent")) }.getOrDefault(s.accent),
            themeMode = runCatching { com.eclipse.launcher.core.design.ThemeMode.valueOf(d.getString("themeMode")) }.getOrDefault(s.themeMode),
            soundPack = d.optString("soundPack", s.soundPack), systemOrder = strings("systemOrder") ?: s.systemOrder,
            hiddenSystems = strings("hiddenSystems")?.toSet() ?: s.hiddenSystems,
        )
    }

    fun nextName(s: EclipseSettings): String { val n = list(s).map { it.name }.toSet(); return (1..999).map { "Preset $it" }.first { it !in n } }
}
