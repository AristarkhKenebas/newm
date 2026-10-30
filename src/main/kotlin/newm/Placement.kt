package newm

import dev.caulis.log.Logger
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

private val log = Logger("layout")

// screens { pullBackMode }: how a gap a closing window leaves is closed — "compact" (a
// neighbouring screen whose windows fit moves in, nothing else) or "shift" (each screen after
// it takes from the next until full).
private val confPullBackMode = configuredValue("screens.pull_back_mode", "compact")

/**
 * windows { newPlacement = "compact" } (the default): a new window goes where the wall stays
 * compact around what you are looking at — the free place next to the focused window that
 * keeps all windows' box small and near a square, with the smallest move of the view; nothing
 * moves aside unless no place next to the focused window is free (then as few windows as can be).
 * On screens the same over the screens: the focused one's screen, a neighbour with room, a new
 * screen next to it where the whole stays nearest a square.
 */
internal object Placement {
    const val COMPACT = "compact"

    /** The ways a new window can be placed (windows { newPlacement }). */
    val NAMES = listOf(COMPACT, "right-of-focused", "beside-focused", "end", "original")

    /** Some tiles: from [i], [j] (whole tiles), [w] x [h] of them. */
    data class Box(val i: Int, val j: Int, val w: Int, val h: Int) {
        val right get() = i + w
        val bottom get() = j + h
        fun overlaps(o: Box) = i < o.right && o.i < right && j < o.bottom && o.j < bottom
        fun moved(di: Int, dj: Int) = Box(i + di, j + dj, w, h)
    }

    /** The tiles a window's state takes (as newm counts them: a part of a tile is the tile). */
    fun boxOf(s: ViewState): Box {
        val (i, j, w, h) = s.ijwh().toList()
        val i0 = floor(i + 1e-6).toInt()
        val j0 = floor(j + 1e-6).toInt()
        val i1 = max(i0 + 1, ceil(i + w - 1e-6).toInt())
        val j1 = max(j0 + 1, ceil(j + h - 1e-6).toInt())
        return Box(i0, j0, i1 - i0, j1 - j0)
    }

    /** The tiled windows of [ws] and their tiles (but [except]). */
    fun boxes(ws: WorkspaceState, except: Int? = null): Map<Int, Box> =
        ws.viewStates.filter { (h, s) -> h != except && s.isTiled && s.swallowed == null && s.w > 0 && s.h > 0 }.mapValues { boxOf(it.value) }

    /** The box around all of [boxes] (null: none). */
    fun bounds(boxes: Collection<Box>): Box? {
        if (boxes.isEmpty()) return null
        val i0 = boxes.minOf { it.i }
        val j0 = boxes.minOf { it.j }
        return Box(i0, j0, boxes.maxOf { it.right } - i0, boxes.maxOf { it.bottom } - j0)
    }

    /**
     * How compact [boxes] lie: the side of the square around them, squared, per window (1.0:
     * one window; a 2 x 2 block of four: 1.0; a row of four: 4.0). Smaller is more compact.
     */
    fun compactness(boxes: Collection<Box>): Double {
        val b = bounds(boxes) ?: return 0.0
        val side = max(b.w, b.h).toDouble()
        return side * side / boxes.sumOf { it.w * it.h }
    }

    // Tiles between [a] and [b] counted as steps from one tile to the next (1: side by side, 2: corner to corner).
    private fun distance(a: Box, b: Box): Int {
        fun gap(a0: Int, a1: Int, b0: Int, b1: Int) = when {
            b0 >= a1 -> b0 - a1 + 1
            a0 >= b1 -> a0 - b1 + 1
            else -> 0
        }
        return gap(a.i, a.right, b.i, b.right) + gap(a.j, a.bottom, b.j, b.bottom)
    }

    // Which side of [anchor] [b] is on: right 0, below 1, left 2, above 3, else 4 (the order ties are decided in).
    private fun side(anchor: Box, b: Box): Int = when {
        b.i >= anchor.right -> 0
        b.j >= anchor.bottom -> 1
        b.right <= anchor.i -> 2
        b.bottom <= anchor.j -> 3
        else -> 4
    }

