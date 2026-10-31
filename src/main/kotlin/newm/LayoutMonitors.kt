package newm

// Layout's part: each monitor with a wall of its own: the focus and windows between them.

import dev.caulis.core.Monitor
import dev.caulis.log.Logger

private val log = Logger("layout")

/** The monitor in the direction [dx], [dy] (-1, 0 or 1) gets the focus: the window focused there last, else its first. */
fun Layout.focusMonitor(dx: Int, dy: Int) {
    val target = Monitors.beside(workspaces, activeWorkspace(), dx, dy) ?: return log.info { "No monitor that way ($dx, $dy)" }
    focusWorkspace(target)
}

// [ws] (a monitor's wall) is the one worked on: the window focused there last, else its
// first; none there: nothing has the keys, and a new window opens there.
internal fun Layout.focusWorkspace(ws: Workspace) {
    val list = views(ws)
    val view = ws.focusViewHint?.let { hint -> list.singleOrNull { it.handle == hint } } ?: list.firstOrNull()
    if (view != null) return focusView(view)
    log.info { "Monitor of workspace ${ws.handle}: no windows there, nothing focused" }
    activeWorkspacePair = activeWorkspacePair.first to ws
    // (No window looks chosen any more: the border goes too, not stays on the other monitor's.)
    focusBorders.unfocus()
    caulis.desktop.focus(null)
}

/** The focused window (a dialog: its window, which takes it along) onto the monitor in the direction [dx], [dy] (-1, 0 or 1). */
fun Layout.moveFocusedViewToMonitor(dx: Int, dy: Int) {
    val view = findFocusedView()?.let { v -> generateSequence(v) { it.parent }.last() } ?: return
    val from = state.findViewOrNull(view)?.third?.let { h -> workspaces.firstOrNull { it.handle == h } } ?: return
    val target = Monitors.beside(workspaces, from, dx, dy) ?: return log.info { "No monitor that way ($dx, $dy)" }
    moveViewToWorkspace(view, target)
}

/**
 * [view] onto [target] (another monitor's wall), focused there: it keeps its size and goes
 * next to the window focused there last, or (on [at], tiles of [target]'s wall) where it
 * was let go. A fullscreen window leaves fullscreen first.
 */
internal fun Layout.moveViewToWorkspace(view: View, target: Workspace, at: Pair<Double, Double>? = null) {
    if (state.findViewOrNull(view)?.second?.isFullscreen() == true && view.isFocused()) toggleFullscreen(false)
    animateTo({ s ->
        val next = Monitors.moved(s, view, target, at) ?: return@animateTo null to null
        if (!view.isFocused()) view.focus()
        workOn(target, view)
        focusBorders.updateFocus(view, null to next)
        null to next
    }, "windowsMove")
}
