package newm

import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import dev.caulis.tiling.Gaps
import dev.caulis.tiling.LayoutWindow
import dev.caulis.tiling.Side
import kotlin.math.max

private val log = Logger("layout")

// screens { }: the wall in whole screens, a grid of them. Each screen holds up to windowsPerScreen
// windows, tiled by its layout; the next window opens on a screen near the focused one; the view
// moves by whole screens. enabled = false: newm's free wall of tiles, as before.
private val confScreensEnabled = configuredValue("screens.enabled", true)
private val confWindowsPerScreen = configuredValue("screens.windows_per_screen", 4)
private val confScreensLayout = configuredValue("screens.layout", "grid")
private val confMasterRatio = configuredValue("screens.master_ratio", 0.6)
private val confMasterSide = configuredValue("screens.master_side", "left")
private val confScreensGaps = configuredValue("screens.gaps", 0)
private val confOverflow = configuredValue("screens.overflow", "grid")
private val confPullBack = configuredValue("screens.pull_back", true)
private val confWalkOntoEmpty = configuredValue("screens.walk_onto_empty", true)
// screens { dropBelowFrom }: on a "grid" screen a window let go with its middle this far down the
// screen (0.5..1; more than 1: never) goes below (not in the middle: a small drag changes nothing).
private val confDropBelowFrom = configuredValue("screens.drop_below_from", 0.6)
private val confLayoutCycle = configuredValue("screens.cycle", listOf("grid", "columns", "rows", "master", "monocle"))
private val confCustomLayouts = configuredValue<Map<String, Any?>>("screens.custom_layouts", emptyMap())

// screens { windowsUnderBar = false }: the windows are cut at the bars' edge, so nothing of a
// window but the screen's own shows under a bar (true: as newm, the wall goes on under them).
internal val confWindowsUnderBar = configuredValue("screens.windows_under_bar", false)

/** Where a screen is on the wall: its column and row, in tiles (left of and above the first screen: below 0). */
data class Cell(val col: Int, val row: Int) {
    internal fun moved(dc: Int, dr: Int) = Cell(col + dc, row + dr)
    internal fun stepsTo(o: Cell) = Math.abs(col - o.col) + Math.abs(row - o.row)
    override fun toString() = "$col,$row"
}

/** One screen of a workspace: its place, its own layout (null: screens { layout }) and its windows' handles in order (the first: the master). */
internal class Screen(var layout: String?, val windows: MutableList<Int>, var cell: Cell = Cell(0, 0))

/**
 * The wall in screens (screens { }): one screen is a tile — exactly the monitor's room
 * left by the bars — and its windows are parts of it, placed by a layout (Caulis' tiling
 * layouts: columns, rows, dwindle, spiral, master; newm's grid; monocle: one a screen).
 */
internal object Screens {
    /** The names of the layouts there are (besides screens { customLayouts }). */
    val LAYOUTS = listOf("columns", "rows", "grid", GRID_ROWS, "dwindle", "spiral", "master", "centered-master", "monocle")

    fun on(): Boolean = confScreensEnabled()

    /** Super+arrow past the last windows goes onto the empty place there (screens { walkOntoEmpty }). */
    fun walkOntoEmpty(): Boolean = confWalkOntoEmpty()

    /** "grid": the same grid, its rows filled first (2: one above the other; 3: a half above, two quarters below). */
    const val GRID_ROWS = "grid-rows"

    private fun overflow(): String = when (val o = confOverflow()) {
        "grid", "right", "down" -> o
        else -> "grid".also { if (warned.add("overflow $o")) log.warn("screens { overflow = \"$o\" } is none of grid, right, down: grid") }
    }

    /** The screens lie in one line (screens { overflow = "right" or "down" }), else in a grid. */
    fun inLine(): Boolean = overflow() != "grid"

    /** The line of screens goes down (true), else right. */
    fun down(): Boolean = overflow() == "down"

    fun pullBack(): Boolean = confPullBack()