    /** How far the view of [ws] moves to show [b] (newm's focusing: the least move), in tiles. */
    fun cameraMove(ws: WorkspaceState, b: Box): Double {
        val size = max(ws.size, max(b.w, b.h).toDouble())
        val ti = max(min(ws.i, b.i.toDouble()), b.right - size)
        val tj = max(min(ws.j, b.j.toDouble()), b.bottom - size)
        return abs(ti - ws.i) + abs(tj - ws.j) + abs(size - ws.size)
    }

    // [b] lies within the view [vi], [vj], [size] (a hair's breadth either way).
    private fun inView(vi: Double, vj: Double, size: Double, b: Box): Boolean =
        b.i >= vi - 1e-6 && b.j >= vj - 1e-6 && b.right <= vi + size + 1e-6 && b.bottom <= vj + size + 1e-6

    /**
     * What placing [b] costs (smaller is better): steps from [anchor], the square around all
     * windows growing (twice), their box growing, how far it is from a square, the view's
     * move (half), the focused window leaving the view.
     */
    private fun cost(ws: WorkspaceState, all: Collection<Box>, before: Box, anchor: Box, b: Box): Double {
        val after = bounds(all + b)!!
        val grow = max(after.w, after.h) - max(before.w, before.h)
        val area = after.w * after.h - before.w * before.h
        val square = abs(after.w - after.h)
        val camera = cameraMove(ws, b)
        // (The view focusing the new one: does the focused one stay in sight?)
        val size = max(ws.size, max(b.w, b.h).toDouble())
        val vi = max(min(ws.i, b.i.toDouble()), b.right - size)
        val vj = max(min(ws.j, b.j.toDouble()), b.bottom - size)
        val anchorGone = if (ws.size > 1.0 + 1e-6 && inView(ws.i, ws.j, ws.size, anchor) && !inView(vi, vj, size, anchor)) 1.0 else 0.0
        return distance(anchor, b) + 2.0 * grow + area + square + 0.5 * camera + anchorGone
    }

    /**
     * Where a new window of [w] x [h] tiles goes on newm's wall [ws] by "compact", next to
     * [anchorState] (the focused window; null: the middle of the view). Windows in the way move
     * aside (in [ws]) only when nothing next to it is free. [except]: the new window's own handle.
     */
    fun placeOnWall(ws: WorkspaceState, anchorState: ViewState?, w: Int, h: Int, except: Int? = null): Pair<Int, Int> {
        val taken = boxes(ws, except)
        val before = bounds(taken.values) ?: return 0 to 0
        val anchor = anchorState?.let(::boxOf)
            ?: Box(floor(ws.i + ws.size / 2).toInt(), floor(ws.j + ws.size / 2).toInt(), 1, 1).let { c ->
                // (No window focused: the window nearest the middle of the view.)
                taken.values.minByOrNull { distance(c, it) } ?: c
            }
        fun free(b: Box) = taken.values.none { it.overlaps(b) }
        val area = Box(min(before.i, anchor.i) - w, min(before.j, anchor.j) - h, 0, 0).let { a ->
            Box(a.i, a.j, max(before.right, anchor.right) + w - a.i + 1, max(before.bottom, anchor.bottom) + h - a.j + 1)
        }
        data class Choice(val box: Box, val cost: Double, val side: Int)
        val choices = ArrayList<Choice>()
        for (j in area.j until area.bottom) for (i in area.i until area.right) {
            val b = Box(i, j, w, h)
            if (!free(b)) continue
            choices += Choice(b, cost(ws, taken.values, before, anchor, b), side(anchor, b))
        }
        val best = choices.minWithOrNull(compareBy<Choice>({ it.cost }, { it.side }, { it.box.j }, { it.box.i }))
        if (best != null && choices.any { distance(anchor, it.box) == 1 }) {
            log.info { "Compact: the new window at ${best.box.i}, ${best.box.j} (costs ${"%.1f".format(best.cost)}; ${choices.size} free places looked at)" }
            return best.box.i to best.box.j
        }
        // Nothing free next to it: the side where the fewest windows move aside.
        val sides = listOf(
            Box(anchor.right, anchor.j, w, h) to (1 to 0),
            Box(anchor.i, anchor.bottom, w, h) to (0 to 1),
            Box(anchor.i - w, anchor.j, w, h) to (-1 to 0),
            Box(anchor.i, anchor.j - h, w, h) to (0 to -1),
        )
        val plans = sides.map { (b, d) -> Triple(b, d, push(taken, b, d.first, d.second)) }
        val (b, d, plan) = plans.withIndex().minWith(compareBy({ it.value.third.size }, { it.index })).value
        for ((handle, by) in plan) ws.viewStates[handle]?.let { s -> s.i += d.first * by; s.j += d.second * by }
        log.info { "Compact: nothing free next to the focused window: ${plan.size} windows move aside, the new one at ${b.i}, ${b.j}" }
        return b.i to b.j
    }

