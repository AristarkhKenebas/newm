package newm

// Layout's part: screens { }: windows between screens, and each screen's layout.

import dev.caulis.core.Window
import dev.caulis.log.Logger

private val log = Logger("layout")

/**
 * Changes the screens of the focused tiled window's workspace by [change] (given the view,
 * its workspace and state, the screens and the index of its own; true: changed), then
 * tiles them anew and brings the view onto the window's screen. [what] is for the log.
 */
internal fun Layout.onScreens(what: String, change: (View, Workspace, WorkspaceState, MutableList<Screen>, Int) -> Boolean) {
    if (!Screens.on()) return
    val view = findFocusedView()?.let { v -> generateSequence(v) { it.parent }.firstOrNull { it.isTiled(state) } } ?: return
    animateTo({ s ->
        val (_, wsState0, wsHandle) = s.findViewOrNull(view) ?: return@animateTo null to null
        val ws = workspaces.firstOrNull { it.handle == wsHandle } ?: return@animateTo null to null
        if (wsState0.isFullscreen()) return@animateTo null to null
        val wsState = wsState0.copy()
        val screens = wsState.readScreens()
        val k = screens.indexOfFirst { view.handle in it.windows }.takeIf { it >= 0 } ?: return@animateTo null to null
        if (!change(view, ws, wsState, screens, k)) return@animateTo null to null
        wsState.writeScreens(screens, closeLines = true)
        wsState.validateStackIndices(view)
        log.info { "Screens: $what: ${view.appId} now on the screen at ${wsState.viewState(view).screen}, place ${wsState.viewState(view).slot + 1}" }
        null to s.settingWorkspaceState(ws, wsState.focusingView(view))
    }, "windowsMove")
}

// [a] and [b] change places in [windows].
internal fun Layout.swapIn(windows: MutableList<Int>, a: Int, b: Int): Boolean {
    val x = windows.indexOf(a)
    val y = windows.indexOf(b)
    if (x < 0 || y < 0 || x == y) return false
    windows[x] = b
    windows[y] = a
    return true
}

// Window [handle] of screen [k] onto the screen [by] in reading order (1: next, -1: previous):
// first there going on, last going back; a full screen gives it its window there in exchange;
// past the last (or first) one, a screen of its own.
internal fun Layout.toScreen(screens: MutableList<Screen>, k: Int, handle: Int, by: Int): Boolean {
    val t = k + by.coerceIn(-1, 1)
    val to = screens.getOrNull(t)
    if (to == null) {
        if (screens[k].windows.size <= 1) return false
        screens[k].windows.remove(handle)
        Placement.addScreen(screens, screens[k], Screen(null, mutableListOf(handle)), before = t < 0)
        return true
    }
    enterScreen(screens[k], to, handle, by > 0)
    return true
}

// Window [handle] of screen [k] onto the screen [di], [dj] from it, as [enterScreen]; no screen
// there: a screen of its own there (not when there is no other: nowhere to go; in a line, across it: neither).
internal fun Layout.toScreenThatWay(screens: MutableList<Screen>, k: Int, handle: Int, di: Int, dj: Int): Boolean {
    if (di == 0 && dj == 0) return false
    val from = screens[k]
    if (Screens.inLine() && (di to dj) !in Screens.directions()) return false
    val cell = from.cell.moved(di, dj)
    val to = screens.firstOrNull { it.cell == cell }
    if (to != null) {
        enterScreen(from, to, handle, di + dj > 0)
        return true
    }
    if (from.windows.size > 1) {
        from.windows.remove(handle)
        screens.add(Screen(null, mutableListOf(handle), cell))
        return true
    }
    if (screens.size == 1 || Screens.inLine()) return false
    from.cell = cell
    return true
}

// [handle] from [from] onto [to]: at its start going on ([onward]), at its end going back; a
// full screen gives it its window there in exchange.
internal fun Layout.enterScreen(from: Screen, to: Screen, handle: Int, onward: Boolean) {
    val there = to.windows
    if (there.size >= Screens.capacity(Screens.layoutOf(to))) {
        val back = if (onward) there.first() else there.last()
        val place = from.windows.indexOf(handle)
        from.windows[place] = back
        there[there.indexOf(back)] = handle
    } else {
        from.windows.remove(handle)
        there.add(if (onward) 0 else there.size, handle)
    }
}

/** The focused window onto the next screen ([by] 1) or the one before (-1). */
fun Layout.moveFocusedViewToScreen(by: Int = 1) = onScreens("to screen ${if (by > 0) "+" else ""}$by") { view, _, _, screens, k -> toScreen(screens, k, view.handle, by) }

/** The focused window changes places with the next one on its screen (the last with the first). */
fun Layout.swapOnScreen(by: Int = 1) = onScreens("swap") { view, _, _, screens, k ->
    val w = screens[k].windows
    if (w.size < 2) false else swapIn(w, view.handle, w[(w.indexOf(view.handle) + by).mod(w.size)])
}

/** The focused window becomes its screen's first (the master); the master already: it changes places with the second. */
fun Layout.promoteToMaster() = onScreens("master") { view, _, _, screens, k ->
    val w = screens[k].windows
    when {
        w.size < 2 -> false
        w[0] == view.handle -> swapIn(w, w[0], w[1])
        else -> {
            w.remove(view.handle)
            w.add(0, view.handle)
            true
        }
    }
}

/** The focused window's screen takes the next layout of screens { cycle } (or [name]). */
fun Layout.nextScreenLayout(name: String? = null) {
    val view = findFocusedView()
    if (view == null) {
        // (No window: the screen in view.)
        val ws = activeWorkspace()
        val wsState = state.workspaceState(ws)
        val cell = Screens.cellAt(wsState.i + .5, wsState.j + .5)
        animateTo({ s ->
            val next = s.workspaceState(ws).copy()
            next.pageLayouts[cell] = name ?: Screens.nextLayout(Screens.layoutOf(next, cell))
            null to s.settingWorkspaceState(ws, next)
        }, "windowsMove")
        return
    }
    onScreens("layout") { _, _, _, screens, k ->
        val layout = name ?: Screens.nextLayout(Screens.layoutOf(screens[k]))
        screens[k].layout = layout
        log.info { "The screen at ${screens[k].cell}: layout $layout" }
        true
    }
}

/** The view onto the next screen ([by] 1) or the one before (-1), its first window focused. */
fun Layout.focusScreen(by: Int = 1) {
    if (!Screens.on()) return basicMove(if (Screens.down()) 0 else by, if (Screens.down()) by else 0)
    val ws = activeWorkspace()
    val wsState = state.workspaceState(ws)
    val screens = wsState.readScreens()
    val cell = findFocusedView()?.let { wsState.viewStateOrNull(it)?.screen } ?: Screens.cellAt(wsState.i + .5, wsState.j + .5)
    val k = screens.indexOfFirst { it.cell == cell }
    // (In reading order; from the view on no screen: the first one after it, or before.)
    val target = (if (k >= 0) screens.getOrNull(k + by) else {
        val after = screens.indexOfFirst { Screens.READING.compare(it.cell, cell) > 0 }.let { if (it < 0) screens.size else it }
        screens.getOrNull(if (by > 0) after + by - 1 else after + by)
    })?.windows?.firstOrNull() ?: return
    views[target]?.let(::focusView)
}