    /** Where the screen at [cell] starts on the wall (in tiles). */
    fun origin(cell: Cell): Pair<Double, Double> = cell.col.toDouble() to cell.row.toDouble()

    /** The place of a screen at (i, j) on the wall (in tiles). */
    fun cellAt(i: Double, j: Double): Cell {
        val col = kotlin.math.floor(i).toInt()
        val row = kotlin.math.floor(j).toInt()
        return when (overflow()) {
            "right" -> Cell(col.coerceAtLeast(0), 0)
            "down" -> Cell(0, row.coerceAtLeast(0))
            else -> Cell(col, row)
        }
    }

    /** The place of screen [page] of a line of screens (as sessions saved them before the grid). */
    fun cellOfPage(page: Int): Cell = if (down()) Cell(0, page) else Cell(page, 0)

    /** The ways to a neighbouring screen, in the order they are tried: right, below, left, above (in a line: along it). */
    fun directions(): List<Pair<Int, Int>> = when (overflow()) {
        "right" -> listOf(1 to 0, -1 to 0)
        "down" -> listOf(0 to 1, 0 to -1)
        else -> listOf(1 to 0, 0 to 1, -1 to 0, 0 to -1)
    }

    /** Screens in reading order: by row, then column (the order "next screen" goes in). */
    val READING: Comparator<Cell> = compareBy({ it.row }, { it.col })

    /** The layout of the screen at [cell] on [ws]. */
    fun layoutOf(ws: WorkspaceState, cell: Cell): String = ws.pageLayouts[cell] ?: defaultLayout()

    /** How a screen's own layout is named for [s]. */
    fun layoutOf(s: Screen): String = s.layout ?: defaultLayout()

    /** screens { layout }: the layout of a screen without one of its own. */
    fun defaultLayout(): String = confScreensLayout()

    /** How many windows a screen of [layout] holds. */
    fun capacity(layout: String): Int = if (layout == "monocle") 1 else confWindowsPerScreen().coerceAtLeast(1)

    /** The layout after [layout] in screens { cycle }. */
    fun nextLayout(layout: String): String {
        val cycle = confLayoutCycle().ifEmpty { listOf("columns") }
        // (A grid turned by a window let go below is that grid still.)
        val now = if (layout == GRID_ROWS && GRID_ROWS !in cycle) "grid" else layout
        return cycle[(cycle.indexOf(now) + 1).mod(cycle.size)]
    }

    /**
     * Where a window let go at [px], [py] (pixels of a screen [width] x [height], of [count] places
     * with it) goes on a screen of layout [name]: the layout from then on and the place, the one
     * nearest that point. On a grid: let go low on the screen (screens { dropBelowFrom }) it goes
     * below — when the grid as it is has no place there, the grid with its rows first has.
     */
    fun dropPlace(name: String, count: Int, width: Int, height: Int, px: Double, py: Double): Pair<String, Int> {
        fun nearest(layout: String): Pair<Int, List<Rect>> {
            val rects = arrange(layout, count, width, height)
            val place = rects.indices.minByOrNull { k ->
                val r = rects[k]
                val dx = r.x + r.width / 2.0 - px
                val dy = r.y + r.height / 2.0 - py
                dx * dx + dy * dy
            } ?: 0
            return place to rects
        }
        if ((name == "grid" || name == GRID_ROWS) && count >= 2) {
            val low = confDropBelowFrom()
            val other = if (name == "grid") GRID_ROWS else "grid"
            if (py >= low * height) {
                for (layout in listOf(name, other)) {
                    val (place, rects) = nearest(layout)
                    if (rects[place].y + rects[place].height / 2.0 > height / 2.0) return layout to place
                }
            } else if (name == GRID_ROWS && py > (1 - low) * height) {
                // (Let go in the middle of a screen turned so: side by side again.)
                return "grid" to nearest("grid").first
            }
        }
        return name to nearest(name).first
    }