    // The windows of [taken] that move (and by how many tiles) when [b] goes where it is,
    // pushing what is in its way in the direction [di], [dj] (and what that runs into, on).
    private fun push(taken: Map<Int, Box>, b: Box, di: Int, dj: Int): Map<Int, Int> {
        val by = HashMap<Int, Int>()
        val queue = ArrayDeque(listOf(b))
        var steps = 0
        while (queue.isNotEmpty() && steps++ < 10_000) {
            val pusher = queue.removeFirst()
            for ((h, box) in taken) {
                val now = box.moved(di * (by[h] ?: 0), dj * (by[h] ?: 0))
                if (!now.overlaps(pusher)) continue
                val need = when {
                    di > 0 -> pusher.right - now.i
                    di < 0 -> now.right - pusher.i
                    dj > 0 -> pusher.bottom - now.j
                    else -> now.bottom - pusher.j
                }
                if (need <= 0) continue
                by[h] = (by[h] ?: 0) + need
                queue += box.moved(di * by.getValue(h), dj * by.getValue(h))
            }
        }
        return by
    }

    /**
     * [added] as a new screen of [screens], near [at]. In a line of screens right after it (the
     * screens after it move on; [before]: right before it). In a grid at the free place next
     * to it that keeps the screens' box nearest a square; none free next to it: the free place
     * nearest it that does.
     */
    fun addScreen(screens: MutableList<Screen>, at: Screen, added: Screen, before: Boolean = false) {
        if (Screens.inLine()) {
            val (dc, dr) = Screens.directions()[0]
            if (before) {
                added.cell = at.cell.moved(-dc, -dr)
                for (s in screens) if (Screens.READING.compare(s.cell, at.cell) < 0) s.cell = s.cell.moved(-dc, -dr)
            } else {
                added.cell = at.cell.moved(dc, dr)
                for (s in screens) if (Screens.READING.compare(s.cell, at.cell) > 0) s.cell = s.cell.moved(dc, dr)
            }
        } else {
            added.cell = freeCellNear(screens.map { it.cell }, at.cell)
        }
        screens.add(added)
    }

    /** The place for a new screen near [at] among the screens at [taken], as [addScreen] says. */
    fun freeCellNear(taken: Collection<Cell>, at: Cell): Cell {
        val used = taken.toSet()
        val order = listOf(1 to 0, 0 to 1, -1 to 0, 0 to -1)
        var distance = 1
        while (true) {
            // The free cells [distance] steps from [at], in the order the sides are tried.
            val free = ArrayList<Cell>()
            for ((side, d) in order.withIndex()) {
                val (nextC, nextR) = order[(side + 1) % order.size]
                for (k in 0 until distance) {
                    val c = at.moved(d.first * (distance - k) + nextC * k, d.second * (distance - k) + nextR * k)
                    if (c !in used) free += c
                }
            }
            if (free.isNotEmpty()) {
                val i0 = used.minOf { it.col }; val i1 = used.maxOf { it.col }
                val j0 = used.minOf { it.row }; val j1 = used.maxOf { it.row }
                fun width(c: Cell) = max(i1, c.col) - min(i0, c.col) + 1
                fun height(c: Cell) = max(j1, c.row) - min(j0, c.row) + 1
                // Smallest square around all, smallest box, nearest a square; ties in the sides' order.
                return free.minWith(compareBy({ max(width(it), height(it)) }, { width(it) * height(it) }, { abs(width(it) - height(it)) }))
            }
            distance++
        }
    }

