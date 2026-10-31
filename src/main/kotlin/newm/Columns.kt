package newm

import dev.caulis.log.Logger
import kotlin.math.abs
import kotlin.math.max

private val log = Logger("layout")

// columns { }: the wall as an endless strip of columns, as niri's (behaviour and numbers from its
// documentation; no code of it): a new window a column right of the focused one, each column as
// wide as it is set, its windows one above the other, the view scrolling just as far as needed.
private val confOn = configuredValue("columns.enabled", false)
private val confGaps = configuredValue("columns.gaps", 16.0)
private val confWidths = configuredValue<List<Number>>("columns.preset_widths", listOf(1.0 / 3, 0.5, 2.0 / 3))
private val confHeights = configuredValue<List<Number>>("columns.preset_heights", listOf(1.0 / 3, 0.5, 2.0 / 3))
private val confDefaultWidth = configuredValue("columns.default_width", 0.5)
private val confCenter = configuredValue("columns.center_focused", "never")
private val confCenterSingle = configuredValue("columns.always_center_single", false)

/** One column of a wall: where it is in the row, its width, its windows from the top. */
internal class Column(var width: Double, var full: Boolean, val windows: MutableList<Int>)

internal object Columns {
    fun on(): Boolean = confOn()

    /** Gaps in units (inside and outside); each window keeps half on each side, as view { padding } does. */
    fun gaps(): Double = confGaps().coerceAtLeast(0.0)

    fun defaultWidth(): Double = confDefaultWidth().coerceIn(0.05, 1.0)

    fun presetWidths(): List<Double> = confWidths().map { it.toDouble() }.filter { it > 0 }.ifEmpty { listOf(0.5) }

    fun presetHeights(): List<Double> = confHeights().map { it.toDouble() }.filter { it > 0 }.ifEmpty { listOf(0.5) }

    fun centerMode(): String = confCenter()

    fun centerSingle(): Boolean = confCenterSingle()

    /**
     * The next of [presets] from [now] (parts of the room): [by] 1 the first more than a hair
     * bigger, else the first; -1 the last more than a hair smaller, else the last.
     */
    fun nextPreset(presets: List<Double>, now: Double, by: Int, hair: Double): Double =
        if (by > 0) presets.firstOrNull { it > now + hair } ?: presets.first()
        else presets.lastOrNull { it < now - hair } ?: presets.last()
}

/** The columns of this wall from the left (tiled windows; one not in a column yet: last, its own). */
internal fun WorkspaceState.readColumns(): MutableList<Column> {
    val tiled = viewStates.entries.filter { (_, s) -> s.isTiled && s.swallowed == null }
    val out = ArrayList<Column>()
    for ((_, list) in tiled.filter { it.value.col >= 0 }.groupBy { it.value.col }.toSortedMap()) {
        val sorted = list.sortedBy { it.value.slot }
        out += Column(sorted.first().value.colWidth, sorted.first().value.colFull, sorted.map { it.key }.toMutableList())
    }
    for ((h, s) in tiled) if (s.col < 0) out += Column(if (s.colWidth > 0) s.colWidth else Columns.defaultWidth(), false, mutableListOf(h))
    return out
}

