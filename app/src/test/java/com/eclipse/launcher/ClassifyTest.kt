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

    @Test fun rescanKeepsUserData() {
        val first = repo.classify(f("Metroid Fusion.gba"), "t", 1, null)!!.copy(favorite = true, launchCount = 3)
        val again = repo.classify(f("Metroid Fusion.gba"), "t", 99, first)!!
        assertEquals(true, again.favorite)
        assertEquals(3, again.launchCount)
        assertEquals(1L, again.addedAt)
    }
}
