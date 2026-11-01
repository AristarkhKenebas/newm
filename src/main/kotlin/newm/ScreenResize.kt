package newm

import dev.caulis.geometry.Rect
import dev.caulis.log.Logger

// resize { }: a window's edges within its screen, by mouse or keys.

private val log = Logger("layout")

// resize { }: how windows are resized on screens.
internal val confResizeQuarters = configuredValue("resize.quarters", true)

internal val confResizeOnBorder = configuredValue("resize.on_border", true)

internal val confResizeBorderGrab = configuredValue("resize.border_grab_size", 10)

internal val confResizeBorderButton = configuredValue("resize.border_button", "left")

internal val confResizeClamp = configuredValue("resize.clamp_to_screen", true)

internal val confResizeKeepAspect = configuredValue("resize.keep_aspect", false)

internal val confResizeMinSize = configuredValue("resize.min_size", 0.1)

internal val confResizeKeyStep = configuredValue("resize.key_step", 0.1)

internal val confResizeMouseButton = configuredValue<String?>("resize.mouse_button", null)

/** resize { }: how windows on screens are resized (by the mouse, at their borders, by keys). */
internal object ScreenResize {
    /** The grabbed quarter decides the corner (true); false: always the bottom right one. */
    fun quarters(): Boolean = confResizeQuarters()
    /** A window resized by dragging the room around it (no modifier needed). */
    fun onBorder(): Boolean = confResizeOnBorder()
    /** How far from a window (pixels) its border can be grabbed. */
    fun borderGrab(): Int = confResizeBorderGrab().coerceIn(1, 100)
    /** The button that drags a border. */
    fun borderButton(): Int? = mouseButtonCode(confResizeBorderButton())
    fun keepAspect(): Boolean = confResizeKeepAspect()
    fun keyStep(): Double = confResizeKeyStep().coerceIn(0.01, 0.5)
    /** resize { mouseButton }, else mouse { resizeButton }. */
    fun mouseButton(): String? = confResizeMouseButton()
}

internal const val EDGE_EPS = 1e-4

/**
 * Moves edge ([edgeX]: -1 left, 1 right; [edgeY]: -1 top, 1 bottom; 0: not that way) of
 * window [handle] by [dx], [dy] (parts of a screen) on its screen, with the line it lies on:
 * the windows on its other side shrink or grow, nothing gets smaller than resize { minSize },
 * and (resize { clampToScreen }) nothing goes past the screen's edges. An edge on the screen's
 * edge: its other edge moves instead (the split follows the pointer, as Hyprland). The screen
 * keeps these sizes until its windows or layout change. True if anything moved.
 */
internal fun WorkspaceState.resizeOnScreen(handle: Int, edgeX: Int, edgeY: Int, dx: Double, dy: Double): Boolean {
    // (Resizing a window made whole: it goes back to its part first.)
    viewStates[handle]?.takeIf { it.maximized != null }?.let {
        it.maximized = null
        tileScreens()
    }
    val screens = readScreens()
    val screen = screens.firstOrNull { handle in it.windows } ?: return false
    val (oi, oj) = Screens.origin(screen.cell)
    // The screen's windows' parts of it (x, y, w, h), as shown now.
    val rects = LinkedHashMap<Int, DoubleArray>()
    for (h in screen.windows) viewStates[h]?.let { s -> rects[h] = doubleArrayOf(s.i - oi, s.j - oj, s.w, s.h) }
    if (handle !in rects) return false
    val clamp = confResizeClamp()
    val min = confResizeMinSize().coerceIn(0.01, 0.5)
    var ddy = dy
    if (confResizeKeepAspect() && edgeX != 0 && edgeY != 0) rects[handle]?.let { r -> ddy = dx * edgeX * edgeY * r[3] / r[2] }
    var moved = false
    if (edgeX != 0 && dx != 0.0) moved = moveLine(rects, handle, horizontal = true, far = edgeX > 0, d = dx, clamp, min) || moved
    if (edgeY != 0 && ddy != 0.0) moved = moveLine(rects, handle, horizontal = false, far = edgeY > 0, d = ddy, clamp, min) || moved
    if (!moved) return false
    writeScreens(screens)
    val key = screenKey(screen)
    for ((h, r) in rects) viewStates[h]?.sized = PageRect(r[0], r[1], r[2], r[3], key)
    placeOnScreens(screens.filter { it.windows.isNotEmpty() })
    return true
}

// One line of the screen moved by [d]: the edge of [handle] across x ([horizontal]) or y, its [far] one (right, bottom) or near one.
internal fun moveLine(rects: MutableMap<Int, DoubleArray>, handle: Int, horizontal: Boolean, far: Boolean, d: Double, clamp: Boolean, min: Double): Boolean {
    val a = if (horizontal) 0 else 1   // start along this way
    val l = if (horizontal) 2 else 3   // length along it
    val r = rects.getValue(handle)
    fun startOf(x: DoubleArray) = x[a]
    fun endOf(x: DoubleArray) = x[a] + x[l]
    var line = if (far) endOf(r) else startOf(r)
    // On the screen's edge: the other edge (the split) instead.
    if (clamp && (line < EDGE_EPS || line > 1 - EDGE_EPS)) {
        line = if (far) startOf(r) else endOf(r)
        if (line < EDGE_EPS || line > 1 - EDGE_EPS) return false
    }
    // The windows on the line, joined to this one across it (a split of a part of the screen moves alone).
    val o = 1 - a
    val ol = 5 - l
    fun across(x: DoubleArray, y: DoubleArray) = x[o] < y[o] + y[ol] - EDGE_EPS && y[o] < x[o] + x[ol] - EDGE_EPS
    fun onLine(x: DoubleArray) = Math.abs(endOf(x) - line) < EDGE_EPS || Math.abs(startOf(x) - line) < EDGE_EPS
    val joined = mutableSetOf(handle)
    var grew = true
    while (grew) {
        grew = false
        for ((h, x) in rects) if (h !in joined && onLine(x) && joined.any { across(x, rects.getValue(it)) }) { joined += h; grew = true }
    }
    val before = joined.filter { Math.abs(endOf(rects.getValue(it)) - line) < EDGE_EPS }
    val after = joined.filter { Math.abs(startOf(rects.getValue(it)) - line) < EDGE_EPS }
    var lo = before.maxOfOrNull { startOf(rects.getValue(it)) + min } ?: if (clamp) 0.0 else -1.0
    var hi = after.minOfOrNull { endOf(rects.getValue(it)) - min } ?: if (clamp) 1.0 else 2.0
    if (clamp) { lo = lo.coerceAtLeast(0.0); hi = hi.coerceAtMost(1.0) }
    if (hi < lo) return false
    val next = (line + d).coerceIn(lo, hi)
    if (Math.abs(next - line) < 1e-9) return false
    for (h in before) rects.getValue(h).let { x -> x[l] = next - x[a] }
    for (h in after) rects.getValue(h).let { x -> x[l] = endOf(x) - next; x[a] = next }
    return true
}

/**
 * The edges a resize of [rect] grabbed at ([px], [py]) moves: the quarter grabbed (resize {
 * quarters }) — its top right quarter the top right corner — else the bottom right one.
 */
internal fun grabbedEdges(rect: Rect, px: Double, py: Double): Pair<Int, Int> {
    if (!ScreenResize.quarters()) return 1 to 1
    val ex = if (px < rect.x + rect.width / 2.0) -1 else 1
    val ey = if (py < rect.y + rect.height / 2.0) -1 else 1
    return ex to ey
}
