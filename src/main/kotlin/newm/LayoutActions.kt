package newm

// Layout's part: what keys and the configuration ask for: the overview, fullscreen, the view, screenshots, the focus.

import dev.caulis.log.Logger
import kotlin.math.max

private val log = Logger("layout")

fun Layout.toggleOverview(onlyActiveWorkspace: Boolean = false) {
    animateTo({ s ->
        val overview = if (onlyActiveWorkspace) !s.workspaceState(activeWorkspace()).isInOverview() else !s.allInOverview()
        // Leaving it: the window under the pointer is the one chosen (Super, a look, the
        // pointer on another, Super again), else the focused one.
        val focused = if (!overview) (viewUnderPointer()?.also { if (!it.isFocused()) it.focus() } ?: findFocusedView()) else null
        null to s.withOverviewSet(overview, if (onlyActiveWorkspace) activeWorkspace() else null, focused)
    }, "overview")
}

fun Layout.toggleFullscreen(definedState: Boolean? = null) {
    val activeWs = activeWorkspace()
    animateTo({ s0 ->
        var s = s0
        if (s.workspaceState(activeWorkspace()).isInOverview()) s = s.withOverviewSet(false, onlyWorkspace = activeWorkspace())

        var view = findFocusedView()
        if (view != null && !view.isTiled(s)) view = null
        while (view != null && view.parent != null && !view.isTiled(s)) view = view.parent

        val ws: Workspace
        val wsState: WorkspaceState
        if (view != null) {
            val (_, vws, wsHandle) = s.findView(view)
            ws = workspaces.first { it.handle == wsHandle }
            wsState = vws
        } else {
            ws = activeWs
            wsState = s.workspaceState(activeWs)
        }

        val fs = wsState.isFullscreen()
        if (fs == definedState) return@animateTo null to null

        // Told to the programs of that workspace's tiles, only when it changes.
        fun tell(on: Boolean) {
            if (confSendFullscreenToViews()) for (v in tiles(ws)) {
                v.setFullscreen(on)
                // (Counted once the layout is fullscreen: the animation there is still to come.)
                if (on) fullscreenComing += v else { fullscreenComing -= v; toldFullscreen -= v }
            }
        }
        when {
            fs -> {
                tell(false)
                null to s.settingWorkspaceState(ws, wsState.withoutFullscreen())
            }
            view != null -> {
                tell(true)
                null to s.settingWorkspaceState(ws, wsState.withFullscreen(view))
            }
            else -> null to null
        }
    }, "fullscreen")
}

fun Layout.basicMove(deltaI: Int, deltaJ: Int) {
    val ws = activeWorkspace()
    animateTo({ s ->
        null to s.replacingWorkspaceState(ws) { copy(i = i + deltaI, j = j + deltaJ) }
    }, "camera")
}

/** Zooms so the focused window fills the screen: its tiles, one by one (the view as big as the window). */
fun Layout.fitFocusedView() {
    val view = findFocusedView() ?: return
    animateTo({ s ->
        val (vs, _, wsHandle) = s.findViewOrNull(view) ?: return@animateTo null to s
        val ws = workspaces.firstOrNull { it.handle == wsHandle }
        if (!vs.isTiled || ws == null) return@animateTo null to s
        // (On screens: its screen, whole.)
        val cell = vs.screen
        if (Screens.on() && cell != null) return@animateTo null to s.replacingWorkspaceState(ws) { copy(size = 1.0).focusingScreen(cell) }
        val size = max(1.0, max(vs.w, vs.h))
        null to s.replacingWorkspaceState(ws) { copy(size = size, i = vs.i - (size - vs.w) / 2, j = vs.j - (size - vs.h) / 2) }
    }, "camera")
}

