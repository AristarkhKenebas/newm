package newm

// Layout's part: a window closing (who gets the focus next), and which wall is worked on.

import dev.caulis.log.Logger
import dev.caulis.wm.Caulis

private val log = Logger("layout")

fun Layout.destroyView(view: View) {
    log.info { "Destroying view $view" }
    val window = view.window
    viewsByWindow.remove(window)
    requestedSize.remove(window)
    // (Caulis gave the focus to another window already: it had it if it had it last.)
    // (Gone into a special workspace: it keeps the focus there, no other view takes it.)
    val justLost = lostFocus?.let { (w, at) -> w === window && now() - at < 0.5 } == true
    val wasFocused = (view.isFocused() || view === closingFocused || view === focusedView || justLost) && caulis.desktop.scratchpadOf(window) == null
    if (justLost) lostFocus = null
    if (closingFocused === view) closingFocused = null
    if (focusedView === view) focusedView = null
    // (Its place in the order is asked for below, by the others'.)
    focusHistory.forget(view.handle)
    val (s, wsState, closedWs) = state.findViewOrNull(view) ?: run {
        // (A view destroyed before it was shown.)
        views.remove(view.handle)
        view.releaseDamage()
        return
    }

    var bestView: Int? = null
    if (wasFocused) {
        log.trace { "Finding view to focus since $view closes..." }
        var p = view.parent
        while (p != null && !p.isTiled(state) && p.parent != null) p = p.parent
        if (p != null) bestView = p.handle
        // A child window (a parent of its own, or the same program's window focused when it
        // came): back to that one, or to the window focused before it opened.
        if (confReturnFocusToParent()) view.returnFocusTo()?.let { back ->
            log.info { "Focus back to ${back.appId} (${back.handle}) as its child window closes" }
            bestView = back.handle
        }

        // windows { focusAfterClose = "recent" }: the window of its screen focused last (one it swallowed comes back instead).
        if (bestView == null && confFocusAfterClose() == "recent" && s.isTiled && s.screen != null && wsState.viewStates.values.none { it.swallowed == view.handle }) {
            bestView = focusHistory.lastOn(wsState, s.screen!!, view.handle)
        }
        if (bestView == null) {
            var bestScore = 1000.0
            for ((k, other) in wsState.views) {
                if (!other.isTiled || k == view.handle || (other.swallowed != null && other.swallowed != view.handle)) continue
                var i = s.i
                var j = s.j
                var w = s.w
                var h = s.h
                if (s.isLayer) {
                    i = wsState.i + 0.5 * wsState.size
                    j = wsState.j + 0.5 * wsState.size
                    w = 0.0
                    h = 0.0
                } else if (!s.isTiled) {
                    i = s.floatPos.first
                    j = s.floatPos.second
                    w = 0.0
                    h = 0.0
                }
                val di = other.i - i + other.w / 2.0 - w / 2.0
                val dj = other.j - j + other.h / 2.0 - h / 2.0
                val sc = di * di + dj * dj
                log.trace { "View ($k) has score $sc" }
                if (sc < bestScore) {
                    bestScore = sc
                    bestView = k
                }
            }
        }
    }

    // On screens: the window's screen tiled anew, taking windows of the next ones (screens { pullBack }).
    // (Not for a swallowed one: hidden behind its swallower, nothing visible closed.)
    val closedPage = s.screen.takeIf { s.isTiled && s.swallowed == null && Screens.on() }
    fun LayoutState.withoutIt(): LayoutState {
        val r = unswallowing(view).withoutViewState(view)
        if (closedPage != null) r.workspaceStates[closedWs]?.pullBackScreens(closedPage)
        return r
    }
    val bv = bestView?.takeIf { it in views }
    if (bv != null) {
        log.trace { "Found view to focus: ${views[bv]}" }
        animateTo({ st ->
            val next = views[bv]
            val result = if (next != null) {
                val r = if (closedPage != null) st.withoutIt().constrain().focusingView(next) else st.unswallowing(view).focusingView(next).withoutViewState(view).constrain()
                focusBorders.updateFocus(next, null to r)
                next.focus()
                r
            } else {
                // (The view may be gone meanwhile.)
                focusBorders.unfocus()
                st.withoutIt().constrain()
            }
            null to result
        }, "windowsOut", { views.remove(view.handle); view.releaseDamage() })
    } else {
        if (wasFocused) focusBorders.unfocus()
        animateTo({ st -> null to st.withoutIt().constrain() }, "windowsOut", { views.remove(view.handle); view.releaseDamage() })
    }
}

/**
 * The minimap clicked at [i], [j] (tiles) of [ws]'s wall: on screens that screen (the window
 * clicked, else its first, focused), else the window there, else the view centred there.
 */
internal fun Layout.minimapGoTo(ws: Workspace, i: Double, j: Double) {
    val s = state.workspaceState(ws)
    val hit = views(ws).firstOrNull { v -> s.viewStateOrNull(v)?.let { it.isTiled && i >= it.i && i < it.i + it.w && j >= it.j && j < it.j + it.h } == true }
    if (Screens.on()) {
        val cell = Screens.cellAt(i, j)
        val first = hit ?: s.copy().readScreens().firstOrNull { it.cell == cell }?.windows?.firstOrNull()?.let { views[it] }
        if (first != null) return focusView(first)
        animateTo({ st -> null to st.settingWorkspaceState(ws, st.workspaceState(ws).focusingScreen(cell)) }, "camera")
        return
    }
    if (hit != null) return focusView(hit)
    animateTo({ st -> null to st.replacingWorkspaceState(ws) { copy(i = i - size / 2, j = j - size / 2) } }, "camera")
}

/** [ws] is the wall worked on now ([view] the window focused there), whatever the pointer's monitor. */
internal fun Layout.workOn(ws: Workspace, view: View?) {
    view?.let { ws.focusViewHint = it.handle }
    activeWorkspacePair = activeWorkspacePair.first to ws
}

fun Layout.focusHint(view: View) {
    val wsHandle = state.findViewOrNull(view)?.third ?: return log.warn("Missing state: $this")
    val ws = workspaces.firstOrNull { it.handle == wsHandle } ?: return
    ws.focusViewHint = view.handle
    activeWorkspacePair = activeWorkspacePair.first to ws
}
