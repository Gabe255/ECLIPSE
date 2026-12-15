package com.eclipse.launcher.core.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.eclipse.launcher.core.data.EclipseDatabase
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.data.SourceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

sealed interface ScanState {
    data object Idle : ScanState
    data class Running(val folder: String, val filesSeen: Int, val gamesFound: Int) : ScanState
    data class Done(val gamesFound: Int, val added: Int, val removed: Int, val errors: List<String>) : ScanState
}

/** A file found during a scan, before it becomes a database row. */
data class FoundFile(val uri: String, val name: String, val size: Long, val parents: List<String>)

/**
 * Scans ROM folders picked through the system folder picker (no storage permission needed) and keeps
 * the Room library in sync. Scans run on IO, are cancellable, and update rows in batches; a scan that
 * is interrupted simply leaves the previous rows in place and the next scan finishes the job.
 */
class LibraryRepository(private val context: Context, private val db: EclipseDatabase) {
    private val _scan = MutableStateFlow<ScanState>(ScanState.Idle)
    val scan: StateFlow<ScanState> = _scan.asStateFlow()
    private val lock = Mutex()

    val games = db.games()
    val sources = db.sources()

    suspend fun addSource(treeUri: Uri) {
        context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val label = DocumentsContract.getTreeDocumentId(treeUri).substringAfterLast(':').ifBlank { "Games" }
        db.sources().upsert(SourceEntity(treeUri.toString(), label, System.currentTimeMillis()))
        scanAll()
    }