    private val warned = HashSet<String>()

    // A window as a layout sees it (its order is all a layout here needs; each one its own object).
    private class Slot(val index: Int) : LayoutWindow {
        override val title = ""
        override val appId = ""
        override val minWidth = 0
        override val minHeight = 0
        override val maxWidth = 0
        override val maxHeight = 0
    }

    /** Where [n] windows go on a screen [width] x [height] (pixels, from 0, 0) by [name]. */
    fun arrange(name: String, n: Int, width: Int, height: Int): List<Rect> {
        if (n <= 0) return emptyList()
        val g = confScreensGaps().coerceIn(0, Gaps.MAX)
        val gaps = Gaps(inner = g, outer = g)
        val area = Rect(0, 0, width.coerceAtLeast(1), height.coerceAtLeast(1))
        val side = when (val s = confMasterSide()) {
            "left" -> Side.LEFT
            "right" -> Side.RIGHT
            "top" -> Side.TOP
            "bottom" -> Side.BOTTOM
            else -> Side.LEFT.also { if (warned.add("side $s")) log.warn("screens { masterSide = \"$s\" } is none of left, right, top, bottom: left") }
        }
        val ratio = confMasterRatio().coerceIn(0.05, 0.95)
        val layout = when (name) {
            "grid" -> return grid(gaps.inset(area), n, g, rowsFirst = false)
            GRID_ROWS -> return grid(gaps.inset(area), n, g, rowsFirst = true)
            "monocle" -> return List(n) { gaps.inset(area) }
            "columns" -> dev.caulis.tiling.Columns(gaps)
            "rows" -> dev.caulis.tiling.Rows(gaps)
            "dwindle" -> dev.caulis.tiling.Dwindle(gaps)
            "spiral" -> dev.caulis.tiling.Spiral(gaps)
            "master" -> dev.caulis.tiling.MasterStack(gaps, ratio, side)
            "centered-master" -> dev.caulis.tiling.CenteredMaster(gaps, ratio)
            else -> confCustomLayouts()[name] as? dev.caulis.tiling.Layout ?: run {
                if (warned.add("layout $name")) log.warn("screens: no layout \"$name\" (there are ${(LAYOUTS + confCustomLayouts().keys).joinToString()}): columns")
                dev.caulis.tiling.Columns(gaps)
            }
        }
        val rects = try {
            layout.createModel().arrange(List(n) { Slot(it) }, area, null)
        } catch (e: Exception) {
            log.error("screens: the layout $name failed: columns instead", e)
            dev.caulis.tiling.Columns(gaps).createModel().arrange(List(n) { Slot(it) }, area, null)
        }
        // (A layout giving fewer places than windows: the rest on the whole screen.)
        return List(n) { rects.getOrNull(it) ?: gaps.inset(area) }
    }

    // Hyprland's halves and quarters as windows come: as many columns as a square needs, the
    // first ones with a window fewer (2: halves; 3: a half and two quarters; 4: quarters).
    // [rowsFirst]: the same turned, rows for columns.
    private fun grid(area: Rect, n: Int, gap: Int, rowsFirst: Boolean): List<Rect> {
        val lines = Math.ceil(Math.sqrt(n.toDouble())).toInt()
        val across = (n + lines - 1) / lines
        val fewer = lines * across - n
        val out = ArrayList<Rect>(n)
        fun part(start: Int, length: Int, k: Int, of: Int): Pair<Int, Int> {
            val a = start + Math.round(k * (length + gap).toDouble() / of).toInt()
            val b = start + Math.round((k + 1) * (length + gap).toDouble() / of).toInt() - gap
            return a to (b - a).coerceAtLeast(1)
        }
        for (c in 0 until lines) {
            val inLine = if (c < fewer) across - 1 else across
            for (r in 0 until inLine) {
                if (rowsFirst) {
                    val (y, h) = part(area.y, area.height, c, lines)
                    val (x, w) = part(area.x, area.width, r, inLine)
                    out += Rect(x, y, w, h)
                } else {
                    val (x, w) = part(area.x, area.width, c, lines)
                    val (y, h) = part(area.y, area.height, r, inLine)
                    out += Rect(x, y, w, h)
                }
            }
        }
        return out
    }
}

