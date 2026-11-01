package newm

import dev.caulis.core.Curve

/**
 * The focus border on its way from where it was drawn last ([from]) to a window, whose place may
 * change meanwhile (the target is asked for at each frame, so the border ends exactly on the
 * window). It glides relative to the window: what is left of the way is an offset from the
 * window's place now, growing and shrinking as the window does, so a zoom or a camera move at the
 * same time carries the border along instead of leaving it behind. A new target makes a new glide
 * starting at what was shown: the border never jumps nor starts over from an old place. What it
 * was moving with, compared to its window ([velocity], units a second), fades out during the
 * glide, at most [MAX_DRIFT] units of it, so a turn is soft.
 */
internal class BorderGlide(val from: Box, val seconds: Double, val curve: Curve, val velocity: Box = Box.ZERO) {
    private var start = -1L

    // The window's place at the glide's first frame, and the way from there to [from].
    private var base: Box? = null
    private var offset = Box.ZERO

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
        } catch (e: Exception) {
            dev.caulis.log.Logger("appearance").warn("The focus border's curve failed (a straight line instead): $e")
            t
        }
        val first = base ?: target.also {
            base = it
            offset = Box(from.x - it.x, from.y - it.y, from.w - it.w, from.h - it.h)
        }
        // How much the window grew since: the rest of the way grows along.
        val sx = if (first.w > 0.0) target.w / first.w else 1.0
        val sy = if (first.h > 0.0) target.h / first.h else 1.0
        // (Zero at both ends, its slope at the start being 1: the velocity it came with.)
        val h = t * (1 - t) * (1 - t) * seconds
        fun of(at: Double, way: Double, scale: Double, v: Double) = at + way * scale * (1 - c) + (v * h).coerceIn(-MAX_DRIFT, MAX_DRIFT)
        return Box(of(target.x, offset.x, sx, velocity.x), of(target.y, offset.y, sy, velocity.y), of(target.w, offset.w, sx, velocity.w), of(target.h, offset.h, sy, velocity.h))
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
