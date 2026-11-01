package newm

import dev.caulis.log.Logger
import kotlin.math.abs
import kotlin.math.max

// View's part: tiled windows.

private val log = Logger("view")

/**
 * Make a best-guess assumption w=h=1 and workspace size unchanged to ask the view to open
 * with correct size. The view may still turn out floating when it maps.
 */
internal fun View.initTiled(up: Up, ws: Workspace): ViewDown {
    val wsState = forFirstWindow(wm.state.workspaceState(ws))
    // In columns: the width it will get, at once.
    if (Columns.on()) {
        val placed = runCatching { wm.placeInColumn(this, ws, wsState.copy()) }.onFailure { log.warn("Placing $this in a column failed (placed the usual way): $it", it) }.getOrNull()
        if (placed != null) {
            val result = reducerTiled(up, wm.state, placed, ws, wsState.copy(size = 1.0, j = 0.0), ignoreMinSize = true)
            result.box = Box.ZERO
            result.floating = false
            return result
        }
    }
    // On screens: the place it will get, asked for at once (a half, a quarter of the screen).
    if (Screens.on()) {
        val placed = runCatching { wm.placeOnScreen(this, ws, wsState.copy()) }.onFailure { log.warn("Placing $this on a screen failed (placed the usual way): $it", it) }.getOrNull()
        if (placed != null) {
            val result = reducerTiled(up, wm.state, ViewState(i = placed.i, j = placed.j, w = placed.w, h = placed.h), ws, wsState.focusingScreen(placed.screen ?: Cell(0, 0)), ignoreMinSize = true)
            result.box = Box.ZERO
            result.floating = false
            return result
        }
    }
    val minW = up.sizeConstraints[0]
    val minH = up.sizeConstraints[2]
    var w = 1.0
    var h = 1.0
    var result = ViewDown()
    repeat(3) {
        result = reducerTiled(up, wm.state, ViewState(w = w, h = h), ws, wsState, ignoreMinSize = true)
        if (result.size.first < minW) w += 1
        if (result.size.second < minH) h += 1
    }
    result.box = Box.ZERO
    // Tiled from the first configure (pywm left it open): programs that size themselves by
    // cells (foot, kitty) then take the tile's size exactly instead of the nearest cell.
    result.floating = false
    return result
}

