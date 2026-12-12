package com.eclipse.launcher

import com.eclipse.launcher.core.library.SystemCatalog
import com.eclipse.launcher.core.library.TitleCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryLogicTest {
    @Test fun cleansNoIntroStyleNames() {
        val p = TitleCleaner.parse("Legend of Zelda, The - Ocarina of Time (USA) (Rev 1).z64")
        assertEquals("The Legend of Zelda - Ocarina of Time", p.title)
        assertEquals("USA", p.region)
        assertEquals(listOf("USA", "Rev 1"), p.tags)
    }

    @Test fun keepsPlainNames() {
        assertEquals("Sonic the Hedgehog", TitleCleaner.parse("Sonic_the_Hedgehog.md").title)
        assertEquals("Metroid Fusion", TitleCleaner.parse("Metroid Fusion [!].gba").title)
    }

    @Test fun keyIgnoresArticlesAndPunctuation() {
        assertEquals(TitleCleaner.key("The Legend of Zelda: Minish Cap"), TitleCleaner.key("Legend of Zelda - Minish Cap"))
    }

    @Test fun foldersBeatExtensions() {
        assertEquals("psx", SystemCatalog.forFolder("PSX")?.id)
        assertEquals("genesis", SystemCatalog.forFolder("Mega Drive")?.id)
        assertEquals("gba", SystemCatalog.forExtension("gba")?.id)
        // iso belongs to many systems, so it is never guessed from the extension alone
        assertNull(SystemCatalog.forExtension("iso"))
    }
}
