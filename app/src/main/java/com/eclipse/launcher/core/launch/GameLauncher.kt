package com.eclipse.launcher.core.launch

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.eclipse.launcher.core.data.GameEntity

/**
 * One way to start a game: an emulator app plus the exact intent it expects. The table in
 * assets/emulators/commands.tsv is derived from ES-DE's Android configuration (MIT licence, see
 * assets/licenses/ES-DE-LICENSE.txt), which documents how each emulator wants to be launched.
 */
data class LaunchCommand(val systemId: String, val label: String, val components: List<String>, val args: String) {
    val standalone: Boolean get() = label.endsWith("(Standalone)")
    /** "Dolphin", "Eden", or "RetroArch · Genesis Plus GX" for RetroArch cores. */
    val displayName: String get() = if (standalone) label.removeSuffix(" (Standalone)") else "RetroArch · $label"
    val id: String get() = "$systemId|$label"
}

/** An emulator that is installed on this device and can run a given system. */
data class InstalledEmulator(val command: LaunchCommand, val component: ComponentName) {
    val id get() = command.id
    val name get() = command.displayName
    val packageName: String get() = component.packageName
}

sealed interface LaunchResult {
    data class Started(val emulator: String) : LaunchResult
    data class Failed(val reason: String) : LaunchResult
}

class EmulatorCatalog(private val context: Context) {
    val commands: List<LaunchCommand> by lazy {
        // ES-DE's table first (its recommended order), then Daijishō's players for emulators ES-DE doesn't cover
        listOf("emulators/commands.tsv", "emulators/daijisho.tsv").flatMap { file ->
            runCatching {
                context.assets.open(file).bufferedReader().useLines { lines ->
                    lines.filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { line ->
                        val p = line.split('\t')
                        if (p.size < 4) null else LaunchCommand(p[0], p[1], p[2].split(','), p[3])
                    }.toList()
                }
            }.getOrDefault(emptyList())
        }
    }

    private val installedPackages = HashMap<String, Boolean>()

    /** Every package ECLIPSE knows as an emulator (from the launch commands), so they're never listed as Android games. */
    fun knownPackages(): Set<String> = commands.flatMap { c -> c.components.map { it.substringBefore('/') } }.toSet() + allEmulatorPackages

    /** Every emulator app Daijishō's database knows, including systems ECLIPSE doesn't list yet. */
    private val allEmulatorPackages: Set<String> by lazy {
        runCatching { context.assets.open("emulators/packages.txt").bufferedReader().readLines().filter { it.isNotBlank() && !it.startsWith("#") }.toSet() }.getOrDefault(emptySet())
    }

    fun forget() = synchronized(installedPackages) { installedPackages.clear() }

    private fun isInstalled(pkg: String): Boolean = synchronized(installedPackages) {
        installedPackages.getOrPut(pkg) { runCatching { context.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false) }
    }

    /** Installed emulators for a system: standalone apps first (in ES-DE's recommended order), then RetroArch cores. */
    fun installedFor(systemId: String): List<InstalledEmulator> =
        commands.filter { it.systemId == systemId }
            .mapNotNull { cmd -> cmd.components.firstOrNull { isInstalled(it.substringBefore('/')) }?.let { InstalledEmulator(cmd, component(it)) } }
            .sortedBy { if (it.command.standalone) 0 else 1 }

    /** Names of emulators that would work for a system, for "install one of these" hints. */
    fun suggestionsFor(systemId: String): List<String> =
        commands.filter { it.systemId == systemId && it.standalone }.map { it.displayName }.distinct().take(4)
            .ifEmpty { if (commands.any { it.systemId == systemId }) listOf("RetroArch") else emptyList() }

    private fun component(entry: String): ComponentName {
        val pkg = entry.substringBefore('/')
        val cls = entry.substringAfter('/')
        return ComponentName(pkg, if (cls.startsWith('.')) pkg + cls else cls)
    }
}