/** The workspace's screens in reading order, each with its windows in order (tiled ones; a new one without a screen: the screen under its middle, last). */
internal fun WorkspaceState.readScreens(): MutableList<Screen> {
    val tiled = viewStates.entries.filter { (_, s) -> s.isTiled && s.swallowed == null }
    for ((_, s) in tiled) if (s.screen == null) {
        s.screen = Screens.cellAt(s.i + s.w / 2, s.j + s.h / 2)
        s.slot = Int.MAX_VALUE / 2
    }
    return tiled.groupBy { it.value.screen!! }.toSortedMap(Screens.READING).map { (cell, list) ->
        Screen(pageLayouts[cell], list.sortedBy { it.value.slot }.map { it.key }.toMutableList(), cell)
    }.toMutableList()
}

/**
 * [screens] as the workspace's: empty ones gone, too full ones giving their last windows to a
 * screen of their own near them, each window's screen and place written, then tiled. In a line of
 * screens they follow each other without a gap; in a grid they stay where they are, and with
 * [closeLines] (a window went or moved) a row or column left wholly empty between others closes.
 */
internal fun WorkspaceState.writeScreens(screens: List<Screen>, closeLines: Boolean = false) {
    val list = screens.filter { it.windows.isNotEmpty() }.toMutableList()
    var k = 0
    while (k < list.size) {
        val s = list[k]
        val cap = Screens.capacity(Screens.layoutOf(s))
        if (s.windows.size > cap) {
            val rest = s.windows.subList(cap, s.windows.size)
            Placement.addScreen(list, s, Screen(null, rest.toMutableList()))
            rest.clear()
        }
        k++
    }
    list.sortWith(compareBy(Screens.READING) { it.cell })
    if (Screens.inLine()) for ((n, s) in list.withIndex()) s.cell = Screens.cellOfPage(n)
    else if (closeLines) closeEmptyLines(list)
    val layouts = HashMap<Cell, String>()
    for (s in list) {
        // (One window left: a grid turned by a drop is the usual one again for the next window.)
        if (s.layout == Screens.GRID_ROWS && s.windows.size <= 1 && Screens.defaultLayout() != Screens.GRID_ROWS) s.layout = if (Screens.defaultLayout() == "grid") null else "grid"
        s.layout?.let { layouts[s.cell] = it }
        for ((slot, h) in s.windows.withIndex()) viewStates[h]?.let { it.screen = s.cell; it.slot = slot }
    }
    pageLayouts = layouts
    placeOnScreens(list)
}

// Rows and columns with no screen between ones that have: gone, what lies after them moving back.
private fun closeEmptyLines(list: List<Screen>) {
    fun squeeze(used: List<Int>): Map<Int, Int> {
        var next = used.firstOrNull() ?: 0
        return used.associateWith { next++ }
    }
    val cols = squeeze(list.map { it.cell.col }.distinct().sorted())
    val rows = squeeze(list.map { it.cell.row }.distinct().sorted())
    for (s in list) s.cell = Cell(cols.getValue(s.cell.col), rows.getValue(s.cell.row))
}

/** The screens as they are, tidied and tiled anew. */
internal fun WorkspaceState.tileScreens() = writeScreens(readScreens())

