package com.eclipse.launcher.core.art

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Artwork for systems: one picture per system, used for its Home tile and as the background behind it.
 * Comes from ECLIPSE's own bundled art, the optional iiSU icon pack (downloaded only when the user picks it),
 * or a picture the user chooses.
 */
class SystemArt(private val context: Context) {

    data class Pack(val name: String, val authors: List<String>, val description: String, val thumbnail: String, val root: String)

    private val dir get() = File(context.filesDir, "systemart").apply { mkdirs() }
    private val _version = MutableStateFlow(0)

    init {
        // Art from the old Daijishō wallpaper packs is removed; pictures the user picked themselves stay.
        val pack = File(dir, "pack.txt")
        if (pack.exists() && !pack.readText().startsWith(IISU.name)) {
            val custom = File(dir, "custom.txt").takeIf { it.exists() }?.readLines()?.toSet() ?: emptySet()
            dir.listFiles()?.filter { it.name != "custom.txt" && it.name.substringBeforeLast('.') !in custom }?.forEach { it.delete() }
        }
    }
    /** Bumps whenever any system's art changes, so screens reload the pictures. */
    val version: StateFlow<Int> = _version

    fun file(systemId: String): File? = dir.listFiles { f -> f.name.substringBeforeLast('.') == systemId }?.firstOrNull()

    /** The pack whose art is installed, if any. */
    fun installedPack(): String? = File(dir, "pack.txt").takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }

    /** The packs on offer. Only the iiSU-style icon pack for now; it's downloaded only when picked. */
    suspend fun packs(): Result<List<Pack>> = Result.success(listOf(IISU))

    /** Downloads a pack's picture for every ECLIPSE system it covers. Systems you set by hand keep your picture. */
    suspend fun install(pack: Pack, onProgress: (Int, Int) -> Unit = { _, _ -> }): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val custom = File(dir, "custom.txt").takeIf { it.exists() }?.readLines()?.toSet() ?: emptySet()
            val entries = IISU_FILES.entries.toList()
            var done = 0
            entries.forEachIndexed { i, (sys, name) ->
                onProgress(i, entries.size)
                if (sys in custom) return@forEachIndexed
                val bytes = get("${pack.root}/$name.png") ?: return@forEachIndexed
                file(sys)?.delete()
                File(dir, "$sys.png").writeBytes(bytes)
                done++
            }
            if (done == 0) error("The pack couldn't be downloaded. Check your connection and try again.")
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

    private fun get(url: String): ByteArray? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 30_000
        c.setRequestProperty("User-Agent", "ECLIPSE-launcher")
        return try { if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else null } finally { c.disconnect() }
    }

    companion object {
        private const val IISU_ROOT = "https://raw.githubusercontent.com/viik4/iisu-asset-tool/28666f0e36fd34ab534a2761499b66befc61dd2c/platform_icons"
        val IISU = Pack("iiSU icons", listOf("the iiSU community"), "Square platform icons in iiSU's style.", "$IISU_ROOT/Switch.png", IISU_ROOT)
        const val CREDIT = "The iiSU icon pack comes from github.com/viik4/iisu-asset-tool (MIT) and is downloaded only when you pick it. Console logos belong to their owners."

        /** ECLIPSE system id → file name in the iiSU icon pack. */
        val IISU_FILES = linkedMapOf(
            "nes" to "NES", "snes" to "SNES", "n64" to "N64", "gc" to "GAMECUBE", "wii" to "Wii", "wiiu" to "Wii_U", "switch" to "Switch",
            "gb" to "Game_Boy", "gbc" to "Game_Boy_Color", "gba" to "Game_Boy_Advance", "nds" to "NINTENDO_DS", "3ds" to "NINTENDO_3DS",
            "psx" to "PS1", "ps2" to "PS2", "ps3" to "PS3", "ps4" to "PS4", "psp" to "PSP", "psvita" to "PS_VITA",
            "xbox" to "Xbox", "xbox360" to "Xbox_360", "genesis" to "GENESIS", "gg" to "GAME_GEAR", "saturn" to "SATURN",
            "dreamcast" to "Dreamcast", "arcade" to "Arcade", "ngp" to "Neo_Geo_Pocket_Color",
            "windows" to "PC", "steam" to "Steam", "android" to "Android",
        )
    }
}