    suspend fun removeSource(treeUri: String) {
        db.games().removeFolder(treeUri)
        db.sources().remove(treeUri)
        runCatching {
            context.contentResolver.releasePersistableUriPermission(Uri.parse(treeUri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun scanAll() = lock.withLock {
        withContext(Dispatchers.IO) {
            var found = 0; var added = 0; var removed = 0
            val errors = mutableListOf<String>()
            for (src in db.sources().list()) {
                val start = System.currentTimeMillis()
                try {
                    val tree = Uri.parse(src.treeUri)
                    val existing = db.games().inFolder(src.treeUri).associateBy { it.uri }
                    val batch = ArrayList<GameEntity>(200)
                    var seen = 0
                    suspend fun keep(entity: GameEntity?) {
                        if (entity == null) return
                        if (existing[entity.uri] == null) added++
                        batch += entity; found++
                        if (batch.size >= 200) { db.games().upsert(batch); batch.clear() }
                    }
                    walk(tree, src.label,
                        onFile = { f, siblings ->
                            seen++
                            keep(classify(f, src.treeUri, start, existing[f.uri], siblings))
                            if (seen % 100 == 0) _scan.value = ScanState.Running(src.label, seen, found)
                        },
                        onGameFolder = { f, system -> seen++; keep(gameFolder(f, system, src.treeUri, start, existing[f.uri])) },
                    )
                    if (batch.isNotEmpty()) db.games().upsert(batch)
                    removed += db.games().removeMissing(src.treeUri, start)
                    db.sources().upsert(src.copy(lastScanAt = start, lastScanCount = found, lastScanError = null))
                } catch (e: SecurityException) {
                    errors += "${src.label}: ECLIPSE lost access to this folder. Remove it and pick it again."
                    db.sources().upsert(src.copy(lastScanError = "Access lost"))
                } catch (e: Exception) {
                    errors += "${src.label}: ${e.message ?: "scan failed"}"
                    db.sources().upsert(src.copy(lastScanError = e.message))
                }
            }
            _scan.value = ScanState.Done(found, added, removed, errors)
        }
    }

    /**
     * Builds a row for a file, or null if it is not a game. Inside a system folder only that system's formats count;
     * elsewhere only formats unique to one system do. [siblings] are the lower-case names in the same folder, used
     * to skip data tracks (.bin next to a .cue) and single discs that a .m3u playlist already covers.
     */
    fun classify(f: FoundFile, folder: String, now: Long, old: GameEntity?, siblings: Set<String> = emptySet()): GameEntity? {
        val ext = f.name.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty() || f.name.startsWith('.')) return null
        val inFolder = f.parents.asReversed().firstNotNullOfOrNull { SystemCatalog.forFolder(it) }
        val system = if (inFolder != null) { if (!SystemCatalog.accepts(inFolder, ext)) return null; inFolder }
            else SystemCatalog.forExtension(ext) ?: return null
        val lower = f.name.lowercase()
        if (ext in TRACKS && (lower.contains("(track") || siblings.any { s -> SHEETS.any { s.endsWith(".$it") } })) return null
        if (ext in DISCS && lower.contains("(disc") && siblings.any { it.endsWith(".m3u") }) return null
        // The same game kept in two formats (game.iso and game.rvz): count it once, in the better format
        val base = lower.substringBeforeLast('.')
        val better = PREFERRED.indexOf(ext).let { mine -> if (mine < 0) emptyList() else PREFERRED.take(mine) }
        if (better.any { "$base.$it" in siblings && SystemCatalog.accepts(system, it) }) return null
        // Extracted Xbox 360 games: name the game after its folder, not "default"
        // Wii/GameCube files named by game code (RSBE01.wbfs inside "Super Smash Bros. Brawl [RSBE01]"): use the folder's name
        val shownName = if (lower == "default.xex") (f.parents.lastOrNull() ?: f.name)
            else if (system.id in setOf("wii", "gc") && GAME_ID.matches(base) && base.any { it.isDigit() } && f.parents.size > 1) (f.parents.last() + "." + ext)
            else f.name
        return entity(f.uri, system, shownName, f.name, f.size, folder, now, old)
    }

    /** A game that is a whole folder (PS3 folder games, extracted Wii U and Xbox 360 games). */
    fun gameFolder(f: FoundFile, system: GameSystem, folder: String, now: Long, old: GameEntity?): GameEntity =
        entity(f.uri, system, f.name, f.name, 0, folder, now, old)

    private fun entity(uri: String, system: GameSystem, shownName: String, fileName: String, size: Long, folder: String, now: Long, old: GameEntity?): GameEntity {
        val parsed = TitleCleaner.parse(shownName)
        return GameEntity(
            uri = uri, systemId = system.id, title = parsed.title, titleKey = TitleCleaner.key(parsed.title),
            fileName = fileName, region = parsed.region, sizeBytes = size, folderUri = folder,
            addedAt = old?.addedAt ?: now, lastSeenAt = now,
            favorite = old?.favorite ?: false, hidden = old?.hidden ?: false, launchCount = old?.launchCount ?: 0,
            lastPlayedAt = old?.lastPlayedAt, coverPath = old?.coverPath, heroPath = old?.heroPath,
            emulatorPackage = old?.emulatorPackage, artCheckedAt = old?.artCheckedAt, playSeconds = old?.playSeconds ?: 0, logoPath = old?.logoPath,
            description = old?.description, genre = old?.genre, releaseYear = old?.releaseYear, developer = old?.developer, players = old?.players,
        )
    }

    private data class Child(val id: String, val name: String, val dir: Boolean, val size: Long)

    private fun children(tree: Uri, docId: String): List<Child> {
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_SIZE,
        )
        val out = ArrayList<Child>()
        context.contentResolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId), cols, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1) ?: continue
                out += Child(c.getString(0), name, c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR, c.getLong(3))
            }
        }
        return out
    }

    /** Is this folder itself one game? Only checked inside the systems that use folder games. */
    private fun folderGame(tree: Uri, dir: Child, context: GameSystem?): GameSystem? {
        val lower = dir.name.lowercase()
        if (lower.endsWith(".ps3")) return SystemCatalog.byId("ps3")
        if (context?.id !in FOLDER_GAME_SYSTEMS) return null
        val inside = children(tree, dir.id).map { it.name.lowercase() }.toSet()
        return when (context?.id) {
            "ps3" -> if (inside.any { it == "ps3_game" || it == "param.sfo" || it == "usrdir" }) context else null
            "wiiu" -> if ("code" in inside && "content" in inside) context else null
            // Extracted 360 games (default.xex) and Games-on-Demand folders (00007000 / 00004000 inside) are one game each
            "xbox360" -> if ("default.xex" in inside || "00007000" in inside || "00004000" in inside) context else null
            // Extracted Wii/GameCube discs (sys + files folders) are one game, not thousands of files
            "wii", "gc" -> if ("sys" in inside && "files" in inside) context else null
            // Unpacked Vita games (a PCSE00000-style folder with eboot.bin and sce_sys) are one game each
            "psvita" -> if ("eboot.bin" in inside || "sce_sys" in inside) context else null
            else -> null
        }
    }

    /**
     * Folder-by-folder walk with DocumentsContract queries (much faster than DocumentFile). Skips hidden folders,
     * emulator data folders (NAND, shader caches, saves...) and artwork folders, and stops at a sensible depth.
     */
    private suspend fun walk(
        tree: Uri,
        rootName: String,
        onFile: suspend (FoundFile, Set<String>) -> Unit,
        onGameFolder: suspend (FoundFile, GameSystem) -> Unit,
    ) {
        val stack = ArrayDeque<Pair<String, List<String>>>()
        stack.add(DocumentsContract.getTreeDocumentId(tree) to listOf(rootName.substringAfterLast('/')))
        while (stack.isNotEmpty()) {
            yield() // cancellable
            val (docId, path) = stack.removeLast()
            val kids = children(tree, docId)
            val names = kids.mapTo(HashSet()) { it.name.lowercase() }
            val system = path.asReversed().firstNotNullOfOrNull { SystemCatalog.forFolder(it) }
            for (k in kids) {
                if (k.name.startsWith('.')) continue
                val uri = DocumentsContract.buildDocumentUriUsingTree(tree, k.id).toString()
                if (k.dir) {
                    if (SystemCatalog.forFolder(k.name) == null && norm(k.name) in SKIP) continue
                    val game = folderGame(tree, k, system)
                    if (game != null) { onGameFolder(FoundFile(uri, k.name, 0, path), game); continue }
                    if (path.size < MAX_DEPTH) stack.add(k.id to (path + k.name))
                } else {
                    onFile(FoundFile(uri, k.name, k.size, path), names)
                }
            }
        }
    }

    private companion object {
        const val MAX_DEPTH = 7
        val TRACKS = setOf("bin", "img", "raw", "ecm")
        val SHEETS = setOf("cue", "gdi", "ccd", "toc", "m3u", "mds")
        /** Formats to keep when the same game is there twice, best first. */
        val PREFERRED = listOf("rvz", "wbfs", "chd", "iso", "gcz", "wia", "ciso", "cso", "pbp", "nsz", "nsp", "xcz", "xci")
        val GAME_ID = Regex("[a-z0-9]{6}")
        val DISCS = setOf("cue", "chd", "iso", "ccd", "gdi", "cdi", "pbp", "cso")
        val FOLDER_GAME_SYSTEMS = setOf("ps3", "wiiu", "xbox360", "wii", "gc", "psvita")
        fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]"), "")
        val SKIP = SystemCatalog.skipFolders.mapTo(HashSet()) { norm(it) }
    }
}