// Each window of [screens] in its place (not one being moved or opening: it glides there itself);
// the fullscreen one's screen stays as it is (that window covers it).
internal fun WorkspaceState.placeOnScreens(screens: List<Screen>) {
    val fullscreenCell = stateBeforeFullscreen?.let { Screens.cellAt(it.fi + .5, it.fj + .5) }
    val uw = max(1, Math.round(usableWidth()).toInt())
    val uh = max(1, Math.round(usableHeight()).toInt())
    for (screen in screens) {
        if (screen.cell == fullscreenCell) continue
        val (oi, oj) = Screens.origin(screen.cell)
        // Resized by hand (and still the same windows and layout): their parts as they were made.
        val key = screenKey(screen)
        val states = screen.windows.mapNotNull { viewStates[it] }
        if (states.isNotEmpty() && states.all { it.sized?.key == key }) {
            for (s in states) {
                if (s.moveOrigin != null || s.scaleOrigin != null) continue
                val r = s.sized ?: continue
                s.i = oi + r.i; s.j = oj + r.j; s.w = r.w; s.h = r.h
            }
            continue
        }
        states.forEach { it.sized = null }
        val rects = Screens.arrange(Screens.layoutOf(screen), screen.windows.size, uw, uh)
        for ((k, h) in screen.windows.withIndex()) {
            val s = viewStates[h] ?: continue
            if (s.moveOrigin != null || s.scaleOrigin != null) continue
            val r = rects[k]
            s.i = oi + r.x.toDouble() / uw
            s.j = oj + r.y.toDouble() / uh
            s.w = r.width.toDouble() / uw
            s.h = r.height.toDouble() / uh
        }
    }
    // A window made whole (Super+Z), while its screen's windows and layout are the same: over the others.
    for (screen in screens) {
        if (screen.cell == fullscreenCell) continue
        val key = screenKey(screen)
        for (h in screen.windows) {
            val s = viewStates[h] ?: continue
            if (s.maximized == null) continue
            if (s.maximized != key) {
                s.maximized = null
                continue
            }
            if (s.moveOrigin != null || s.scaleOrigin != null) continue
            val (oi, oj) = Screens.origin(screen.cell)
            val r = Screens.arrange("monocle", 1, uw, uh)[0]
            s.i = oi + r.x.toDouble() / uw
            s.j = oj + r.y.toDouble() / uh
            s.w = r.width.toDouble() / uw
            s.h = r.height.toDouble() / uh
        }
    }
    // A swallowed window in its swallower's place.
    for (s in viewStates.values) s.swallowed?.let { viewStates[it] }?.let { b -> s.i = b.i; s.j = b.j; s.w = b.w; s.h = b.h }
}

/**
 * Screens turned off: windows still on screens become tiles of newm's wall again, one beside
 * the other in their order (screen by screen).
 */
internal fun WorkspaceState.untileScreens() {
    if (viewStates.values.none { it.isTiled && it.screen != null }) return
    val order = viewStates.entries.filter { it.value.isTiled && it.value.screen != null }.sortedWith(compareBy({ it.value.screen!!.row }, { it.value.screen!!.col }, { it.value.slot }))
    for ((n, e) in order.withIndex()) {
        val s = e.value
        s.screen = null
        s.slot = 0
        s.i = n.toDouble()
        s.j = 0.0
        s.w = 1.0
        s.h = 1.0
    }
    pageLayouts = HashMap()
    log.info { "Screens off: ${order.size} windows are tiles of the wall again" }
}

/** The view on the screen at [cell]: the whole screen (zoomed out: that screen in sight, on whole screens). */
internal fun WorkspaceState.focusingScreen(cell: Cell): WorkspaceState {
    val (pi, pj) = Screens.origin(cell)
    if (size <= 1.0 + 1e-6) return copy(i = pi, j = pj, size = 1.0)
    var ti = kotlin.math.min(i, pi)
    var tj = kotlin.math.min(j, pj)
    ti = max(ti, pi + 1 - size)
    tj = max(tj, pj + 1 - size)
    return copy(i = ti, j = tj)
}

