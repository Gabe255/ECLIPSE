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
                    walk(tree) { f ->
                        seen++
                        val entity = classify(f, src.treeUri, start, existing[f.uri])
                        if (entity != null) {
                            if (existing[f.uri] == null) added++
                            batch += entity; found++
                            if (batch.size >= 200) { db.games().upsert(batch); batch.clear() }
                        }
                        if (seen % 50 == 0) _scan.value = ScanState.Running(src.label, seen, found)
                    }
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

    /** Builds a row for a file, or null if it is not a game ECLIPSE can place on a system. */
    fun classify(f: FoundFile, folder: String, now: Long, old: GameEntity?): GameEntity? {
        val ext = f.name.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty() || !SystemCatalog.isGameFile(ext)) return null
        val system = f.parents.asReversed().firstNotNullOfOrNull { SystemCatalog.forFolder(it) }
            ?: SystemCatalog.forExtension(ext) ?: return null
        // .bin/.img next to a .cue are the cue's data tracks, not separate games
        if (ext in setOf("bin", "img") && f.name.contains("(Track", true)) return null
        val parsed = TitleCleaner.parse(f.name)
        return GameEntity(
            uri = f.uri, systemId = system.id, title = parsed.title, titleKey = TitleCleaner.key(parsed.title),
            fileName = f.name, region = parsed.region, sizeBytes = f.size, folderUri = folder,
            addedAt = old?.addedAt ?: now, lastSeenAt = now,
            favorite = old?.favorite ?: false, hidden = old?.hidden ?: false, launchCount = old?.launchCount ?: 0,
            lastPlayedAt = old?.lastPlayedAt, coverPath = old?.coverPath, heroPath = old?.heroPath,
            emulatorPackage = old?.emulatorPackage,
        )
    }

    /** Iterative SAF tree walk using DocumentsContract queries (much faster than DocumentFile). */
    private suspend fun walk(tree: Uri, onFile: suspend (FoundFile) -> Unit) {
        val resolver = context.contentResolver
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val stack = ArrayDeque<Pair<String, List<String>>>()
        stack.add(rootId to emptyList())
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_SIZE,
        )
        while (stack.isNotEmpty()) {
            yield() // cancellable
            val (docId, parents) = stack.removeLast()
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            resolver.query(children, cols, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0); val name = c.getString(1) ?: continue
                    if (name.startsWith('.')) continue
                    if (c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (parents.size < 8) stack.add(id to (parents + name))
                    } else {
                        onFile(FoundFile(DocumentsContract.buildDocumentUriUsingTree(tree, id).toString(), name, c.getLong(3), parents))
                    }
                }
            }
        }
    }
}
