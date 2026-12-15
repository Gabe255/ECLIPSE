package com.eclipse.launcher

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.test.core.app.ApplicationProvider
import com.eclipse.launcher.core.art.CoverArt
import com.eclipse.launcher.core.art.EsdeImport
import com.eclipse.launcher.core.data.EclipseDatabase
import com.eclipse.launcher.core.data.GameEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.io.File

/** A folder on disk served like Android's file picker serves a picked folder. */
class FakeDocs : ContentProvider() {
    companion object { lateinit var base: File; const val AUTH = "eclipse.test.docs" }
    private fun file(id: String) = File(base, id.removePrefix("r").trimStart('/'))
    override fun onCreate() = true
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor {
        val id = DocumentsContract.getDocumentId(uri)
        val cols = p ?: arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
        val c = MatrixCursor(cols)
        for (f in file(id).listFiles().orEmpty()) {
            val childId = "$id/${f.name}"
            c.addRow(cols.map { when (it) {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID -> childId
                DocumentsContract.Document.COLUMN_DISPLAY_NAME -> f.name
                DocumentsContract.Document.COLUMN_MIME_TYPE -> if (f.isDirectory) DocumentsContract.Document.MIME_TYPE_DIR else "application/octet-stream"
                else -> null
            } }.toTypedArray())
        }
        return c
    }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(file(DocumentsContract.getDocumentId(uri)), ParcelFileDescriptor.MODE_READ_ONLY)
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}

@RunWith(RobolectricTestRunner::class)
class EsdeImportTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val db = androidx.room.Room.inMemoryDatabaseBuilder(ctx, EclipseDatabase::class.java).allowMainThreadQueries().build()
    private val art = CoverArt(ctx, db, com.eclipse.launcher.core.settings.Secrets(ctx), { null })
    private val esde = EsdeImport(ctx, db, art)
    private lateinit var root: File

    private fun game(file: String, sys: String, title: String, cover: String? = null) =
        GameEntity("content://g/$file", sys, title, title.lowercase(), file, null, 1, "f", 1, 1, coverPath = cover)

    private fun put(path: String, text: String = "img") = File(root, path).apply { parentFile!!.mkdirs(); writeText(text) }

    @Before fun setUp() {
        root = createTempFile("esde", "").let { it.delete(); it.mkdirs(); it }
        FakeDocs.base = root
        Robolectric.setupContentProvider(FakeDocs::class.java, FakeDocs.AUTH)
        put("ES-DE/downloaded_media/snes/covers/Super Metroid (USA).png", "cover")
        put("ES-DE/downloaded_media/snes/screenshots/Super Metroid (USA).png", "shot")
        put("ES-DE/downloaded_media/snes/fanart/Super Metroid (USA).jpg", "fan")
        put("ES-DE/downloaded_media/snes/marquees/Super Metroid (USA).png", "logo")
        put("ES-DE/downloaded_media/snes/covers/Chrono Trigger (USA).png", "cover2")
        put("ES-DE/downloaded_media/snes/covers/Not In Library.png")
        put("ES-DE/downloaded_media/n3ds/covers/Pilotwings Resort (USA).png")
        put("ES-DE/gamelists/snes/gamelist.xml", """<?xml version="1.0"?>
<gameList>
  <game><path>./Super Metroid (USA).sfc</path><name>Super Metroid</name><desc>Samus returns.</desc>
    <releasedate>19940318T000000</releasedate><developer>Nintendo R&amp;D1</developer><genre>Action</genre><players>1</players></game>
  <game><path>./Missing.sfc</path><desc>x</desc></game>
</gameList>""")
        runBlocking {
            db.games().upsert(listOf(
                game("Super Metroid (USA).sfc", "snes", "Super Metroid"),
                game("Chrono Trigger (USA).sfc", "snes", "Chrono Trigger", cover = "/my/own/pick.png"),
                game("Pilotwings Resort (USA).3ds", "3ds", "Pilotwings Resort"),
            ))
        }
    }

    private fun tree(id: String) = DocumentsContract.buildTreeDocumentUri(FakeDocs.AUTH, id)
    private fun g(file: String) = runBlocking { db.games().byUri("content://g/$file").first()!! }

    @Test fun importsFromParentFolder() = runBlocking {
        val r = esde.run(tree("r"))
        val sm = g("Super Metroid (USA).sfc")
        assertEquals("cover", File(sm.coverPath!!).readText())
        assertEquals("fan", File(sm.heroPath!!).readText())       // fanart beats screenshots
        assertEquals("logo", File(sm.logoPath!!).readText())
        assertEquals("Samus returns.", sm.description)
        assertEquals(1994, sm.releaseYear)
        assertEquals("Nintendo R&D1", sm.developer)
        assertEquals("/my/own/pick.png", g("Chrono Trigger (USA).sfc").coverPath)  // user's pick kept
        assertNotNull(g("Pilotwings Resort (USA).3ds").coverPath)                  // n3ds -> 3ds
        assertEquals(2, r.systems); assertEquals(4, r.art); assertEquals(1, r.info)
    }

    @Test fun importsFromDownloadedMediaFolder() = runBlocking {
        esde.run(tree("r/ES-DE/downloaded_media"))
        assertNotNull(g("Super Metroid (USA).sfc").coverPath)
    }

    @Test fun runningTwiceAddsNothing() = runBlocking {
        esde.run(tree("r/ES-DE"))
        val again = esde.run(tree("r/ES-DE"))
        assertEquals(0, again.art)
    }

    @Test fun wrongFolderSaysSo() {
        put("Other/readme.txt")
        val e = runCatching { runBlocking { esde.run(tree("r/Other")) } }.exceptionOrNull()
        assertTrue(e?.message.orEmpty().contains("ES-DE"))
        assertNull(g("Super Metroid (USA).sfc").coverPath)
    }
}