/** Fullscreen on screens: the window covers its screen, the view on it. */
internal fun WorkspaceState.withScreenFullscreen(view: View, state: ViewState): WorkspaceState {
    val (pi, pj) = Screens.origin(state.screen ?: Screens.cellAt(i + .5, j + .5))
    val result = copy(stateBeforeFullscreen = BeforeFullscreen(i, j, size, pi, pj, 1.0), i = pi, j = pj, size = 1.0)
    result.updateViewState(view) { i = pi; j = pj; w = 1.0; h = 1.0 }
    return result
}

/**
 * After a window of the screen at [cell] went (screens { pullBack }): "compact" (pullBackMode, the
 * default) — a neighbouring screen whose windows fit into the room left moves in, nothing else
 * (a screen left empty goes anyway); "shift" — windows of the screens after it (in reading order)
 * move up until that one is full again.
 */
internal fun WorkspaceState.pullBackScreens(cell: Cell) {
    if (!Screens.pullBack()) return
    val screens = readScreens()
    if (Placement.pullBackMode() == "compact") {
        screens.firstOrNull { it.cell == cell }?.let { Placement.closeGap(screens, it) }
        writeScreens(screens, closeLines = true)
        return
    }
    val k = screens.indexOfFirst { Screens.READING.compare(it.cell, cell) >= 0 }
    // (From this screen on: each takes from the next until it is full.)
    if (k >= 0) for (q in k until screens.size - 1) {
        val cap = Screens.capacity(Screens.layoutOf(screens[q]))
        while (screens[q].windows.size < cap && screens[q + 1].windows.isNotEmpty()) screens[q].windows += screens[q + 1].windows.removeAt(0)
    }
    writeScreens(screens, closeLines = true)
}

/**
 * Window [handle] let go with its middle at ([ci], [cj]) (moved with the mouse or fingers):
 * onto the screen there, at the place there nearest to that point — changing places with the
 * window there when the screen is full (or is its own); where no screen is, one of its own there.
 */
internal fun WorkspaceState.dropOnScreen(handle: Int, ci: Double, cj: Double) {
    val screens = readScreens()
    val from = screens.firstOrNull { handle in it.windows } ?: return
    val target = Screens.cellAt(ci, cj)
    val to = screens.firstOrNull { it.cell == target }
    if (to == null) {
        when {
            from.windows.size > 1 -> {
                from.windows.remove(handle)
                screens.add(Screen(null, mutableListOf(handle), target))
            }
            // (Alone on its screen: the screen goes there; in a line it has no other place.)
            !Screens.inLine() -> from.cell = target
        }
        log.info { "Screens: window $handle let go where no screen is: at $target" }
        writeScreens(screens, closeLines = true)
        return
    }
    val full = to.windows.size >= Screens.capacity(Screens.layoutOf(to))
    // The places of the screen there as they would be: its windows (and this one, if it has room).
    val count = if (to === from || full) to.windows.size else to.windows.size + 1
    val uw = max(1, Math.round(usableWidth()).toInt())
    val uh = max(1, Math.round(usableHeight()).toInt())
    val (oi, oj) = Screens.origin(target)
    val (layout, place) = Screens.dropPlace(Screens.layoutOf(to), count, uw, uh, (ci - oi) * uw, (cj - oj) * uh)
    if (layout != Screens.layoutOf(to)) to.layout = layout
    when {
        to === from || full -> {
            val other = to.windows.getOrNull(place.coerceAtMost(to.windows.size - 1))
            if (other != null && other != handle) {
                val a = from.windows.indexOf(handle)
                val b = to.windows.indexOf(other)
                from.windows[a] = other
                to.windows[b] = handle
            }
        }
        else -> {
            from.windows.remove(handle)
            to.windows.add(place.coerceAtMost(to.windows.size), handle)
        }
    }
    log.info { "Screens: window $handle let go on the screen at $target, place ${place + 1}, layout $layout" }
    writeScreens(screens, closeLines = true)
}

// What a hand-made size of a screen's windows holds for: the same windows, in the same order, the same layout.
internal fun screenKey(screen: Screen): Int = java.util.Objects.hash(screen.windows, Screens.layoutOf(screen))