fun Layout.sideBySide() {
    // (On screens windows are side by side already: the screen's next layout instead.)
    if (Screens.on()) return nextScreenLayout()
    // (The key that asked, for the words if there is no neighbour.)
    val key = runningKey
    val view = findFocusedView() ?: return
    animateTo({ s0 ->
        val s = s0.copy()
        val (fs, wsState, wsHandle) = s.findViewOrNull(view) ?: return@animateTo null to s0
        val ws = workspaces.firstOrNull { it.handle == wsHandle } ?: return@animateTo null to s0
        if (!fs.isTiled || wsState.isFullscreen()) return@animateTo null to s0
        val u = 1.0
        fun near(a: Double, b: Double) = Math.abs(a - b) < 0.01
        // The window right beside it in its row (its right neighbour, else its left one).
        val row = wsState.viewStates.entries.filter { (h, v) -> h != view.handle && v.isTiled && near(v.j, fs.j) }
        val other = row.firstOrNull { near(it.value.i, fs.i + fs.w) } ?: row.firstOrNull { near(it.value.i + it.value.w, fs.i) }
        if (other == null) {
            val keyWords = key?.let { k -> keyNames(k).joinToString(", ") { it.joinToString("+") } }
            caulis.notify(
                if (keyWords != null) newm.bar.tr("Open a second window first: %s puts it beside this one.").replace("%s", keyWords)
                else newm.bar.tr("Open a second window first: then the two go side by side."),
                title = "newm",
            )
            return@animateTo null to s0
        }
        val os = other.value
        if (near(fs.w, u) && near(os.w, u) && near(fs.h, 2 * u) && near(os.h, 2 * u)) {
            // Apart again: one tile each, the focused one on the screen.
            fs.h = u
            os.h = u
            val next = s.replacingWorkspaceState(ws) { copy(size = u, i = fs.i, j = fs.j) }
            next.constrain()
            return@animateTo null to next
        }
        // The rows below make room, then both are one tile wide and two tall, side by side.
        val fj = fs.j
        for ((h, v) in wsState.viewStates) {
            if (h == view.handle || h == other.key || !v.isTiled) continue
            if (v.j >= fj + minOf(fs.h, os.h) - 0.01) v.j += 2 * u - minOf(fs.h, os.h)
        }
        val left = minOf(fs.i, os.i)
        fs.w = u
        fs.h = 2 * u
        os.w = u
        os.h = 2 * u
        os.j = fj
        if (fs.i < os.i) os.i = fs.i + u else fs.i = os.i + u
        val next = s.replacingWorkspaceState(ws) { copy(size = 2 * u, i = left, j = fj) }
        log.info { "Side by side: ${view.appId} and ${views[other.key]?.appId} (a tile: $u)" }
        null to next.constrain()
    }, "windowsMove")
}

/** A screenshot: the chooser (a part of the screen first, as Super+Shift+S on Windows). */
fun Layout.screenshot() = shotsNow().choose()

/** A screenshot of the screen with the pointer, at once (saved and copied). */
fun Layout.screenshotScreen() = shotsNow().screen()

/** A screenshot of the focused window, at once. */
fun Layout.screenshotWindow() = shotsNow().window()

/**
 * Shows the scratchpad [name] (one of caulis.scratchpad(...) of the configuration) above
 * the wall, or hides it; its program is started on the first press (newm issue 70).
 */
fun Layout.scratchpad(name: String) = caulis.toggleScratchpad(name)

/**
 * Shows the special workspace [name] (Hyprland's togglespecialworkspace; "special" without
 * a name) above the wall on the focused monitor, or hides it.
 */
fun Layout.toggleSpecialWorkspace(name: String = "special") {
    // In the overview: it ends, and the special workspace shows (above the wall as usual).
    if (!specials.shownHere(name)) leaveOverviewFor("special workspace $name")
    caulis.toggleSpecialWorkspace(name)
}

/** Moves the focused window into the special workspace [name] — shown with it, or [silent]ly waiting there. */
fun Layout.moveToSpecialWorkspace(name: String = "special", silent: Boolean = false) {
    if (!silent) leaveOverviewFor("special workspace $name")
    caulis.moveToSpecialWorkspace(null, name, silent)
}

/**
 * Moves the focused window out of its special workspace back onto the wall — or, with no
 * window of one focused (the special workspace hidden), the one focused last in it. It
 * comes back as a new view, placed as a new window is, focused.
 */
fun Layout.moveOutOfSpecialWorkspace() = caulis.moveOutOfSpecialWorkspace(null)

