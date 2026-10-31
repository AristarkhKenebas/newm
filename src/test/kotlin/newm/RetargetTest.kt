package newm

import kotlin.test.Test
import kotlin.test.assertTrue

/** A new animation takes over at once, from where things are on the screen. */
class RetargetTest {
    private fun settings(retarget: Boolean) = mapOf("animations" to mapOf("enabled" to true, "millis" to 1500, "retarget" to retarget))

    // The first window's place over [millis], sampled; and how long until the view starts going back.
    private fun T.sample(millis: Long): List<Int> {
        val w = window("a")
        val out = ArrayList<Int>()
        val end = System.nanoTime() + millis * 1_000_000
        while (System.nanoTime() < end) {
            out += onLoop { caulis.desktop.shownRect(w)?.width ?: Int.MIN_VALUE }
            Thread.sleep(16)
        }
        return out
    }

    @Test
    fun `turning back mid way is at once and without a jump`() = withNewm(settings(true)) { t ->
        t.open("a")
        t.open("b")
        Thread.sleep(2500) // (settled)
        val start = t.onLoop { t.caulis.desktop.shownRect(t.window("a"))!!.width }
        t.onLoop { t.layout.basicScale(1) }
        val going = t.sample(500)
        val mid = going.last()
        assertTrue(mid != start, "it is on its way: $start, $going")
        t.onLoop { t.layout.basicScale(-1) }
        val back = t.sample(500)
        val widest = (going + back).zipWithNext { x, y -> Math.abs(x - y) }.max()
        // (No frame jumps: at 1500 ms for one monitor's width far less than a fifth of it a step.)
        assertTrue(widest < 200, "a jump of $widest: $going $back")
        // Already going back within this half second, not after the first ended.
        val moved = back.last() - mid
        val towards = start - mid
        assertTrue(moved != 0 && moved * towards > 0, "it turned back: from $mid towards $start, $back")
    }
}