class GameLauncher(private val context: Context, val catalog: EmulatorCatalog) {

    /**
     * Starts [game] with [emulator]. Builds the intent exactly as the emulator expects it: content URIs get a
     * temporary read grant, file-path arguments are resolved from the storage location of the picked folder.
     */
    /**
     * For an Xbox 360 game stored as a folder: default.xex for an extracted game, or the container file inside
     * 00007000 / 00004000 for Games on Demand. Null when [folder] is already a file or nothing fits.
     */
    internal fun xbox360File(folder: Uri): Uri? = runCatching {
        if (!DocumentsContract.isTreeUri(folder)) return null
        fun children(dir: Uri): List<Pair<String, Uri>> {
            val id = DocumentsContract.getDocumentId(dir)
            val list = mutableListOf<Pair<String, Uri>>()
            context.contentResolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(dir, id),
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                while (c.moveToNext()) list += c.getString(1) to DocumentsContract.buildDocumentUriUsingTree(dir, c.getString(0))
            }
            return list
        }
        val inside = children(folder)
        if (inside.isEmpty()) return null   // a file, not a folder
        inside.firstOrNull { it.first.equals("default.xex", true) }?.let { return it.second }
        for (god in listOf("00007000", "00004000")) {
            val dir = inside.firstOrNull { it.first == god }?.second ?: continue
            children(dir).firstOrNull()?.let { return it.second }
        }
        null
    }.getOrNull()

    fun launch(game: GameEntity, emulator: InstalledEmulator): LaunchResult {
        val intent = try { buildIntent(game, emulator) } catch (e: NeedsPath) {
            return LaunchResult.Failed("${emulator.name} needs a normal file path, and this game's folder isn't on internal storage or an SD card. Try another emulator or move the folder.")
        }
        return try {
            run { com.eclipse.launcher.core.launch.OutsideLaunch.pending = true }; context.startActivity(intent)
            LaunchResult.Started(emulator.name)
        } catch (e: SecurityException) {
            LaunchResult.Failed("${emulator.name} refused the launch. Open it once by itself, give it storage access, then try again.")
        } catch (e: Exception) {
            LaunchResult.Failed("${emulator.name} couldn't be opened: ${e.message ?: "unknown error"}")
        }
    }

    private class NeedsPath : Exception()

    fun buildIntent(game: GameEntity, emulator: InstalledEmulator): Intent {
        // Xbox 360 folder games: emulators want the game file inside, not the folder
        val gameUri = (if (game.systemId == "xbox360") xbox360File(Uri.parse(game.uri)) else null)?.toString() ?: game.uri
        val uri = Uri.parse(gameUri)
        val pkg = emulator.packageName
        val intent = Intent().setComponent(emulator.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        var grants = false
        var type: String? = null
        fun value(raw: String): String {
            var v = raw.trim().removeSurrounding("\"")
            // "%INJECT%=%ROM%": the value is what's written inside the game file (a Steam app id in a .steam file, for example)
            if (v.startsWith("%INJECT%=")) {
                return runCatching { context.contentResolver.openInputStream(uri)?.use { String(it.readBytes().take(512).toByteArray()) } }.getOrNull()
                    ?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() } ?: game.fileName.substringBeforeLast('.')
            }
            if (v.contains("%INJECT%")) {
                // The game file holds the value itself (PS4: the game id inside a small .ps4 file)
                val inner = runCatching { context.contentResolver.openInputStream(uri)?.use { String(it.readBytes().take(256).toByteArray()).trim() } }.getOrNull()
                v = v.replace("%INJECT%", inner?.takeIf { it.isNotEmpty() } ?: game.fileName.substringBeforeLast('.'))
            }
            if (v.contains("%ROMSAF%") || v.contains("%ROMPROVIDER%")) grants = true
            v = v.replace("%ROMSAF%", gameUri).replace("%ROMPROVIDER%", gameUri)
            if (v.contains("%ROM%") || v.contains("%ROMPATHRAW%") || v.contains("%GAMEDIRRAW%")) {
                val path = filePath(uri) ?: throw NeedsPath()
                v = v.replace("%ROM%", path).replace("%GAMEDIRRAW%", path.substringBeforeLast('/'))
                    .replace("%ROMPATHRAW%", path.substringBeforeLast('/').substringBeforeLast('/'))
            }
            return v.replace("%ANDROIDPACKAGE%", pkg).replace("%INTERNALDATA%", "/data/data").replace("%EXTERNALDATA%", "/storage/emulated/0")
        }
        for (token in tokenize(emulator.command.args)) {
            val key = token.substringBefore('=')
            val raw = token.substringAfter('=', "")
            when {
                token == "%ACTIVITY_CLEAR_TASK%" -> intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
                token == "%ACTIVITY_CLEAR_TOP%" -> intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                token == "%ACTIVITY_NO_HISTORY%" -> intent.addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
                key == "%ACTION%" -> intent.action = raw
                key == "%CATEGORY%" -> intent.addCategory(raw)
                key == "%TYPE%" -> type = raw
                key == "%DATA%" -> intent.data = Uri.parse(value(raw))
                key.startsWith("%EXTRABOOL_") -> intent.putExtra(key.removePrefix("%EXTRABOOL_").removeSuffix("%"), value(raw) == "true")
                key.startsWith("%EXTRAINT_") -> raw.toIntOrNull()?.let { intent.putExtra(key.removePrefix("%EXTRAINT_").removeSuffix("%"), it) }
                key.startsWith("%EXTRAINTEGER_") -> value(raw).filter { it.isDigit() }.toIntOrNull()?.let { intent.putExtra(key.removePrefix("%EXTRAINTEGER_").removeSuffix("%"), it) }
                key.startsWith("%EXTRAARRAY_") -> intent.putExtra(key.removePrefix("%EXTRAARRAY_").removeSuffix("%"), value(raw).split(',').toTypedArray())
                key.startsWith("%EXTRA_") -> intent.putExtra(key.removePrefix("%EXTRA_").removeSuffix("%"), value(raw))
            }
        }
        // setType alone would clear the data, so both are set together
        type?.let { intent.setDataAndType(intent.data, it) }
        if (grants) {
            intent.clipData = ClipData.newRawUri(game.title, uri)
            runCatching { context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        return intent
    }

    /** Opens an emulator app by itself (used when a game needs setting up inside the emulator first). */
    fun openApp(pkg: String): Boolean = context.packageManager.getLaunchIntentForPackage(pkg)?.let {
        runCatching { run { com.eclipse.launcher.core.launch.OutsideLaunch.pending = true }; context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
    } ?: false

    companion object {
        /** Splits ES-DE arguments on spaces, keeping "quoted values" together. */
        fun tokenize(args: String): List<String> {
            val out = ArrayList<String>(); val cur = StringBuilder(); var quoted = false
            for (ch in args) {
                when {
                    ch == '"' -> { quoted = !quoted; cur.append(ch) }
                    ch == ' ' && !quoted -> { if (cur.isNotEmpty()) out += cur.toString(); cur.clear() }
                    else -> cur.append(ch)
                }
            }
            if (cur.isNotEmpty()) out += cur.toString()
            return out
        }

        /**
         * Real file path for a document picked through the folder picker, when it lives on internal storage
         * ("primary:Roms/psx/x.chd") or an SD card ("1234-ABCD:Roms/psx/x.chd"). Null for other providers.
         */
        fun filePath(uri: Uri): String? {
            if (uri.authority != "com.android.externalstorage.documents") return null
            val id = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
            val volume = id.substringBefore(':'); val rel = id.substringAfter(':', "")
            return if (volume == "primary") "/storage/emulated/0/$rel" else "/storage/$volume/$rel"
        }
    }
}
