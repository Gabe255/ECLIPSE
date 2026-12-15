package com.eclipse.launcher.core.art

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Xml
import com.eclipse.launcher.core.data.EclipseDatabase
import com.eclipse.launcher.core.data.GameEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

/**
 * Reads art and game info that ES-DE already downloaded, so games don't need scraping again.
 * The user picks the ES-DE folder (or its downloaded_media folder). Only fills art a game doesn't have yet:
 * art the user chose is never replaced.
 */
class EsdeImport(private val context: Context, private val db: EclipseDatabase, private val art: CoverArt) {

    data class Result(val systems: Int, val art: Int, val info: Int, val matchedGames: Int)

    private data class Doc(val id: String, val name: String, val dir: Boolean)

    suspend fun run(tree: Uri, progress: (String) -> Unit = {}): Result = withContext(Dispatchers.IO) {
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val top = list(tree, rootId)
        // Work out where downloaded_media and gamelists are, whichever folder was picked.
        var media: Doc? = top.firstOrNull { it.dir && it.name.equals("downloaded_media", true) }
        var lists: Doc? = top.firstOrNull { it.dir && it.name.equals("gamelists", true) }
        val esde = top.firstOrNull { it.dir && it.name.equals("ES-DE", true) }
        if (media == null && lists == null && esde != null) {
            val inner = list(tree, esde.id)
            media = inner.firstOrNull { it.dir && it.name.equals("downloaded_media", true) }
            lists = inner.firstOrNull { it.dir && it.name.equals("gamelists", true) }
        }
        val mediaRoot = media?.id ?: if (lists == null && top.any { it.dir && systemFor(it.name) != null }) rootId else null
        if (mediaRoot == null && lists == null) error("No ES-DE media found in that folder. Pick the ES-DE folder or its downloaded_media folder.")

        var artCount = 0; var infoCount = 0; var systems = 0; val matched = HashSet<String>()
        val mediaSystems = mediaRoot?.let { list(tree, it).filter { d -> d.dir } }.orEmpty()
        val listSystems = lists?.let { list(tree, it.id).filter { d -> d.dir } }.orEmpty()
        val names = (mediaSystems.map { it.name } + listSystems.map { it.name }).distinct()
        for (folder in names) {
            val sys = systemFor(folder) ?: continue
            val games = db.games().forSystem(sys).first()
            if (games.isEmpty()) continue
            systems++
            progress("ES-DE: ${folder}…")
            val byFile = HashMap<String, GameEntity>(); val byKey = HashMap<String, GameEntity>()
            for (g in games) {
                byFile.putIfAbsent(g.fileName.substringBeforeLast('.').lowercase(), g)
                byFile.putIfAbsent(g.fileName.lowercase(), g)
                byKey.putIfAbsent(CoverArt.matchKey(g.title), g)
                byKey.putIfAbsent(CoverArt.matchKey(g.fileName.substringBeforeLast('.')), g)
            }
            fun find(stem: String): GameEntity? = byFile[stem.lowercase()] ?: byKey[CoverArt.matchKey(stem)]

            // Game info from gamelist.xml
            listSystems.firstOrNull { it.name == folder }?.let { dir ->
                val xml = list(tree, dir.id).firstOrNull { it.name.equals("gamelist.xml", true) } ?: return@let
                runCatching {
                    parseGamelist(tree, xml.id).forEach { e ->
                        val g = find(e.path.substringAfterLast('/').substringBeforeLast('.')) ?: find(e.path.substringAfterLast('/')) ?: return@forEach
                        if (e.desc == null && e.genre == null && e.year == null && e.developer == null && e.players == null) return@forEach
                        db.games().setInfo(g.uri, e.desc, e.genre, e.year, e.developer, e.players)
                        infoCount++; matched += g.uri
                    }
                }
            }

            // Pictures from downloaded_media/<system>/<type>/
            val sysMedia = mediaSystems.firstOrNull { it.name == folder } ?: continue
            val types = list(tree, sysMedia.id).filter { it.dir }.associateBy { it.name.lowercase() }
            val filled = HashMap<String, MutableSet<CoverArt.Kind>>()
            for ((typeName, kind) in ORDER) {
                val t = types[typeName] ?: continue
                for (f in list(tree, t.id)) {
                    if (f.dir || !f.name.substringAfterLast('.').lowercase().let { it == "png" || it == "jpg" || it == "jpeg" || it == "webp" }) continue
                    val g = find(f.name.substringBeforeLast('.')) ?: continue
                    val done = filled.getOrPut(g.uri) { HashSet() }
                    if (kind in done) continue
                    val current = db.games().byUri(g.uri).first() ?: g
                    val has = when (kind) { CoverArt.Kind.COVER -> current.coverPath; CoverArt.Kind.HERO -> current.heroPath; CoverArt.Kind.LOGO -> current.logoPath }
                    if (has != null) { done += kind; continue }
                    val bytes = runCatching { context.contentResolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, f.id))?.use { it.readBytes() } }.getOrNull() ?: continue
                    if (art.applyBytes(current, kind, bytes).isSuccess) { artCount++; done += kind; matched += g.uri }
                }
            }
        }
        Result(systems, artCount, infoCount, matched.size)
    }

    private fun list(tree: Uri, parentId: String): List<Doc> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val out = ArrayList<Doc>()
        context.contentResolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE), null, null, null)?.use { c ->
            while (c.moveToNext()) out += Doc(c.getString(0), c.getString(1) ?: "", c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR)
        }
        return out
    }

    private class Entry(val path: String, val desc: String?, val genre: String?, val year: Int?, val developer: String?, val players: String?)

    private fun parseGamelist(tree: Uri, id: String): List<Entry> {
        val out = ArrayList<Entry>()
        context.contentResolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, id))?.use { input ->
            val p = Xml.newPullParser(); p.setInput(input, null)
            var fields: HashMap<String, String>? = null; var tag: String? = null
            while (p.next() != XmlPullParser.END_DOCUMENT) {
                when (p.eventType) {
                    XmlPullParser.START_TAG -> if (p.name == "game") fields = HashMap() else if (fields != null && p.depth == 3) tag = p.name
                    XmlPullParser.TEXT -> { val t = tag; val f = fields; if (t != null && f != null) f[t] = (f[t] ?: "") + p.text }
                    XmlPullParser.END_TAG -> if (p.name == "game") {
                        val f = fields; fields = null
                        val path = f?.get("path")?.trim()
                        if (!path.isNullOrEmpty()) out += Entry(
                            path,
                            f["desc"]?.trim()?.takeIf { it.isNotEmpty() },
                            f["genre"]?.trim()?.takeIf { it.isNotEmpty() },
                            f["releasedate"]?.trim()?.take(4)?.toIntOrNull()?.takeIf { it in 1950..2100 },
                            f["developer"]?.trim()?.takeIf { it.isNotEmpty() },
                            f["players"]?.trim()?.takeIf { it.isNotEmpty() },
                        )
                    } else tag = null
                }
            }
        }
        return out
    }

    companion object {
        /** Folder types in order of preference: the first one found for a game wins. */
        private val ORDER = listOf(
            "covers" to CoverArt.Kind.COVER,
            "fanart" to CoverArt.Kind.HERO, "screenshots" to CoverArt.Kind.HERO, "titlescreens" to CoverArt.Kind.HERO,
            "marquees" to CoverArt.Kind.LOGO,
        )

        private val MAP = mapOf(
            "nes" to "nes", "famicom" to "nes", "fds" to "nes", "snes" to "snes", "sfc" to "snes", "n64" to "n64", "gc" to "gc", "wii" to "wii", "wiiu" to "wiiu",
            "psx" to "psx", "ps2" to "ps2", "ps3" to "ps3", "ps4" to "ps4", "psp" to "psp", "psvita" to "psvita",
            "gb" to "gb", "gbc" to "gbc", "gba" to "gba", "nds" to "nds", "n3ds" to "3ds", "3ds" to "3ds", "switch" to "switch",
            "genesis" to "genesis", "megadrive" to "genesis", "mastersystem" to "sms", "gamegear" to "gg", "sega32x" to "32x", "segacd" to "segacd", "megacd" to "segacd",
            "saturn" to "saturn", "dreamcast" to "dreamcast", "arcade" to "arcade", "mame" to "arcade", "fbneo" to "arcade", "neogeo" to "neogeo", "neogeocd" to "neogeocd",
            "atari2600" to "atari2600", "atari5200" to "atari5200", "atari7800" to "atari7800", "atarijaguar" to "jaguar", "atarilynx" to "lynx", "atarist" to "atarist",
            "amiga" to "amiga", "c64" to "c64", "msx" to "msx", "msx1" to "msx", "msx2" to "msx", "zxspectrum" to "zxspectrum",
            "pcengine" to "pce", "tg16" to "pce", "pcenginecd" to "pce", "ngp" to "ngp", "ngpc" to "ngp", "wonderswan" to "ws", "wonderswancolor" to "ws",
            "colecovision" to "colecovision", "intellivision" to "intellivision", "vectrex" to "vectrex", "virtualboy" to "virtualboy", "pokemini" to "pokemini",
            "gameandwatch" to "gameandwatch", "3do" to "3do", "scummvm" to "scummvm", "xbox" to "xbox", "xbox360" to "xbox360", "sg-1000" to "sg1000",
            "pc" to "windows", "windows" to "windows", "steam" to "steam", "android" to "android", "dos" to "dos",
        )

        fun systemFor(folder: String): String? = MAP[folder.lowercase()]?.takeIf { id -> com.eclipse.launcher.core.library.SystemCatalog.byId(id) != null }
    }
}
