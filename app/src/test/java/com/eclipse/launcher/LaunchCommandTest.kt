package com.eclipse.launcher

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.eclipse.launcher.core.launch.EmulatorCatalog
import com.eclipse.launcher.core.launch.GameLauncher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LaunchCommandTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test fun tokenizerKeepsQuotedValues() {
        val t = GameLauncher.tokenize("%ACTION%=a.b %EXTRA_x%=\"-rompath 'a;b'\" %DATA%=%ROMSAF%")
        assertEquals(3, t.size)
        assertEquals("%EXTRA_x%=\"-rompath 'a;b'\"", t[1])
    }

    @Test fun filePathsForInternalAndSdCard() {
        assertEquals("/storage/emulated/0/Roms/psx/a.chd",
            GameLauncher.filePath(Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ARoms/document/primary%3ARoms%2Fpsx%2Fa.chd")))
        assertEquals("/storage/1234-ABCD/Roms/a.iso",
            GameLauncher.filePath(Uri.parse("content://com.android.externalstorage.documents/tree/1234-ABCD%3ARoms/document/1234-ABCD%3ARoms%2Fa.iso")))
        assertNull(GameLauncher.filePath(Uri.parse("content://some.other.provider/document/1")))
    }

    @Test fun catalogKnowsTheEmulatorsPeopleUse() {
        val names = EmulatorCatalog(ctx).commands.map { it.systemId to it.displayName }.toSet()
        for (pair in listOf("switch" to "Eden", "3ds" to "Azahar", "wiiu" to "Cemu", "gc" to "Dolphin", "nds" to "melonDS",
                "psx" to "DuckStation", "ps2" to "ARMSX2", "psp" to "PPSSPP", "xbox360" to "XenDroid", "xbox" to "hakuX")) {
            assertTrue("missing $pair", pair in names)
        }
    }
}
