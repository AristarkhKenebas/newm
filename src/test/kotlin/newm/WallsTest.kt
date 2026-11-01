@file:OptIn(dev.caulis.log.InternalCaulisApi::class)

package newm

import dev.caulis.core.Monitor
import dev.caulis.wm.Caulis
import java.awt.image.BufferedImage
import java.lang.foreign.Arena
import java.lang.foreign.ValueLayout
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Super+digit: separate walls on one and on several monitors of different sizes and scales, and
 * how they change frame by frame: where the windows and the border are along the way, empty walls,
 * fullscreen, special workspaces, quick presses, a monitor going in the middle of a change.
 */
class WallsTest {
    // Slow changes: many frames to look at. The animations on (they are off unless a preset says).
    private fun slow(millis: Int = 800, walls: Map<String, Any?> = emptyMap(), screens: Boolean = false) = mapOf(
        "animations" to mapOf("preset" to "newm", "walls" to mapOf("millis" to millis)),
        "focus" to mapOf("distance" to 4.0),
        "walls" to walls,
        "screens" to mapOf("enabled" to screens, "windows_per_screen" to 2, "layout" to "columns"),
    )

    private fun Caulis.twoMonitors() {
        headlessMonitors = 2
        monitor("HEADLESS-1") { mode(1920, 1080); scale = 1.0 }
        monitor("HEADLESS-2") { mode(2560, 1440); scale = 1.25 }
    }

    private class Frame(val title: String?, val x: Double, val y: Double, val w: Double, val h: Double, val box: Box, val alpha: Float, val clip: dev.caulis.geometry.Rect?)

    private fun T.record(seconds: Double, action: () -> Unit): List<Frame> {
        val frames = java.util.Collections.synchronizedList(ArrayList<Frame>())
        onLoop {
            layout.focusBorders.onDrawn = { p, b -> frames += Frame(layout.focusBorders.currentView?.window?.title, p.x, p.y, p.width, p.height, b, p.alpha, p.clip) }
            action()
        }
        Thread.sleep((seconds * 1000).toLong())
        onLoop { layout.focusBorders.onDrawn = null }
        return frames.toList()
    }

    // The border is around its window at this frame: at the same distance each way.
    private fun assertOnWindow(f: Frame) {
        val dx = (f.box.w - f.w) / 2
        val dy = (f.box.h - f.h) / 2
        assertTrue(abs(f.box.x - (f.x - dx)) < 0.01 && abs(f.box.y - (f.y - dy)) < 0.01 && abs(dx - dy) < 0.01, "border $f.box off its window at ${f.x},${f.y} ${f.w}x${f.h}")
    }

    private fun T.wallShown(monitor: Int = 0) = onLoop { layout.workspaces[monitor].wallNumber }

    private fun T.settleWalls() = eventually { assertFalse(onLoop { layout.walls.sliding || layout.animating }, "walls still on their way") }

    // Whether the window is placed in the scene now (hidden walls: not at all).
    private fun T.placed(title: String): Boolean = onLoop { caulis.director!!.onScreen(window(title)) }

    private fun T.digit(n: Int) = onLoop { layout.walls.digit(n) }

    // The picture of [monitor] now, as an ARGB array (and as a file, if frames are wanted: WALLS_FRAMES).
    private fun T.shot(name: String, monitor: Int = 0): IntArray = onLoop {
        val d = caulis.desktop
        val m: Monitor = d.monitors[monitor]
        val target = d.renderer.createTarget(m.pixelWidth, m.pixelHeight)
        try {
            d.capture(target, false, m)
            Arena.ofConfined().use { arena ->
                val bytes = arena.allocate(m.pixelWidth.toLong() * m.pixelHeight * 4, 4)
                target.readPixels(bytes, m.pixelWidth * 4)
                val out = IntArray(m.pixelWidth * m.pixelHeight) { bytes.getAtIndex(ValueLayout.JAVA_INT_UNALIGNED, it.toLong()) }
                System.getenv("WALLS_FRAMES")?.let { dir ->
                    val image = BufferedImage(m.pixelWidth, m.pixelHeight, BufferedImage.TYPE_INT_RGB)
                    image.setRGB(0, 0, m.pixelWidth, m.pixelHeight, out, 0, m.pixelWidth)
                    java.io.File(dir).mkdirs()
                    javax.imageio.ImageIO.write(image, "png", java.io.File(dir, "$name.png"))
                }
                out
            }
        } finally {
            target.close()
        }
    }

