package newm

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * What the graph shows: [cx], [cy] in the middle, [pxPerUnit] pixels for each unit of both axes
 * (a circle stays round). Everything drawn comes from this and the size in pixels.
 */
internal data class GraphView(val cx: Double, val cy: Double, val pxPerUnit: Double) {
    fun xOf(column: Double, width: Int) = cx + (column - width / 2.0) / pxPerUnit
    fun yOf(row: Double, height: Int) = cy - (row - height / 2.0) / pxPerUnit
    fun columnOf(x: Double, width: Int) = (x - cx) * pxPerUnit + width / 2.0
    fun rowOf(y: Double, height: Int) = height / 2.0 - (y - cy) * pxPerUnit

    /** Moved by a drag of [dx], [dy] pixels (the paper follows the pointer). */
    fun panned(dx: Double, dy: Double) = copy(cx = limited(cx - dx / pxPerUnit), cy = limited(cy + dy / pxPerUnit))

    /** Zoomed by [factor] with what is at pixel ([px], [py]) staying there; within [MIN_SCALE]..[MAX_SCALE]. */
    fun zoomed(factor: Double, px: Double, py: Double, width: Int, height: Int): GraphView {
        val scale = (pxPerUnit * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        val x = xOf(px, width)
        val y = yOf(py, height)
        return GraphView(limited(x - (px - width / 2.0) / scale), limited(y + (py - height / 2.0) / scale), scale)
    }

    private fun limited(v: Double) = v.coerceIn(-FARTHEST, FARTHEST)

    companion object {
        const val MIN_SCALE = 1e-5
        const val MAX_SCALE = 1e8
        const val FARTHEST = 1e9
    }
}

/**
 * The curves in pixels. Each curve is at most a known number of points, whatever it is:
 * [perColumn] samples for each pixel column (at most [MAX_PER_COLUMN]; columns at most
 * [MAX_COLUMNS]), with one more look at a sudden jump; a point moving with t, at most
 * [maxPoints]. Pure and on any thread; nothing here runs unless the curve or the view changed.
 */
internal object GraphSampling {
    const val MAX_COLUMNS = 4096
    const val MAX_PER_COLUMN = 8
    // A curve far off the picture is cut off here (Skia draws nothing sensible at huge coordinates).
    private const val OUTSIDE = 4.0

    /** Points as x, y pairs in pixels; a pair of NaN breaks the line. [count] floats are used. */
    class Line(val points: FloatArray, val count: Int)

    private class Builder(capacity: Int) {
        val out = FloatArray(capacity)
        var n = 0
        var open = false
        fun add(x: Float, y: Float) {
            if (n + 2 > out.size) return
            out[n++] = x
            out[n++] = y
            open = true
        }
        fun cut() {
            if (!open || n + 2 > out.size) return
            out[n++] = Float.NaN
            out[n++] = Float.NaN
            open = false
        }
        fun line() = Line(out, n)
    }

    /** How many floats a curve of y(x) can take at most (each sample, and a break after it). */
    fun capacityOf(columns: Int, perColumn: Int): Int = (columns.coerceIn(1, MAX_COLUMNS) * perColumn.coerceIn(1, MAX_PER_COLUMN) + 2) * 4

