package newm

import dev.caulis.log.Logger

// The two halves of moving and resizing a tiled window, and resizing on screens.

private val log = Logger("overlay")

/** newm's MoveOverlay: the view follows the finger(s), snapping to whole tiles, onto other workspaces too. */
internal class MoveOverlay(private val layout: Layout, private val view: View) : MoveResizePart {
    private var workspace = layout.workspaces[0]
    private var wsState = layout.state.workspaceState(workspace)
    private var i = 0.0
    private var j = 0.0
    private var w = 1.0
    private var h = 1.0

    // In case of a switched workspace.
    private var di = 0.0
    private var dj = 0.0

    private val iGrid: Grid
    private val jGrid: Grid
    // What the window snaps to while it moves: whole tiles; on screens quarters of a screen (a window there is a part of one).
    private val unit = if (Screens.on()) 4.0 else 1.0
    private var lastDx = 0.0
    private var lastDy = 0.0
    private var closed = false

    init {
        val found = layout.state.findViewOrNull(view)
        if (found != null) {
            val (vs, ws, wsHandle) = found
            wsState = ws
            workspace = layout.workspaces.first { it.handle == wsHandle }
            i = vs.i
            j = vs.j
            w = vs.w
            h = vs.h
            layout.update(layout.state.settingWorkspaceState(workspace, wsState.replacingViewState(view) { moveOrigin = MoveOrigin(i, j, workspace) }))
        } else {
            log.warn("Unexpected: Could not access view $view state")
        }
        // (As far as the whole view and the window beyond it each way, at least 3 tiles: so it
        // reaches past the monitor's edge onto the next monitor's wall, zoomed out too.)
        val reachI = maxOf(3.0, wsState.size + w)
        val reachJ = maxOf(3.0, wsState.size + h)
        iGrid = Grid("i", pyRound((i - reachI) * unit), pyRound((i + reachI) * unit), i * unit, confMoveGridOvr(), confMoveGridM())
        jGrid = Grid("j", pyRound((j - reachJ) * unit), pyRound((j + reachJ) * unit), j * unit, confMoveGridOvr(), confMoveGridM())
    }

    override fun resetGesture() {
        lastDx = 0.0
        lastDy = 0.0
    }

    override fun onGesture(values: Map<String, Double>) {
        if (closed) return
        val factor = confGestureFactor() * wsState.size
        val dx = values["delta_x"] ?: 0.0
        val dy = values["delta_y"] ?: 0.0
        i += factor * (dx - lastDx)
        j += factor * (dy - lastDy)
        var i0 = iGrid.at(i * unit) / unit
        var j0 = jGrid.at(j * unit) / unit
        lastDx = dx
        lastDy = dy
        i0 += di
        j0 += dj

        val (ws, box) = view.transformToClosestWs(workspace, i0, j0, w, h)
        val (ni, nj, nw, nh) = box.toList()
        w = nw
        h = nh
        if (ws !== workspace) {
            log.trace { "Move - switching workspace ${workspace.handle} ($i0 $j0) -> ${ws.handle} ($ni $nj)" }
            di += ni - i0
            dj += nj - j0
            layout.state.moveViewState(view, workspace, ws)
            workspace = ws
        }
        layout.state.updateViewState(view) { this.i = ni; this.j = nj; this.w = nw; this.h = nh }
        layout.damage()
    }

