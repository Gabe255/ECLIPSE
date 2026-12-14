package com.eclipse.launcher.core.display

import android.view.KeyEvent
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.feature.dashboard.SystemTile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The bottom screen's navigation, kept in one place shared by both screens (Cocoon-style dual screen):
 * the bottom screen holds the grid and dock, the top screen shows whatever is selected.
 *
 * It isn't driven by Compose focus, because Android may deliver controller buttons to either screen's window.
 * Whichever screen gets a button passes it to [key], so the controller always moves the bottom screen's selection.
 */
class HubController {
    enum class Zone { GRID, DOCK }

    data class State(
        /** null = the systems grid; otherwise the id of the system whose games are showing. */
        val systemId: String? = null,
        val systemIndex: Int = 0,
        val gameIndex: Int = 0,
        val zone: Zone = Zone.GRID,
        val dockIndex: Int = 0,
    )

    /** What is selected, for the top screen. */
    sealed interface Focus {
        data class System(val tile: SystemTile) : Focus
        data class Game(val game: GameEntity, val tile: SystemTile?) : Focus
        data class Dock(val label: String) : Focus
    }

    val state = MutableStateFlow(State())
    val focus = MutableStateFlow<Focus?>(null)

    // What the bottom screen is showing right now; it updates these as its data changes.
    @Volatile var systems: List<SystemTile> = emptyList()
    @Volatile var games: List<GameEntity> = emptyList()
    @Volatile var systemColumns = 4
    @Volatile var gameColumns = 5
    @Volatile var dock: List<Pair<String, () -> Unit>> = emptyList()

    /** Called by the bottom screen with the things a selection does. */
    @Volatile var onLaunch: (GameEntity) -> Unit = {}
    @Volatile var onDetails: (GameEntity) -> Unit = {}
    @Volatile var onSwap: () -> Unit = {}
    /**
     * Set on two-screen devices: A on a system opens that console's own page on the main screen (Konsoru-style)
     * instead of a game grid down here. Null keeps the games on this screen (tests, or no main screen to open it on).
     */
    @Volatile var onOpenSystem: ((String) -> Unit)? = null
    var confirmIsB = false

    /** Interface sound for a move ("move"), opening something ("select") or going back ("back"). */
    @Volatile var onSound: (String) -> Unit = {}

    fun refreshFocus() {
        val s = state.value
        focus.value = when {
            s.zone == Zone.DOCK -> dock.getOrNull(s.dockIndex)?.let { Focus.Dock(it.first) }
            s.systemId == null -> systems.getOrNull(s.systemIndex)?.let { Focus.System(it) }
            else -> games.getOrNull(s.gameIndex)?.let { g -> Focus.Game(g, systems.firstOrNull { it.system.id == g.systemId }) }
        }
    }

    private fun set(change: (State) -> State) { state.update(change); refreshFocus() }

    /** A selection change from the controller: plays the move tick only when something actually moved. */
    private fun step(change: (State) -> State) { val before = state.value; set(change); if (state.value != before) onSound("move") }

    fun selectSystem(i: Int) = set { it.copy(zone = Zone.GRID, systemIndex = i) }
    fun selectGame(i: Int) = set { it.copy(zone = Zone.GRID, gameIndex = i) }
    fun selectDock(i: Int) = set { it.copy(zone = Zone.DOCK, dockIndex = i) }

    fun openSystem(i: Int) {
        val t = systems.getOrNull(i) ?: return
        games = emptyList()
        set { it.copy(zone = Zone.GRID, systemIndex = i, systemId = t.system.id, gameIndex = 0) }
    }

    /** Back: from games to systems, from the dock to the grid. Returns false at the top level. */
    fun back(): Boolean {
        val s = state.value
        return when {
            s.zone == Zone.DOCK -> { set { it.copy(zone = Zone.GRID) }; true }
            s.systemId != null -> { set { it.copy(systemId = null) }; true }
            else -> false
        }
    }

    fun activate() {
        val s = state.value
        when {
            s.zone == Zone.DOCK -> dock.getOrNull(s.dockIndex)?.second?.invoke()
            s.systemId == null -> {
                val open = onOpenSystem
                val t = systems.getOrNull(s.systemIndex)
                if (open != null && t != null) open(t.system.id) else openSystem(s.systemIndex)
            }
            else -> games.getOrNull(s.gameIndex)?.let(onLaunch)
        }
    }

    private fun move(dx: Int, dy: Int) {
        val s = state.value
        if (s.zone == Zone.DOCK) {
            if (dy < 0) { step { it.copy(zone = Zone.GRID) }; return }
            if (dx != 0) step { it.copy(dockIndex = (it.dockIndex + dx).coerceIn(0, (dock.size - 1).coerceAtLeast(0))) }
            return
        }
        val inGames = s.systemId != null
        val count = if (inGames) games.size else systems.size
        val cols = if (inGames) gameColumns else systemColumns
        val i = if (inGames) s.gameIndex else s.systemIndex
        if (count == 0) { if (dy > 0 && dock.isNotEmpty()) step { it.copy(zone = Zone.DOCK) }; return }
        var n = i + dx + dy * cols
        if (dx != 0 && (n < 0 || n >= count)) n = i
        if (dy > 0 && n >= count) {
            // Off the bottom row: into the dock (or the last item if it's on a shorter last row)
            val lastRowStart = (count - 1) / cols * cols
            if (i >= lastRowStart) { if (dock.isNotEmpty()) step { it.copy(zone = Zone.DOCK) }; return }
            n = count - 1
        }
        if (n < 0) return
        step { if (inGames) it.copy(gameIndex = n) else it.copy(systemIndex = n) }
    }

    /** Handles a controller button. Returns true when it was used (or is the release of one that was). */
    fun key(e: KeyEvent): Boolean {
        val down = e.action == KeyEvent.ACTION_DOWN
        val confirm = if (confirmIsB) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
        val backKey = if (confirmIsB) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
        when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> if (down) move(-1, 0)
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (down) move(1, 0)
            KeyEvent.KEYCODE_DPAD_UP -> if (down) move(0, -1)
            KeyEvent.KEYCODE_DPAD_DOWN -> if (down) move(0, 1)
            confirm, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> if (down && e.repeatCount == 0) { onSound("select"); activate() }
            backKey, KeyEvent.KEYCODE_BACK -> if (down && e.repeatCount == 0) return back().also { if (it) onSound("back") }
            KeyEvent.KEYCODE_BUTTON_Y -> if (down && e.repeatCount == 0) (focus.value as? Focus.Game)?.let { onDetails(it.game) }
            KeyEvent.KEYCODE_BUTTON_X -> if (down && e.repeatCount == 0) onSwap()
            else -> return false
        }
        return true
    }
}
