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

/** Kinds of entertainment app, for the Entertainment page's rows. */
enum class MediaKind(val title: String) { WATCH("Watch"), LIVE("Live & sports"), MUSIC("Music & podcasts"), PLAYERS("Your media") }

@Immutable
data class MediaApp(val app: AppEntry, val kind: MediaKind)

/**
 * Watching and listening apps. Android's own app categories (video / audio) find most of them, including ones not
 * listed here; the list below just sorts well-known ones into the right row and catches apps that don't set a category.
 */
object MediaCatalog {
    val known: Map<String, MediaKind> = mapOf(
        // Watch
        "com.netflix.mediaclient" to MediaKind.WATCH, "com.google.android.youtube" to MediaKind.WATCH, "com.amazon.avod.thirdpartyclient" to MediaKind.WATCH,
        "com.disney.disneyplus" to MediaKind.WATCH, "com.hulu.plus" to MediaKind.WATCH, "com.wbd.stream" to MediaKind.WATCH, "com.hbo.hbonow" to MediaKind.WATCH,
        "com.cbs.app" to MediaKind.WATCH, "com.peacocktv.peacockandroid" to MediaKind.WATCH, "com.crunchyroll.crunchyroid" to MediaKind.WATCH,
        "com.apple.atve.androidtv.appletv" to MediaKind.WATCH, "com.tubitv" to MediaKind.WATCH, "tv.pluto.android" to MediaKind.WATCH,
        "com.discovery.discoveryplus.mobile" to MediaKind.WATCH, "com.amazon.amazonvideo.livingroom" to MediaKind.WATCH, "com.stremio.one" to MediaKind.WATCH,
        "com.google.android.apps.youtube.kids" to MediaKind.WATCH, "com.funimation.funimation" to MediaKind.WATCH, "com.starz.starzplay.android" to MediaKind.WATCH,
        "com.showtime.standalone" to MediaKind.WATCH, "com.mubi" to MediaKind.WATCH, "com.vudu.android.app" to MediaKind.WATCH, "com.google.android.videos" to MediaKind.WATCH,
        // Live & sports
        "tv.twitch.android.app" to MediaKind.LIVE, "com.espn.score_center" to MediaKind.LIVE, "com.dazn" to MediaKind.LIVE, "com.fubo.firetv.screen" to MediaKind.LIVE,
        "com.fubo.mobile" to MediaKind.LIVE, "com.sling" to MediaKind.LIVE, "com.google.android.youtube.tv" to MediaKind.LIVE, "com.kick.mobile" to MediaKind.LIVE,
        "com.nba.app" to MediaKind.LIVE, "com.nfl.gamepass" to MediaKind.LIVE, "com.philo.philo.google" to MediaKind.LIVE,
        // Music & podcasts
        "com.spotify.music" to MediaKind.MUSIC, "com.google.android.apps.youtube.music" to MediaKind.MUSIC, "com.apple.android.music" to MediaKind.MUSIC,
        "com.amazon.mp3" to MediaKind.MUSIC, "com.soundcloud.android" to MediaKind.MUSIC, "com.pandora.android" to MediaKind.MUSIC, "deezer.android.app" to MediaKind.MUSIC,
        "com.aspiro.tidal" to MediaKind.MUSIC, "com.google.android.apps.podcasts" to MediaKind.MUSIC, "au.com.shiftyjelly.pocketcasts" to MediaKind.MUSIC,
        // Your own media
        "com.plexapp.android" to MediaKind.PLAYERS, "org.jellyfin.mobile" to MediaKind.PLAYERS, "org.jellyfin.androidtv" to MediaKind.PLAYERS,
        "org.xbmc.kodi" to MediaKind.PLAYERS, "org.videolan.vlc" to MediaKind.PLAYERS, "com.mxtech.videoplayer.ad" to MediaKind.PLAYERS,
        "com.mxtech.videoplayer.pro" to MediaKind.PLAYERS, "tv.emby.embyatv" to MediaKind.PLAYERS, "com.emby.mobile" to MediaKind.PLAYERS,
        "is.xyz.mpv" to MediaKind.PLAYERS, "com.brouken.player" to MediaKind.PLAYERS,
    )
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
    /**
     * Android games: apps Android marks as games (minus emulators and tools), plus any app the user added
     * (ports and games that don't mark themselves), minus any the user removed. Like ES-DE's game importer.
     */
    fun games(all: List<AppEntry> = launchable(), exclude: Set<String> = emptySet(), added: Set<String> = emptySet(), removed: Set<String> = emptySet()): List<AppEntry> =
        all.filter { a ->
            when {
                a.packageName in removed -> false
                a.packageName in added -> true
                a.packageName in exclude || looksLikeTool(a) -> false
                else -> isMarkedGame(a.packageName)
            }
        }

