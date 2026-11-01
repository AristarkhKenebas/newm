package newm

// Layout's part: what is done to the focused window: floating, moved, resized, swallowed.

import dev.caulis.log.Logger

private val log = Logger("layout")

fun Layout.toggleFocusedViewFloating() {
    animateTo({ s ->
        val view = findFocusedView() ?: return@animateTo null to s
        try {
            val (vs, wsState, wsHandle) = s.findView(view)
            val ws = workspaces.first { it.handle == wsHandle }
            val (s1, s2) = view.toggleFloating(vs, ws, wsState)
            val wsState1 = wsState.withViewState(view, s1)
            val wsState2 = wsState.replacingViewState(view) {
                isTiled = s2.isTiled; i = s2.i; j = s2.j; w = s2.w; h = s2.h; floatPos = s2.floatPos; floatSize = s2.floatSize
            }
            wsState2.validateStackIndices(view)
            s.settingWorkspaceState(ws, wsState1) to s.settingWorkspaceState(ws, wsState2)
        } catch (e: Exception) {
            log.warn("Moving $view in its stack failed: nothing changes: $e", e)
            null to s
        }
    }, "windowsMove")
}

/** The focused window onto the next monitor ([ds] 1) or the one before (-1), keeping its size. */
fun Layout.changeFocusedViewWorkspace(ds: Int = 1) {
    val view = findFocusedView()?.let { v -> generateSequence(v) { it.parent }.last() } ?: return
    val i = state.findViewOrNull(view)?.third?.let { h -> workspaces.indexOfFirst { it.handle == h } }?.takeIf { it >= 0 } ?: return
    val target = workspaces[Math.floorMod(i + ds, workspaces.size)]
    if (target !== workspaces[i]) moveViewToWorkspace(view, target)
}

fun Layout.moveFocusedView(di: Int, dj: Int) {
    // On screens: it changes places with the window that way on its screen, or goes onto the screen that way.
    if (Screens.on()) return onScreens("move ${di} ${dj}") { view, ws, wsState, screens, k ->
        val s0 = wsState.viewState(view)
        val sameScreen = screens[k].windows.filter { it != view.handle }
        val other = sameScreen.mapNotNull { h -> wsState.viewStates[h]?.let { h to score(s0.i, s0.j, s0.w, s0.h, di, dj, it.i, it.j, it.w, it.h) } }
            .filter { it.second < 1000.0 }.minByOrNull { it.second }?.first
        when {
            other != null -> swapIn(screens[k].windows, view.handle, other)
            else -> toScreenThatWay(screens, k, view.handle, di, dj)
        }
    }
    animateTo({ s ->
        val view = findFocusedView() ?: return@animateTo null to s
        try {
            val (vs, wsState, wsHandle) = s.findView(view)
            val ws = workspaces.first { it.handle == wsHandle }
            val next = wsState.replacingViewState(view) { i = vs.i + di; j = vs.j + dj }.focusingView(view)
            next.validateStackIndices(view)
            null to s.settingWorkspaceState(ws, next)
        } catch (e: Exception) {
            log.warn("Moving $view in its stack failed: nothing changes: $e", e)
            null to s
        }
    }, "windowsMove")
}

