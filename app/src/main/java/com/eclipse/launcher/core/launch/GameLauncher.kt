package com.eclipse.launcher.core.launch

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.eclipse.launcher.core.data.GameEntity

/**
 * How a specific emulator wants to receive a game. Every profile is marked [verified] = false until it
 * has been tested on a real device; the UI shows that honestly.
 */
data class EmulatorProfile(
    val packageName: String,
    val label: String,
    val systems: Set<String>,
    val verified: Boolean = false,
    val activity: String? = null,
)

object EmulatorProfiles {
    val known = listOf(
        EmulatorProfile("org.ppsspp.ppsspp", "PPSSPP", setOf("psp")),
        EmulatorProfile("org.ppsspp.ppssppgold", "PPSSPP Gold", setOf("psp")),
        EmulatorProfile("com.github.stenzek.duckstation", "DuckStation", setOf("psx")),
        EmulatorProfile("org.dolphinemu.dolphinemu", "Dolphin", setOf("gc", "wii")),
        EmulatorProfile("me.magnum.melonds", "melonDS", setOf("nds")),
        EmulatorProfile("com.swordfish.lemuroid", "Lemuroid", setOf("nes", "snes", "gb", "gbc", "gba", "genesis", "sms", "gg", "n64", "psx", "psp", "nds", "pce", "atari2600", "lynx", "ngp", "ws", "arcade")),
        EmulatorProfile("xyz.aethersx2.android", "AetherSX2", setOf("ps2")),
        EmulatorProfile("com.flycast.emulator", "Flycast", setOf("dreamcast", "arcade")),
        EmulatorProfile("io.github.lime3ds.android", "Lime3DS", setOf("3ds")),
    )

    fun forSystem(systemId: String) = known.filter { systemId in it.systems }
}

sealed interface LaunchResult {
    data class Started(val packageName: String?) : LaunchResult
    data class Failed(val reason: String) : LaunchResult
}

class GameLauncher(private val context: Context) {

    fun installed(profile: EmulatorProfile): Boolean = runCatching {
        context.packageManager.getPackageInfo(profile.packageName, 0); true
    }.getOrDefault(false)

    fun installedFor(systemId: String) = EmulatorProfiles.forSystem(systemId).filter(::installed)

    /**
     * Opens the game in the chosen emulator with a temporary read grant. With no emulator chosen,
     * Android's own chooser lists every app that says it can open the file.
     */
    fun launch(game: GameEntity, packageName: String?): LaunchResult {
        val uri = Uri.parse(game.uri)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeFor(game.fileName))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = ClipData.newRawUri(game.title, uri)
            if (packageName != null) setPackage(packageName)
        }
        return try {
            if (packageName != null) {
                if (intent.resolveActivity(context.packageManager) == null) {
                    return LaunchResult.Failed("This emulator doesn't accept this file type through Android. Try another emulator for this game.")
                }
                context.grantUriPermission(packageName, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                context.startActivity(intent)
            } else {
                val generic = Intent(intent).apply { setDataAndType(uri, "*/*") }
                val chooser = Intent.createChooser(generic, "Open ${game.title} with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (context.packageManager.queryIntentActivities(generic, PackageManager.MATCH_DEFAULT_ONLY).isEmpty()) {
                    return LaunchResult.Failed("No installed app can open this game. Install an emulator for this system first.")
                }
                context.startActivity(chooser)
            }
            LaunchResult.Started(packageName)
        } catch (e: SecurityException) {
            LaunchResult.Failed("ECLIPSE lost access to this game's folder. Re-add the folder in Settings → Library.")
        } catch (e: Exception) {
            LaunchResult.Failed("The emulator couldn't be opened: ${e.message ?: "unknown error"}")
        }
    }

    private fun mimeFor(name: String) =
        android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
            ?: "application/octet-stream"
}
