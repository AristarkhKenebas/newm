package newm

import dev.caulis.wm.Caulis
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** How things move, by the numbers of each frame: no jumps, nothing waits, nothing left running. */
class MotionTest {
    private fun settings(slowdown: Double = 4.0, extra: Map<String, Any?> = emptyMap()) = mapOf(
        "animations" to mapOf("preset" to "newm", "slowdown" to slowdown),
        "focus" to mapOf("distance" to 4.0),
        "swipe" to mapOf("gesture_factor" to 4.0),
        "gesture_bindings" to mapOf("swipe" to listOf(null, "swipe-3")),
    ) + extra

    private fun Caulis.small() {
        headlessMonitors = 1
        monitor("HEADLESS-1") { mode(960, 540); scale = 1.0 }
    }

    private fun T.still() = eventually {
        onLoop {
            assertFalse(layout.animatingNow(), "parts on their way")
            assertFalse(layout.walls.sliding)
            assertFalse(layout.focusBorders.animating, "the border")
        }
    }

    private fun T.assertAtRestAndCheap() {
        still()
        eventually {
            onLoop {
                assertEquals(0, layout.framesHeld, "no frames held on")
                assertFalse(layout.queueTicking, "the queue asleep")
            }
        }
    }

    @Test
    fun `the border fades as the launcher comes and goes, and it ends costing nothing`() = withNewm(settings(), { small() }) { t ->
        t.painter().use { p ->
            p.open("a", 0xC04040)
            t.eventually { assertEquals("a", t.focused()) }
            t.still()
            val drawn = java.util.concurrent.atomic.AtomicInteger()
            t.onLoop {
                t.layout.focusBorders.onDrawn = { _, _ -> drawn.incrementAndGet() }
                t.layout.damage()
            }
            t.eventually { assertTrue(drawn.get() >= 1, "drawn at all before: view ${t.onLoop { t.layout.focusBorders.currentView }}, placed ${t.onLoop { t.caulis.desktop.shownRect(t.window("a")) }}") }
            drawn.set(0)
            t.onLoop { t.layout.enterLauncherOverlay() }
            // (The launcher's first picture may hold the loop for a while on software; the fade counts from the first frame after.)
            t.eventually { assertTrue(drawn.get() >= 2, "still drawn, fading, after the launcher came: ${drawn.get()} frames") }
            Thread.sleep(2000)
            drawn.set(0)
            Thread.sleep(200)
            assertEquals(0, drawn.get(), "gone once it faded")
            t.onLoop { t.layout.exitOverlay() }
            t.eventually { assertTrue(drawn.get() >= 2, "back, fading in") }
            t.onLoop { t.layout.focusBorders.onDrawn = null }
            t.assertAtRestAndCheap()
        }
    }

    @Test
    fun `a closing window leaves its picture for a while, then nothing`() = withNewm(settings(), { small() }) { t ->
        t.client.paint(0xE00000)
        val w = t.open("red")
        t.still()
        Thread.sleep(4500) // (the start's fading in over)
        fun reds(frame: IntArray) = frame.count { val r = (it shr 16) and 255; val g = (it shr 8) and 255; val b = it and 255; r > 90 && r > 2 * g && r > 2 * b }
        assertTrue(reds(t.shotOf()) > 1000, "seen")
        w.close()
        Thread.sleep(100)
        assertTrue(reds(t.shotOf()) > 1000, "its last picture")
        t.assertAtRestAndCheap()
        Thread.sleep(800)
        assertEquals(0, reds(t.shotOf()), "gone")
    }

    @Test
    fun `off, a closing window is simply gone`() = withNewm(mapOf("animations" to mapOf("preset" to "none")), { small() }) { t ->
        t.client.paint(0xE00000)
        val w = t.open("red")
        w.close()
        Thread.sleep(150)
        fun reds(frame: IntArray) = frame.count { val r = (it shr 16) and 255; val g = (it shr 8) and 255; val b = it and 255; r > 90 && r > 2 * g && r > 2 * b }
        assertEquals(0, reds(t.shotOf()))
    }

    @Test
    fun `fingers during an animation are taken at once and nothing jumps`() = withNewm(settings(6.0), { small() }) { t ->
        t.painter().use { p ->
            p.open("a", 0xC04040)
            t.eventually { assertEquals("a", t.focused()) }
            p.open("b", 0x3060C0)
            t.eventually { assertEquals("b", t.focused()) }
            Thread.sleep(2500)
            t.still()
            val g = NewmGesture("swipe-3")
            val film = t.film("fingers-during", 1.6) {
                t.layout.basicScale(1)
            }.let { first ->
                assertTrue(t.onLoop { t.layout.animatingNow() }, "still under way")
                first
            }
            assertTrue(t.onLoop { t.layout.gesture(g) }, "taken at once")
            assertNotNull(t.onLoop { t.layout.overlay }, "the overlay is there at once, nothing waited")
            val after = t.film("fingers-after", 1.0) {}
            assertEquals(emptyList(), Film("all", film.frames + after.frames).allJumps(40), "no jump")
            t.onLoop { g.terminate() }
            t.assertAtRestAndCheap()
        }
    }