/** [columns] as the wall's: each window's column and place written, and placed in tiles (a tile: the room left by the bars). */
internal fun WorkspaceState.writeColumns(columns: List<Column>) {
    val uw = max(1.0, usableWidth())
    val uh = max(1.0, usableHeight())
    val g = Columns.gaps()
    val fullscreen = stateBeforeFullscreen?.let { it.fi to it.fj }
    var x = 0.0
    var k = 0
    for (c in columns) {
        if (c.windows.isEmpty()) continue
        // A part of the room counts gaps as niri's does: four at 0.25 fit exactly, whatever the gaps.
        val w = if (c.full) 1.0 else if (c.width > 1.0) (c.width + g) / uw else c.width * (uw - g) / uw
        // Heights: set ones as they are, the rest share what is left.
        val states = c.windows.mapNotNull { viewStates[it] }
        val set = states.sumOf { if (it.rowHeight > 0) it.rowHeight else 0.0 }
        val free = states.count { it.rowHeight <= 0 }
        val room = (uh - g) / uh
        val share = if (free > 0) ((room - set * room).coerceAtLeast(0.05 * room)) / free else 0.0
        var y = g / 2 / uh
        for ((slot, s) in states.withIndex()) {
            s.col = k
            s.slot = slot
            s.colWidth = c.width
            s.colFull = c.full
            val h = if (s.rowHeight > 0) s.rowHeight * room else share
            // (The fullscreen one covers the screen; moving and opening ones glide there themselves.)
            val free2 = s.moveOrigin == null && s.scaleOrigin == null && !(fullscreen != null && s.w == 1.0 && s.h == 1.0 && abs(s.i - fullscreen.first) < 1e-6)
            if (free2) {
                s.i = x
                s.j = y
                s.w = w
                s.h = h
            }
            y += h
        }
        x += w
        k++
    }
}

/** The columns as they are, placed anew. */
internal fun WorkspaceState.arrangeColumns() = writeColumns(readColumns())

/**
 * The view on the column of [state] as niri scrolls: as little as needed. A column wider than the
 * view: at its left. In view with its padding: the view stays. Else the nearer of its two edges;
 * columns { centerFocused = "always" }: in the middle; "on-overflow": in the middle unless the one
 * next to it on the way it came from fits beside it.
 */
internal fun WorkspaceState.scrolledTo(state: ViewState): Double {
    val uw = max(1.0, usableWidth())
    val g = Columns.gaps() / uw
    val x = state.i + g / 2
    val w = state.w - g
    val middle = x + w / 2 - .5
    val count = viewStates.values.filter { it.isTiled && it.swallowed == null }.distinctBy { it.col }.size
    if (w >= 1.0) return x
    if (count == 1 && Columns.centerSingle()) return middle
    when (Columns.centerMode()) {
        "always" -> return middle
        "on-overflow" -> {
            // (The neighbour towards where the view is: from there it came.)
            val fromLeft = i + .5 < x + w / 2
            val beside = viewStates.values.filter { it.isTiled && it.col == state.col + (if (fromLeft) -1 else 1) }.maxByOrNull { it.w }
            if (beside != null && beside.w + state.w + g > 1.0) return middle
        }
    }
    val padding = ((1 - w) / 2).coerceIn(0.0, g)
    if (i <= x - padding + 1e-9 && x + w + padding <= i + 1 + 1e-9) return i
    val left = x - padding
    val right = x + w + padding - 1
    return if (abs(left - i) <= abs(right - i)) left else right
}

/** Puts the new tiled [view] in a column of its own right of the focused one; its state is given back. */
internal fun Layout.placeInColumn(view: View, workspace: Workspace, wsState: WorkspaceState): ViewState {
    val columns = wsState.readColumns()
    columns.forEach { it.windows.remove(view.handle) }
    columns.removeAll { it.windows.isEmpty() }
    val anchor = generateSequence(view.focusedAtOpen ?: findFocusedView()) { it.parent }.firstOrNull { it !== view && wsState.viewStates[it.handle]?.isTiled == true }?.handle
        ?: workspace.focusViewHint?.takeIf { h -> h != view.handle && wsState.viewStates[h]?.isTiled == true }
    val k = columns.indexOfFirst { anchor != null && anchor in it.windows }
    columns.add(if (k >= 0) k + 1 else columns.size, Column((view.rules["column_width"] as? Number)?.toDouble() ?: Columns.defaultWidth(), false, mutableListOf(view.handle)))
    wsState.viewStates[view.handle] = ViewState(isTiled = true, stackIdx = view.handle)
    wsState.writeColumns(columns)
    return wsState.viewState(view)
}

