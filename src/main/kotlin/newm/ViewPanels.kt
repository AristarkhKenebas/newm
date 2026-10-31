package newm

import dev.caulis.log.Logger

// View's part: panels (the lock screen's and launcher's programs), and whether a window floats.

private val log = Logger("view")

internal fun View.numberPair(value: Any?, name: String): Pair<Double, Double>? {
    if (value == null) return null
    val list = value as? List<*>
    val a = (list?.getOrNull(0) as? Number)?.toDouble()
    val b = (list?.getOrNull(1) as? Number)?.toDouble()
    if (a == null || b == null) {
        if (!badRuleTold) log.warn("Rule: $name is two numbers ([800, 600]), not $value: left out for $appId")
        badRuleTold = true
        return null
    }
    return a to b
}

internal data class Floating(val floats: Boolean, val sizeHint: Pair<Int, Int>?, val posHint: Pair<Double, Double>?)

@Suppress("UNCHECKED_CAST")
internal fun View.decideFloating(): Floating {
    val up = upState
    var floats = up != null && up.isFloating
    // (Two numbers each; anything else in a rule is not taken: a typo never breaks the window's place.)
    val sizeHint = numberPair(rules["float_size"], "float_size")?.let { it.first.toInt() to it.second.toInt() }
    val posHint = numberPair(rules["float_pos"], "float_pos")

    if (up != null) {
        // (Not for being a child: that is windows { childPlacement } below.)
        floats = up.prefersFloating && parent == null
        val c = up.sizeConstraints
        if (c[0] > 0 && c[2] > 0 && c[0] == c[1] && c[2] == c[3]) floats = true
    }
    // A child window: floating over its parent (newm: every window with a parent), or tiled beside it.
    if (openedAsChildOf() != null && confChildPlacement() == "over") floats = true
    // A rule says last (view.rules: float = false tiles a dialog or a fixed-size window too).
    (rules["float"] as? Boolean)?.let { rule ->
        if (rule != floats) log.info { "Rule: ${if (rule) "floating" else "tiled"} although it would ${if (floats) "float" else "tile"}: $this" }
        floats = rule
    }
    return Floating(floats, sizeHint, posHint)
}

// --- Panel

internal fun View.initPanel(): ViewDown = ViewDown()

internal fun View.reducerPanel(state: LayoutState, ws: Workspace): ViewDown {
    val result = ViewDown(opacity = opacity)
    result.logicalBox = Box.ZERO
    if (panel == "launcher") {
        result.zIndex = 1000.0
        result.acceptsInput = true
        result.cornerRadius = confPanelLauncherCornerRadius()
        result.size = pyRound(ws.width * confPanelLauncherW()) to pyRound(ws.height * confPanelLauncherH())
        result.box = Box(
            ws.posX + (ws.width - result.size.first) / 2.0,
            ws.posY + (ws.height - result.size.second) / 2.0 + (1.0 - state.launcherPerc) * ws.height,
            result.size.first.toDouble(), result.size.second.toDouble(),
        )
    } else if (panel == "lock") {
        result.zIndex = 10000.0
        result.acceptsInput = true
        result.cornerRadius = confPanelLockCornerRadius()
        result.lockEnabled = true
        result.size = pyRound(ws.width * confPanelLockW()) to pyRound(ws.height * confPanelLockH())
        result.box = Box(
            ws.posX + (ws.width - result.size.first) / 2.0,
            ws.posY + (ws.height - result.size.second) / 2.0 + (1.0 - state.lockPerc) * ws.height,
            result.size.first.toDouble(), result.size.second.toDouble(),
        )
    }
    result.logicalBox = result.box
    return result
}

internal fun View.showPanel(ws: Workspace, state: LayoutState, wsState: WorkspaceState): Pair<LayoutState?, LayoutState?> {
    log.info { "Show - panel: $panel $this" }
    damage()
    // Place dummy ViewState
    val wsState1 = wsState.withViewState(this, ViewState(isTiled = false, isLayer = true))
    return state.settingWorkspaceState(ws, wsState1) to null
}

// --- Floating
