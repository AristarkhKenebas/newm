package newm

// Layout's part: where a new window goes, on the wall or on screens.

import dev.caulis.log.Logger
import kotlin.math.max

private val log = Logger("layout")

fun Layout.findFocusedBox(): Pair<Workspace, DoubleArray> {
    // A dialog's place is its window's (moving from it goes from there, newm issue 140).
    val view = findFocusedView()?.let { v -> generateSequence(v) { it.parent }.last() } ?: return workspaces[0] to doubleArrayOf(0.0, 0.0, 1.0, 1.0)
    val (s, _, wsHandle) = state.findViewOrNull(view) ?: return workspaces[0] to doubleArrayOf(0.0, 0.0, 1.0, 1.0)
    val ws = workspaces.firstOrNull { it.handle == wsHandle } ?: return workspaces[0] to doubleArrayOf(0.0, 0.0, 1.0, 1.0)
    return ws to doubleArrayOf(s.i, s.j, s.w, s.h)
}

/**
 * newm's place_initial: where a new view of [w] x [h] tiles goes. If the view shows more
 * than the views take: at 0, 0 (the first), else beside them; else the first free place in
 * view, row by row; else right of the focused one.
 */
fun Layout.placeInitial(workspace: Workspace, wsState: WorkspaceState, w: Int, h: Int): Pair<Int, Int> {
    var placeI = 0
    var placeJ = 0
    val extent = wsState.extent()
    val minI = floor(extent[0])
    val minJ = floor(extent[1])
    val maxI = floor(extent[2])
    val maxJ = floor(extent[3])
    val viewMinI = floor(wsState.i)
    val viewMinJ = floor(wsState.j)
    val viewMaxI = ceil(wsState.i + wsState.size - 1)
    val viewMaxJ = ceil(wsState.j + wsState.size - 1)

    if (tiles(workspace).isEmpty()) {
        placeI = 0
        placeJ = 0
    } else if (viewMaxI - viewMinI > maxI - minI) {
        placeI = maxI + 1
        placeJ = max(minJ, viewMinJ)
    } else if (viewMaxJ - viewMinJ > maxJ - minJ) {
        placeI = max(minI, viewMinI)
        placeJ = maxJ + 1
    } else {
        var found = false
        outer@ for (j in floor(wsState.j) until ceil(wsState.j + wsState.size)) {
            for (i in floor(wsState.i) until ceil(wsState.i + wsState.size)) {
                if (isFree(wsState, i, j, w, h)) {
                    placeI = i
                    placeJ = j
                    found = true
                    break@outer
                }
            }
        }
        if (!found) {
            var (ws, box) = findFocusedBox()
            if (ws.handle != workspace.handle) box = doubleArrayOf(0.0, 0.0, 1.0, 1.0)
            placeI = pyRound(box[0] + box[2])
            placeJ = pyRound(box[1])
            while (!wsState.isTileFree(placeI, placeJ)) placeI += 1
        }
    }
    log.trace { "Found initial placement at $placeI, $placeJ" }
    return placeI to placeJ
}

// All tiles of [w] x [h] at [i], [j] free.
internal fun Layout.isFree(wsState: WorkspaceState, i: Int, j: Int, w: Int, h: Int): Boolean =
    (j until j + h).all { jp -> (i until i + w).all { ip -> wsState.isTileFree(ip, jp) } }

/**
 * Where the new tiled [view] of [w] x [h] tiles goes on [wsState] (room made there: what
 * is in the way moves aside). A child window (see [View.childOf]) by windows { childPlacement }:
 * below its parent or right of it; any other by windows { newPlacement }.
 */