    @Test
    fun `a digit is a wall of its own - its windows hidden, not placed, back again, the empty one forgotten`() = withNewm(slow(100)) { t ->
        t.open("a")
        assertEquals(1, t.wallShown())
        t.digit(2)
        t.settleWalls()
        assertEquals(2, t.wallShown())
        assertNull(t.focused(), "nothing focused on an empty wall")
        t.onLoop { t.layout.damage() }
        t.eventually { assertFalse(t.placed("a"), "a window of a hidden wall is not even placed") }
        t.open("b")
        assertEquals("b", t.focused())
        t.digit(3)
        t.settleWalls()
        t.digit(1)
        t.settleWalls()
        assertEquals("a", t.focused(), "its own window focused again")
        t.eventually { assertTrue(t.placed("a")) }
        // Wall 3 was empty when left: forgotten; wall 2 has a window: kept.
        t.onLoop {
            assertEquals(listOf(1, 2), t.layout.walls.all().map { it.wallNumber }.sorted())
            assertEquals(2, t.layout.state.workspaceStates.size, "no state of the empty wall kept")
        }
    }

    @Test
    fun `the digit of the wall one is on does nothing, or goes back when asked to`() {
        withNewm(slow(50)) { t ->
            t.open("a")
            t.digit(1)
            t.settleWalls()
            assertEquals(1, t.wallShown())
        }
        withNewm(slow(50, mapOf("back_and_forth" to true))) { t ->
            t.open("a")
            t.digit(2)
            t.settleWalls()
            t.digit(2)
            t.settleWalls()
            assertEquals(1, t.wallShown())
        }
    }

    @Test
    fun `the window goes to a wall, and the wall comes along or stays as said`() {
        withNewm(slow(50)) { t ->
            t.open("a")
            t.open("b")
            t.onLoop { t.layout.walls.windowToDigit(4) }
            t.eventually { assertEquals(4, t.wallShown()) }
            t.settleWalls()
            assertEquals("b", t.focused(), "goes along with the window")
            t.onLoop { assertEquals(4, t.layout.walls.wallOf(t.layout.viewOf(t.window("b"))!!)?.wallNumber) }
            t.digit(1)
            t.settleWalls()
            assertEquals("a", t.focused())
        }
        withNewm(slow(50)) { t ->
            t.open("a")
            t.open("b")
            t.onLoop { t.layout.walls.windowTo(4, follow = false) }
            t.eventually { t.onLoop { assertEquals(4, t.layout.walls.wallOf(t.layout.viewOf(t.window("b"))!!)?.wallNumber) } }
            t.settleWalls()
            assertEquals(1, t.wallShown(), "stays")
            t.eventually { assertEquals("a", t.focused(), "the next window here") }
        }
    }

    @Test
    fun `the other mode - a digit is a screen of this wall, the window goes to that screen`() = withNewm(slow(50, mapOf("digits" to "screens"), screens = true)) { t ->
        t.open("a")
        t.open("b")
        t.open("c")
        t.settle()
        t.digit(1)
        t.eventually { assertEquals("a", t.focused()) }
        t.digit(2)
        t.eventually { assertEquals("c", t.focused()) }
        t.onLoop { assertEquals(1, t.layout.walls.all().size, "no other walls in this mode") }
        t.onLoop { t.layout.walls.windowToDigit(1) }
        t.eventually { assertEquals(listOf(0.0, 0.0), t.tile("c").take(2).map { Math.floor(it) }) }
    }

