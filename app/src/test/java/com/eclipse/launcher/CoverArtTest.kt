package com.eclipse.launcher

import com.eclipse.launcher.core.art.CoverArt
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.playTimeText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoverArtTest {
    private fun game(file: String, title: String, region: String? = null) = GameEntity(
        uri = file, systemId = "psx", title = title, titleKey = title.lowercase(), fileName = file, region = region,
        sizeBytes = 0, folderUri = "", addedAt = 0, lastSeenAt = 0,
    )
    private val names = listOf("Final Fantasy VII (Europe) (Disc 1)", "Final Fantasy VII (USA) (Disc 1)", "Final Fantasy VII (USA) (Disc 2)",
        "Legend of Zelda, The - A Link to the Past (USA)", "Crash Bandicoot (USA)", "Crash Bandicoot (Beta)")

    @Test fun exactFileNameWins() = assertEquals("Final Fantasy VII (Europe) (Disc 1)",
        CoverArt.bestMatch(game("Final Fantasy VII (Europe) (Disc 1).chd", "Final Fantasy VII"), names))

    @Test fun titleMatchPrefersRegionAndDiscOne() = assertEquals("Final Fantasy VII (USA) (Disc 1)",
        CoverArt.bestMatch(game("ff7.m3u", "Final Fantasy VII", "USA"), names))

    @Test fun articlesAndPunctuationDontMatter() = assertEquals("Legend of Zelda, The - A Link to the Past (USA)",
        CoverArt.bestMatch(game("zelda.sfc", "The Legend of Zelda - A Link to the Past"), names))

    @Test fun avoidsBetas() = assertEquals("Crash Bandicoot (USA)", CoverArt.bestMatch(game("crash.chd", "Crash Bandicoot"), names))

    @Test fun noGuessing() = assertNull(CoverArt.bestMatch(game("x.chd", "Some Other Game"), names))

    @Test fun playTime() {
        assertNull(playTimeText(30)); assertEquals("45 min", playTimeText(45 * 60)); assertEquals("2 h 5 min", playTimeText(125 * 60))
    }
}

class EsdeFolderTest {
    @org.junit.Test fun mapsEsdeFolders() {
        org.junit.Assert.assertEquals("3ds", com.eclipse.launcher.core.art.EsdeImport.systemFor("n3ds"))
        org.junit.Assert.assertEquals("genesis", com.eclipse.launcher.core.art.EsdeImport.systemFor("megadrive"))
        org.junit.Assert.assertEquals("gc", com.eclipse.launcher.core.art.EsdeImport.systemFor("GC"))
        org.junit.Assert.assertEquals("arcade", com.eclipse.launcher.core.art.EsdeImport.systemFor("mame"))
        org.junit.Assert.assertNull(com.eclipse.launcher.core.art.EsdeImport.systemFor("covers"))
    }
}
