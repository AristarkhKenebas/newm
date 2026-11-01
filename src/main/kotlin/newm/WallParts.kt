package newm

import dev.caulis.core.Curve
import dev.caulis.core.Monitor
import dev.caulis.log.Logger

// The walls' small parts: how one is drawn on its way, the other mode of the digits, what the bar shows.

private val log = Logger("walls")

/** What the bar shows of one wall. */
data class WallChip(val number: Int, val shown: Boolean, val focused: Boolean, val windows: Int, val urgent: Boolean)

/**
 * How one wall is drawn just now, moved and faded as a whole on top of where its windows are: the
 * windows, their borders and their clips all take it at each frame, so nothing can be left behind
 * (Hyprland's way, a workspace's render offset; numbers as its own `slide`).
 */
internal data class WallLook(val dx: Double, val dy: Double, val alpha: Double) {
    companion object {
        val STILL = WallLook(0.0, 0.0, 1.0)
    }
}

/** How a window is placed while its wall is on its way: the wall's [look], cut to its monitor's [area]. */
internal class WallPlacing(val look: WallLook, val area: dev.caulis.geometry.Rect, val takesInput: Boolean)

/** A wall on its way: from where it was shown when asked, to where it goes. */
internal class WallSlide(val wall: Workspace, val from: WallLook, val to: WallLook, start: Long, val seconds: Double, val curve: Curve, val leaving: Boolean, val speedX: Double = 0.0, val speedY: Double = 0.0) {
    private var start = start
    private var begun = false

    // Its time counts from the first frame that shows it: a late frame takes nothing from the way.
    fun begin(now: Long) {
        if (begun) return
        begun = true
        start = now
    }

    fun t(now: Long): Double = if (seconds <= 0.0) 1.0 else ((now - start) / 1e9 / seconds).coerceIn(0.0, 1.0)

    fun over(now: Long): Boolean = t(now) >= 1.0

    fun at(now: Long): WallLook {
        val k = try {
            curve.at(t(now))
        } catch (e: Exception) {
            dev.caulis.log.Logger("walls").warn("The curve of a wall's change failed (a straight line instead): $e")
            t(now)
        }
        val c = curve.carried(t(now)) * seconds
        return WallLook(from.dx + (to.dx - from.dx) * k + speedX * c, from.dy + (to.dy - from.dy) * k + speedY * c, (from.alpha + (to.alpha - from.alpha) * k).coerceIn(0.0, 1.0))
    }

    /** How fast it is going at [now], units a second: a change of mind goes on at that speed. */
    fun speedAt(now: Long): Pair<Double, Double> {
        val a = at(now - 8_000_000L)
        val b = at(now)
        return (b.dx - a.dx) / 0.008 to (b.dy - a.dy) / 0.008
    }
}

/** The size and place of a wall, and its monitors. */
internal class WallGeometry(val x: Int, val y: Int, val width: Int, val height: Int, val outputs: List<Monitor?>)

internal fun Workspace.geometry() = WallGeometry(posX, posY, width, height, outputs.toList())

internal fun Workspace.takeGeometry(g: WallGeometry) {
    posX = g.x
    posY = g.y
    width = g.width
    height = g.height
    outputs.clear()
    outputs += g.outputs
}

/** A new wall's state: on screens the view is a whole screen from the start, as on the first wall. */
internal fun freshWallState(wall: Workspace): WorkspaceState =
    WorkspaceState(wall).let { if (Screens.on()) it.copy(i = 0.0, j = 0.0, size = 1.0) else it }

/**
 * A state computed before a wall was made (an animation's end) knows nothing of it, and walls hold
 * their states there: put back what is missing, of the walls shown as of the hidden ones. Without
 * it every look at that wall fails, the bars and the keys with it.
 */
internal fun Layout.keepWalls(next: LayoutState) {
    for (wall in workspaces) keepWall(next, wall)
    for (wall in walls.hidden.values) keepWall(next, wall)
}

private fun Layout.keepWall(next: LayoutState, wall: Workspace) {
    if (wall.handle in next.workspaceStates) return
    log.info { "A state from before wall ${wall.wallNumber} was made: the wall kept" }
    next.workspaceStates[wall.handle] = freshWallState(wall).also {
        it.validateBars(this, next)
        it.constrain()
    }
}

/** Whether the overview is open on [wall]. */
internal fun Layout.overviewShownOn(wall: Workspace): Boolean = state.workspaceStates[wall.handle]?.isInOverview() == true

// The focused window is one of the walls' (not a special workspace's, which keeps it).
internal fun Layout.focusedWindowOnWall(): Boolean = findFocusedView() != null

// The monitors' walls changed places: the bars and backgrounds look at the state anew.
internal fun Layout.onLayoutChangeOfWalls() {
    state = state.withWorkspaces(this)
    damage()
}

// The pointer into the middle of [wall] (walls { warpPointer }).
internal fun Layout.warpTo(wall: Workspace) {
    caulis.simulatePointer(wall.posX + wall.width / 2.0, wall.posY + wall.height / 2.0)
}

/** Super+digit in the other mode: the screen number [n] of this wall, in reading order (no such one: nothing). */
internal fun Walls.goToScreen(n: Int) {
    val ws = wm.activeWorkspace()
    if (!Screens.on()) return wm.gotoView(n - 1)
    val screens = wm.state.workspaceState(ws).copy().readScreens()
    val target = screens.getOrNull(n - 1) ?: return log.info { "No screen $n on this wall (${screens.size} there)" }
    val view = target.windows.firstOrNull()?.let { wm.viewByHandle(it) } ?: return
    wm.focusView(view)
}

/** Super+Shift+digit in the other mode: the focused window onto the screen number [n]; past the last, one of its own. */
internal fun Walls.windowToScreen(n: Int) = wm.onScreens("to screen number $n") { view, _, _, screens, k ->
    val to = screens.getOrNull(n - 1)
    when {
        to === screens[k] -> false
        to != null -> {
            wm.enterScreen(screens[k], to, view.handle, n - 1 > k)
            true
        }
        screens[k].windows.size <= 1 -> false
        else -> {
            screens[k].windows.remove(view.handle)
            Placement.addScreen(screens, screens.last(), Screen(null, mutableListOf(view.handle)), before = false)
            true
        }
    }
}


/** What the bar's wall module shows of [monitor]'s walls ("none": nothing of them). */
internal fun Walls.chips(monitor: Monitor): List<WallChip> {
    if (!digitsAreWalls() || confBarShows() == "map") return emptyList()
    val focused = wm.activeWorkspace()
    val stack = stacked()
    val list = if (stack) all().filter { monitorOf(it) === monitor }.sortedBy { it.wallNumber } else all().sortedBy { it.wallNumber }
    return list.mapIndexed { k, wall ->
        val onIt = wm.views(wall)
        WallChip(
            number = if (stack) k + 1 else wall.wallNumber, shown = isCurrent(wall.handle), focused = wall === focused,
            windows = onIt.size, urgent = onIt.any { it.window.urgent },
        )
    }.filter { it.windows > 0 || it.shown }
}