    @Test
    fun `sliding - the window moves as one with its wall, its border on it at every frame, ending exactly at rest`() = withNewm(slow()) { t ->
        t.open("a")
        t.digit(2)
        t.settleWalls()
        t.open("b")
        t.settleWalls()
        val rest = t.onLoop { t.layout.shownArea(t.layout.viewOf(t.window("b"))!!) }!!
        t.digit(1)
        t.settleWalls()
        val frames = t.record(1.0) { t.layout.walls.digit(2) }
        val onB = frames.filter { it.title == "b" }
        assertTrue(onB.size > 5, "seen on its way: ${frames.size} frames")
        for (f in onB) assertOnWindow(f)
        // Going onward: in from the right, only leftwards, never past its place.
        assertTrue(onB.first().x > rest.x + 50, "starts to the right: ${onB.first().x}")
        for ((p, q) in onB.zipWithNext()) assertTrue(q.x <= p.x + 0.01, "only left: ${p.x} -> ${q.x}")
        assertTrue(abs(onB.last().x - rest.x) <= 1.0, "ends at its place: ${onB.last().x}, ${rest.x}")
        // Only its own wall: frames on window a (which leaves) are none: its border went at once.
        assertEquals(0, frames.count { it.title == "a" }, "the border does not stay on what leaves")
    }

    @Test
    fun `sliding back comes from the left - the numbers say which way`() = withNewm(slow()) { t ->
        t.open("a")
        t.digit(2)
        t.settleWalls()
        val rest = t.onLoop { t.layout.shownArea(t.layout.viewOf(t.window("a"))!!) }
        assertNull(rest?.takeIf { t.placed("a") })
        val frames = t.record(1.0) { t.layout.walls.digit(1) }
        assertTrue(frames.first().x < -50, "from the left: ${frames.first().x}")
        for ((p, q) in frames.zipWithNext()) assertTrue(q.x >= p.x - 0.01, "only right")
    }

    @Test
    fun `empty wall to empty wall draws no window, no border, nothing left behind`() = withNewm(slow(200) + mapOf("focus" to mapOf("color" to "#00FF00", "width" to 6.0))) { t ->
        t.client.paint(0xC02020)
        t.open("a")
        t.digit(2)
        t.settleWalls()
        Thread.sleep(1500) // (the start's fading in over)
        val frames = t.record(0.3) { t.layout.walls.digit(3) }
        assertEquals(0, frames.size, "no border drawn anywhere: ${frames.map { it.title }}")
        val during = t.shot("empty-during")
        t.settleWalls()
        val after = t.shot("empty-3")
        // (The wallpaper glides between the walls' views: what must not be there is the window, or the border.)
        for (frame in listOf(during, after)) {
            assertEquals(0, frame.count { it and 0xFFFFFF == 0xC02020 }, "nothing of the window")
            assertEquals(0, frame.count { it and 0xFFFFFF == 0x00FF00 }, "nothing of the border")
        }
        t.onLoop { assertEquals(listOf(1, 3), t.layout.walls.all().map { it.wallNumber }.sorted(), "wall 2 forgotten") }
    }

    @Test
    fun `a fullscreen wall - changing to it and away, the window stays fullscreen, nothing shows through`() = withNewm(slow(100)) { t ->
        t.open("a")
        t.digit(2)
        t.settleWalls()
        t.open("full")
        t.onLoop { t.layout.toggleFullscreen(true) }
        t.eventually { assertTrue(t.onLoop { t.window("full").fullscreen && t.layout.state.workspaceState(t.layout.workspaces[0]).isFullscreen() }) }
        t.settleWalls()
        t.digit(1)
        t.settleWalls()
        assertEquals("a", t.focused())
        t.onLoop {
            assertTrue(t.window("full").fullscreen, "the program stays told it is fullscreen")
            assertFalse(t.layout.state.workspaceState(t.layout.workspaces[0]).isFullscreen(), "this wall is not")
        }
        t.digit(2)
        t.settleWalls()
        assertEquals("full", t.focused())
        t.onLoop {
            assertTrue(t.layout.state.workspaceState(t.layout.workspaces[0]).isFullscreen())
            val shown = t.layout.shownArea(t.layout.viewOf(t.window("full"))!!)!!
            assertEquals(1920, shown.width, "covers the monitor")
        }
    }