    /** y = [e] over the view: [perColumn] samples a column; a jump to infinity and back (tan x) breaks the line. */
    fun function(e: GraphExpr, vars: DoubleArray, view: GraphView, width: Int, height: Int, perColumn: Int): Line {
        val columns = width.coerceIn(1, MAX_COLUMNS)
        val per = perColumn.coerceIn(1, MAX_PER_COLUMN)
        val b = Builder(capacityOf(columns, per))
        val v = vars.copyOf()
        val xSlot = GraphExpr.slot('x')
        val total = columns * per
        val far = height * OUTSIDE
        var last = Double.NaN
        var lastRow = Double.NaN
        for (i in 0..total) {
            val column = i.toDouble() / per
            val x = view.xOf(column, width)
            v[xSlot] = x
            val y = e.eval(v)
            if (!y.isFinite()) {
                b.cut()
                last = Double.NaN
                lastRow = Double.NaN
                continue
            }
            val row = view.rowOf(y, height)
            if (last.isFinite()) {
                val jump = abs(row - lastRow)
                if (jump > height) {
                    // A real asymptote or a steep line? Look halfway: on a line it is between the two.
                    v[xSlot] = view.xOf(column - 0.5 / per, width)
                    val mid = e.eval(v)
                    val low = minOf(last, y)
                    val high = maxOf(last, y)
                    if (!mid.isFinite() || mid < low || mid > high) b.cut()
                }
                // Both ends far beyond the same edge: nothing to draw between them.
                if (row < -far && lastRow < -far || row > height + far && lastRow > height + far) {
                    b.cut()
                    last = y
                    lastRow = row
                    continue
                }
            }
            b.add(column.toFloat(), row.coerceIn(-far, height + far).toFloat())
            last = y
            lastRow = row
        }
        return b.line()
    }

    /** A point moving with t from [from] to [to], at most [maxPoints] of it: x(t), y(t) by [xy], which gets the variables with t set. */
    private inline fun moving(vars: DoubleArray, view: GraphView, width: Int, height: Int, from: Double, to: Double, maxPoints: Int, xy: (DoubleArray, DoubleArray) -> Unit): Line {
        val points = maxPoints.coerceIn(2, MAX_COLUMNS * MAX_PER_COLUMN)
        val b = Builder((points + 2) * 4)
        val v = vars.copyOf()
        val tSlot = GraphExpr.slot('t')
        val at = DoubleArray(2)
        val jump = (width + height).toDouble()
        val far = (width + height) * OUTSIDE
        var lastX = Double.NaN
        var lastY = Double.NaN
        for (i in 0 until points) {
            v[tSlot] = from + (to - from) * i / (points - 1)
            xy(v, at)
            val px = view.columnOf(at[0], width)
            val py = view.rowOf(at[1], height)
            if (!px.isFinite() || !py.isFinite()) {
                b.cut()
                lastX = Double.NaN
                continue
            }
            if (lastX.isFinite() && (abs(px - lastX) > jump || abs(py - lastY) > jump)) b.cut()
            b.add(px.coerceIn(-far, far).toFloat(), py.coerceIn(-far, far).toFloat())
            lastX = px
            lastY = py
        }
        return b.line()
    }

    fun parametric(x: GraphExpr, y: GraphExpr, vars: DoubleArray, view: GraphView, width: Int, height: Int, from: Double, to: Double, maxPoints: Int): Line =
        moving(vars, view, width, height, from, to, maxPoints) { v, at ->
            at[0] = x.eval(v)
            at[1] = y.eval(v)
        }

    fun polar(r: GraphExpr, vars: DoubleArray, view: GraphView, width: Int, height: Int, from: Double, to: Double, maxPoints: Int): Line {
        val tSlot = GraphExpr.slot('t')
        return moving(vars, view, width, height, from, to, maxPoints) { v, at ->
            val radius = r.eval(v)
            at[0] = radius * Math.cos(v[tSlot])
            at[1] = radius * Math.sin(v[tSlot])
        }
    }

    /** A step of 1, 2 or 5 times a power of ten so that lines stand at least [minPixels] apart. */
    fun step(pxPerUnit: Double, minPixels: Double): Double {
        val raw = minPixels / pxPerUnit
        val power = 10.0.pow(floor(log10(raw)))
        val m = raw / power
        return power * when {
            m <= 1.0 -> 1.0
            m <= 2.0 -> 2.0
            m <= 5.0 -> 5.0
            else -> 10.0
        }
    }

    /** The grid's lines from [low] to [high] every [step], at most [most] of them (none rather than endless). */
    fun ticks(low: Double, high: Double, step: Double, most: Int = 128): DoubleArray {
        if (!(step > 0) || !low.isFinite() || !high.isFinite() || high < low) return DoubleArray(0)
        val first = ceil(low / step)
        val last = floor(high / step)
        val n = last - first + 1
        if (n <= 0 || n > most) return DoubleArray(0)
        return DoubleArray(n.toInt()) { (first + it) * step }
    }
}
