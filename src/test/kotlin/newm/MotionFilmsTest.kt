package newm

import dev.caulis.wm.Caulis
import kotlin.test.Test

/** Every animation filmed slowly (MOTION_FRAMES=dir: its pictures and numbers, to look at). */
class MotionFilmsTest {
    private val red = 0xC04040
    private val blue = 0x3060C0
    private val green = 0x30A060
    private val amber = 0xC09030

    private fun settings(extra: Map<String, Any?> = emptyMap()) = mapOf(
        "animations" to mapOf("preset" to "newm", "slowdown" to 8.0),
        "focus" to mapOf("distance" to 4.0, "width" to 3.0, "color" to "#FFFF00"),
        "view" to mapOf("padding" to 12.0),
        "autostart" to mapOf("desktop_entries" to false),
        "screens" to mapOf("enabled" to false),
    ) + extra

    private fun Caulis.small() {
        headlessMonitors = 1
        monitor("HEADLESS-1") { mode(960, 540); scale = 1.0 }
    }

    private fun T.twoWindows(p: Painter): Pair<Painter.Win, Painter.Win> {
        val a = p.open("a", red)
        eventually { kotlin.test.assertNotNull(onLoop { caulis.desktop.windows.firstOrNull { it.title == "a" } }) }
        Thread.sleep(3500)
        val b = p.open("b", blue)
        Thread.sleep(3500)
        return a to b
    }

    @Test
    fun `opening, others shifting`() = withNewm(settings(), { small() }) { t ->
        t.painter().use { p ->
            t.twoWindows(p)
            p.open("c", green)
            t.film("open", 2.5) {}
        }
    }

    @Test
    fun `closing`() = withNewm(settings(), { small() }) { t ->
        t.painter().use { p ->
            val (_, b) = t.twoWindows(p)
            b.close()
            t.film("close2", 3.0) {}
        }
    }

    @Test
    fun `launcher`() = withNewm(settings(), { small() }) { t ->
        t.painter().use { p ->
            t.twoWindows(p)
            t.film("launcher-in", 3.0) { t.layout.enterLauncherOverlay() }
            t.film("launcher-out", 3.0) { t.layout.exitOverlay() }
        }
    }

    @Test
    fun `clipboard`() = withNewm(settings(), { small() }) { t ->
        t.painter().use { p ->
            t.twoWindows(p)
            t.film("clipboard-in", 2.0) { t.layout.clipboardHistory.open() }
            t.film("clipboard-out", 2.0) { t.layout.clipboardHistory.close() }
        }
    }

    @Test
    fun `lock`() = withNewm(settings(), { small() }) { t ->
        t.painter().use { p ->
            t.twoWindows(p)
            t.film("lock-in", 2.5) { t.layout.ensureLocked() }
            t.film("lock-out", 2.5) { t.layout.trustedUnlock() }
        }
    }

    @Test
    fun `overview`() = withNewm(settings(), { small() }) { t ->
        t.painter().use { p ->
            t.twoWindows(p)
            t.film("overview-in", 2.5) { t.layout.toggleOverview() }
            t.film("overview-out", 2.5) { t.layout.toggleOverview() }
        }
    }

    @Test
    fun `fullscreen`() = withNewm(settings(), { small() }) { t ->
        t.painter().use { p ->
            t.twoWindows(p)
            t.film("full-in", 2.5) { t.layout.toggleFullscreen(true) }
            t.film("full-out", 2.5) { t.layout.toggleFullscreen(false) }
        }
    }

    @Test
    fun `zoom`() = withNewm(settings(), { small() }) { t ->
        t.painter().use { p ->
            t.twoWindows(p)
            t.film("zoom-out", 2.5) { t.layout.basicScale(1) }
            t.film("zoom-in", 2.5) { t.layout.basicScale(-1) }
        }
    }

    @Test
    fun `floating - toggled and a new buffer`() = withNewm(settings(), { small() }) { t ->
        t.painter(lag = 40).use { p ->
            t.twoWindows(p)
            t.film("float-in", 3.0) { t.layout.toggleFocusedViewFloating() }
            t.film("float-out", 3.0) { t.layout.toggleFocusedViewFloating() }
            val d = p.open("dialog", amber, fixed = 300 to 200)
            t.film("float-open", 3.0) {}
            d.close()
            t.film("float-close", 3.0) {}
        }
    }

    @Test
    fun `walls and a special workspace`() = withNewm(settings(), { small() }) { t ->
        t.painter().use { p ->
            t.twoWindows(p)
            t.onLoop { t.layout.walls.digit(2) }
            Thread.sleep(3500)
            p.open("two", green)
            Thread.sleep(3500)
            t.film("wall-back", 2.5) { t.layout.walls.digit(1) }
            p.open("music", amber)
            Thread.sleep(2000)
            t.onLoop { t.layout.moveToSpecialWorkspace("special") }
            Thread.sleep(2000)
            t.film("special-wall", 2.5) { t.layout.walls.digit(2) }
            t.film("special-out", 2.0) { t.layout.toggleSpecialWorkspace("special") }
            t.film("special-in", 2.0) { t.layout.toggleSpecialWorkspace("special") }
        }
    }

    @Test
    fun `moves`() = withNewm(settings(), { small() }) { t ->
        t.painter().use { p ->
            t.twoWindows(p)
            t.film("focus-next", 2.5) { t.layout.moveNextView(-1, true) }
            t.film("swap", 2.5) { t.layout.moveFocusedView(1, 0) }
            t.film("resize", 2.5) { t.layout.resizeFocusedView(1, 0) }
        }
    }

    @Test
    fun `two monitors`() = withNewm(settings(), { headlessMonitors = 2; monitor("HEADLESS-1") { mode(960, 540); scale = 1.0 }; monitor("HEADLESS-2") { mode(800, 600); scale = 1.25 } }) { t ->
        t.painter().use { p ->
            t.twoWindows(p)
            t.onLoop { t.layout.focusMonitor(1, 0) }
            Thread.sleep(1000)
            p.open("right", green)
            Thread.sleep(3500)
            t.onLoop { t.layout.focusMonitor(-1, 0) }
            Thread.sleep(500)
            t.film("mon-move", 2.5) { t.layout.moveFocusedViewToMonitor(1, 0) }
        }
    }
}