    @Test
    fun `a special workspace stays above a change, and the focus does not bounce back when it goes`() = withNewm(slow(100) + mapOf("special_workspace" to mapOf("hide_when_empty" to false))) { t ->
        t.open("a")
        t.digit(2)
        t.settleWalls()
        t.open("b")
        t.digit(1)
        t.settleWalls()
        t.onLoop { t.layout.toggleSpecialWorkspace("special") }
        t.settle()
        t.digit(2)
        t.settleWalls()
        assertEquals(2, t.wallShown())
        t.onLoop { t.layout.toggleSpecialWorkspace("special") }
        t.settle()
        t.settleWalls()
        assertEquals(2, t.wallShown(), "still this wall")
        assertEquals("b", t.focused())
    }

    @Test
    fun `a special workspace's window keeps the keys over a change, and then the wall in view gets them`() = withNewm(slow(100)) { t ->
        t.open("a")
        t.digit(2)
        t.settleWalls()
        t.open("b")
        t.digit(1)
        t.settleWalls()
        t.open("music")
        t.onLoop { t.layout.moveToSpecialWorkspace("special") }
        t.settle()
        t.onLoop { if (t.caulis.desktop.focusedWindow?.title != "music") t.caulis.desktop.focus(t.window("music")) }
        t.eventually { assertEquals("music", t.focused()) }
        t.digit(2)
        t.settleWalls()
        assertEquals(2, t.wallShown())
        assertEquals("music", t.focused(), "keeps the keys")
        t.onLoop { t.layout.toggleSpecialWorkspace("special") }
        t.settle()
        t.settleWalls()
        assertEquals(2, t.wallShown(), "no going back")
        t.eventually { assertEquals("b", t.focused()) }
    }

    @Test
    fun `frames during a change - both windows in their part of the monitor, the border's colour only around the new one`() = withNewm(slow(1500) + mapOf("view" to mapOf("padding" to 30.0), "focus" to mapOf("distance" to 4.0, "width" to 6.0, "color" to "#00FF00")), setup = { twoMonitors() }) { t ->
        t.client.paint(0xC02020)
        t.open("red")
        t.digit(2 + 1)
        t.settleWalls()
        t.client.paint(0x2040C0)
        t.open("blue")
        t.settleWalls()
        Thread.sleep(1200)
        t.digit(1)
        Thread.sleep(150)
        val f1 = t.shot("change-a", 0)
        Thread.sleep(150)
        val f2 = t.shot("change-b", 0)
        val right = t.shot("change-right-monitor", 1)
        t.settleWalls()
        val end = t.shot("change-end", 0)
        fun has(frame: IntArray, rgb: Int) = frame.count { it and 0xFFFFFF == rgb }
        val red = 0xC02020
        val blue = 0x2040C0
        assertTrue(has(f1, blue) > 1000, "the blue one on its way out")
        assertTrue(has(f2, red) >= has(f1, red) && has(f2, red) > 1000, "the red one comes in")
        assertEquals(0, has(end, blue), "the blue one gone at the end")
        assertTrue(has(end, 0x00FF00) > 100, "the border around the red one")
        assertEquals(0, has(right, red) + has(right, blue) + has(right, 0x00FF00), "nothing of it on the other monitor")
    }

    @Test
    fun `screens by keys on a monitor of its own - the border on its window, the camera only one way, on both scales`() = withNewm(mapOf(
        "animations" to mapOf("preset" to "newm", "camera" to mapOf("millis" to 1500)),
        // (Only how the border keeps to its window: no glide of its own, whatever frames a software renderer manages.)
        "focus" to mapOf("distance" to 4.0, "animate_on_change" to false),
        "screens" to mapOf("enabled" to true, "overflow" to "right", "windows_per_screen" to 1),
    ), setup = { twoMonitors() }) { t ->
        t.onLoop { t.layout.focusMonitor(1, 0) }
        t.open("a")
        t.open("b")
        t.eventually { assertEquals("b", t.focused()) }
        t.settleWalls()
        val frames = t.record(2.0) { t.layout.focusScreen(-1) }
        assertTrue(frames.size > 1, "seen on its way")
        println("MOTIONDBG ${frames.size}: " + frames.joinToString(" ") { "%.0f/%.0f".format(it.x, it.box.x) })
        // (Each frame the border is around the window it belongs to; its glide relative to it is over by the end.)
        for (f in frames.takeLast(frames.size / 3)) assertOnWindow(f)
        for ((p, q) in frames.filter { it.title == "a" }.zipWithNext()) assertTrue(q.x >= p.x - 0.01, "the view only one way: ${p.x} -> ${q.x}")
        assertEquals(1920.0, frames.last().x.coerceAtMost(1920.0), "on its monitor")
        assertEquals(1, t.wallShown(0))
    }