    /**
     * On screens: the new window [handle] onto [screens] by "compact", next to [anchor] (the
     * focused window) on its screen [k]: there if it has room, else at the near end of a
     * neighbouring screen with room (right, below, left, above), else on a new screen next to it
     * ([addScreen]). Null [k]: the screen in view, at [viewCell] (none there: a new one there).
     */
    fun placeOnScreens(screens: MutableList<Screen>, k: Int?, anchor: Int?, handle: Int, viewCell: Cell) {
        fun room(s: Screen) = s.windows.size < Screens.capacity(Screens.layoutOf(s))
        if (screens.isEmpty()) {
            screens += Screen(null, mutableListOf(handle), if (Screens.inLine()) Screens.cellOfPage(0) else viewCell)
            return
        }
        val s = if (k != null) screens[k] else screens.firstOrNull { it.cell == viewCell } ?: run {
            if (Screens.inLine()) screens.last() else {
                screens += Screen(null, mutableListOf(handle), viewCell)
                log.info { "Compact: no screen in view: a new one there ($viewCell)" }
                return
            }
        }
        if (room(s)) {
            val after = anchor?.let { s.windows.indexOf(it) }?.takeIf { it >= 0 }
            s.windows.add(if (after != null) after + 1 else s.windows.size, handle)
            log.info { "Compact: the new window on the screen at ${s.cell}, with the focused one" }
            return
        }
        for ((dc, dr) in Screens.directions()) {
            val n = screens.firstOrNull { it.cell == s.cell.moved(dc, dr) } ?: continue
            if (!room(n)) continue
            // (The end near the screen it came from: going on the first place, going back the last.)
            if (dc + dr > 0) n.windows.add(0, handle) else n.windows.add(handle)
            log.info { "Compact: the screen at ${s.cell} full, the new window on the one at ${n.cell}, which had room" }
            return
        }
        addScreen(screens, s, Screen(null, mutableListOf(handle)))
        log.info { "Compact: no room around the screen at ${s.cell}: a new screen at ${screens.last().cell}" }
    }

    /**
     * A child window [child] of [parent] on screen [k]: right after its window there; on a
     * full screen at the start of the next one that way if that has room, else on a new
     * screen near it.
     */
    fun placeChildOnScreens(screens: MutableList<Screen>, k: Int, parent: Int, child: Int) {
        fun room(s: Screen) = s.windows.size < Screens.capacity(Screens.layoutOf(s))
        val s = screens[k]
        if (room(s)) {
            s.windows.add(s.windows.indexOf(parent) + 1, child)
            return
        }
        val next = Screens.directions().filter { (dc, dr) -> dc + dr > 0 }.firstNotNullOfOrNull { (dc, dr) -> screens.firstOrNull { it.cell == s.cell.moved(dc, dr) && room(it) } }
        if (next != null) {
            next.windows.add(0, child)
            log.info { "Child window: the screen at ${s.cell} full, onto the one at ${next.cell} (it had room)" }
        } else {
            addScreen(screens, s, Screen(null, mutableListOf(child)))
        }
    }

    /** screens { pullBackMode }: "compact" or "shift" (anything else: compact, told once). */
    fun pullBackMode(): String = when (val m = confPullBackMode()) {
        "compact", "shift" -> m
        else -> "compact".also { if (warned.add(m)) log.warn("screens { pullBackMode = \"$m\" } is neither compact nor shift: compact") }
    }

    private val warned = HashSet<String>()

    /**
     * After a window of the screen [here] of [screens] went (screens { pullBack }, "compact"): a
     * neighbouring screen whose windows all fit into its room moves in (right, below, left,
     * above; the one earlier in reading order stays), so one screen fewer; else nothing moves.
     * True if anything changed.
     */
    fun closeGap(screens: List<Screen>, here: Screen): Boolean {
        if (here.windows.isEmpty()) return false
        for ((dc, dr) in Screens.directions()) {
            val other = screens.firstOrNull { it.cell == here.cell.moved(dc, dr) } ?: continue
            val (first, second) = if (Screens.READING.compare(here.cell, other.cell) < 0) here to other else other to here
            if (second.windows.isEmpty() || first.windows.size + second.windows.size > Screens.capacity(Screens.layoutOf(first))) continue
            first.windows += second.windows
            second.windows.clear()
            log.info { "Screens: a window closed; the screens at ${first.cell} and ${second.cell} fit on one: put together" }
            return true
        }
        return false
    }
}