    @Test
    fun `new fingers during the snap of the last ones are taken too`() = withNewm(settings(6.0), { small() }) { t ->
        t.painter().use { p ->
            p.open("a", 0xC04040)
            t.eventually { assertEquals("a", t.focused()) }
            p.open("b", 0x3060C0)
            t.eventually { assertEquals("b", t.focused()) }
            Thread.sleep(2500)
            t.still()
            val first = NewmGesture("swipe-3")
            assertTrue(t.onLoop { t.layout.gesture(first) })
            t.eventually { assertNotNull(t.onLoop { t.layout.overlay }) }
            for (n in 1..10) {
                t.onLoop { first.update(mapOf("delta_x" to n * 0.01, "delta_y" to 0.0, "delta2_s" to 0.0)) }
                Thread.sleep(16)
            }
            t.onLoop { first.terminate() }
            t.eventually { assertNotNull(t.onLoop { t.layout.destroyingOverlay }, "its exit under way") }
            val second = NewmGesture("swipe-3")
            assertTrue(t.onLoop { t.layout.gesture(second) }, "not lost")
            val o = t.onLoop { t.layout.overlay }
            assertTrue(o is SwipeOverlay && t.onLoop { t.layout.destroyingOverlay } == null, "the new one")
            t.onLoop { second.terminate() }
            t.assertAtRestAndCheap()
        }
    }

    @Test
    fun `a key right after a window closed does not wait for the closing`() = withNewm(settings(10.0), { small() }) { t ->
        t.painter().use { p ->
            p.open("a", 0xC04040)
            t.eventually { assertEquals("a", t.focused()) }
            val b = p.open("b", 0x3060C0)
            t.eventually { assertEquals("b", t.focused()) }
            Thread.sleep(3500)
            t.still()
            b.close()
            t.eventually { assertTrue(t.onLoop { t.layout.animatingNow() }) }
            val before = t.view()
            t.onLoop { t.layout.basicScale(1) }
            // (3 s for each at this slowdown: the new state counts within a moment.)
            t.eventually { assertTrue(t.view() != before) }
            Thread.sleep(200)
            assertTrue(t.view() != before, "at once, not after the closing's three seconds")
        }
    }

    @Test
    fun `turning back keeps going - no corner in the speed`() = withNewm(settings(5.0), { small() }) { t ->
        t.painter().use { p ->
            p.open("a", 0xC04040)
            t.eventually { assertEquals("a", t.focused()) }
            p.open("b", 0x3060C0)
            Thread.sleep(2500)
            t.still()
            t.onLoop { t.layout.basicScale(1) }
            Thread.sleep(220)
            val film = t.film("turn", 1.0) { t.layout.basicScale(-1) }
            assertEquals(emptyList(), film.allJumps(30), "no jump")
        }
    }

    @Test
    fun `made floating, it goes to its size, a late picture is no jump at the end`() = withNewm(settings(5.0), { small() }) { t ->
        t.painter(lag = 120).use { p ->
            val a = p.open("a", 0xC04040)
            t.eventually { assertEquals("a", t.focused()) }
            Thread.sleep(2500)
            t.still()
            val film = t.film("float-lag", 2.6) { t.layout.toggleFocusedViewFloating() }
            assertEquals(emptyList(), film.jumps("a", 12), "no jump")
            val rest = film.track("a").last().second!!
            assertTrue(rest.width < 930, "came out smaller: $rest")
            // The program draws another size by itself, on its way or not: its place goes along.
            t.still()
            a.resizeItself(300, 200)
            t.eventually { assertEquals(300, t.onLoop { t.caulis.desktop.shownRect(t.window("a"))!!.width }) }
            t.assertAtRestAndCheap()
        }
    }

    @Test
    fun `a program's new picture during a floating window's way changes where it goes`() = withNewm(settings(8.0), { small() }) { t ->
        t.painter().use { p ->
            val a = p.open("a", 0xC04040)
            t.eventually { assertEquals("a", t.focused()) }
            Thread.sleep(3500)
            t.still()
            t.onLoop { t.layout.toggleFocusedViewFloating() }
            Thread.sleep(300)
            assertTrue(t.onLoop { t.layout.animatingNow() }, "on its way")
            a.resizeItself(300, 200)
            val rest = t.film("float-buffer", 3.0) {}
            assertEquals(emptyList(), rest.jumps("a", 60), "no jump")
            assertEquals(300, rest.track("a").last().second!!.width)
        }
    }

    @Test
    fun `off, there is no frame in between and nothing runs`() = withNewm(mapOf("animations" to mapOf("preset" to "none")), { small() }) { t ->
        t.client.paint(0x808080)
        t.open("a")
        t.open("b")
        t.onLoop { t.layout.basicScale(1) }
        t.assertAtRestAndCheap()
        assertNull(t.onLoop { t.layout.overlay })
        assertTrue(abs(NewmAnimations["camera"].seconds) < 1e-9)
    }
}

// The picture of the first monitor now.
@OptIn(dev.caulis.log.InternalCaulisApi::class)
internal fun T.shotOf(): IntArray = onLoop {
    val d = caulis.desktop
    val m = d.monitors[0]
    val target = d.renderer.createTarget(m.pixelWidth, m.pixelHeight)
    try {
        d.capture(target, false, m)
        java.lang.foreign.Arena.ofConfined().use { arena ->
            val bytes = arena.allocate(m.pixelWidth.toLong() * m.pixelHeight * 4, 4)
            target.readPixels(bytes, m.pixelWidth * 4)
            IntArray(m.pixelWidth * m.pixelHeight) { bytes.getAtIndex(java.lang.foreign.ValueLayout.JAVA_INT_UNALIGNED, it.toLong()) }
        }
    } finally {
        target.close()
    }
}
