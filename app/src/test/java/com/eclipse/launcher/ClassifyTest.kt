package com.eclipse.launcher

import androidx.test.core.app.ApplicationProvider
import com.eclipse.launcher.core.data.EclipseDatabase
import com.eclipse.launcher.core.library.FoundFile
import com.eclipse.launcher.core.library.LibraryRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ClassifyTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val repo = LibraryRepository(ctx, androidx.room.Room.inMemoryDatabaseBuilder(ctx, EclipseDatabase::class.java).allowMainThreadQueries().build())

    private fun f(name: String, vararg parents: String) = FoundFile("content://x/$name", name, 1000, parents.toList())

    @Test fun placesFilesOnSystems() {
        assertEquals("psx", repo.classify(f("Crash Bandicoot (USA).chd", "roms", "psx"), "t", 1, null)?.systemId)
        assertEquals("snes", repo.classify(f("Chrono Trigger.sfc", "random"), "t", 1, null)?.systemId)
        assertEquals("ps2", repo.classify(f("Okami (USA).iso", "PS2"), "t", 1, null)?.systemId)
    }

    @Test fun skipsUnknownAndNonGames() {
        assertNull(repo.classify(f("readme.txt", "snes"), "t", 1, null))
        assertNull(repo.classify(f("Mystery.iso", "downloads"), "t", 1, null))
        assertNull(repo.classify(f("Game (Track 2).bin", "psx"), "t", 1, null))
    }

    @Test fun onlyCountsRealGameFiles() {
        // Switch emulator data (NAND .nca files) and saves are not games
        assertNull(repo.classify(f("0a1b2c.nca", "switch", "registered"), "t", 1, null))
        assertNull(repo.classify(f("save.bin", "wii"), "t", 1, null))
        assertEquals("switch", repo.classify(f("Some Game [0100].nsp", "Switch"), "t", 1, null)?.systemId)
        // A .bin next to its .cue is a data track, not a second game
        assertNull(repo.classify(f("Game (USA).bin", "psx"), "t", 1, null, setOf("game (usa).cue", "game (usa).bin")))
        assertEquals("psx", repo.classify(f("Game (USA).cue", "psx"), "t", 1, null, setOf("game (usa).cue", "game (usa).bin"))?.systemId)
        // Single discs covered by a .m3u playlist are hidden; the playlist is the game
        assertNull(repo.classify(f("FF7 (Disc 2).chd", "psx"), "t", 1, null, setOf("ff7.m3u", "ff7 (disc 2).chd")))
        // A GameCube file inside a Wii folder only counts if Wii uses that format
        assertNull(repo.classify(f("Game.gcm", "wii"), "t", 1, null))
        // PS3 ISO in a PS3 folder
        assertEquals("ps3", repo.classify(f("Game.iso", "PS3"), "t", 1, null)?.systemId)
    }

    @Test fun rescanKeepsUserData() {
        val first = repo.classify(f("Metroid Fusion.gba"), "t", 1, null)!!.copy(favorite = true, launchCount = 3)
        val again = repo.classify(f("Metroid Fusion.gba"), "t", 99, first)!!
        assertEquals(true, again.favorite)
        assertEquals(3, again.launchCount)
        assertEquals(1L, again.addedAt)
    }
}
