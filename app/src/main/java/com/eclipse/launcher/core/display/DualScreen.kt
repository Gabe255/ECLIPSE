package com.eclipse.launcher.core.display

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.view.Display
import com.eclipse.launcher.core.data.GameEntity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Two-screen support (AYN Thor and other devices whose second screen Android reports as a display).
 *
 * ECLIPSE runs its main screen as usual and opens a second screen, [com.eclipse.launcher.feature.hub.HubActivity],
 * on the other display with ActivityOptions.setLaunchDisplayId. A second activity (not a Presentation) is used so
 * the bottom screen keeps working while a game covers the top one. Both screens share this object, so a tap on one
 * acts on the other.
 *
 * NOT YET TESTED ON A THOR: how the Thor reports its bottom screen to apps is unverified. Settings → Display shows
 * what this device reports, so the first test on real hardware tells us whether this works as written.
 */
class DualScreen(private val app: Context) {

    /** The bottom half of a console page (3DS lower screen, Wii/PSP game details), drawn by the second screen. */
    val consoleBottom = kotlinx.coroutines.flow.MutableStateFlow<(@androidx.compose.runtime.Composable () -> Unit)?>(null)

    sealed interface Event {
        data class OpenSystem(val id: String) : Event
        data class OpenGame(val uri: String) : Event
        data object Home : Event
        data class Route(val route: String) : Event
        data class Launch(val uri: String) : Event
        /** Pick a games folder (adds its systems). */
        data object AddFolder : Event
    }

    /** Things the second screen asks the main screen to do. */
    val events = MutableSharedFlow<Event>(extraBufferCapacity = 8)

    /** The game ECLIPSE just started and when, for the Now Playing view on the second screen. */
    val nowPlaying = MutableStateFlow<Pair<GameEntity, Long>?>(null)

    /** The bottom screen's selection and navigation, shared by both screens. */
    val hub = HubController()

    /** True while the main screen's route is Home. */
    @Volatile var routeHome = false
    /** A panel is open over Home on the main screen (Start menu, status panel): it needs the controller. */
    @Volatile var mainOverlay = false
    /** Home is on the main screen with nothing open over it: then the controller drives the bottom screen. */
    val mainOnHome: Boolean get() = routeHome && !mainOverlay

    /**
     * The one rule for who gets the controller with two screens: the bottom hub while the main screen shows Home with
     * nothing over it (and no console page), the main screen otherwise. Both windows ask this, so a button is never
     * handled twice or by the wrong screen. The on-screen keyboard (hubKeysOpen) keeps it on the hub.
     */
    val hubOwnsController: Boolean get() = hubShowing.value && mainOnHome && mainSystem.value == null
    /** The on-screen keyboard/trackpad is open on the bottom screen: it keeps the controller. */
    @Volatile var hubKeysOpen = false

    /** The system whose console page the main screen is showing (Konsoru-style), or null. */
    val mainSystem = MutableStateFlow<String?>(null)

    /** The game selected on that console page, for the bottom screen's companion view. */
    val pageGame = MutableStateFlow<GameEntity?>(null)

    /** Controller buttons the bottom screen received while the console page (top) should get them. */
    val forwardKeys = kotlinx.coroutines.flow.MutableSharedFlow<android.view.KeyEvent>(extraBufferCapacity = 16)

    /** True while the second screen is showing. */
    val hubShowing = MutableStateFlow(false)

    private val dm get() = app.getSystemService(DisplayManager::class.java)

    /** Every display Android reports, for the Display check page. */
    fun displays(): List<Display> = dm.displays.toList()

