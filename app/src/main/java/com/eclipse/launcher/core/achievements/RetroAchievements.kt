package com.eclipse.launcher.core.achievements

import android.content.Context
import android.net.Uri
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.settings.Secrets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/** One achievement as RetroAchievements reports it for the signed-in user. */
data class Achievement(
    val id: Int, val title: String, val description: String, val points: Int,
    val badgeUrl: String, val earned: Boolean, val hardcore: Boolean, val earnedAt: String?,
)

/** A game's achievement set and the user's progress in it. Only real data from retroachievements.org. */
data class GameProgress(
    val raGameId: Int, val raTitle: String, val total: Int, val earned: Int, val award: String?,
    val achievements: List<Achievement>,
) {
    val mastered get() = award == "mastered" || (total > 0 && earned == total)
}

/**
 * RetroAchievements (optional, free). The user signs in with their own user name and Web API key
 * (retroachievements.org → Settings → Keys); both are stored encrypted. Games are matched to RA by
 * the same ROM hash RA uses for cartridge systems, then by name. The user can override a match.
 */
class RetroAchievements(private val context: Context, private val secrets: Secrets) {
    private val dir = File(context.filesDir, "ra").apply { mkdirs() }
    private val mutex = Mutex()

    val user: String? get() = secrets.get(Secrets.RA_USER)
    val signedIn get() = secrets.has(Secrets.RA_USER) && secrets.has(Secrets.RA_KEY)

    private val _crowned = MutableStateFlow(loadCrowned())
    /** Game uris that get a crown: every achievement earned on RA, or marked complete by the user. */
    val crowned: StateFlow<Set<String>> = _crowned

    fun signIn(user: String?, key: String?) {
        secrets.put(Secrets.RA_USER, user?.takeIf { it.isNotBlank() })
        secrets.put(Secrets.RA_KEY, key?.takeIf { it.isNotBlank() && !user.isNullOrBlank() })
        if (user.isNullOrBlank()) { File(dir, "progress.json").delete(); _crowned.value = loadCrowned() }
    }

    /** Asks RA who the key belongs to. Returns a sentence for the Settings screen. */
    suspend fun check(): String = withContext(Dispatchers.IO) {
        if (!signedIn) return@withContext "Not signed in."
        runCatching {
            val p = JSONObject(get("API_GetUserProfile.php", "u" to user!!))
            val name = p.optString("User").ifEmpty { return@runCatching "RetroAchievements didn't recognise that user name and key." }
            "Signed in as $name · ${p.optInt("TotalPoints")} points."
        }.getOrElse { "RetroAchievements said: ${it.message ?: "no answer"}. Check the user name and Web API key." }
    }

    /** The user's progress in this game, or null when the system has no RA support, no match, or no network. */
    suspend fun progress(game: GameEntity): Result<GameProgress?> = withContext(Dispatchers.IO) {
        runCatching {
            if (!signedIn) return@runCatching null
            val id = gameId(game) ?: return@runCatching null
            val o = JSONObject(get("API_GetGameInfoAndUserProgress.php", "g" to id.toString(), "u" to user!!, "a" to "1"))
            val list = mutableListOf<Achievement>()
            o.optJSONObject("Achievements")?.let { a ->
                for (k in a.keys()) {
                    val x = a.getJSONObject(k)
                    val badge = x.optString("BadgeName")
                    val earnedAt = x.optString("DateEarned").ifEmpty { null }
                    list += Achievement(x.optInt("ID"), x.optString("Title"), x.optString("Description"), x.optInt("Points"),
                        "https://media.retroachievements.org/Badge/$badge${if (earnedAt == null) "_lock" else ""}.png",
                        earnedAt != null, x.optString("DateEarnedHardcore").isNotEmpty(), earnedAt)
                }
            }
            val p = GameProgress(id, o.optString("Title"), o.optInt("NumAchievements", list.size), o.optInt("NumAwardedToUser", list.count { it.earned }),
                o.optString("HighestAwardKind").ifEmpty { null }, list.sortedWith(compareByDescending<Achievement> { it.earned }.thenBy { it.id }))
            setCrown(game.uri, p.mastered, auto = true)
            p
        }
    }