internal fun View.reducerTiled(up: Up, state: LayoutState, selfState: ViewState, ws: Workspace, wsState: WorkspaceState, ignoreMinSize: Boolean = false): ViewDown {
    val result = ViewDown()
    result.floating = false
    result.acceptsInput = true
    result.cornerRadius = confViewCornerRadius()
    if (wsState.isFullscreen() && confFullscreenPadding() == 0.0) result.cornerRadius = 0.0

    // z_index based on hierarchy
    var depth = 0
    var p = parent
    while (p != null) {
        depth += 1
        p = p.parent
    }
    result.zIndex = depth.toDouble()
    // Keep focused view on top
    if (isFocused()) result.zIndex += 1

    // Handle box
    var i = selfState.i
    var j = selfState.j
    var w = selfState.w
    var h = selfState.h
    val usableHeight = wsState.usableHeight()
    val usableWidth = wsState.usableWidth()

    var stackLen = 1
    if (!wsState.isFullscreen()) {
        val stackIdx = selfState.stackData.index
        stackLen = selfState.stackData.length
        // (On screens only a window made whole lies over others: nothing to fan out.)
        if (stackLen > 1 && selfState.screen == null) {
            i += 0.05 * stackIdx / (stackLen - 1)
            j += 0.05 * usableWidth / usableHeight * stackIdx / (stackLen - 1)
            w -= 0.05
            h -= 0.05 * usableWidth / usableHeight
        }
    }

    var x = i - wsState.i
    var y = j - wsState.j
    x *= usableWidth / wsState.size
    y *= usableHeight / wsState.size
    w *= usableWidth / wsState.size
    h *= usableHeight / wsState.size
    x += wsState.leftExcluded
    y += wsState.topExcluded

    result.cornerRadius /= max(1.0, wsState.size / 2.0)
    result.isFullscreen = wsState.isFullscreen()

    val padding = if (result.isFullscreen) confFullscreenPadding() else confViewPadding()
    val paddingScaled = padding / max(1.0, wsState.size / 2.0)
    var paddingForSize = paddingScaled
    wsState.sizeOrigin?.let { paddingForSize = padding / max(1.0, it / 2.0) }

    if (w != 0.0 && h != 0.0) {
        x += paddingScaled
        y += paddingScaled
        w -= 2 * paddingScaled
        h -= 2 * paddingScaled
    }

    // Handle client size
    var (wForSize, hForSize) = selfState.scaleOrigin ?: (selfState.w to selfState.h)
    val size = wsState.sizeOrigin ?: wsState.size
    if (stackLen > 1) {
        wForSize -= 0.05
        hForSize -= 0.05 * usableWidth / usableHeight
    }
    wForSize *= usableWidth / size
    hForSize *= usableHeight / size
    wForSize -= 2 * paddingForSize
    hForSize -= 2 * paddingForSize

    var width = pyRound(wForSize)
    var height = pyRound(hForSize)
    result.size = width to height

    // Override: Keep aspect-ratio of windows
    if (!ignoreMinSize) {
        val (minW, maxW, minH, maxH) = up.sizeConstraints.toList()
        if (width < minW && minW > 0) width = minW
        if (width > maxW && maxW > 0) width = maxW
        if (height < minH && minH > 0) height = minH
        if (height > maxH && maxH > 0) height = maxH // (newm set width = minW here: its bug)

        val oldAr = if (result.size.first > 0) result.size.second.toDouble() / result.size.first else 1.0
        val newAr = if (width > 0) height.toDouble() / width else 1.0
        if (abs(oldAr - newAr) > 0.001) {
            if (newAr < oldAr) h *= newAr / oldAr // new width is larger - would appear scaled up vertically
            else w *= oldAr / newAr // new width is smaller - would appear scaled up horizontally
        }
    }

    result.logicalBox = Box(x + ws.posX, y + ws.posY, w, h)

    // (pywm placed the whole surface, client-side shadows too: newm moved it by their size
    // and masked them off. Caulis places the window's visible part itself and leaves the
    // shadows out — moving it again cut off the top of programs with shadows: Firefox's
    // tabs, GTK programs' header bars.)
    result.mask = Box(0.0, 0.0, w, h)
    result.size = width to height
    result.box = Box(x, y, w, h)

    result.opacity = opacity * (if (result.lockEnabled && !state.final) 1.0 else state.backgroundOpacity)
    if (!isFocused()) result.opacity *= confViewUnfocusedOpacity()
    // Opening: see-through until it has appeared; closing (no size any more) too (newm issue 183).
    if (confFade()) result.opacity *= if (selfState.w == 0.0 || selfState.h == 0.0) 0.0 else selfState.appear
    // Behind a window made whole on its screen: not seen, even through a see-through terminal.
    if (selfState.screen != null && selfState.maximized == null && !isFocused() && !wsState.isInOverview() &&
        wsState.viewStates.values.any { it.maximized != null && it.screen == selfState.screen }
    ) result.opacity = 0.0
    result.box = Box(result.box.x + ws.posX, result.box.y + ws.posY, result.box.w, result.box.h)

    if (selfState.swallowed != null) {
        val b = result.box
        result.mask = Box.ZERO
        result.box = Box(b.x + 0.5 * b.w, b.y + 0.5 * b.h, 0.0, 0.0)
        result.logicalBox = result.box
    }

    result.workspace = if (selfState.moveOrigin != null && selfState.scaleOrigin == null) {
        null // No fixed output during a move
    } else if (!confWindowsUnderBar()) {
        // Cut at the bars' edge: under a bar only the bar shows (the window above or below
        // the one in view showed through it, newm's wall going on under the bars).
        Box(ws.posX + wsState.leftExcluded, ws.posY + wsState.topExcluded, usableWidth, usableHeight)
    } else {
        Box(ws.posX.toDouble(), ws.posY.toDouble(), ws.width.toDouble(), ws.height.toDouble())
    }
    return result
}