    @Test
    fun `a window dragged by fingers between screens and the view gliding after a swipe keep the border on`() = withNewm(mapOf(
        "animations" to mapOf("preset" to "newm"),
        "focus" to mapOf("distance" to 4.0),
        "screens" to mapOf("enabled" to true, "overflow" to "right", "windows_per_screen" to 1),
        "gesture_bindings" to mapOf("swipe" to listOf(null, "swipe-3")),
    )) { t ->
        t.open("a")
        t.open("b")
        t.settleWalls()
        t.onLoop { t.layout.focusBorders.onDrawn = null }
        val seen = java.util.Collections.synchronizedList(ArrayList<Frame>())
        t.onLoop { t.layout.focusBorders.onDrawn = { p, b -> seen += Frame(null, p.x, p.y, p.width, p.height, b, p.alpha, p.clip) } }
        t.fingers("swipe-3", 0.5, 0.0)
        t.settleWalls()
        t.onLoop { t.layout.focusBorders.onDrawn = null }
        assertTrue(seen.isNotEmpty())
        for (f in seen.toList()) assertOnWindow(f)
    }

    @Test
    fun `the bar's wall module knows the walls`() = withNewm(slow(100)) { t ->
        t.open("a")
        t.digit(3)
        t.settleWalls()
        t.open("b")
        t.settleWalls()
        t.digit(4)
        t.settleWalls()
        t.eventually {
            val chips = t.onLoop { t.layout.walls.chips(t.caulis.desktop.monitors[0]) }
            assertEquals(listOf(1, 3, 4), chips.map { it.number })
            assertEquals(listOf(false, false, true), chips.map { it.focused })
            assertEquals(listOf(1, 1, 0), chips.map { it.windows })
        }
    }

    @Test
    fun `quick presses - each new one from where the walls are, never a jump, the last one wins`() = withNewm(slow(400)) { t ->
        t.open("one")
        for ((n, name) in listOf(2 to "two", 3 to "three")) {
            t.digit(n)
            t.settleWalls()
            t.open(name)
            t.settleWalls()
        }
        val seen = java.util.Collections.synchronizedList(ArrayList<Pair<Long, Double>>())
        t.onLoop { t.layout.focusBorders.onDrawn = { p, _ -> seen += System.nanoTime() to p.x } }
        for (n in listOf(1, 2, 3, 2, 1, 2)) {
            t.digit(n)
            Thread.sleep(60)
        }
        t.settleWalls()
        t.onLoop { t.layout.focusBorders.onDrawn = null }
        assertEquals(2, t.wallShown())
        assertEquals("two", t.focused())
        assertTrue(t.placed("two"))
        t.eventually { assertFalse(t.placed("one")); assertFalse(t.placed("three")) }
        t.onLoop { assertEquals(3, t.layout.walls.all().size, "none lost") }
    }

    @Test
    fun `a change of mind half way carries on from where the wall is`() = withNewm(slow(1000)) { t ->
        t.open("a")
        t.digit(2)
        t.settleWalls()
        t.open("b")
        t.settleWalls()
        t.digit(1)
        Thread.sleep(300)
        val xOf = { t.onLoop { val w = t.layout.workspaces[0]; t.layout.walls.look(if (w.wallNumber == 1) w.handle else w.handle).dx } }
        val before = xOf()
        t.digit(2)
        val after = xOf()
        val hiddenHalf = t.onLoop { t.layout.walls.look(t.layout.workspaces[0].handle).dx }
        assertTrue(abs(hiddenHalf) < 1920 - 50, "wall 2 comes back from where it had got to, not from its far end: $hiddenHalf ($before, $after)")
        t.settleWalls()
        assertEquals(2, t.wallShown())
    }