// Changes the columns around the focused window by [change] (its column's index): then placed anew, the view on it.
internal fun Layout.onColumns(what: String, change: (View, WorkspaceState, MutableList<Column>, Int) -> Boolean) {
    if (!Columns.on()) return
    val view = findFocusedView()?.let { v -> generateSequence(v) { it.parent }.firstOrNull { it.isTiled(state) } } ?: return
    animateTo({ s ->
        val (_, ws0, handle) = s.findViewOrNull(view) ?: return@animateTo null to null
        val ws = walls.byHandle(handle) ?: return@animateTo null to null
        if (ws0.isFullscreen()) return@animateTo null to null
        val next = ws0.copy()
        val columns = next.readColumns()
        val k = columns.indexOfFirst { view.handle in it.windows }.takeIf { it >= 0 } ?: return@animateTo null to null
        if (!change(view, next, columns, k)) return@animateTo null to null
        next.writeColumns(columns)
        log.info { "Columns: $what: ${view.appId} in column ${next.viewState(view).col}, place ${next.viewState(view).slot + 1}" }
        null to s.settingWorkspaceState(ws, next.focusingView(view))
    }, "windowsMove")
}

/** The window in the column [by] from the focused one gets the focus (its first, or the one last there). */
fun Layout.focusColumn(by: Int) = focusInColumns { columns, k, _ -> columns.getOrNull(k + by)?.windows?.firstOrNull() }

/** The first ([last] false) or last column's window gets the focus. */
fun Layout.focusEdgeColumn(last: Boolean) = focusInColumns { columns, _, _ -> (if (last) columns.lastOrNull() else columns.firstOrNull())?.windows?.firstOrNull() }

/** The window [by] below in the column gets the focus. */
fun Layout.focusInColumn(by: Int) = focusInColumns { columns, k, handle -> columns[k].windows.let { it.getOrNull(it.indexOf(handle) + by) } }

private fun Layout.focusInColumns(pick: (List<Column>, Int, Int) -> Int?) {
    val view = findFocusedView()
    val wsState = state.workspaceState(activeWorkspace())
    val columns = wsState.copy().readColumns()
    if (view == null) {
        columns.firstOrNull()?.windows?.firstOrNull()?.let { views[it] }?.let(::focusView)
        return
    }
    val k = columns.indexOfFirst { view.handle in it.windows }.takeIf { it >= 0 } ?: return
    pick(columns, k, view.handle)?.let { views[it] }?.let(::focusView)
}

/** The focused window's column moves [by] columns along the row. */
fun Layout.moveColumn(by: Int) = onColumns("move column $by") { _, _, columns, k ->
    val t = k + by
    if (t !in columns.indices) return@onColumns false
    columns.add(t, columns.removeAt(k))
    true
}

/** The focused window's column to the first ([last] false) or last place. */
fun Layout.moveColumnToEdge(last: Boolean) = onColumns("move column to the edge") { _, _, columns, k ->
    columns.add(if (last) columns.size - 1 else 0, columns.removeAt(k))
    true
}

/** The focused window changes places with the one [by] below in its column. */
fun Layout.moveWindowInColumn(by: Int) = onColumns("move window $by") { view, _, columns, k ->
    val w = columns[k].windows
    val a = w.indexOf(view.handle)
    if (a + by !in w.indices) return@onColumns false
    w[a] = w[a + by].also { w[a + by] = view.handle }
    true
}

/** The column right of the focused one gives its first window to it ([by] 1); the focused window into the column to the side ([by] -1 or 1: [expel] false). */
fun Layout.consumeIntoColumn() = onColumns("consume") { _, _, columns, k ->
    val next = columns.getOrNull(k + 1) ?: return@onColumns false
    columns[k].windows += next.windows.removeAt(0)
    if (next.windows.isEmpty()) columns.removeAt(k + 1)
    true
}

/** The last window of the focused column goes into a column of its own right of it. */
fun Layout.expelFromColumn() = onColumns("expel") { _, _, columns, k ->
    if (columns[k].windows.size < 2) return@onColumns false
    columns.add(k + 1, Column(columns[k].width, false, mutableListOf(columns[k].windows.removeLast())))
    true
}

