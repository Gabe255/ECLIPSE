package com.eclipse.launcher.core.apps

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Immutable

@Immutable
data class AppEntry(val packageName: String, val label: String, val note: String? = null)

/**
 * Streaming apps ECLIPSE knows how to present. ECLIPSE only opens these apps; it does not stream by itself and
 * cannot read what's on your console. Package names are matched first, then app names, so forks and renamed
 * builds (for example chiaki-ng) are still found. Not yet checked on a device.
 */
object StreamCatalog {
    data class Known(val packageName: String, val label: String, val note: String)

    val known = listOf(
        Known("com.playstation.remoteplay", "PS Remote Play", "Stream from your PS5 or PS4"),
        Known("com.metallic.chiaki", "Chiaki", "Open-source PlayStation streaming"),
        Known("com.microsoft.xboxone.smartglass", "Xbox", "Remote play from your Xbox"),
        Known("com.gamepass", "Game Pass", "Xbox cloud gaming"),
        Known("com.limelight", "Moonlight", "Stream games from your PC"),
        Known("com.valvesoftware.steamlink", "Steam Link", "Stream your Steam library"),
        Known("com.nvidia.geforcenow", "GeForce NOW", "Cloud gaming"),
        Known("com.parsec.app", "Parsec", "Stream from your PC"),
    )

    /** App-name keywords for builds whose package name differs. */
    val keywords = listOf("chiaki", "remote play", "moonlight", "steam link", "xcloud", "greenlight", "pxplay", "psplay", "xbplay", "asobi", "artemis")
}

class AppsRepository(private val context: Context) {
    private val pm get() = context.packageManager

    /** Every app with a launcher icon, except ECLIPSE itself, A–Z. */
    fun launchable(): List<AppEntry> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { AppEntry(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    /** Installed streaming apps: known package names first, then any app whose name matches a keyword. */
    fun streaming(all: List<AppEntry> = launchable()): List<AppEntry> {
        val byPkg = all.associateBy { it.packageName }
        val known = StreamCatalog.known.mapNotNull { k -> byPkg[k.packageName]?.let { AppEntry(it.packageName, it.label, k.note) } }
        val knownPkgs = StreamCatalog.known.map { it.packageName }.toSet()
        val extra = all.filter { a -> a.packageName !in knownPkgs && StreamCatalog.keywords.any { a.label.contains(it, ignoreCase = true) } }
            .map { it.copy(note = "Streaming app") }
        return (known + extra).distinctBy { it.packageName }
    }

    /** Installed Android games (apps that mark themselves as games), for the Android system. */
    fun games(all: List<AppEntry> = launchable()): List<AppEntry> = all.filter { a ->
        runCatching {
            val info = pm.getApplicationInfo(a.packageName, 0)
            @Suppress("DEPRECATION")
            info.category == android.content.pm.ApplicationInfo.CATEGORY_GAME || (info.flags and android.content.pm.ApplicationInfo.FLAG_IS_GAME) != 0
        }.getOrDefault(false)
    }

    fun launch(packageName: String): Boolean {
        val intent = pm.getLaunchIntentForPackage(packageName) ?: return false
        return runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
    }
}