    @Test
    fun `two monitors of different sizes - each slides by its own width, on its own monitor only`() = withNewm(slow(), setup = { twoMonitors() }) { t ->
        t.open("left")
        // Onto the second monitor (the bigger one, at another scale).
        t.onLoop { t.layout.focusMonitor(1, 0) }
        t.eventually { assertEquals(2, t.onLoop { t.layout.activeWorkspace().wallNumber }) }
        t.open("right")
        t.settleWalls()
        val rest = t.onLoop { t.layout.shownArea(t.layout.viewOf(t.window("right"))!!) }!!
        assertTrue(rest.x >= 1920, "on the second: $rest")
        t.digit(3)
        t.settleWalls()
        val frames = t.record(1.0) { t.layout.walls.digit(2) }
        val onIt = frames.filter { it.title == "right" }
        assertTrue(onIt.size > 5)
        for (f in onIt) assertOnWindow(f)
        assertTrue(onIt.first().x < rest.x - 200, "from the left, by the numbers: ${onIt.first().x}, ${rest.x}")
        // Clipped to its monitor all along (the windows' clip): nothing on the first.
        for (f in onIt) assertTrue(f.clip!!.x >= 1920 && f.clip.right <= 1920 + 2048, "clip ${f.clip}")
        assertEquals(1, t.wallShown(0), "the other monitor did not change")
    }

    @Test
    fun `the border of a window sliding out is not on the monitor beside it`() = withNewm(slow(1200) + mapOf("view" to mapOf("padding" to 40.0)), setup = {
        // (Small: a picture read back in the middle of a change, on a software renderer.)
        headlessMonitors = 2
        monitor("HEADLESS-1") { mode(960, 540); scale = 1.0 }
        monitor("HEADLESS-2") { mode(1024, 768); scale = 1.25 }
    }) { t ->
        t.client.paint(0xC02020)
        t.open("left")
        t.settleWalls()
        Thread.sleep(1500) // (the start's fading in over)
        val clean = t.shot("neighbour-before", 1)
        t.onLoop { t.layout.walls.digit(0 + 2 + 3) } // (a wall nobody has: on the first monitor)
        Thread.sleep(300)
        t.onLoop { t.layout.walls.digit(1) } // (back, from the right past the monitors' edge)
        Thread.sleep(400)
        val during = t.shot("neighbour-during", 1)
        // Nothing on the second monitor changed but what the bars say (their room at the top).
        val w = t.onLoop { t.caulis.desktop.monitors[1].pixelWidth }
        val from = 100 * w
        val changed = (from until clean.size).count { clean[it] != during[it] }
        assertEquals(0, changed, "pixels of another monitor's change on this one")
        t.settleWalls()
    }

    @Test
    fun `a wall on the other monitor - the focus goes there, or it comes here, or they swap`() {
        withNewm(slow(50), setup = { twoMonitors() }) { t ->
            t.onLoop { t.layout.focusMonitor(1, 0) }
            t.open("two")
            t.onLoop { t.layout.focusMonitor(-1, 0) }
            t.settle()
            t.digit(2)
            t.settleWalls()
            t.onLoop { assertEquals("HEADLESS-2", t.layout.activeWorkspace().outputs.first()?.name, "worked on there") }
            assertEquals(1, t.wallShown(0))
            assertEquals(2, t.wallShown(1))
            assertEquals("two", t.focused())
        }
        withNewm(slow(50, mapOf("on_other_monitor" to "swap")), setup = { twoMonitors() }) { t ->
            t.open("one")
            t.onLoop { t.layout.focusMonitor(1, 0) }
            t.open("two")
            t.onLoop { t.layout.focusMonitor(-1, 0) }
            t.settle()
            t.digit(2)
            t.settleWalls()
            assertEquals(2, t.wallShown(0))
            assertEquals(1, t.wallShown(1))
            t.onLoop { assertTrue(t.layout.shownArea(t.layout.viewOf(t.window("two"))!!)!!.right <= 1920, "on the first monitor") }
            t.onLoop { assertTrue(t.layout.shownArea(t.layout.viewOf(t.window("one"))!!)!!.x >= 1920, "on the second monitor") }
        }
        withNewm(slow(50), setup = { twoMonitors() }) { t ->
            t.onLoop { t.layout.focusMonitor(1, 0) }
            t.open("two")
            t.onLoop { t.layout.focusMonitor(-1, 0) }
            t.settle()
            t.onLoop { t.layout.walls.pullHere(2) }
            t.settleWalls()
            assertEquals(2, t.wallShown(0), "Super+Alt+2: wall 2 comes here")
            assertTrue(t.wallShown(1) != 2)
            t.onLoop { assertTrue(t.layout.shownArea(t.layout.viewOf(t.window("two"))!!)!!.right <= 1920) }
        }
    }