/** Alone in its column: the focused window joins the one [by] to the side; else a column of its own there. */
fun Layout.consumeOrExpel(by: Int) = onColumns("consume or expel $by") { view, _, columns, k ->
    val c = columns[k]
    if (c.windows.size > 1) {
        c.windows.remove(view.handle)
        columns.add(if (by > 0) k + 1 else k, Column(c.width, false, mutableListOf(view.handle)))
        return@onColumns true
    }
    val to = columns.getOrNull(k + by) ?: return@onColumns false
    to.windows += view.handle
    columns.removeAt(k)
    true
}

/** The column to its next width of columns { presetWidths } ([by] 1), or the one before (-1). */
fun Layout.nextColumnWidth(by: Int) = onColumns("width") { _, next, columns, k ->
    val c = columns[k]
    val now = if (c.full) 1.0 else c.width
    c.width = Columns.nextPreset(Columns.presetWidths(), now, by, 1.0 / max(1.0, next.usableWidth()))
    c.full = false
    true
}

/** The column's width changed by [part] of the room (-0.1, 0.1). */
fun Layout.changeColumnWidth(part: Double) = onColumns("width $part") { _, _, columns, k ->
    columns[k].full = false
    columns[k].width = (columns[k].width + part).coerceIn(0.05, 1.0)
    true
}

/** The window's height changed by [part] of the room. */
fun Layout.changeWindowHeight(part: Double) = onColumns("height $part") { view, next, columns, k ->
    if (columns[k].windows.size < 1) return@onColumns false
    val s = next.viewState(view)
    val room = (next.usableHeight() - Columns.gaps()) / next.usableHeight()
    s.rowHeight = ((if (s.rowHeight > 0) s.rowHeight else s.h / room) + part).coerceIn(0.05, 1.0)
    true
}

/** The window to the next height of columns { presetHeights }. */
fun Layout.nextWindowHeight() = onColumns("height") { view, next, _, _ ->
    val s = next.viewState(view)
    val room = (next.usableHeight() - Columns.gaps()) / next.usableHeight()
    s.rowHeight = Columns.nextPreset(Columns.presetHeights(), if (s.rowHeight > 0) s.rowHeight else s.h / room, 1, 1.0 / next.usableHeight())
    true
}

/** The window shares its column's height with the others again. */
fun Layout.resetWindowHeight() = onColumns("height reset") { view, next, _, _ ->
    next.viewState(view).rowHeight = 0.0
    true
}

/** The column on the whole room (the bars stay), and back. */
fun Layout.maximizeColumn() = onColumns("maximize") { _, _, columns, k ->
    columns[k].full = !columns[k].full
    true
}

/** The column takes what is free in view beside the others shown whole. */
fun Layout.expandColumn() = onColumns("expand") { view, next, columns, k ->
    val s = next.viewState(view)
    val others = next.viewStates.values.filter { it.isTiled && it.col != s.col && it.i >= next.i - 1e-6 && it.i + it.w <= next.i + 1 + 1e-6 }.distinctBy { it.col }.sumOf { it.w }
    val room = (next.usableWidth() - Columns.gaps()) / next.usableWidth()
    columns[k].full = false
    columns[k].width = ((1 - others) / room).coerceIn(0.05, 1.0)
    true
}

/** The view with the focused column in the middle. */
fun Layout.centerColumn() {
    val view = findFocusedView() ?: return
    animateTo({ s ->
        val (vs, ws0, h) = s.findViewOrNull(view) ?: return@animateTo null to null
        val ws = walls.byHandle(h) ?: return@animateTo null to null
        null to s.settingWorkspaceState(ws, ws0.copy(i = vs.i + vs.w / 2 - .5))
    }, "camera")
}

/** The view with the columns fully in sight in the middle. */
fun Layout.centerVisibleColumns() {
    val ws = activeWorkspace()
    animateTo({ s ->
        val w = s.workspaceState(ws)
        val shown = w.viewStates.values.filter { it.isTiled && it.i >= w.i - 1e-6 && it.i + it.w <= w.i + 1 + 1e-6 }
        if (shown.isEmpty()) return@animateTo null to null
        null to s.settingWorkspaceState(ws, w.copy(i = (shown.minOf { it.i } + shown.maxOf { it.i + it.w }) / 2 - .5))
    }, "camera")
}