// A special workspace is to show: the overview ends first (it shows newm's views only, and
// hides special workspaces as it opens).
internal fun Layout.leaveOverviewFor(what: String) {
    if (!overviewShown()) return
    log.info { "The overview ends: $what shows" }
    animateTo({ s -> null to s.withOverviewSet(false, null, findFocusedView()) }, "overview")
}

fun Layout.basicScale(deltaS: Int) {
    val ws = activeWorkspace()
    animateTo({ s ->
        null to s.replacingWorkspaceState(ws) { copy(size = max(1.0, size + deltaS)) }
    }, "camera")
}

fun Layout.focusView(view: View) {
    animateTo({ s ->
        view.focus()
        null to s.focusingView(view)
    }, "camera")
}

fun Layout.moveInStack(@Suppress("UNUSED_PARAMETER") delta: Int) {
    val view = findFocusedView() ?: return
    try {
        val (viewState, wsState, _) = state.findView(view)
        val (sid, idx, siz) = viewState.stackData
        val nidx = (idx + 1) % siz
        val next = wsState.views.entries.filter { (_, s) -> s.stackData.id == sid && s.stackData.index == nidx }.map { it.key }
        if (next.isNotEmpty() && next[0] != view.handle) views[next[0]]?.focus()
    } catch (e: Exception) {
        log.error("Unexpected", e)
    }
}

fun Layout.move(deltaI: Int, deltaJ: Int) {
    val (ws, box) = findFocusedBox()
    val (i, j, w, h) = box.toList()
    val wsState = state.workspaceState(ws)
    if ((i + w > wsState.i + wsState.size && deltaI > 0) || (i < wsState.i && deltaI < 0) ||
        (j + h > wsState.j + wsState.size && deltaJ > 0) || (j < wsState.j && deltaJ < 0)
    ) {
        findFocusedView()?.let {
            focusView(it)
            return
        }
    }
    var best: Int? = null
    var bestScore = 1000.0
    for ((k, s) in wsState.views) {
        // (A swallowed window is hidden behind the one that took its place: never focused so.)
        if (!s.isTiled || s.swallowed != null) continue
        val sc = score(i, j, w, h, deltaI, deltaJ, s.i, s.j, s.w, s.h)
        if (sc < bestScore) {
            bestScore = sc
            best = k
        }
    }
    best?.let { views[it] }?.let(::focusView)
}

fun Layout.moveNextView(dv: Int = 1, activeWorkspace: Boolean = true) {
    val list = shownViews(if (activeWorkspace) activeWorkspace() else null)
    val focused = findFocusedView()
    if (focused != null && focused in list) {
        focusView(list[Math.floorMod(list.indexOf(focused) + dv, list.size)])
    } else if (list.isNotEmpty()) {
        focusView(list[0])
    }
}

/** The next (or, with -1, the previous) window in turn (CRAG666's cycle_views, newm PR #180). */
fun Layout.cycleViews(steps: Int = 1, activeWorkspace: Boolean = true) = moveNextView(steps, activeWorkspace)

/** The window before (newm PR #165's move_prev_view). */
fun Layout.movePrevView(activeWorkspace: Boolean = true) = moveNextView(-1, activeWorkspace)

/** The window at [index] in turn, from 0 (newm PR #165's goto_view). */
fun Layout.gotoView(index: Int, activeWorkspace: Boolean = true) {
    shownViews(if (activeWorkspace) activeWorkspace() else null).getOrNull(index)?.let(::focusView)
}

// The windows in turn, less those swallowed (hidden behind the window that took their place).
internal fun Layout.shownViews(workspace: Workspace?): List<View> =
    views(workspace).filter { v -> state.findViewOrNull(v)?.first?.swallowed == null }

/** Starts [command] inside newm (as in a shell). */
fun Layout.launch(command: String) = caulis.launch(command)

fun Layout.moveWorkspace(ds: Int = 1) {
    val ws = activeWorkspace()
    val i = workspaces.indexOfFirst { it.handle == ws.handle }
    focusWorkspace(workspaces[Math.floorMod(i + ds, workspaces.size)])
}