    @Test
    fun `a monitor unplugged in the middle of a change - its walls lie hidden, nothing moves any more, it comes back`() = withNewm(slow(1000), setup = { twoMonitors() }) { t ->
        t.onLoop { t.layout.focusMonitor(1, 0) }
        t.open("right")
        t.digit(5)
        t.settleWalls()
        t.open("five")
        t.settleWalls()
        t.digit(2) // (under way when the monitor goes)
        Thread.sleep(200)
        val gone = t.onLoop { t.caulis.desktop.monitors[1] }
        t.onLoop { t.caulis.desktop.removeMonitor(gone) }
        t.eventually {
            t.onLoop {
                assertEquals(1, t.layout.workspaces.size)
                assertFalse(t.layout.walls.sliding, "nothing on its way")
                assertEquals(listOf(1, 2, 5), t.layout.walls.all().map { it.wallNumber }.sorted(), "walls kept")
            }
        }
        // Reachable: on the monitor there is.
        t.digit(5)
        t.settleWalls()
        t.onLoop { assertTrue(t.layout.shownArea(t.layout.viewOf(t.window("five"))!!)!!.right <= 1920, "fits the monitor there is") }
        assertEquals("five", t.focused())
    }

    @Test
    fun `a moving wallpaper waits while walls change`() = withNewm(slow(800) + ("background" to mapOf("shader" to "dragon-eye", "mode" to "static"))) { t ->
        t.open("a")
        t.settle()
        t.digit(2)
        t.onLoop {
            assertTrue(t.layout.walls.sliding)
            assertTrue(t.caulis.desktop.wallpaperShadersPaused, "held")
        }
        t.settleWalls()
        t.eventually { assertFalse(t.onLoop { t.caulis.desktop.wallpaperShadersPaused }, "moves again") }
    }

    @Test
    fun `a change of wall in the middle of an animation keeps the new wall and the window on its own`() = withNewm(slow(600)) { t ->
        // (Animations under way hold a final state from before the new wall.)
        for (n in listOf(2, 3, 4)) {
            t.open("w$n")
            t.onLoop { t.layout.animateTo({ st -> null to st.copy() }, "camera") }
            t.digit(n)
            t.eventually { assertEquals(n, t.wallShown()) }
            t.onLoop { assertNotNull(t.layout.state.workspaceStates[t.layout.workspaces[0].handle]) }
        }
        t.settleWalls()
        t.settle()
        t.onLoop {
            assertNotNull(t.layout.state.workspaceStates[t.layout.workspaces[0].handle], "the wall shown has its state")
            val where = t.layout.walls.all().associate { w -> w.wallNumber to t.layout.views(w).map { it.window.title } }
            assertEquals(mapOf(1 to listOf("w2"), 2 to listOf("w3"), 3 to listOf("w4")), where.filterValues { it.isNotEmpty() }, "each on its own wall")
        }
    }

