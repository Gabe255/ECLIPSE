package com.eclipse.launcher.core.data

import com.eclipse.launcher.core.settings.SettingsStore
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.firstOrNull
import java.io.InputStream
import java.io.OutputStream

/**
 * Backup and restore of what the user made: settings, favourites, hidden games, play counts, play time and per-game
 * emulator choices. Game files and art are not included (art is fetched again; games stay where they are).
 * Restoring merges into the current library, matching games by file first and by system + title second, so a backup
 * still applies after moving games to a new SD card. Nothing is deleted by a restore.
 */
class Backup(private val db: EclipseDatabase, private val settings: SettingsStore) {
    companion object { const val FORMAT = 1 }

    suspend fun export(out: OutputStream) {
        val root = JSONObject()
        root.put("format", FORMAT).put("app", "ECLIPSE").put("createdAt", System.currentTimeMillis())
        root.put("settings", JSONObject(settings.snapshot()))
        val games = JSONArray()
        for (g in db.games().everything()) {
            if (!g.favorite && !g.hidden && g.launchCount == 0 && g.playSeconds == 0L && g.emulatorPackage == null) continue
            games.put(JSONObject().put("uri", g.uri).put("system", g.systemId).put("titleKey", g.titleKey)
                .put("favorite", g.favorite).put("hidden", g.hidden).put("launchCount", g.launchCount)
                .put("lastPlayedAt", g.lastPlayedAt ?: JSONObject.NULL).put("playSeconds", g.playSeconds)
                .put("emulator", g.emulatorPackage ?: JSONObject.NULL))
        }
        root.put("games", games)
        out.bufferedWriter().use { it.write(root.toString(2)) }
    }

    /** Returns how many games were matched. Throws with a readable message if the file isn't an ECLIPSE backup. */
    suspend fun restore(input: InputStream): Int {
        val root = runCatching { JSONObject(input.bufferedReader().use { it.readText() }) }.getOrElse { error("That file isn't an ECLIPSE backup.") }
        if (root.optString("app") != "ECLIPSE") error("That file isn't an ECLIPSE backup.")
        if (root.optInt("format") > FORMAT) error("This backup is from a newer ECLIPSE. Update the app first.")
        root.optJSONObject("settings")?.let { s -> settings.restore(s.keys().asSequence().associateWith { s.get(it) }) }
        val dao = db.games()
        val arr = root.optJSONArray("games") ?: JSONArray()
        var matched = 0
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val targets = listOfNotNull(dao.byUri(o.getString("uri")).firstOrNull())
                .ifEmpty { dao.byTitle(o.getString("system"), o.getString("titleKey")) }
            for (g in targets) {
                dao.update(g.copy(
                    favorite = g.favorite || o.optBoolean("favorite"),
                    hidden = g.hidden || o.optBoolean("hidden"),
                    launchCount = maxOf(g.launchCount, o.optInt("launchCount")),
                    lastPlayedAt = listOfNotNull(g.lastPlayedAt, if (o.isNull("lastPlayedAt")) null else o.getLong("lastPlayedAt")).maxOrNull(),
                    playSeconds = maxOf(g.playSeconds, o.optLong("playSeconds")),
                    emulatorPackage = g.emulatorPackage ?: if (o.isNull("emulator")) null else o.getString("emulator"),
                ))
            }
            if (targets.isNotEmpty()) matched++
        }
        return matched
    }
}
