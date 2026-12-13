package com.eclipse.launcher

import android.app.Activity
import androidx.test.core.app.ApplicationProvider
import com.eclipse.launcher.core.display.DualScreen
import com.eclipse.launcher.feature.hub.HubActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDisplayManager

/** Two-screen logic against a simulated second display. This is not a test on real Thor hardware. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DualScreenTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun oneScreenMeansNoHub() {
        val dual = DualScreen(ctx)
        assertNull(dual.secondary())
        val a = Robolectric.setupActivity(Activity::class.java)
        assertEquals("No second screen found.", dual.openHub(a))
    }

    @Test fun hubOpensOnTheSecondDisplay() {
        val id = ShadowDisplayManager.addDisplay("w400dp-h460dp")
        val dual = DualScreen(ctx)
        assertEquals(id, dual.secondary()?.displayId)
        val a = Robolectric.setupActivity(Activity::class.java)
        assertNull(dual.openHub(a))
        val started = shadowOf(a).nextStartedActivityForResult
        assertNotNull(started)
        assertEquals(HubActivity::class.java.name, started.intent.component?.className)
        assertEquals(id, started.options?.getInt("android.activity.launchDisplayId"))
    }

    @Test fun swapMovesMainToTheOtherDisplay() {
        val id = ShadowDisplayManager.addDisplay("w400dp-h460dp")
        val dual = DualScreen(ctx)
        val a = Robolectric.setupActivity(Activity::class.java)
        assertNull(dual.swap(a, android.view.Display.DEFAULT_DISPLAY))
        val started = shadowOf(a).nextStartedActivityForResult
        assertEquals(MainActivity::class.java.name, started.intent.component?.className)
        assertEquals(id, started.options?.getInt("android.activity.launchDisplayId"))
        assertEquals(android.view.Display.DEFAULT_DISPLAY, dual.otherDisplayId(id))
    }
}