internal fun Layout.placeNew(view: View, workspace: Workspace, wsState: WorkspaceState, w: Int, h: Int): Pair<Int, Int> {
    val tiled = tiles(workspace).filter { it !== view }
    if (tiled.isEmpty()) return placeInitial(workspace, wsState, w, h)
    // The tiled window it comes from: its parent's (a dialog's window), or the focused one.
    fun tiledOf(v: View?): ViewState? = generateSequence(v) { it.parent }.firstNotNullOfOrNull { a -> wsState.viewStates[a.handle]?.takeIf { it.isTiled && it.w > 0 } }
    val child = view.openedAsChildOf()
    if (child != null) {
        val p = tiledOf(child)
        // (Free room there already: it goes there, nothing moves; else what is in the way makes room.)
        when (view.childPlacement().takeIf { p != null }) {
            "below" -> return (pyRound(p!!.i) to pyRound(p.j + p.h)).takeIf { (i, j) -> isFree(wsState, i, j, w, h) }
                ?.also { log.info { "Child window ${view.appId} below its parent, at ${it.first}, ${it.second} (free)" } }
                ?: insertAt(wsState, pyRound(p.i), pyRound(p.j + p.h), w, h, columns = false).also { log.info { "Child window ${view.appId} below its parent, at ${it.first}, ${it.second}" } }
            "right" -> return (pyRound(p!!.i + p.w) to pyRound(p.j)).takeIf { (i, j) -> isFree(wsState, i, j, w, h) }
                ?.also { log.info { "Child window ${view.appId} right of its parent, at ${it.first}, ${it.second} (free)" } }
                ?: insertAt(wsState, pyRound(p.i + p.w), pyRound(p.j), w, h, columns = true).also { log.info { "Child window ${view.appId} right of its parent, at ${it.first}, ${it.second}" } }
            else -> {}
        }
    }
    val placement = confPlaceBesideFocused()?.let { if (it) "beside-focused" else "original" } ?: confNewPlacement()
    val anchor = tiledOf(view.focusedAtOpen) ?: tiledOf(findFocusedView()?.takeIf { it !== view }) ?: workspace.focusViewHint?.let { h0 -> wsState.viewStates[h0]?.takeIf { it.isTiled && it.w > 0 } }
    return when (placement) {
        Placement.COMPACT -> Placement.placeOnWall(wsState, anchor, w, h, except = view.handle)
        "right-of-focused" -> if (anchor == null) placeInitial(workspace, wsState, w, h)
            else insertAt(wsState, pyRound(anchor.i + anchor.w), pyRound(anchor.j), w, h, columns = true)
        "beside-focused" -> if (anchor == null) placeInitial(workspace, wsState, w, h) else {
            // The first free place right of it in its row.
            var i = pyRound(anchor.i + anchor.w)
            val j = pyRound(anchor.j)
            while (!isFree(wsState, i, j, w, h)) i += 1
            i to j
        }
        "end" -> {
            // Right of all windows, in the focused one's row (or the first row in view).
            val e = wsState.extent()
            val j = anchor?.let { pyRound(it.j) } ?: max(floor(e[1]), floor(wsState.j))
            var i = floor(e[2]) + 1
            while (!isFree(wsState, i, j, w, h)) i += 1
            i to j
        }
        "original" -> placeInitial(workspace, wsState, w, h)
        else -> {
            if (warnedPlacement.add(placement)) log.warn("windows { newPlacement = \"$placement\" } is none of ${Placement.NAMES.joinToString()}: compact")
            Placement.placeOnWall(wsState, anchor, w, h, except = view.handle)
        }
    }
}

/**
 * On screens (screens { }): puts the new tiled [view] on a screen of [wsState] and tiles
 * them anew; its state there is given back. A child window goes right after its window on
 * its screen (a full screen's last window onto the next screen if that has room), any other
 * by windows { newPlacement }: next to the focused one, else on a neighbour with room, else a
 * new screen next to it, the screens staying near a square ("compact"); after the focused one
 * ("right-of-focused", "beside-focused"), on the last screen ("end"), on the first with room
 * ("original"). A full screen: on a new one near it.
 */
