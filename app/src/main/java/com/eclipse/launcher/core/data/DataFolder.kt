package com.eclipse.launcher.core.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

/**
 * The user's ECLIPSE data folder (like other frontends' "downloaded media" folder): art and backups live there too,
 * so they survive reinstalling ECLIPSE and can be copied to another device.
 *   <folder>/media/<system>/covers/<title>.png
 *   <folder>/media/<system>/screenshots/<title>.png
 *   <folder>/backups/eclipse-backup-<date>.json
 * Works through Android's folder picker permission, so ECLIPSE needs no storage permission.
 */
class DataFolder(private val context: Context, private val tree: Uri) {
    private val resolver = context.contentResolver
    private val dirCache = HashMap<String, String>()          // path → document id
    private val listCache = HashMap<String, Map<String, String>>() // dir doc id → (name → doc id)

    private val rootId = DocumentsContract.getTreeDocumentId(tree)

    private fun list(dirId: String): Map<String, String> = listCache.getOrPut(dirId) {
        val kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, dirId)
        val out = HashMap<String, String>()
        resolver.query(kids, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
            while (c.moveToNext()) out[c.getString(1)] = c.getString(0)
        }
        out
    }

    /** Finds or makes a folder path like "media/psx/covers". */
    fun dir(path: String): String? = dirCache[path] ?: run {
        var id = rootId
        for (part in path.split('/').filter { it.isNotEmpty() }) {
            id = list(id)[part] ?: DocumentsContract.createDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, id),
                DocumentsContract.Document.MIME_TYPE_DIR, part)?.let { DocumentsContract.getDocumentId(it) }
                ?.also { newId -> listCache[id] = list(id) + (part to newId) } ?: return null
        }
        id.also { dirCache[path] = it }
    }

    fun find(path: String, name: String): Uri? = dir(path)?.let { d -> list(d)[name]?.let { DocumentsContract.buildDocumentUriUsingTree(tree, it) } }

    fun read(path: String, name: String): ByteArray? = find(path, name)?.let { u -> runCatching { resolver.openInputStream(u)?.use { it.readBytes() } }.getOrNull() }

    fun write(path: String, name: String, mime: String, bytes: ByteArray): Boolean = runCatching {
        val d = dir(path) ?: return false
        val uri = find(path, name) ?: DocumentsContract.createDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, d), mime, name)
            ?.also { listCache[d] = list(d) + (name to DocumentsContract.getDocumentId(it)) } ?: return false
        resolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } != null
    }.getOrDefault(false)

    fun isUsable(): Boolean = runCatching { list(rootId); true }.getOrDefault(false)
}
