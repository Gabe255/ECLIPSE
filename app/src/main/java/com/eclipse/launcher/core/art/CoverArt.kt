package com.eclipse.launcher.core.art

import android.content.Context
import com.eclipse.launcher.core.data.EclipseDatabase
import com.eclipse.launcher.core.data.GameEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

sealed interface ArtState {
    data object Idle : ArtState
    data class Running(val done: Int, val total: Int) : ArtState
    data class Done(val found: Int, val checked: Int, val error: String?) : ArtState
}

/**
 * Art comes from, in order: the user's data folder (art saved earlier, even by another device), libretro-thumbnails,
 * then SteamGridDB if the user added their own free key (it covers Switch and other gaps, and has wide hero banners).
 *
 * Free cover art with no account or key: the libretro-thumbnails project on GitHub, which has box art and
 * in-game screenshots for most systems, named after the No-Intro / Redump file names most ROM sets use.
 *
 * For each game ECLIPSE first tries the file's own name, then the closest title in that system's list of art (fetched
 * once per system and cached). Box art becomes the cover; a screenshot becomes the hero background. Images are saved in
 * the app's own storage so the library looks the same offline. A game with no match is not asked about again for a
 * week. Nothing is invented: no match means the clean title card stays.
 */
class CoverArt(
    private val context: Context,
    private val db: EclipseDatabase,
    private val secrets: com.eclipse.launcher.core.settings.Secrets,
    private val dataFolder: suspend () -> com.eclipse.launcher.core.data.DataFolder?,
    /** Enabled sources in the user's priority order. */
    private val sources: suspend () -> List<String> = { com.eclipse.launcher.core.settings.ART_SOURCES },
) {
    private val _state = MutableStateFlow<ArtState>(ArtState.Idle)
    val state: StateFlow<ArtState> = _state.asStateFlow()
    private val lock = Mutex()
    private val dir get() = File(context.filesDir, "art").apply { mkdirs() }
    private val indexDir get() = File(context.cacheDir, "art-index").apply { mkdirs() }
    private val indexes = HashMap<String, ArtIndex?>()

    companion object {
        private const val RAW = "https://raw.githubusercontent.com/libretro-thumbnails"
        private const val WEEK = 7L * 24 * 3600 * 1000

        /** ECLIPSE system id → libretro-thumbnails repository. Switch and Android have no free source. */
        val repos = mapOf(
            "nes" to "Nintendo_-_Nintendo_Entertainment_System", "snes" to "Nintendo_-_Super_Nintendo_Entertainment_System",
            "n64" to "Nintendo_-_Nintendo_64", "gc" to "Nintendo_-_GameCube", "wii" to "Nintendo_-_Wii", "wiiu" to "Nintendo_-_Wii_U",
            "gb" to "Nintendo_-_Game_Boy", "gbc" to "Nintendo_-_Game_Boy_Color", "gba" to "Nintendo_-_Game_Boy_Advance",
            "nds" to "Nintendo_-_Nintendo_DS", "3ds" to "Nintendo_-_Nintendo_3DS",
            "psx" to "Sony_-_PlayStation", "ps2" to "Sony_-_PlayStation_2", "ps3" to "Sony_-_PlayStation_3",
            "psp" to "Sony_-_PlayStation_Portable", "psvita" to "Sony_-_PlayStation_Vita",
            "xbox" to "Microsoft_-_Xbox", "xbox360" to "Microsoft_-_Xbox_360",
            "genesis" to "Sega_-_Mega_Drive_-_Genesis", "sms" to "Sega_-_Master_System_-_Mark_III", "gg" to "Sega_-_Game_Gear",
            "segacd" to "Sega_-_Mega-CD_-_Sega_CD", "32x" to "Sega_-_32X", "saturn" to "Sega_-_Saturn", "dreamcast" to "Sega_-_Dreamcast",
            "arcade" to "FBNeo_-_Arcade_Games", "pce" to "NEC_-_PC_Engine_-_TurboGrafx_16", "atari2600" to "Atari_-_2600",
            "lynx" to "Atari_-_Lynx", "ngp" to "SNK_-_Neo_Geo_Pocket_Color", "ws" to "Bandai_-_WonderSwan_Color", "dos" to "DOS",
            "amiga" to "Commodore_-_Amiga", "c64" to "Commodore_-_64", "3do" to "The_3DO_Company_-_3DO", "virtualboy" to "Nintendo_-_Virtual_Boy",
            "pokemini" to "Nintendo_-_Pokemon_Mini", "gameandwatch" to "Handheld_Electronic_Game", "neogeo" to "SNK_-_Neo_Geo", "neogeocd" to "SNK_-_Neo_Geo_CD",
            "sg1000" to "Sega_-_SG-1000", "atari5200" to "Atari_-_5200", "atari7800" to "Atari_-_7800", "jaguar" to "Atari_-_Jaguar", "atarist" to "Atari_-_ST",
            "colecovision" to "Coleco_-_ColecoVision", "intellivision" to "Mattel_-_Intellivision", "vectrex" to "GCE_-_Vectrex", "msx" to "Microsoft_-_MSX",
            "zxspectrum" to "Sinclair_-_ZX_Spectrum", "scummvm" to "ScummVM",
        )

        /** libretro's file-name rule: these characters become underscores. */
        fun safeName(name: String) = name.replace(Regex("""[&*/:`<>?\\|"]"""), "_")

        /** Title without tags, articles or punctuation, for matching "Zelda, The (USA) [!]" to "The Legend of Zelda (USA)". */
        fun matchKey(name: String): String {
            var t = name.substringBeforeLast(".png").replace(Regex("""\s*[\(\[][^)\]]*[\)\]]"""), "").lowercase()
            t = t.replace(Regex(""",\s*(the|a|an)\b"""), "").replace(Regex("""^(the|a|an)\s+"""), "")
            return t.replace("&", "and").replace(Regex("[^a-z0-9]"), "")
        }

        /** Picks the best art name for a game from a system's list: exact file name, then same title (region and disc 1 first). */
        fun bestMatch(game: GameEntity, names: List<String>): String? {
            val base = safeName(game.fileName.substringBeforeLast('.'))
            names.firstOrNull { it.equals(base, ignoreCase = true) }?.let { return it }
            val key = matchKey(game.title)
            if (key.isEmpty()) return null
            val same = names.filter { matchKey(it) == key }
            if (same.isEmpty()) return null
            val region = game.region?.lowercase()
            return same.maxByOrNull { n ->
                val l = n.lowercase()
                (if (region != null && region in l) 8 else 0) +
                    (if ("(usa" in l || "world" in l) 3 else 0) + (if ("europe" in l) 2 else 0) +
                    (if ("(disc" !in l || "disc 1" in l) 2 else 0) - (if ("(beta" in l || "(proto" in l || "(demo" in l) 5 else 0) -
                    l.length / 40
            }
        }
    }

    private var folder: com.eclipse.launcher.core.data.DataFolder? = null
    private var sgdbKey: String? = null
    private var ss: ScreenScraper? = null
    private var order: List<String> = com.eclipse.launcher.core.settings.ART_SOURCES

    private class ArtIndex(val boxes: List<String>, val snaps: Set<String>)

    /**
     * Looks for art for every game that lacks it, or only one system's or one game's. Safe to call repeatedly;
     * only one run happens at a time.
     */
    suspend fun fetchMissing(systemId: String? = null, uri: String? = null): Unit = withContext(Dispatchers.IO) {
        if (!lock.tryLock()) return@withContext
        try {
            val games = db.games()
            folder = dataFolder()
            order = sources()
            sgdbKey = secrets.get(com.eclipse.launcher.core.settings.Secrets.STEAMGRIDDB)?.takeIf { "steamgriddb" in order }
            ss = screenScraper(secrets)
                .takeIf { it.usable && "screenscraper" in order }
            val libretro = "libretro" in order
            val todo = games.needingArt(System.currentTimeMillis() - WEEK, 5000, info = ss != null).filter {
                (systemId == null || it.systemId == systemId) && (uri == null || it.uri == uri) && it.systemId != "android" && it.systemId != "remote" && ((libretro && it.systemId in repos) || sgdbKey != null || (ss != null && it.systemId in ScreenScraper.systems) || folder != null)
            }
            var found = 0
            var error: String? = null
            todo.forEachIndexed { i, g ->
                _state.value = ArtState.Running(i, todo.size)
                val r = kotlin.runCatching { fetch(g) }
                r.onSuccess { (cover, hero, logo) ->
                    if (cover != null || hero != null) found++
                    games.setArt(g.uri, cover, hero, System.currentTimeMillis(), logo)
                }.onFailure { e ->
                    // Offline or GitHub refused: stop now and try again later instead of marking every game as missing.
                    error = if (e is java.net.UnknownHostException) "No internet connection." else (e.message ?: "Couldn't reach the art server.")
                }
                if (r.isFailure) { _state.value = ArtState.Done(found, i, error); return@withContext }
            }
            _state.value = ArtState.Done(found, todo.size, error)
        } finally { lock.unlock() }
    }

    suspend fun retryAll(systemId: String? = null) { db.games().retryArt(); fetchMissing(systemId) }

    /**
     * Fills a game's missing art and info from each enabled source in the user's order. A source only
     * fills what the ones before it missed, so the first source wins and later ones fill the gaps.
     */
    private suspend fun fetch(g: GameEntity): Triple<String?, String?, String?> {
        val id = hash(g.uri)
        val coverFile = File(dir, "$id-box.png"); val heroFile = File(dir, "$id-snap.png"); val logoFile = File(dir, "$id-logo.png")
        var cover = g.coverPath?.takeIf { File(it).exists() }
        var hero = g.heroPath?.takeIf { File(it).exists() }
        var logo = g.logoPath?.takeIf { File(it).exists() }
        var haveInfo = g.description != null
        val title = safeName(g.title) + ".png"
        val df = folder
        fun keep(kind: String, bytes: ByteArray?, toFolder: Boolean = true): String? {
            if (bytes == null) return null
            val f = when (kind) { "covers" -> coverFile; "screenshots" -> heroFile; else -> logoFile }
            f.writeBytes(bytes)
            if (toFolder) df?.write("media/${g.systemId}/$kind", title, "image/png", bytes)
            return f.absolutePath
        }
        for (src in order) {
            if (cover != null && hero != null && logo != null && (haveInfo || ss == null)) break
            when (src) {
                "folder" -> if (df != null) {
                    if (cover == null) cover = keep("covers", df.read("media/${g.systemId}/covers", title), false)
                    if (hero == null) hero = keep("screenshots", df.read("media/${g.systemId}/screenshots", title), false)
                    if (logo == null) logo = keep("logos", df.read("media/${g.systemId}/logos", title), false)
                }
                "steamgriddb" -> {
                    val key = sgdbKey ?: continue
                    if (cover != null && hero != null && logo != null) continue
                    steamGridGame(key, g)?.let { gid ->
                        if (cover == null) cover = keep("covers", steamGridImage(key, "grids/game/$gid?dimensions=600x900,342x482,660x930&types=static"))
                        if (hero == null) hero = keep("screenshots", steamGridImage(key, "heroes/game/$gid?types=static"))
                        if (logo == null) logo = keep("logos", steamGridImage(key, "logos/game/$gid?types=static"))
                    }
                }
                "screenscraper" -> {
                    val client = ss ?: continue
                    val r = client.lookup(g) ?: continue
                    if (cover == null) cover = keep("covers", r.cover?.let(client::download))
                    if (hero == null) hero = keep("screenshots", r.hero?.let(client::download))
                    if (logo == null) logo = keep("logos", r.logo?.let(client::download))
                    if (!haveInfo && (r.description != null || r.genre != null || r.year != null)) {
                        db.games().setInfo(g.uri, r.description, r.genre, r.year, r.developer, r.players)
                        haveInfo = true
                    }
                }
                "libretro" -> {
                    val repo = repos[g.systemId] ?: continue
                    if (cover != null && hero != null) continue
                    val idx = index(repo)
                    val name = (if (idx != null) bestMatch(g, idx.boxes) else safeName(g.fileName.substringBeforeLast('.'))) ?: continue
                    if (cover == null) cover = keep("covers", image("$RAW/$repo/master/Named_Boxarts/${enc(name)}.png"))
                    if (hero == null && (idx == null || name in idx.snaps)) hero = keep("screenshots", image("$RAW/$repo/master/Named_Snaps/${enc(name)}.png"))
                }
            }
        }
        return Triple(cover, hero, logo)
    }

    // ---- Choosing art by hand ----

    enum class Kind(val label: String) { COVER("Cover"), HERO("Background"), LOGO("Logo") }
    /** One picture the user can pick: a small preview and the full image. */
    data class Choice(val thumb: String, val full: String, val source: String)

    /** Every picture we can find for a game of one kind: libretro first (free), then all of SteamGridDB's when there's a key. */
    suspend fun choices(g: GameEntity, kind: Kind): Result<List<Choice>> = withContext(Dispatchers.IO) {
        runCatching {
            val out = ArrayList<Choice>()
            val repo = repos[g.systemId]
            if (repo != null && kind != Kind.LOGO) {
                val idx = index(repo)
                val folder0 = if (kind == Kind.COVER) "Named_Boxarts" else "Named_Snaps"
                val name = if (idx != null) bestMatch(g, idx.boxes)
                    else guesses(g).firstOrNull { exists("$RAW/$repo/master/$folder0/${enc(it)}.png") }
                if (name != null) {
                    val folders = if (kind == Kind.COVER) listOf("Named_Boxarts") else listOf("Named_Snaps", "Named_Titles")
                    for (f in folders) {
                        val url = "$RAW/$repo/master/$f/${enc(name)}.png"
                        if (f == "Named_Boxarts" || idx == null || name in idx.snaps || f == "Named_Titles") out += Choice(url, url, "libretro")
                    }
                }
            }
            val key = secrets.get(com.eclipse.launcher.core.settings.Secrets.STEAMGRIDDB)
            if (key != null && g.systemId != "android" && g.systemId != "remote") {
                val gid = steamGridGame(key, g) ?: steamGridSearch(key, g.title)
                if (gid != null) {
                    val path = when (kind) {
                        Kind.COVER -> "grids/game/$gid?dimensions=600x900,342x482,660x930&types=static"
                        Kind.HERO -> "heroes/game/$gid?types=static"
                        Kind.LOGO -> "logos/game/$gid?types=static"
                    }
                    val data = JSONObject(String(getBytes("https://www.steamgriddb.com/api/v2/$path", key) ?: ByteArray(0)).ifEmpty { "{}" }).optJSONArray("data")
                    if (data != null) for (i in 0 until minOf(data.length(), 60)) {
                        val o = data.getJSONObject(i)
                        val full = o.optString("url").takeIf { it.startsWith("https://") } ?: continue
                        out += Choice(o.optString("thumb").takeIf { it.startsWith("https://") } ?: full, full, "SteamGridDB")
                    }
                }
            }
            out
        }
    }

    /** Downloads a chosen picture and makes it the game's art. A new file name each time, so the screen shows the change at once. */
    suspend fun apply(g: GameEntity, kind: Kind, choice: Choice): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = (if (choice.source == "libretro") image(choice.full) else getBytes(choice.full)) ?: error("That picture couldn't be downloaded.")
            save(g, kind, bytes)
        }
    }

    /** Uses a picture from the device as the game's art. */
    suspend fun applyBytes(g: GameEntity, kind: Kind, bytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) { runCatching { save(g, kind, bytes) } }

    private suspend fun save(g: GameEntity, kind: Kind, bytes: ByteArray) {
        val id = hash(g.uri)
        val tag = when (kind) { Kind.COVER -> "box"; Kind.HERO -> "snap"; Kind.LOGO -> "logo" }
        dir.listFiles { f -> f.name.startsWith("$id-$tag") }?.forEach { it.delete() }
        val f = File(dir, "$id-$tag-${System.currentTimeMillis()}.png"); f.writeBytes(bytes)
        val games = db.games()
        when (kind) { Kind.COVER -> games.setCover(g.uri, f.absolutePath); Kind.HERO -> games.setHero(g.uri, f.absolutePath); Kind.LOGO -> games.setLogo(g.uri, f.absolutePath) }
        val folderName = when (kind) { Kind.COVER -> "covers"; Kind.HERO -> "screenshots"; Kind.LOGO -> "logos" }
        runCatching { dataFolder()?.write("media/${g.systemId}/$folderName", safeName(g.title) + ".png", "image/png", bytes) }
    }

    /** Removes one kind of art from a game (it falls back to the title card). */
    suspend fun clear(g: GameEntity, kind: Kind) {
        val games = db.games()
        when (kind) { Kind.COVER -> games.setCover(g.uri, null); Kind.HERO -> games.setHero(g.uri, null); Kind.LOGO -> games.setLogo(g.uri, null) }
    }

    /** When no name matches exactly, the first search result: only used when the user is choosing by eye. */
    private fun steamGridSearch(key: String, title: String): Int? {
        val json = JSONObject(String(getBytes("https://www.steamgriddb.com/api/v2/search/autocomplete/${enc(title)}", key) ?: return null))
        return json.optJSONArray("data")?.optJSONObject(0)?.optInt("id")?.takeIf { it > 0 }
    }

    /** SteamGridDB game id for a title, only when its name really matches (no guessing a different game). */
    private fun steamGridGame(key: String, g: GameEntity): Int? {
        val json = JSONObject(String(getBytes("https://www.steamgriddb.com/api/v2/search/autocomplete/${enc(g.title)}", key) ?: return null))
        val data = json.optJSONArray("data") ?: return null
        val want = matchKey(g.title)
        for (i in 0 until data.length()) {
            val o = data.getJSONObject(i)
            if (matchKey(o.optString("name")) == want) return o.getInt("id")
        }
        return null
    }

    private fun steamGridImage(key: String, path: String): ByteArray? {
        val json = JSONObject(String(getBytes("https://www.steamgriddb.com/api/v2/$path", key) ?: return null))
        val url = json.optJSONArray("data")?.optJSONObject(0)?.optString("url")?.takeIf { it.startsWith("https://") } ?: return null
        return getBytes(url)
    }

    /** The list of art names for one repository, from GitHub's API once, then from the cache for 30 days. */
    private fun index(repo: String): ArtIndex? = indexes.getOrPut(repo) {
        val box = File(indexDir, "$repo.box"); val snap = File(indexDir, "$repo.snap")
        val fresh = box.exists() && System.currentTimeMillis() - box.lastModified() < 30L * 24 * 3600 * 1000
        if (!fresh) runCatching {
            val root = JSONObject(get("https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/master"))
            fun treeOf(folder: String): List<String> {
                val arr = root.getJSONArray("tree")
                val sha = (0 until arr.length()).map { arr.getJSONObject(it) }.firstOrNull { it.getString("path") == folder }?.getString("sha") ?: return emptyList()
                val t = JSONObject(get("https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/$sha")).getJSONArray("tree")
                return (0 until t.length()).map { t.getJSONObject(it).getString("path") }.filter { it.endsWith(".png") }.map { it.removeSuffix(".png") }
            }
            box.writeText(treeOf("Named_Boxarts").joinToString("\n"))
            snap.writeText(treeOf("Named_Snaps").joinToString("\n"))
        }.onFailure {
            // GitHub's API allows 60 requests an hour per device. libretro's own thumbnail server lists the same files with no limit.
            runCatching {
                val names = listing(repo, "Named_Boxarts")
                if (names.isNotEmpty()) {
                    box.writeText(names.joinToString("\n"))
                    snap.writeText(runCatching { listing(repo, "Named_Snaps") }.getOrDefault(emptyList()).joinToString("\n"))
                }
            }
        }
        if (!box.exists()) null
        else ArtIndex(box.readLines().filter { it.isNotBlank() }, if (snap.exists()) snap.readLines().toHashSet() else emptySet())
    }

    /** File names in one folder of libretro's thumbnail server (a plain directory listing). */
    private fun listing(repo: String, folder: String): List<String> {
        val system = repo.replace('_', ' ')
        val html = get("https://thumbnails.libretro.com/${enc(system)}/$folder/")
        return Regex("href=\"([^\"/?]+)\\.png\"").findAll(html).map { java.net.URLDecoder.decode(it.groupValues[1].replace("+", "%2B"), "UTF-8") }.toList()
    }

    /** True if a file exists, without downloading it. */
    private fun exists(url: String): Boolean = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "HEAD"; c.connectTimeout = 8_000; c.readTimeout = 8_000
        c.setRequestProperty("User-Agent", "ECLIPSE-launcher")
        try { c.responseCode == 200 } finally { c.disconnect() }
    }.getOrDefault(false)

    /** Likely libretro names for a game when there's no index: its file name, then its title with common regions. */
    private fun guesses(g: GameEntity): List<String> {
        val t = safeName(g.title)
        return listOfNotNull(safeName(g.fileName.substringBeforeLast('.')), "$t (USA)", "$t (USA, Europe)", "$t (World)", "$t (Europe)", "$t (Japan)", t).distinct()
    }

    /** Downloads a PNG. libretro stores some entries as links to another file; those are followed once. */
    private fun image(url: String, depth: Int = 0): ByteArray? {
        val bytes = getBytes(url) ?: return null
        val png = bytes.size > 8 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte()
        if (png) return bytes
        val target = String(bytes).trim()
        if (depth > 0 || target.isEmpty() || target.length > 300 || '\n' in target) return null
        return image(url.substringBeforeLast('/') + "/" + enc(target.substringAfterLast('/').removeSuffix(".png")) + ".png", depth + 1)
    }

    private fun get(url: String): String = getBytes(url)?.let { String(it) } ?: error("Not found")

    private fun getBytes(url: String, bearer: String? = null): ByteArray? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 20_000
        c.setRequestProperty("User-Agent", "ECLIPSE-launcher")
        bearer?.let { c.setRequestProperty("Authorization", "Bearer $it") }
        return try {
            when (c.responseCode) {
                200 -> c.inputStream.use { it.readBytes() }
                404 -> null
                401 -> error("SteamGridDB didn't accept the API key. Check it in Settings → Art.")
                403, 429 -> error("The art server is busy. Try again in an hour.")
                else -> error("Art server error ${c.responseCode}")
            }
        } finally { c.disconnect() }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    private fun hash(s: String) = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }.take(20)
}

/** One ScreenScraper client from whatever logins are saved on this device. */
fun screenScraper(secrets: com.eclipse.launcher.core.settings.Secrets) = com.eclipse.launcher.core.settings.Secrets.run {
    ScreenScraper(secrets.get(SS_USER), secrets.get(SS_PASS), secrets.get(SS_DEVID), secrets.get(SS_DEVPASS))
}