internal fun Layout.placeOnScreen(view: View, workspace: Workspace, wsState: WorkspaceState): ViewState {
    val screens = wsState.readScreens()
    screens.forEach { s -> s.windows.remove(view.handle) }
    fun tiledOf(v: View?): Int? = generateSequence(v) { it.parent }.firstOrNull { a -> a !== view && wsState.viewStates[a.handle]?.let { it.isTiled && it.swallowed == null } == true }?.handle
    val child = view.openedAsChildOf()?.takeIf { view.childPlacement() != "over" }?.let(::tiledOf)
    // The view stands on an empty place (Super+arrow past the windows): the new window makes its screen there.
    val viewCell = Screens.cellAt(wsState.i + .5, wsState.j + .5)
    val onEmpty = child == null && Screens.walkOntoEmpty() && !Screens.inLine() && wsState.size <= 1.0 + 1e-6 && screens.isNotEmpty() && screens.none { it.cell == viewCell }
    val placement = if (child != null) "child" else confPlaceBesideFocused()?.let { if (it) "beside-focused" else "original" } ?: confNewPlacement()
    val anchor = if (onEmpty) null else child ?: tiledOf(view.focusedAtOpen) ?: tiledOf(findFocusedView()?.takeIf { it !== view })
        ?: workspace.focusViewHint?.takeIf { h -> h != view.handle && wsState.viewStates[h]?.isTiled == true }
    fun room(s: Screen) = s.windows.size < Screens.capacity(Screens.layoutOf(s))
    fun newScreenAfter(s: Screen?) {
        val added = Screen(null, mutableListOf(view.handle))
        if (s != null) Placement.addScreen(screens, s, added) else screens.add(added)
    }
    val anchorScreen = anchor?.let { a -> screens.indexOfFirst { a in it.windows } }?.takeIf { it >= 0 }
    val known = placement in Placement.NAMES || placement == "child"
    when {
        onEmpty -> {
            screens += Screen(null, mutableListOf(view.handle), viewCell)
            log.info { "The view on the empty place at $viewCell: a new screen there" }
        }
        placement == "child" && anchorScreen != null -> Placement.placeChildOnScreens(screens, anchorScreen, anchor, view.handle)
        placement == Placement.COMPACT || !known ->
            Placement.placeOnScreens(screens, anchorScreen, anchor?.takeIf { anchorScreen != null }, view.handle, Screens.cellAt(wsState.i + .5, wsState.j + .5))
        placement == "original" || (anchorScreen == null && placement != "end") -> screens.firstOrNull(::room)?.windows?.add(view.handle)
            ?: newScreenAfter(screens.lastOrNull())
        placement == "end" -> screens.lastOrNull()?.takeIf(::room)?.windows?.add(view.handle) ?: newScreenAfter(screens.lastOrNull())
        else -> {
            val s = screens[anchorScreen!!]
            if (room(s)) s.windows.add(s.windows.indexOf(anchor) + 1, view.handle)
            else newScreenAfter(s)
        }
    }
    if (!known && warnedPlacement.add(placement)) {
        log.warn("windows { newPlacement = \"$placement\" } is none of ${Placement.NAMES.joinToString()}: compact")
    }
    wsState.viewStates[view.handle] = ViewState(isTiled = true, stackIdx = view.handle)
    wsState.writeScreens(screens)
    return wsState.viewState(view)
}

// Room for [w] x [h] tiles at [i], [j]: with [columns], every window from column [i] on
// moves [w] right (a column put in); else every window from row [j] on moves [h] down. A
// window reaching over that line from before stays; if it is in the way still, the place
// moves on right until free.
internal fun Layout.insertAt(wsState: WorkspaceState, i: Int, j: Int, w: Int, h: Int, columns: Boolean): Pair<Int, Int> {
    for (s in wsState.viewStates.values) {
        if (!s.isTiled) continue
        if (columns && s.i >= i - 0.01) s.i += w
        if (!columns && s.j >= j - 0.01) s.j += h
    }
    var pi = i
    while (!isFree(wsState, pi, j, w, h)) pi += 1
    log.trace { "Room made at $pi, $j (${if (columns) "columns" else "rows"})" }
    return pi to j
}