    override fun close(): MoveResizeResult {
        closed = true
        val found = layout.state.findViewOrNull(view) ?: run {
            log.warn("Unexpected: Could not access view $view state... returning default placement")
            return MoveResizeResult(workspace, i, j, 1.0, 1.0, pyRound(i).toDouble(), pyRound(j).toDouble(), 1.0, 1.0, 1.0)
        }
        val (s, ws0, wsHandle) = found
        wsState = ws0
        workspace = layout.workspaces.first { it.handle == wsHandle }
        val (fi0, ti) = iGrid.final()
        val (fj0, tj) = jGrid.final()
        val (ws, box) = view.transformToClosestWs(workspace, fi0 / unit + di, fj0 / unit + dj, w, h)
        val fi = if (Screens.on()) box[0] else pyRound(box[0]).toDouble()
        val fj = if (Screens.on()) box[1] else pyRound(box[1]).toDouble()
        // (On screens it keeps its size until it is let go: its place there decides it then.)
        if (!Screens.on()) {
            w = maxOf(1, pyRound(w)).toDouble()
            h = maxOf(1, pyRound(h)).toDouble()
        }
        if (ws !== workspace) {
            log.trace { "Move - switching workspace ${workspace.handle} -> ${ws.handle}" }
            layout.state.moveViewState(view, workspace, ws)
            workspace = ws
        }
        log.trace { "Move - Grid finals: $fi $fj ($ti $tj)" }
        return MoveResizeResult(workspace, s.i, s.j, s.w, s.h, fi, fj, w, h, maxOf(ti, tj))
    }
}

/** newm's ResizeOverlay: the view's size follows the fingers, snapping to whole tiles (growing left and up past 1). */
internal class ResizeOverlay(private val layout: Layout, private val view: View) : MoveResizePart {
    private var workspace = layout.workspaces[0]
    private var wsState = layout.state.workspaceState(workspace)
    private var i = 0.0
    private var j = 0.0
    private var w = 1.0
    private var h = 1.0
    private var hystW: (Double) -> Double = { it }
    private var hystH: (Double) -> Double = { it }
    private val iGrid: Grid
    private val jGrid: Grid
    private val wGrid: Grid
    private val hGrid: Grid
    private var closed = false

    init {
        val found = layout.state.findViewOrNull(view)
        if (found != null) {
            val (vs, ws, wsHandle) = found
            wsState = ws
            workspace = layout.workspaces.first { it.handle == wsHandle }
            i = vs.i
            j = vs.j
            w = vs.w
            h = vs.h
            val hw = Hysteresis(confHyst(), w)
            val hh = Hysteresis(confHyst(), h)
            hystW = { hw(it).toDouble() }
            hystH = { hh(it).toDouble() }
            layout.update(
                layout.state.settingWorkspaceState(
                    workspace,
                    wsState.replacingViewState(view) {
                        moveOrigin = MoveOrigin(i, j, workspace)
                        scaleOrigin = w to h
                    },
                ),
            )
        } else {
            log.warn("Unexpected: Could not access view $view state")
        }
        iGrid = Grid("i", pyRound(i - 3), pyRound(i + 3), i, confMoveGridOvr(), confMoveGridM())
        jGrid = Grid("j", pyRound(j - 3), pyRound(j + 3), j, confMoveGridOvr(), confMoveGridM())
        wGrid = Grid("w", 1, pyRound(w + 3), w, confResizeGridOvr(), confResizeGridM())
        hGrid = Grid("h", 1, pyRound(h + 3), h, confResizeGridOvr(), confResizeGridM())
    }

    override fun onGesture(values: Map<String, Double>) {
        if (closed) return
        val factor = confGestureFactor() * wsState.size
        val dw = factor * (values["delta_x"] ?: 0.0)
        val dh = factor * (values["delta_y"] ?: 0.0)
        val ni: Double
        val nw: Double
        // (Past one tile it grows the other way: left and up.)
        if (w + dw < 1) {
            val d = 1 - (w + dw)
            ni = i - d
            nw = 1 + d
        } else {
            ni = i
            nw = w + dw
        }
        val nj: Double
        val nh: Double
        if (h + dh < 1) {
            val d = 1 - (h + dh)
            nj = j - d
            nh = 1 + d
        } else {
            nj = j
            nh = h + dh
        }
        val w2 = wGrid.at(nw)
        val h2 = hGrid.at(nh)
        val gi = iGrid.at(ni)
        val gj = jGrid.at(nj)
        layout.state.updateViewState(view) {
            this.i = gi; this.j = gj; this.w = w2; this.h = h2
            scaleOrigin = hystW(w2) to hystH(h2)
        }
        layout.damage()
    }

