package newm

// Layout's part: the window made whole on its screen, even shares, and the view walking onto an empty place.

import dev.caulis.log.Logger
import newm.bar.hintPill

private val log = Logger("layout")

// screens { maximizeEndsOnFocus }: a neighbour on its screen getting the focus ends a window made whole.
private val confMaximizeEndsOnFocus = configuredValue("screens.maximize_ends_on_focus", true)
// screens { walkHint }: a short line when the view stands on an empty place; layoutHint: the name of a screen's new layout.
private val confWalkHint = configuredValue("screens.walk_hint", true)
private val confLayoutHint = configuredValue("screens.layout_hint", true)

/**
 * The focused window on its whole screen, the bar still there, and back; the screen's other
 * windows wait behind it. It ends by itself when the screen's windows change. Without screens: the view fits the window.
 */
fun Layout.toggleMaximize() {
    if (!Screens.on()) return fitFocusedView()
    onScreens("whole screen") { view, _, wsState, screens, k ->
        val s = wsState.viewState(view)
        val key = screenKey(screens[k])
        val on = s.maximized != key
        for (h in screens[k].windows) wsState.viewStates[h]?.maximized = null
        if (on) s.maximized = key
        log.info { "${view.appId} ${if (on) "on its whole screen" else "back to its part"}" }
        true
    }
}

/** The windows of the focused one's screen in the shares its layout gives: sizes made by hand are gone. */
fun Layout.evenWindows() = onScreens("even shares") { _, _, wsState, screens, k ->
    for (h in screens[k].windows) wsState.viewStates[h]?.let {
        it.sized = null
        it.maximized = null
    }
    true
}

// [view] got the focus: a neighbour made whole on its screen goes back (screens { maximizeEndsOnFocus }).
internal fun Layout.endMaximizeFor(view: View) {
    if (!confMaximizeEndsOnFocus()) return
    val (vs, wsState, handle) = state.findViewOrNull(view) ?: return
    val cell = vs.screen ?: return
    if (vs.maximized != null || wsState.viewStates.values.none { it.maximized != null && it.screen == cell }) return
    val ws = workspaces.firstOrNull { it.handle == handle } ?: return
    log.info { "${view.appId} got the focus: its neighbour made whole goes back" }
    animateTo({ s ->
        val next = s.workspaceState(ws).copy()
        for (o in next.viewStates.values) if (o.screen == cell) o.maximized = null
        next.tileScreens()
        null to s.settingWorkspaceState(ws, next)
    }, "windowsMove")
}

/**
 * No window that way: the view takes one step onto the empty place there, whole, and nothing has
 * the keys; a new window opens there, and left alone nothing stays of it. Only from a screen with
 * windows: one step, never further out (screens { walkOntoEmpty }).
 */
internal fun Layout.walkOntoEmpty(ws: Workspace, di: Int, dj: Int) {
    if (!Screens.on() || !Screens.walkOntoEmpty() || Screens.inLine()) return
    val s = state.workspaceState(ws)
    if (s.size > 1.0 + 1e-6 || s.isFullscreen() || s.isInOverview()) return
    val screens = s.copy().readScreens()
    val here = Screens.cellAt(s.i + .5, s.j + .5)
    val there = here.moved(di, dj)
    if (screens.none { it.cell == here } || screens.any { it.cell == there }) return
    log.info { "The view onto the empty place at $there" }
    focusBorders.unfocus()
    caulis.desktop.focus(null)
    animateTo({ st -> null to st.replacingWorkspaceState(ws) { copy(i = there.col.toDouble(), j = there.row.toDouble(), size = 1.0) } }, "camera")
    if (confWalkHint()) barModel.hintPill("An empty screen: a new window opens here")
}

// The name of a screen's new layout, said for a moment (screens { layoutHint }).
internal fun Layout.sayLayout(name: String) {
    if (confLayoutHint()) barModel.hintPill(newm.bar.tr("Layout: %s").replace("%s", newm.bar.tr(name)))
}

/**
 * The windows by when they had the focus, the last first: Super+Tab goes back. With a modifier held
 * each press goes one further, the order counting only once it is let go, as Alt+Tab on any desktop.
 */
internal class FocusHistory(private val wm: Layout) {
    private val order = ArrayList<Int>()
    private var walking: List<Int>? = null
    private var at = 0

    /** [view] got the focus. */
    fun focused(view: View?) {
        if (view == null || view.isPanel() || walking != null) return
        order.remove(view.handle)
        order.add(0, view.handle)
    }

    /** How long ago [handle] had the focus (0: last; not at all: the most there is). */
    fun rank(handle: Int): Int = order.indexOf(handle).let { if (it < 0) Int.MAX_VALUE else it }

    fun forget(handle: Int) {
        order.remove(handle)
    }

    /** The window focused last of those on the screen at [cell] of [ws], but [closing]. */
    fun lastOn(ws: WorkspaceState, cell: Cell, closing: Int): Int? = order.firstOrNull { h ->
        h != closing && ws.viewStates[h]?.let { it.isTiled && it.swallowed == null && it.screen == cell } == true
    }

    /** One step back: the window before; again while a modifier is held, the one before that. */
    fun step() {
        val list = walking ?: order.filter { wm.viewByHandle(it) != null }
        if (list.size < 2) return log.trace { "No window before this one" }
        at = (at + 1) % list.size
        val view = wm.viewByHandle(list[at])
        walking = list
        if (wm.modifiers == 0) finish()
        if (view == null) return
        wm.state.findViewOrNull(view)?.third?.let { h -> wm.workspaces.firstOrNull { it.handle == h } }?.let { wm.workOn(it, view) }
        wm.focusView(view)
    }

    /** The modifiers changed: all let go ends a walk through the order. */
    fun modifiers(now: Int) {
        if (now == 0 && walking != null) finish()
    }

    private fun finish() {
        val h = walking?.getOrNull(at)
        walking = null
        at = 0
        if (h != null) {
            order.remove(h)
            order.add(0, h)
        }
    }
}
