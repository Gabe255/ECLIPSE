package com.eclipse.launcher.core.art

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Artwork for systems: one picture per system, used for its Home tile and as the background behind it.
 * Comes from a community wallpaper pack (Daijishō's pack library on GitHub, downloaded only when the user
 * picks one; authors credited) or from a picture the user chooses. Nothing is bundled with the app.
 */
class SystemArt(private val context: Context) {

    data class Pack(val name: String, val authors: List<String>, val description: String, val thumbnail: String, val root: String)

    private val dir get() = File(context.filesDir, "systemart").apply { mkdirs() }
    private val _version = MutableStateFlow(0)
    /** Bumps whenever any system's art changes, so screens reload the pictures. */
    val version: StateFlow<Int> = _version

    fun file(systemId: String): File? = dir.listFiles { f -> f.name.substringBeforeLast('.') == systemId }?.firstOrNull()

    /** The pack whose art is installed, if any. */
    fun installedPack(): String? = File(dir, "pack.txt").takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }

    suspend fun packs(): Result<List<Pack>> = withContext(Dispatchers.IO) {
        runCatching {
            val json = JSONObject(String(get("$BASE/index.json") ?: error("Couldn't load the pack list.")))
            val arr = json.getJSONArray("platformWallpapersPackList")
            (0 until arr.length()).map { arr.getJSONObject(it) }
                .filter { !it.optBoolean("platformWallpapersPackIsNSFW") }
                .map { o ->
                    val authors = o.optJSONArray("platformWallpapersPackAuthors")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
                    Pack(o.getString("platformWallpapersPackName"), authors, o.optString("platformWallpapersPackDescription"),
                        url(o.optString("platformWallpapersPackPreviewThumbnailPath")), o.getString("platformWallpapersPackRootPath"))
                }
        }
    }

    /** Downloads a pack's picture for every ECLIPSE system it covers. Systems you set by hand keep your picture. */
    suspend fun install(pack: Pack, onProgress: (Int, Int) -> Unit = { _, _ -> }): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val meta = JSONObject(String(get(url("${pack.root}/index.json")) ?: error("That pack couldn't be loaded.")))
            val list = meta.getJSONArray("wallpaperList")
            val wanted = LinkedHashMap<String, String>()
            for (i in 0 until list.length()) {
                val o = list.getJSONObject(i)
                val ours = MAP[o.optString("matchPlatformUniqueId")] ?: MAP[o.optString("matchPlatformShortname")] ?: continue
                val fileName = o.getString("filename")
                if (ours !in wanted || "-alt" in wanted[ours]!!) wanted[ours] = fileName
            }
            val custom = File(dir, "custom.txt").takeIf { it.exists() }?.readLines()?.toSet() ?: emptySet()
            var done = 0
            wanted.entries.forEachIndexed { i, (sys, name) ->
                onProgress(i, wanted.size)
                if (sys in custom) return@forEachIndexed
                val bytes = get(url("${pack.root}/$name")) ?: return@forEachIndexed
                file(sys)?.delete()
                File(dir, "$sys.${name.substringAfterLast('.', "img")}").writeBytes(bytes)
                done++
            }
            File(dir, "pack.txt").writeText("${pack.name} by ${pack.authors.joinToString(", ")}")
            _version.value++
            done
        }
    }

    /** Uses a picture from the device for one system. Packs installed later won't replace it. */
    fun setCustom(systemId: String, bytes: ByteArray) {
        file(systemId)?.delete()
        File(dir, "$systemId.img").writeBytes(bytes)
        val f = File(dir, "custom.txt")
        f.writeText(((if (f.exists()) f.readLines() else emptyList()) + systemId).toSet().joinToString("\n"))
        _version.value++
    }

    fun clear(systemId: String) {
        file(systemId)?.delete()
        val f = File(dir, "custom.txt")
        if (f.exists()) f.writeText(f.readLines().filter { it != systemId }.joinToString("\n"))
        _version.value++
    }

    fun clearAll() {
        dir.listFiles()?.forEach { it.delete() }
        _version.value++
    }

    private fun url(path: String) = BASE + "/" + path.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    private fun get(url: String): ByteArray? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 30_000
        c.setRequestProperty("User-Agent", "ECLIPSE-launcher")
        return try { if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else null } finally { c.disconnect() }
    }

    companion object {
        const val BASE = "https://raw.githubusercontent.com/TapiocaFox/Daijishou/main/themes/platform_wallpapers_packs"
        const val CREDIT = "Wallpaper packs are made by the Daijishō community and downloaded from github.com/TapiocaFox/Daijishou."

        /** Daijishō platform id → ECLIPSE system id. */
        val MAP = mapOf(
            "nes" to "nes", "snes" to "snes", "n64" to "n64", "gc" to "gc", "wii" to "wii", "wiiu" to "wiiu", "switch" to "switch",
            "gb" to "gb", "gbc" to "gbc", "gba" to "gba", "nds" to "nds", "3ds" to "3ds",
            "psx" to "psx", "ps2" to "ps2", "ps3" to "ps3", "ps4" to "ps4", "psp" to "psp", "vita" to "psvita", "psvita" to "psvita",
            "xbox" to "xbox", "xbox360" to "xbox360",
            "genesis" to "genesis", "megadrive" to "genesis", "master" to "sms", "mastersystem" to "sms", "gamegear" to "gg",
            "segacd" to "segacd", "sega32x" to "32x", "saturn" to "saturn", "dreamcast" to "dreamcast",
            "mame" to "arcade", "fbneo" to "arcade", "arcade" to "arcade", "tg16" to "pce", "pcengine" to "pce",
            "atari2600" to "atari2600", "lynx" to "lynx", "ngp" to "ngp", "ngpc" to "ngp", "ws" to "ws", "wsc" to "ws",
            "dos" to "dos", "android" to "android", "ports" to "ports",
        )
    }
}
