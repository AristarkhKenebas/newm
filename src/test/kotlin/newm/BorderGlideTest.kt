package newm

import dev.caulis.core.Curve
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The focus border's glide: it goes on from what is shown, never jumps, ends on the window. */
class BorderGlideTest {
    private val a = Box(0.0, 0.0, 800.0, 1000.0)
    private val b = Box(960.0, 0.0, 800.0, 1000.0)
    private val frame = 16_666_667L

    private fun near(x: Box, y: Box, by: Double) = assertTrue(abs(x.x - y.x) <= by && abs(x.w - y.w) <= by, "$x and $y differ by more than $by")

    @Test
    fun `it starts where it was and ends exactly on the window`() {
        val g = BorderGlide(a, 0.25, Curve.EASE_OUT)
        near(a, g.at(b, 1_000_000_000L), 100.0)
        assertEquals(b, g.at(b, 1_000_000_000L + 300_000_000L))
        assertTrue(g.over(1_000_000_000L + 300_000_000L))
    }

    @Test
    fun `a new target goes on from the place shown, at every moment of rapid changes`() {
        // The pointer goes back and forth every 50 ms; each frame is compared with the one before.
        var now = 1_000_000_000L
        var target = b
        var g = BorderGlide(a, 0.25, Curve.bezier(0.05, 0.9, 0.1, 1.05))
        var last = a
        var biggest = 0.0
        for (f in 0 until 60) {
            now += frame
            if (f > 0 && f % 3 == 0) {
                // Its speed comes along, as in FocusBorders.
                val shown = g.at(target, now - frame)
                target = if (target === b) a else b
                g = BorderGlide(shown, 0.25, Curve.bezier(0.05, 0.9, 0.1, 1.05))
                last = shown
            }
            val p = g.at(target, now)
            biggest = maxOf(biggest, abs(p.x - last.x))
            last = p
        }
        // (A fast curve moves far in a frame, but no frame crosses the whole way from where it was.)
        assertTrue(biggest < 960.0 * 0.6, "the biggest step: $biggest")
    }

    @Test
    fun `the first frame after a retarget is right at the place shown`() {
        val g = BorderGlide(a, 0.25, Curve.bezier(0.42, 0.0, 0.58, 1.0))
        val p0 = g.at(b, 5_000_000_000L)
        near(a, p0, 5.0)
    }

    @Test
    fun `the speed it came with fades and is bounded`() {
        val fast = Box(100000.0, 0.0, 0.0, 0.0)
        val g = BorderGlide(a, 0.25, Curve.LINEAR, fast)
        g.at(a, 1_000_000_000L)
        val mid = g.at(a, 1_000_000_000L + 60_000_000L)
        assertTrue(mid.x <= BorderGlide.MAX_DRIFT + 0.001 && mid.x > 0.0, "$mid")
        assertEquals(a, g.at(a, 1_000_000_000L + 400_000_000L))
    }

    @Test
    fun `pixels round the edges`() {
        val p = BorderGlide.pixels(Box(10.4, 0.0, 100.2, 50.0))
        assertEquals(10, p[0])
        assertEquals(101, p[2]) // (10.4 + 100.2 = 110.6, so 111; less 10)
    }

    @Test
    fun `a window moving and zooming meanwhile carries the glide along`() {
        val g = BorderGlide(a, 1.0, Curve.LINEAR)
        val t0 = 1_000_000_000L
        val start = b
        g.at(start, t0)
        // Half way, the camera has made the window half as big: half of the way is left, at half the size.
        val half = Box(100.0, 50.0, 400.0, 500.0)
        val at = g.at(half, t0 + 500_000_000L)
        val left = 0.5 * 0.5
        near(at, Box(100.0 + (a.x - b.x) * left, 50.0, 400.0 + (a.w - b.w) * left, 500.0), 8.0)
        assertEquals(half, g.at(half, t0 + 1_100_000_000L), "it ends on the window")
    }
}