    // ---- crowns: auto (all achievements earned) and manual ("Mark as completed")
    private fun crownFile() = File(dir, "crowns.json")
    private fun loadCrowned(): Set<String> = runCatching {
        val o = JSONObject(crownFile().readText()); val out = mutableSetOf<String>()
        for (k in o.keys()) if (o.getBoolean(k)) out += k
        out
    }.getOrDefault(emptySet())

    fun isManual(uri: String) = runCatching { JSONObject(File(dir, "manual.json").readText()).optBoolean(uri) }.getOrDefault(false)

    fun markCompleted(uri: String, done: Boolean) {
        val f = File(dir, "manual.json"); val o = runCatching { JSONObject(f.readText()) }.getOrDefault(JSONObject())
        if (done) o.put(uri, true) else o.remove(uri); f.writeText(o.toString())
        setCrown(uri, done, auto = false)
    }

    private fun setCrown(uri: String, on: Boolean, auto: Boolean) {
        val f = crownFile(); val o = runCatching { JSONObject(f.readText()) }.getOrDefault(JSONObject())
        val keep = on || (auto && isManual(uri))
        if (keep) o.put(uri, true) else o.remove(uri)
        f.writeText(o.toString()); _crowned.value = loadCrowned()
    }

    // ---- matching
    /** A user-chosen RA game id for this game (0 = "no achievements"), or null for automatic. */
    fun overrideFor(uri: String): Int? = runCatching { JSONObject(File(dir, "override.json").readText()).let { if (it.has(uri)) it.getInt(uri) else null } }.getOrNull()
    fun setOverride(uri: String, raId: Int?) {
        val f = File(dir, "override.json"); val o = runCatching { JSONObject(f.readText()) }.getOrDefault(JSONObject())
        if (raId == null) o.remove(uri) else o.put(uri, raId); f.writeText(o.toString())
        File(dir, "match.json").let { m -> runCatching { JSONObject(m.readText()) }.getOrNull()?.let { it.remove(uri); m.writeText(it.toString()) } }
    }

    /** RA games for this system, best name matches first, for the "Pick the RetroAchievements game" list. */
    suspend fun candidates(game: GameEntity, limit: Int = 8): List<Pair<Int, String>> = withContext(Dispatchers.IO) {
        val console = CONSOLES[game.systemId] ?: return@withContext emptyList()
        val key = norm(game.title)
        runCatching { gameList(console) }.getOrDefault(emptyList())
            .map { it to similarity(key, norm(it.title)) }.sortedByDescending { it.second }.take(limit).map { it.first.id to it.first.title }
    }

    private suspend fun gameId(game: GameEntity): Int? = mutex.withLock {
        overrideFor(game.uri)?.let { return it.takeIf { id -> id > 0 } }
        val console = CONSOLES[game.systemId] ?: return null
        val cache = File(dir, "match.json"); val o = runCatching { JSONObject(cache.readText()) }.getOrDefault(JSONObject())
        if (o.has(game.uri)) return o.getInt(game.uri).takeIf { it > 0 }
        val games = gameList(console)
        val hash = runCatching { romHash(game) }.getOrNull()
        val found = hash?.let { h -> games.firstOrNull { h in it.hashes } }
            ?: norm(game.title).let { k -> games.firstOrNull { norm(it.title) == k } ?: games.map { it to similarity(k, norm(it.title)) }.filter { it.second >= 0.82 }.maxByOrNull { it.second }?.first }
        o.put(game.uri, found?.id ?: 0); cache.writeText(o.toString())
        found?.id
    }

    private class RaGame(val id: Int, val title: String, val hashes: Set<String>)

    private fun gameList(console: Int): List<RaGame> {
        val f = File(dir, "games_$console.json")
        val fresh = f.exists() && System.currentTimeMillis() - f.lastModified() < 7L * 24 * 3600 * 1000
        val text = if (fresh) f.readText() else get("API_GetGameList.php", "i" to console.toString(), "f" to "1", "h" to "1").also { f.writeText(it) }
        val a = JSONArray(text)
        return (0 until a.length()).map { a.getJSONObject(it) }.filter { "~" !in it.optString("Title") }.map { o ->
            val h = o.optJSONArray("Hashes"); RaGame(o.optInt("ID"), o.optString("Title"), (0 until (h?.length() ?: 0)).map { h!!.getString(it).lowercase() }.toSet())
        }
    }

