package newm

import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** The focus border goes with its window at every frame of anything that moves the window. */
class BorderFollowsTest {
    @AfterTest
    fun reset() = Config.loadConfig(emptyMap())

    // Slow animations, so there are many frames to look at.
    private fun slow(onChange: Boolean) = mapOf(
        "animations" to mapOf("preset" to "newm", "overview" to mapOf("millis" to 1000), "camera" to mapOf("millis" to 1000)),
        "focus" to mapOf("animate_on_change" to onChange, "distance" to 4.0),
    )

    private class Frame(val place: dev.caulis.core.WindowPlace, val box: Box, val window: String?, val at: Long)

    // How far the border is from around its window: its middle off, and any difference between its sides.
    private fun off(f: Frame): Double {
        val dx = (f.box.w - f.place.width) / 2
        val dy = (f.box.h - f.place.height) / 2
        return listOf(abs(f.box.x - (f.place.x - dx)), abs(f.box.y - (f.place.y - dy)), abs(dx - dy), (abs(dx) - 4.0).coerceAtLeast(0.0)).max()
    }

    private fun record(t: T, seconds: Double, action: () -> Unit): List<Frame> {
        val frames = java.util.Collections.synchronizedList(ArrayList<Frame>())
        t.onLoop { t.layout.focusBorders.onDrawn = { p, b -> frames += Frame(p, b, t.layout.focusBorders.currentView?.window?.title, System.nanoTime()) } }
        t.onLoop { action() }
        Thread.sleep((seconds * 1000).toLong())
        t.onLoop { t.layout.focusBorders.onDrawn = null }
        return frames.toList()
    }

    private fun assertFollows(frames: List<Frame>, what: String) {
        val sizes = frames.map { it.place.width }.distinct()
        assertTrue(sizes.size > 5, "$what: the window really changes size while recorded (${sizes.size})")
        val worst = frames.maxOf { off(it) }
        assertTrue(worst < 0.01, "$what: the border is off its window by up to $worst")
    }

    @Test
    fun `overview in and out - the border stays on its window at every frame`() {
        for (onChange in listOf(false, true)) withNewm(slow(onChange)) { t ->
            t.open("w1")
            t.open("w2")
            t.settle()
            Thread.sleep(1200)
            assertFollows(record(t, 1.3) { t.layout.toggleOverview() }, "in, animate_on_change=$onChange")
            assertFollows(record(t, 1.3) { t.layout.toggleOverview() }, "out, animate_on_change=$onChange")
        }
    }

    @Test
    fun `the focus changing during a zoom - the border glides relative to the moving window, never left behind`() = withNewm(slow(true)) { t ->
        t.open("w1")
        t.open("w2")
        Thread.sleep(1200)
        val frames = record(t, 1.3) {
            t.layout.toggleOverview()
            // A quarter of the way, the other window gets the focus (the pointer came onto it, the windows moved under it).
            val other = t.layout.viewOf(t.window("w1"))!!
            t.caulis.post { Thread.ofVirtual().start { Thread.sleep(250); t.caulis.post { other.focus() } } }
        }
        val onOther = frames.filter { it.window == "w1" }
        assertTrue(onOther.size > 5, "the focus went to the other window: ${frames.size} frames, ${onOther.size} on it")
        // The glide's own time (focus { animTime }, 0.3 s) of the 1 s zoom: after it, on the window while it still shrinks.
        val after = onOther.filter { it.at - onOther.first().at > 400_000_000L }
        assertTrue(after.map { it.place.width }.distinct().size > 3, "the zoom goes on after the glide")
        assertTrue(after.maxOf { off(it) } < 0.01, "on its window once the glide is over: ${after.maxOf { off(it) }}")
        // The offset only shrinks: the size of the border stays near the window's, as it has been since the focus changed.
        val first = off(onOther.first())
        assertTrue(onOther.all { off(it) <= first + 8 }, "the border never gets further from its window ($first at first, ${onOther.maxOf { off(it) }} at most)")
    }

    @Test
    fun `zoomed out, the border's distance shrinks with the windows, down to its floor`() {
        withNewm(slow(false)) { t ->
            t.open("w1")
            t.open("w2")
            Thread.sleep(1200)
            val frames = record(t, 1.3) { t.layout.toggleOverview() }
            val zoomedIn = frames.first()
            val zoomedOut = frames.last()
            assertTrue((zoomedIn.box.w - zoomedIn.place.width) / 2 > 3.5, "as set at first")
            assertTrue(zoomedOut.place.width < zoomedIn.place.width, "zoomed out")
            val d = (zoomedOut.box.w - zoomedOut.place.width) / 2
            assertTrue(d < 3.5 && d >= 4.0 * 0.4 - 0.01, "smaller, but not less than its floor: $d")
        }
        withNewm(mapOf("focus" to mapOf("scale_with_zoom" to false)) + slow(false).filterKeys { it != "focus" }) { t ->
            t.open("w1")
            t.open("w2")
            Thread.sleep(1200)
            val last = record(t, 1.3) { t.layout.toggleOverview() }.last()
            assertTrue(abs((last.box.w - last.place.width) / 2 - 4.0) < 0.01, "off: as set")
        }
    }

    @Test
    fun `the border follows a window being moved, and may stay hidden as before`() {
        fun moved(settings: Map<String, Any?>) = run {
            var frames = emptyList<Frame>()
            withNewm(settings + mapOf("gesture_bindings" to mapOf("move_resize" to listOf(null, "move-1", "swipe-2")))) { t ->
                t.open("w1")
                t.open("w2")
                Thread.sleep(1200)
                val g = NewmGesture("move-1")
                frames = record(t, 0.0) { assertTrue(t.layout.gesture(g), "the drag is taken") }
                val all = java.util.Collections.synchronizedList(ArrayList<Frame>())
                t.onLoop { t.layout.focusBorders.onDrawn = { p, b -> all += Frame(p, b, null, System.nanoTime()) } }
                for (n in 1..40) {
                    t.onLoop { g.update(mapOf("delta_x" to n * 0.005, "delta_y" to n * 0.005, "delta2_s" to 0.0)) }
                    Thread.sleep(16)
                }
                t.onLoop { t.layout.focusBorders.onDrawn = null }
                frames = all.toList()
                t.onLoop { g.terminate() }
                t.settle()
            }
            frames
        }
        val follows = moved(slow(false))
        assertTrue(follows.map { it.place.x }.distinct().size > 3, "it moves, its border drawn: ${follows.size} frames")
        assertTrue(follows.maxOf { off(it) } < 0.01, "on it at each frame")
        val hidden = moved(mapOf("focus" to mapOf("hide_while_moving" to true)))
        assertTrue(hidden.size <= 2, "hidden once the drag runs: ${hidden.size} frames") // (the drag starts with the next frame)
    }
}
