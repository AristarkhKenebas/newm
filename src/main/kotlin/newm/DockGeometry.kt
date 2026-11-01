package newm

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/** The Dock's sums, in units along its length (nothing of Compose here). */
internal object DockGeometry {
    /** The icons' size so that [count] of them fit in [room]: [wanted], or smaller (never below 16). */
    fun fitted(wanted: Float, count: Int, spacing: Float, padding: Float, room: Float): Float {
        if (count <= 0) return wanted
        val most = (room - 2 * padding - spacing * (count - 1)) / count
        return minOf(wanted, most).coerceAtLeast(16f)
    }

    /** How much an icon whose middle is [distance] away from the pointer grows, 0..1: most under it, none past [reach]. */
    fun growth(distance: Float, reach: Float): Float {
        if (reach <= 0f) return 0f
        val d = abs(distance) / reach
        if (d >= 1f) return 0f
        val c = cos(d * PI.toFloat() / 2)
        return c * c
    }

    /**
     * The sizes of [count] icons with the pointer [at] (from the row's middle, as it is at rest)
     * and [hover] (0..1) how far it has grown. At rest each is [base], and the pointer never
     * chases what moves under it: the distances are those of the row at rest.
     */
    fun sizes(count: Int, base: Float, spacing: Float, magnification: Float, range: Float, at: Float, hover: Float): FloatArray {
        val step = base + spacing
        val first = -(count - 1) / 2f * step
        return FloatArray(count) { i ->
            base * (1f + (magnification - 1f) * hover * growth(at - (first + i * step), range * step))
        }
    }

    /** The icon at [at] (from the row's middle) in a row of [sizes], or -1 outside it. */
    fun indexAt(sizes: FloatArray, spacing: Float, at: Float): Int {
        val whole = sizes.sum() + spacing * (sizes.size - 1)
        var from = -whole / 2
        for (i in sizes.indices) {
            if (at >= from - spacing / 2 && at < from + sizes[i] + spacing / 2) return i
            from += sizes[i] + spacing
        }
        return -1
    }

    /** The length of the Dock's picture for [count] icons, in steps of eight: it is not made anew for each program opening. */
    fun sceneLength(count: Int, base: Float, spacing: Float, padding: Float, magnification: Float, range: Float, monitor: Int): Int {
        val slots = ((count.coerceAtLeast(1) + 7) / 8) * 8
        val extra = base * (magnification - 1f) * (range + 1f)
        return minOf(monitor.toFloat(), slots * (base + spacing) + 2 * padding + extra + 2 * SHADOW).toInt()
    }

    /** Room around the shelf for its shadow. */
    const val SHADOW = 16f

    /** Whether program [appId] is what [pin] names: the same, or its last part ("firefox", "org.mozilla.firefox"). */
    fun sameProgram(pin: String, appId: String): Boolean {
        val a = pin.lowercase().removeSuffix(".desktop")
        val b = appId.lowercase()
        return a == b || a == b.substringAfterLast('.') || a.substringAfterLast('.') == b
    }
}