    fun isMarkedGame(pkg: String): Boolean = runCatching {
        val info = pm.getApplicationInfo(pkg, 0)
        @Suppress("DEPRECATION")
        info.category == android.content.pm.ApplicationInfo.CATEGORY_GAME || (info.flags and android.content.pm.ApplicationInfo.FLAG_IS_GAME) != 0
    }.getOrDefault(false)

    /**
     * Installed watching/listening apps: known packages, then anything Android marks as video, audio or image/video
     * players. Streaming-game apps (Remote Play etc.) and ECLIPSE's own game list are left out.
     */
    fun media(all: List<AppEntry> = launchable()): List<MediaApp> {
        val streamPkgs = streaming(all).map { it.packageName }.toSet()
        return all.filter { it.packageName !in streamPkgs }.mapNotNull { a ->
            MediaCatalog.known[a.packageName]?.let { return@mapNotNull MediaApp(a, it) }
            val cat = runCatching { pm.getApplicationInfo(a.packageName, 0).category }.getOrDefault(-1)
            when (cat) {
                android.content.pm.ApplicationInfo.CATEGORY_VIDEO -> MediaApp(a, MediaKind.WATCH)
                android.content.pm.ApplicationInfo.CATEGORY_AUDIO -> MediaApp(a, MediaKind.MUSIC)
                else -> null
            }
        }
    }

    /** A TV-style banner if the app has one (many streaming apps do), else null. */
    fun banner(packageName: String): android.graphics.drawable.Drawable? = runCatching { pm.getApplicationBanner(packageName) }.getOrNull()

    /** Emulators, frontends and game utilities often call themselves games; these words give them away. */
    private fun looksLikeTool(a: AppEntry): Boolean {
        val l = a.label.lowercase(); val p = a.packageName.lowercase()
        return listOf("emulator", "retroarch", "launcher", "frontend", "controller", "mapper", "keymapper", "remote", "stream", "store", "daijisho", "es-de", "cocoon", "beacon", "pegasus", "obtainium", "firmware", "bios")
            .any { it in l || p.contains(it.replace("-", "")) } ||
            EMULATOR_WORDS.any { w -> Regex("\\b${Regex.escape(w)}\\b").containsMatchIn(l) || p.contains(w.replace(" ", "")) }
    }

    /** Emulator names, for emulator forks and builds that aren't in any database yet. */
    private val EMULATOR_WORDS = listOf(
        "dolphin", "ppsspp", "duckstation", "aethersx2", "nethersx2", "armsx2", "armsx3", "citra", "azahar", "lime3ds", "drastic",
        "melonds", "yuzu", "citron", "sudachi", "suyu", "strato", "kenjinx", "ryujinx", "vita3k", "cemu", "flycast", "redream",
        "mupen64", "m64plus", "fbneo", "snes9x", "mgba", "dosbox", "winlator", "mobox", "xemu", "ax360e", "aps3e", "rpcsx",
        "scummvm", "emucore", "bachata", "omnidroid", "lemuroid", "my boy", "pizza boy", "nostalgia.nes", "eden emulator", "eden duo",
    )

    fun launch(packageName: String): Boolean {
        val intent = pm.getLaunchIntentForPackage(packageName) ?: return false
        return runCatching { run { com.eclipse.launcher.core.launch.OutsideLaunch.pending = true }; context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
    }
}