internal fun View.showTiled(ws: Workspace, state: LayoutState, wsState: WorkspaceState): Pair<LayoutState?, LayoutState?> {
    log.trace { "Show - tiled: $this" }
    val up = upState
    var minW = (up?.sizeConstraints?.get(0) ?: 0).toDouble()
    var minH = (up?.sizeConstraints?.get(2) ?: 0).toDouble()
    val size = wsState.sizeOrigin ?: wsState.size
    minW *= size / wsState.usableWidth()
    minH *= size / wsState.usableHeight()

    val referenceState = when {
        state.allInOverview() -> state.withOverviewSet(false)
        wsState.isInOverview() -> state.withOverviewSet(false, onlyWorkspace = ws)
        else -> state.copy()
    }
    val referenceWsState = forFirstWindow(referenceState.workspaceState(ws))

    // On screens: its place on a screen (the others there make room, gliding).
    if (Columns.on()) return showInColumn(ws, state, wsState, referenceState, referenceWsState)
    if (Screens.on()) return showOnScreen(ws, state, wsState, referenceState, referenceWsState)

    // One tile, or more if the program needs it.
    val w = max(ceil(minW), 1)
    val h = max(ceil(minH), 1)

    // (Room is made in the reference state: what moves aside glides there.)
    val (i1, j1) = wm.placeNew(this, ws, referenceWsState, w, h)

    // It opens in its place, a little smaller and see-through, and grows to its size as it
    // appears (newm grew it out of a point in its middle while the view moved: it seemed to
    // fly in at a slant).
    val start = if (confFade()) 0.85 else 0.0
    val wsState1 = wsState.withViewState(
        this,
        ViewState(
            isTiled = true, i = i1 + (1 - start) / 2 * w, j = j1 + (1 - start) / 2 * h, w = start * w, h = start * h,
            scaleOrigin = w.toDouble() to h.toDouble(), moveOrigin = MoveOrigin(i1.toDouble(), j1.toDouble(), ws), stackIdx = handle,
            appear = 0.0,
        ),
    )
    val wsState2 = referenceWsState.withViewState(
        this,
        ViewState(isTiled = true, i = i1.toDouble(), j = j1.toDouble(), w = w.toDouble(), h = h.toDouble(), stackIdx = handle),
    ).focusingView(this)
    val state1 = state.settingWorkspaceState(ws, wsState1)
    val state2 = referenceState.settingWorkspaceState(ws, wsState2)

    focus()
    wm.focusBorders.updateFocus(this, state1 to state2)
    return state1 to state2
}

internal fun View.showInColumn(ws: Workspace, state: LayoutState, wsState: WorkspaceState, referenceState: LayoutState, referenceWsState: WorkspaceState): Pair<LayoutState?, LayoutState?> {
    val placed = wm.placeInColumn(this, ws, referenceWsState)
    val start = if (confFade()) 0.5 else 0.0
    val wsState1 = wsState.withViewState(
        this,
        placed.copy(
            i = placed.i + (1 - start) / 2 * placed.w, j = placed.j + (1 - start) / 2 * placed.h, w = start * placed.w, h = start * placed.h,
            scaleOrigin = placed.w to placed.h, moveOrigin = MoveOrigin(placed.i, placed.j, ws), stackIdx = handle, appear = 0.0,
        ),
    )
    val wsState2 = referenceWsState.focusingView(this)
    val state1 = state.settingWorkspaceState(ws, wsState1)
    val state2 = referenceState.settingWorkspaceState(ws, wsState2)
    focus()
    wm.focusBorders.updateFocus(this, state1 to state2)
    wm.walls.windowArrived()
    return state1 to state2
}

internal fun View.showOnScreen(ws: Workspace, state: LayoutState, wsState: WorkspaceState, referenceState: LayoutState, referenceWsState: WorkspaceState): Pair<LayoutState?, LayoutState?> {
    val placed = wm.placeOnScreen(this, ws, referenceWsState)
    val (i1, j1, w, h) = listOf(placed.i, placed.j, placed.w, placed.h)
    val start = if (confFade()) 0.85 else 0.0
    val wsState1 = wsState.withViewState(
        this,
        placed.copy(
            i = i1 + (1 - start) / 2 * w, j = j1 + (1 - start) / 2 * h, w = start * w, h = start * h,
            scaleOrigin = w to h, moveOrigin = MoveOrigin(i1, j1, ws), stackIdx = handle, appear = 0.0,
        ),
    )
    val wsState2 = referenceWsState.focusingView(this)
    val state1 = state.settingWorkspaceState(ws, wsState1)
    val state2 = referenceState.settingWorkspaceState(ws, wsState2)
    log.info { "$appId on the screen at ${placed.screen}, place ${placed.slot + 1}" }
    focus()
    wm.focusBorders.updateFocus(this, state1 to state2)
    return state1 to state2
}

// The workspace as the first window sees it: zoomed in on one tile, if it is empty (on screens: always, the first screen).
internal fun View.forFirstWindow(wsState: WorkspaceState): WorkspaceState {
    if (!(confFillFirst() || Screens.on() || Columns.on()) || wsState.viewStates.values.any { it.isTiled } || wsState.isInOverview() || wsState.isFullscreen()) return wsState
    return wsState.copy(i = 0.0, j = 0.0, size = 1.0, sizeOrigin = null)
}

// --- Init and map