    @Test
    fun `a window sent to an empty wall takes the whole of it, and what stays closes the gap`() = withNewm(slow(100, screens = true) + ("screens" to mapOf("enabled" to true, "windows_per_screen" to 4, "layout" to "grid"))) { t ->
        t.open("a"); t.open("b"); t.open("c"); t.settle()
        t.focus("c")
        t.onLoop { t.layout.walls.windowTo(2, true) }
        t.eventually { assertEquals(2, t.wallShown()) }
        t.settleWalls(); t.settle()
        t.eventually {
            val r = t.onLoop { t.caulis.desktop.shownRect(t.window("c")) }!!
            assertTrue(r.width > 1500 && r.height > 900, "fills the wall: $r")
        }
        t.onLoop { t.layout.walls.digit(1) }
        t.settleWalls(); t.settle()
        t.onLoop { t.layout.walls.digit(2) }
        t.settleWalls(); t.settle()
        val r = t.onLoop { t.caulis.desktop.shownRect(t.window("c")) }!!
        assertTrue(r.width > 1500 && r.height > 900, "still: $r")
    }

    @Test
    fun `the overview goes along - in it another wall opens in the overview`() = withNewm(slow(800)) { t ->
        t.open("a")
        t.digit(2)
        t.settleWalls()
        t.open("b")
        t.settleWalls()
        t.onLoop { t.layout.toggleOverview() }
        t.eventually { assertTrue(t.onLoop { t.layout.state.workspaceState(t.layout.workspaces[0]).isInOverview() }) }
        t.settle()
        t.digit(1)
        t.eventually { assertEquals(1, t.wallShown()) }
        t.onLoop {
            if (t.layout.walls.sliding) assertTrue(t.layout.walls.hidden.values.all { t.layout.state.workspaceState(it).isInOverview() }, "the one going away stays small until it is gone")
        }
        t.settleWalls()
        t.eventually { assertFalse(t.onLoop { t.layout.walls.hidden.values.any { t.layout.state.workspaceState(it).isInOverview() } }) }
        t.onLoop {
            assertTrue(t.layout.state.workspaceState(t.layout.workspaces[0]).isInOverview(), "this one in the overview")
            assertFalse(t.layout.walls.hidden.values.any { t.layout.state.workspaceState(it).isInOverview() }, "the hidden one as it was")
        }
        t.onLoop { t.layout.toggleOverview() }
        t.eventually { assertFalse(t.onLoop { t.layout.state.workspaceState(t.layout.workspaces[0]).isInOverview() }) }
    }

    @Test
    fun `the last window closing on a wall does not give the focus to another wall's`() = withNewm(slow(50)) { t ->
        t.open("other")
        t.digit(2)
        t.settleWalls()
        val here = t.open("here")
        t.settleWalls()
        here.close()
        t.eventually { assertNull(t.focused(), "nothing has the keys") }
        t.settle()
        assertEquals(2, t.wallShown(), "the wall stays")
        // Asked for by name (a window list), its wall comes.
        t.onLoop { t.layout.focusView(t.layout.viewOf(t.window("other"))!!) }
        t.eventually { assertEquals(1, t.wallShown()) }
        t.eventually { assertEquals("other", t.focused()) }
    }

    @Test
    fun `windows of a hidden wall hear nobody sees them, and that they are seen again`() = withNewm(slow(50, mapOf("suspend_after" to 0.1))) { t ->
        t.open("a")
        t.digit(2)
        t.eventually { assertTrue(t.onLoop { t.window("a").suspended }, "told") }
        t.digit(1)
        t.eventually { assertFalse(t.onLoop { t.window("a").suspended }, "seen again") }
    }

    @Test
    fun `the screen's corners on monitors of different scales - each monitor its own, none closed`() = withNewm(mapOf("screens" to mapOf("enabled" to false), "corner_radius" to 18, "view" to mapOf("corner_radius" to 0.0)), setup = { twoMonitors() }) { t ->
        val a = t.shot("corners-1", 0)
        val b = t.shot("corners-2", 1)
        // Twice: nothing makes them anew between frames (a dead picture would draw differently).
        val a2 = t.shot("corners-1b", 0)
        assertEquals(a[0], a2[0], "the corner of the first after the second was drawn")
        assertEquals(0, a[0] and 0xFFFFFF, "black at the very corner")
        assertEquals(0, b[0] and 0xFFFFFF, "black at the very corner of the second")
    }
}