    /** RA's hash for cartridge systems: MD5 of the ROM, minus the copier/iNES header where RA strips it. Discs fall back to names. */
    private fun romHash(game: GameEntity): String? {
        if (game.systemId !in CART || game.sizeBytes > 64L * 1024 * 1024) return null
        val bytes = open(game.uri)?.use { it.readBytes() } ?: return null
        val skip = when (game.systemId) {
            "nes" -> if (bytes.size > 16 && bytes[0] == 'N'.code.toByte() && bytes[1] == 'E'.code.toByte() && bytes[2] == 'S'.code.toByte()) 16 else 0
            "snes" -> if (bytes.size % 8192 == 512) 512 else 0
            "lynx" -> if (bytes.size > 64 && String(bytes, 0, 4) == "LYNX") 64 else 0
            "pce" -> if (bytes.size % 131072 == 512) 512 else 0
            else -> 0
        }
        val md = MessageDigest.getInstance("MD5"); md.update(bytes, skip, bytes.size - skip)
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun open(uri: String) = runCatching {
        if (uri.startsWith("content:")) context.contentResolver.openInputStream(Uri.parse(uri)) else File(uri.removePrefix("file://")).inputStream()
    }.getOrNull()

    private fun get(endpoint: String, vararg params: Pair<String, String>): String {
        val key = secrets.get(Secrets.RA_KEY) ?: error("not signed in")
        val q = (params.toList() + ("z" to (user ?: "")) + ("y" to key)).joinToString("&") { "${it.first}=${URLEncoder.encode(it.second, "UTF-8")}" }
        val c = URL("https://retroachievements.org/API/$endpoint?$q").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 20_000
        c.setRequestProperty("User-Agent", "ECLIPSE-launcher")
        try {
            if (c.responseCode == 401 || c.responseCode == 403) error("the key was refused")
            if (c.responseCode == 429) error("too many requests, try again in a minute")
            if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().readText()
        } finally { c.disconnect() }
    }

    companion object {
        /** ECLIPSE system id → RetroAchievements console id. Only systems RA really supports. */
        val CONSOLES = mapOf(
            "nes" to 7, "snes" to 3, "n64" to 2, "gc" to 16, "gb" to 4, "gbc" to 6, "gba" to 5, "nds" to 18,
            "psx" to 12, "ps2" to 21, "psp" to 41, "genesis" to 1, "sms" to 11, "gg" to 15, "segacd" to 9, "32x" to 10,
            "saturn" to 39, "dreamcast" to 40, "arcade" to 27, "pce" to 8, "atari2600" to 25, "lynx" to 13, "ngp" to 14, "ws" to 53,
            "virtualboy" to 28, "pokemini" to 24, "atari7800" to 51, "jaguar" to 17, "colecovision" to 44, "intellivision" to 45, "vectrex" to 46, "sg1000" to 33,
        )
        private val CART = setOf("nes", "snes", "n64", "gb", "gbc", "gba", "genesis", "sms", "gg", "32x", "pce", "atari2600", "lynx", "ngp", "ws", "virtualboy", "pokemini", "atari7800", "jaguar", "colecovision", "intellivision", "vectrex", "sg1000")

        fun norm(t: String): String {
            var s = t.lowercase().replace(Regex("\\(.*?\\)|\\[.*?]"), " ")
            Regex("^(.*), (the|a|an)\\b(.*)$").find(s)?.let { s = "${it.groupValues[2]} ${it.groupValues[1]}${it.groupValues[3]}" }
            return s.replace("&", "and").replace(Regex("[^a-z0-9]+"), " ").trim()
        }

        /** Word-overlap score from 0 to 1. */
        fun similarity(a: String, b: String): Double {
            val x = a.split(' ').filter { it.isNotEmpty() }.toSet(); val y = b.split(' ').filter { it.isNotEmpty() }.toSet()
            if (x.isEmpty() || y.isEmpty()) return 0.0
            return 2.0 * x.intersect(y).size / (x.size + y.size)
        }
    }
}