    /** The other screen: a presentation display if Android marks one, else any display that isn't the built-in one. */
    fun secondary(): Display? {
        val all = dm.displays.filter { it.displayId != Display.DEFAULT_DISPLAY && it.state != Display.STATE_OFF }
        val presentation = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).map { it.displayId }.toSet()
        return all.firstOrNull { it.displayId in presentation } ?: all.firstOrNull()
    }

    /** The display that isn't [mainId]: the second screen when ECLIPSE is on the built-in one, and the other way round. */
    fun otherDisplayId(mainId: Int): Int? {
        val second = secondary()?.displayId ?: return null
        return if (mainId == second) Display.DEFAULT_DISPLAY else second
    }

    /** Opens the second screen on whichever display ECLIPSE's main screen isn't on. Returns a reason when it couldn't. */
    fun openHub(from: Activity): String? {
        val target = otherDisplayId(displayIdOf(from)) ?: return "No second screen found."
        // Only one bottom screen: ignore repeat calls while one is already open or still opening
        val now = android.os.SystemClock.elapsedRealtime()
        if (hubShowing.value || now - openingAt < 4000) return null
        openingAt = now
        return runCatching {
            val intent = Intent(from, com.eclipse.launcher.feature.hub.HubActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            from.startActivity(intent, ActivityOptions.makeBasic().setLaunchDisplayId(target).toBundle())
            null
        }.getOrElse { "Android wouldn't open ECLIPSE on the second screen: ${it.message ?: it.javaClass.simpleName}" }
    }

    /** Asks the second screen to close. */
    val closeHub = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /**
     * Swaps the two screens: closes the second screen, reopens ECLIPSE's main screen on the other display, and the
     * main screen then reopens the second screen where it used to be.
     */
    fun swap(from: Activity, mainId: Int): String? {
        val target = otherDisplayId(mainId) ?: return "No second screen found."
        preferredMain = target
        return moveMain(from, target)
    }

    @Volatile private var openingAt = -10_000L

    /**
     * Swapped: the grid and dock show on the big screen and the showcase on the small one. Swapping just switches what
     * each screen draws (nothing closes or reopens), so it's instant and smooth.
     */
    val swapped = MutableStateFlow(false)
    fun swapRoles() { swapped.value = !swapped.value }

    /** The display the user put ECLIPSE's main screen on with Swap; null until they swap. */
    @Volatile var preferredMain: Int? = null

    /** Set once ECLIPSE has moved itself to the big screen, so it never bounces back and forth. */
    @Volatile var autoMoved = false

    /** The biggest switched-on display: where the main screen belongs unless the user swapped. */
    fun largestDisplayId(): Int? = dm.displays.filter { it.state != Display.STATE_OFF }
        .maxByOrNull { d -> android.util.DisplayMetrics().also { @Suppress("DEPRECATION") d.getRealMetrics(it) }.let { it.widthPixels.toLong() * it.heightPixels } }
        ?.displayId

    /** Reopens ECLIPSE's main screen on [target] and closes the second screen, which then reopens on the other display. */
    fun moveMain(from: Activity, target: Int): String? {
        closeHub.tryEmit(Unit)
        return runCatching {
            val intent = Intent(from, com.eclipse.launcher.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            from.startActivity(intent, ActivityOptions.makeBasic().setLaunchDisplayId(target).toBundle())
            null
        }.getOrElse { "Android wouldn't move ECLIPSE to the other screen: ${it.message ?: it.javaClass.simpleName}" }
    }

    /** The display an activity is on. Uses the call that works on every Android version ECLIPSE supports. */
    @Suppress("DEPRECATION")
    fun displayIdOf(a: Activity): Int = runCatching { a.windowManager.defaultDisplay.displayId }.getOrDefault(Display.DEFAULT_DISPLAY)

    /** One line per display, for the Display check page. */
    fun describe(d: Display): String {
        val m = android.util.DisplayMetrics().also { @Suppress("DEPRECATION") d.getRealMetrics(it) }
        val flags = buildList {
            if (d.displayId == Display.DEFAULT_DISPLAY) add("built-in main")
            if (d.flags and Display.FLAG_PRESENTATION != 0) add("presentation")
            if (d.flags and Display.FLAG_PRIVATE != 0) add("private")
            if (d.flags and Display.FLAG_SECURE != 0) add("secure")
            if (d.state == Display.STATE_OFF) add("off")
        }
        return "#${d.displayId} ${d.name}: ${m.widthPixels}×${m.heightPixels}, ${m.densityDpi} dpi, ${"%.0f".format(d.refreshRate)} Hz" +
            (if (flags.isNotEmpty()) " (${flags.joinToString(", ")})" else "")
    }
}
