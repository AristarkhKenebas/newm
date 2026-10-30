package newm

import dev.caulis.core.Curve

/**
 * The focus border on its way from where it was drawn last ([from]) to a window, whose place may
 * change meanwhile (the target is asked for at each frame, so the border ends exactly on the
 * window). A new target makes a new glide starting at what was shown: the border never jumps
 * nor starts over from an old place. What it was moving with ([velocity], units a second) fades
 * out during the glide, at most [MAX_DRIFT] units of it, so a turn is soft.
 */
internal class BorderGlide(val from: Box, val seconds: Double, val curve: Curve, val velocity: Box = Box.ZERO) {
    private var start = -1L

    // (Its time starts with its first frame: else a slow first frame would skip its beginning.)
    private fun elapsed(now: Long): Double {
        if (start < 0) start = now - FIRST_STEP
        return (now - start) / 1e9
    }

    /** True once its time is over (at [now]). */
    fun over(now: Long): Boolean = start >= 0 && (now - start) / 1e9 >= seconds

    /** Where the border is at [now], the window being at [target]. */
    fun at(target: Box, now: Long): Box {
        val t = if (seconds <= 0.0) 1.0 else (elapsed(now) / seconds).coerceIn(0.0, 1.0)
        if (t >= 1.0) return target
        val c = try {
            curve.at(t)
        } catch (_: Exception) {
            t
        }
        // (Zero at both ends, its slope at the start being 1: the velocity it came with.)
        val h = t * (1 - t) * (1 - t) * seconds
        fun of(a: Double, b: Double, v: Double) = a + (b - a) * c + (v * h).coerceIn(-MAX_DRIFT, MAX_DRIFT)
        return Box(of(from.x, target.x, velocity.x), of(from.y, target.y, velocity.y), of(from.w, target.w, velocity.w), of(from.h, target.h, velocity.h))
    }

    companion object {
        const val MAX_DRIFT = 48.0
        private const val FIRST_STEP = 8_000_000L

        /** The speed between two boxes shown [seconds] apart (none over a long pause). */
        fun speed(a: Box, b: Box, seconds: Double): Box =
            if (seconds <= 0.0 || seconds > 0.1) Box.ZERO
            else Box((b.x - a.x) / seconds, (b.y - a.y) / seconds, (b.w - a.w) / seconds, (b.h - a.h) / seconds)

        /** The pixels of [b] with its edges rounded, not its size: its far side does not wobble as it moves. */
        fun pixels(b: Box): IntArray {
            val left = Math.round(b.x).toInt()
            val top = Math.round(b.y).toInt()
            return intArrayOf(left, top, Math.round(b.x + b.w).toInt() - left, Math.round(b.y + b.h).toInt() - top)
        }
    }
}
