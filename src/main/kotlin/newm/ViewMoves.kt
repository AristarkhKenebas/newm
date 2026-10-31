package newm

import dev.caulis.log.Logger

// View's part: moved to the closest workspace, and swallowing.

private val log = Logger("view")

fun View.transformToClosestWs(ws: Workspace, i0: Double, j0: Double, w0: Double, h0: Double): Pair<Workspace, DoubleArray> {
    val up = upState
    if (panel != null || up == null) return ws to doubleArrayOf(i0, j0, w0, h0)

    val wsState = wm.state.workspaceState(ws)
    val border = confBorderWsSwitch()
    if (isFloat(wm.state)) {
        val down = reducerFloating(up, wm.state, ViewState(isTiled = false, floatPos = i0 to j0, floatSize = w0.toInt() to h0.toInt()), ws, wsState)
        val b = down.box
        val cx = b.x + .5 * b.w
        val cy = b.y + .5 * b.h
        if (ws.posX - border <= cx && cx <= ws.posX + ws.width + border && ws.posY - border <= cy && cy <= ws.posY + ws.height + border) {
            return ws to doubleArrayOf(i0, j0, w0, h0)
        }
        for (wsp in wm.workspaces) {
            if (wsp.posX < cx && cx < wsp.posX + wsp.width && wsp.posY < cy && cy < wsp.posY + wsp.height) {
                val statep = wm.state.copy()
                statep.moveViewState(this, ws, wsp)
                statep.updateViewState(this) { floatPos = 0.0 to 0.0 }
                val (viewState, wspState, _) = statep.findView(this)
                val t = reducerFloating(up, statep, viewState, wsp, wspState).box
                val ip = (cx - (t.x + .5 * t.w)) * wspState.size / wsp.width
                val jp = (cy - (t.y + .5 * t.h)) * wspState.size / wsp.height
                return wsp to doubleArrayOf(ip, jp, w0, h0)
            }
        }
    } else {
        val down = reducerTiled(up, wm.state, ViewState(i = i0, j = j0, w = w0, h = h0), ws, wsState)
        val b = down.box
        val cx = b.x + .5 * b.w
        val cy = b.y + .5 * b.h
        if (ws.posX - border <= cx && cx <= ws.posX + ws.width + border && ws.posY - border <= cy && cy <= ws.posY + ws.height + border) {
            return ws to doubleArrayOf(i0, j0, w0, h0)
        }
        for (wsp in wm.workspaces) {
            if (wsp.posX < cx && cx < wsp.posX + wsp.width && wsp.posY < cy && cy < wsp.posY + wsp.height) {
                // It keeps its size in tiles (on screens its share of a screen): a tile is
                // a screen's worth on each monitor, so what it takes of one stays the same.
                val (wp, hp) = w0 to h0
                var ip = 0.0
                var jp = 0.0
                val statep = wm.state.copy()
                statep.moveViewState(this, ws, wsp)
                statep.updateViewState(this) { this.i = ip; this.j = jp; this.w = wp; this.h = hp }
                repeat(3) {
                    statep.updateViewState(this) { this.i = ip; this.j = jp }
                    val (viewState, wspState, _) = statep.findView(this)
                    val t = reducerTiled(up, statep, viewState, wsp, wspState).box
                    ip += (cx - (t.x + .5 * t.w)) * wspState.size / wsp.width
                    jp += (cy - (t.y + .5 * t.h)) * wspState.size / wsp.height
                }
                return wsp to doubleArrayOf(ip, jp, wp, hp)
            }
        }
    }
    log.trace { "View outside of workspaces - defaulting" }
    return ws to doubleArrayOf(i0, j0, w0, h0)
}

/**
 * The view that swallows this one (newm's find_swallower): one whose program was started
 * by this view's (a player started from a terminal) — the topmost of them if several are.
 */
fun View.findSwallower(): View? {
    fun parentOf(pid: Long): Long? = java.lang.ProcessHandle.of(pid).flatMap { it.parent() }.map { it.pid() }.orElse(null)
    // The process and its ancestors (as newm walks them: down to 1).
    fun lineage(pid: Long): Sequence<Long> = generateSequence(pid) { p -> parentOf(p) }.takeWhile { it > 1 }
    if (pid <= 0) return null
    val res = wm.views().filter { v -> v !== this && v.pid > 0 && pid.toLong() in lineage(v.pid.toLong()) }
    return when (res.size) {
        0 -> null
        1 -> res[0]
        else -> {
            val pids = res.map { it.pid.toLong() }.toSet()
            // (Not one started by another of them.)
            res.firstOrNull { v -> lineage(v.pid.toLong()).drop(1).none { it in pids } } ?: null.also { log.trace { "Unexpected" } }
        }
    }
}

// --- Callbacks