    override fun close(): MoveResizeResult {
        closed = true
        val s = layout.state.findViewOrNull(view)?.first ?: run {
            log.warn("Unexpected: Could not access view $view state... returning default placement")
            return MoveResizeResult(workspace, i, j, w, h, i, j, w, h, 1.0)
        }
        val (fi, ti) = iGrid.final()
        val (fj, tj) = jGrid.final()
        val (fw, tw) = wGrid.final()
        val (fh, th) = hGrid.final()
        log.trace { "Resize - Grid finals: $fi $fj $fw $fh ($ti $tj $tw $th)" }
        return MoveResizeResult(workspace, s.i, s.j, s.w, s.h, fi.toDouble(), fj.toDouble(), fw.toDouble(), fh.toDouble(), maxOf(ti, tj, tw, th))
    }
}

/**
 * On screens: a window's edges follow the pointer (Super + right drag, two fingers, or its
 * border dragged), its neighbours on the screen making way; nothing leaves the screen (resize
 * { clampToScreen }). Which edges: [edgeX] (-1 left, 1 right) and [edgeY] (-1 top, 1 bottom),
 * from the quarter grabbed. Driven by a gesture, or (a border dragged) by the pointer itself
 * until [button] is let go.
 */
class ScreenResizeOverlay(layout: Layout, private val view: View, private val edgeX: Int, private val edgeY: Int, private val button: Int? = null) : Overlay(layout) {
    private val found = layout.state.findViewOrNull(view)
    private val workspace = found?.third?.let { h -> layout.workspaces.firstOrNull { it.handle == h } }
    // The workspace as it was at the start: each step is made from it (never step on step).
    private val start = found?.second?.copy()
    private var hasGesture = false
    private var px = 0.0
    private var py = 0.0

    init {
        log.info { "Resizing ${view.appId} on its screen from its ${if (edgeY < 0) "top" else "bottom"} ${if (edgeX < 0) "left" else "right"} corner" }
    }

    private fun apply(dx: Double, dy: Double) {
        val ws = workspace ?: return
        val next = start?.copy() ?: return
        next.resizeOnScreen(view.handle, edgeX, edgeY, dx, dy)
        next.validateStackIndices(view)
        layout.update(layout.state.settingWorkspaceState(ws, next))
    }

    override fun onGesture(gesture: NewmGesture): Boolean {
        if (hasGesture || button != null) return false
        hasGesture = true
        LowpassGesture(gesture, NewmAnimations.gestureInertia(confLpInertia(), confLpFreq()), confLpFreq(), layout::every).listener(GestureListener({ values ->
            // (A gesture's 1 is moveResizeFactor() screens wide, times the view's size: as the pointer moves.)
            val f = moveResizeFactor() * (start?.size ?: 1.0)
            apply((values["delta_x"] ?: 0.0) * f, (values["delta_y"] ?: 0.0) * f)
        }) { layout.exitOverlay() })
        return true
    }

    override fun onMotion(timeMillis: Int, dx: Double, dy: Double): Boolean {
        if (button == null) return false
        val s = start ?: return true
        px += dx / s.usableWidth().coerceAtLeast(1.0) * s.size
        py += dy / s.usableHeight().coerceAtLeast(1.0) * s.size
        apply(px, py)
        return true
    }

    override fun onButton(timeMillis: Int, button: Int, pressed: Boolean): Boolean {
        if (this.button == null || button != this.button) return false
        if (!pressed) layout.exitOverlay()
        return true
    }

    override fun onAxis(timeMillis: Int, vertical: Boolean, delta: Double, steps: Double): Boolean = false
}