fun Layout.resizeFocusedView(di: Int, dj: Int) {
    // On screens: its edge moves within its screen (the right or bottom one; on the screen's edge, the other one), the neighbours making way.
    if (Screens.on()) {
        val view = findFocusedView()?.let { v -> generateSequence(v) { it.parent }.firstOrNull { it.isTiled(state) } } ?: return
        val step = ScreenResize.keyStep()
        animateTo({ s ->
            val (_, wsState0, wsHandle) = s.findViewOrNull(view) ?: return@animateTo null to null
            val ws = workspaces.firstOrNull { it.handle == wsHandle } ?: return@animateTo null to null
            val next = wsState0.copy()
            // (Wider: the right edge right; on the screen's edge, resizeOnScreen moves the left one — so it goes the other way.)
            val vs = next.viewState(view)
            val (oi, oj) = Screens.origin(vs.screen ?: Screens.cellAt(next.i + .5, next.j + .5))
            val rightOnEdge = vs.i - oi + vs.w > 1 - 1e-4
            val bottomOnEdge = vs.j - oj + vs.h > 1 - 1e-4
            val dx = di * step * (if (rightOnEdge) -1 else 1)
            val dy = dj * step * (if (bottomOnEdge) -1 else 1)
            if (!next.resizeOnScreen(view.handle, if (di != 0) 1 else 0, if (dj != 0) 1 else 0, dx, dy)) return@animateTo null to null
            next.validateStackIndices(view)
            null to s.settingWorkspaceState(ws, next.focusingView(view))
        }, "windowsMove")
        return
    }
    animateTo({ s ->
        val view = findFocusedView() ?: return@animateTo null to s
        try {
            val (vs, wsState, wsHandle) = s.findView(view)
            val ws = workspaces.first { it.handle == wsHandle }
            var i = vs.i
            var j = vs.j
            var w = vs.w + di
            var h = vs.h + dj
            // (Narrower than one tile: two wide, reaching left; shorter: two tall, reaching up — as newm.)
            if (w == 0.0) {
                w = 2.0
                i -= 1
            }
            if (h == 0.0) {
                h = 2.0
                j -= 1
            }
            val next = wsState.replacingViewState(view) { this.i = i; this.j = j; this.w = w; this.h = h }
            if (confResizePushes()) makeRoom(next, view.handle, vs, i, j, w, h)
            // (The new state's stacks, not the live one's: that is changed only through update.)
            next.validateStackIndices(view)
            null to s.settingWorkspaceState(ws, next.focusingView(view))
        } catch (e: Exception) {
            log.warn("The window could not be resized: $e")
            null to s
        }
    }, "windowsMove")
}

// A window grown over its neighbours pushes them aside (the columns right of it, the rows
// below it) instead of stacking on them; shrunk, the room it leaves is closed again when
// nothing else is there (newm issue 160; view { resizePushes = false }: as newm did).
internal fun Layout.makeRoom(ws: WorkspaceState, handle: Int, before: ViewState, i: Double, j: Double, w: Double, h: Double) {
    val others = ws.viewStates.filter { (k, v) -> k != handle && v.isTiled }.values
    val oldRight = before.i + before.w
    val oldBottom = before.j + before.h
    fun overlapsRows(v: ViewState) = v.j < j + h && v.j + v.h > j
    fun overlapsCols(v: ViewState) = v.i < i + w && v.i + v.w > i
    when {
        // Wider to the right: what was right of it in its rows moves on.
        i + w > oldRight && i == before.i -> if (others.any { it.i >= oldRight && it.i < i + w && overlapsRows(it) })
            others.filter { it.i >= oldRight }.forEach { it.i += (i + w) - oldRight }
        // Wider to the left (from a width of one): what was left of it moves away.
        i < before.i -> if (others.any { it.i + it.w > i && it.i < before.i && overlapsRows(it) })
            others.filter { it.i + it.w <= before.i }.forEach { it.i -= before.i - i }
        // Narrower: the column it left is closed when nothing is in it.
        i + w < oldRight -> if (others.none { it.i < oldRight && it.i + it.w > i + w })
            others.filter { it.i >= oldRight }.forEach { it.i -= oldRight - (i + w) }
    }
    when {
        j + h > oldBottom && j == before.j -> if (others.any { it.j >= oldBottom && it.j < j + h && overlapsCols(it) })
            others.filter { it.j >= oldBottom }.forEach { it.j += (j + h) - oldBottom }
        j < before.j -> if (others.any { it.j + it.h > j && it.j < before.j && overlapsCols(it) })
            others.filter { it.j + it.h <= before.j }.forEach { it.j -= before.j - j }
        j + h < oldBottom -> if (others.none { it.j < oldBottom && it.j + it.h > j + h })
            others.filter { it.j >= oldBottom }.forEach { it.j -= oldBottom - (j + h) }
    }
}

fun Layout.swallowFocusedView() {
    animateTo({ s ->
        val view = findFocusedView() ?: return@animateTo null to null
        if (!(view.isTiled(s) || view.isFloat(s))) return@animateTo null to null
        val by = view.findSwallower() ?: return@animateTo null to null
        val next = s.focusingView(by)
        if (view.isTiled(s)) {
            val bs = s.viewState(by)
            next.updateViewState(view) { swallowed = by.handle; i = bs.i; j = bs.j; w = bs.w; h = bs.h }
        } else {
            next.updateViewState(view) { swallowed = by.handle }
        }
        next.constrain()
        focusBorders.updateFocus(by, null to next)
        by.focus()
        null to next
    }, "windowsMove")
}
