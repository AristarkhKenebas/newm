package newm

import dev.caulis.log.Logger
import kotlin.math.max
import kotlin.math.min

// View's part: floating windows.

private val log = Logger("view")

/**
 * Two options: CSD or no decoration necessary (no masking), or SSD (masking and corner
 * radius). Heuristic based on the decoration protocols and the offset.
 */
internal fun View.needsSsd(up: Up): Boolean {
    var ssd = true
    if (up.showsCsd) ssd = false
    if (up.offset != (0 to 0)) ssd = false // Assume some CSD
    if (appId == "catapult") ssd = false
    return ssd
}

internal fun View.initFloating(up: Up, sizeHint: Pair<Int, Int>?): ViewDown {
    val result = ViewDown()
    var (width, height) = up.size
    if (sizeHint != null) {
        width = sizeHint.first
        height = sizeHint.second
    } else if (confFloatingMinSize() && (width <= 0 || height <= 0)) {
        // (Only for a program that chose no size itself: the size it drew is its own wish —
        // a dialog squeezed to its smallest came out narrow and askew, as WakaTime's key one.)
        if (up.sizeConstraints[0] > 0 && up.sizeConstraints[2] > 0) {
            width = up.sizeConstraints[0]
            height = up.sizeConstraints[2]
        }
    }
    val (minW, maxW0, minH, maxH0) = up.sizeConstraints.toList()
    val maxW = if (maxW0 <= 0) width else maxW0
    val maxH = if (maxH0 <= 0) height else maxH0
    width = max(minW, min(maxW, width))
    height = max(minH, min(maxH, height))
    result.floating = true
    result.size = width to height
    log.trace { "Floating size decision: ${up.size} (${up.sizeConstraints.toList()}) --> ${width}x$height" }
    return result
}

internal fun View.reducerFloating(up: Up, state: LayoutState, selfState: ViewState, ws: Workspace, wsState: WorkspaceState): ViewDown {
    val result = ViewDown()
    result.floating = true
    result.acceptsInput = true
    result.cornerRadius = confViewCornerRadius() / max(1.0, wsState.size / 2.0)

    // z_index based on hierarchy
    var depth = 0
    var p = parent
    while (p != null) {
        depth += 1
        p = p.parent
    }
    result.zIndex = depth + 2.0
    // Keep focused view on top
    if (isFocused()) result.zIndex += 1

    // Handle client size
    result.size = if (selfState.floatSize.first > 0) selfState.floatSize else (-1 to -1)
    // Its place has the size asked, not the last picture's: an animation goes there at once, and a
    // new buffer on the way is no jump at its end. (Being resized by hand: what the program has drawn.)
    var (width, height) = (if (selfState.scaleOrigin == null && selfState.floatSize.first > 0) selfState.floatSize else up.size).let { it.first.toDouble() to it.second.toDouble() }
    // For animation purposes
    if (selfState.floatSize == (0 to 0)) {
        width = 0.0
        height = 0.0
    }

    // Handle box
    val size = wsState.sizeOrigin ?: wsState.size
    width = pyRound(width * size / wsState.size).toDouble()
    height = pyRound(height * size / wsState.size).toDouble()

    val (i, j) = selfState.floatPos
    var x = i - wsState.i
    var y = j - wsState.j
    x *= ws.width / wsState.size
    y *= ws.height / wsState.size
    result.box = Box(x, y, width, height)

    if (needsSsd(up)) {
        result.mask = Box(0.0, 0.0, width, height)
    } else {
        result.cornerRadius = 0.0
        result.mask = Box(-ws.width.toDouble(), -ws.height.toDouble(), width + 2 * ws.width, height + 2 * ws.height)
    }

    result.opacity = opacity * (if (result.lockEnabled && !state.final) 1.0 else state.backgroundOpacity)
    if (!isFocused()) result.opacity *= confViewUnfocusedOpacity()
    result.box = Box(result.box.x + ws.posX, result.box.y + ws.posY, result.box.w, result.box.h)
    result.logicalBox = result.box

    if (selfState.swallowed != null) {
        val b = result.box
        result.box = Box(b.x + 0.5 * b.w, b.y + 0.5 * b.h, 0.0, 0.0)
        result.logicalBox = result.box
    }
    // Workspaces don't really matter for floating windows, just leave them attached to initial workspace
    result.workspace = null
    return result
}

internal fun View.showFloating(ws: Workspace, state: LayoutState, wsState: WorkspaceState, posHint: Pair<Double, Double>?): Pair<LayoutState?, LayoutState?> {
    log.trace { "Show - floating: $this" }
    val initial = initialState ?: return null to null

    val referenceState = when {
        state.allInOverview() -> state.withOverviewSet(false)
        wsState.isInOverview() -> state.withOverviewSet(false, onlyWorkspace = ws)
        else -> state.copy()
    }
    val referenceWsState = referenceState.workspaceState(ws)

    val (w, h) = initial.size
    var ci = referenceWsState.i + referenceWsState.size / 2.0
    var cj = referenceWsState.j + referenceWsState.size / 2.0
    val parentView = openedAsChildOf()
    if (posHint != null) {
        ci = referenceWsState.i + posHint.first * referenceWsState.size
        cj = referenceWsState.j + posHint.second * referenceWsState.size
        log.trace { "Respecting position hint $posHint -> $ci $cj" }
    } else if (parentView != null) {
        val pState = referenceState.findViewOrNull(parentView)?.first
        if (pState == null) {
            log.warn("Unexpected: Could not access parent $parentView state")
        } else if (pState.isTiled) {
            ci = pState.i + pState.w / 2.0
            cj = pState.j + pState.h / 2.0
        } else {
            ci = pState.floatPos.first + pState.floatSize.first * referenceWsState.size / ws.width / 2.0
            cj = pState.floatPos.second + pState.floatSize.second * referenceWsState.size / ws.height / 2.0
        }
    }

    val wt = w.toDouble() / ws.width * referenceWsState.size
    val ht = h.toDouble() / ws.height * referenceWsState.size
    val i = ci - wt / 2.0
    val j = cj - ht / 2.0

    val wsState1 = wsState.withViewState(this, ViewState(isTiled = false, floatPos = ci to cj, floatSize = 0 to 0, stackIdx = handle))
    val wsState2 = referenceWsState.withViewState(this, ViewState(isTiled = false, floatPos = i to j, floatSize = w to h, stackIdx = handle))
    val state1 = state.settingWorkspaceState(ws, wsState1)
    val state2 = referenceState.settingWorkspaceState(ws, wsState2)

    focus()
    wm.focusBorders.updateFocus(this, state1 to state2)
    return state1 to state2
}

// --- Tiled
