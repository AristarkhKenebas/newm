package newm

import dev.caulis.wm.Caulis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** mouse { }: buttons and wheels with modifiers, consumed or passed on, gestures; the radial menu. */
class MouseBindingsTest {
    private val side = 275
    private val task = 279
    private val superKey = 125

    private fun runs(log: MutableList<String>, word: String): (Layout) -> Unit = { log += word }

    @Test
    fun `the DSL, JSON and Lua say the same`() {
        val dsl = MouseSection(LinkedHashMap())
        dsl.bind("Super+WheelLeft", "next-screen", cooldownMillis = 150)
        dsl.bind("ThumbBack", "overview", pass = true)
        dsl.click("WheelClick", "overview")
        dsl.longPress("WheelClick", "launcher", millis = 300)
        dsl.gesture("BTN_TASK") {
            left("previous-screen")
            right("next-screen")
            click("overview")
            threshold = 20.0
        }
        dsl.unbind("Super+WheelRight")
        @Suppress("UNCHECKED_CAST")
        val bindings = dsl.values["bindings"] as Map<String, Map<String, Any?>?>
        assertEquals(150L, bindings["Super+WheelLeft"]!!["cooldown_ms"])
        assertEquals(true, bindings["ThumbBack"]!!["pass"])
        assertTrue(bindings["WheelClick"]!!.containsKey("click") && bindings["WheelClick"]!!.containsKey("long_press"))
        assertEquals(20.0, bindings["BTN_TASK"]!!["threshold"])
        assertTrue(bindings.containsKey("Super+WheelRight") && bindings["Super+WheelRight"] == null)

        val data = linkedMapOf<String, Any?>(
            "mouse" to linkedMapOf(
                "defaults" to false,
                "bindings" to linkedMapOf(
                    "Super+WheelLeft" to "previous-screen",
                    "ThumbBack" to linkedMapOf("press" to "overview", "pass" to true),
                    "BTN_TASK" to linkedMapOf("left" to "previous-screen", "click" to "overview", "threshold" to 20),
                    "Super+WheelRight" to false,
                ),
            ),
            "radial" to linkedMapOf("radius" to 150, "items" to listOf(linkedMapOf("label" to "Go", "action" to "overview", "icon" to "grid"))),
        )
        val (s, problems) = DataConfig.settings(data, Caulis(), "config.json")
        assertEquals(emptyList(), problems)
        @Suppress("UNCHECKED_CAST")
        val read = (s["mouse"] as Map<String, Any?>)["bindings"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        assertTrue((read["Super+WheelLeft"] as Map<String, Any?>)["press"] is Function1<*, *>)
        assertNull(read["Super+WheelRight"])
        @Suppress("UNCHECKED_CAST")
        assertTrue(((s["radial"] as Map<String, Any?>)["items"] as List<Map<String, Any?>>).single()["run"] is Function1<*, *>)

        // Wrong names are told.
        val (_, wrong) = DataConfig.settings(linkedMapOf("mouse" to linkedMapOf("bindings" to linkedMapOf("Super+Nonsense" to "overview", "MouseSide" to linkedMapOf("pres" to "overview")), "wheelz" to 1)), Caulis(), "config.json")
        assertEquals(3, wrong.size, wrong.toString())
    }

    @Test
    fun `config lua, with a function and a table`() {
        val file = java.nio.file.Files.createTempFile("config", ".lua")
        java.nio.file.Files.writeString(file, """
            return {
              mouse = { bindings = {
                ["Super+WheelLeft"] = "previous-screen",
                ["ThumbBack"] = { press = function() end, pass = true },
              } },
              radial = { items = { { label = "Go", action = "overview", icon = "grid" } } },
            }
        """.trimIndent())
        val (s, problems) = LuaConfig.load(file, Caulis()) { error("not used") }
        assertEquals(emptyList(), problems)
        @Suppress("UNCHECKED_CAST")
        val read = (s["mouse"] as Map<String, Any?>)["bindings"] as Map<String, Map<String, Any?>>
        assertTrue(read["ThumbBack"]!!["press"] is Function1<*, *>)
        assertEquals(true, read["ThumbBack"]!!["pass"])
        @Suppress("UNCHECKED_CAST")
        assertEquals("Go", ((s["radial"] as Map<String, Any?>)["items"] as List<Map<String, Any?>>).single()["label"])
        java.nio.file.Files.deleteIfExists(file)
    }

    private fun settings(log: MutableList<String>, vararg more: Pair<String, Any?>): Map<String, Any?> = mapOf(
        "mouse" to mapOf(
            "defaults" to false,
            "bindings" to mapOf(
                "Super+MouseSide" to mapOf("press" to runs(log, "super-side")),
                "MouseSide" to mapOf("press" to runs(log, "side"), "pass" to true),
                "Super+WheelRight" to mapOf("press" to runs(log, "wheel-right")),
                "BTN_TASK" to mapOf("left" to runs(log, "left"), "right" to runs(log, "right"), "click" to runs(log, "click")),
                "MouseExtra" to mapOf("press" to { l: Layout -> l.mouse.radialMenu().toggle(l.mouse.pressing) }),
            ),
        ),
        *more,
    )

    @Test
    fun `consumed, passed on, modifiers, the wheel and a gesture`() {
        val log = ArrayList<String>()
        withNewm(settings(log, "radial" to mapOf("items" to listOf(mapOf("label" to "A", "run" to runs(log, "a"))), "show_delay_ms" to 0L))) { t ->
            t.onLoop {
                val c = t.caulis
                val d = c.desktop
                c.simulatePointer(200.0, 200.0)
                // Alone: bound with pass, it runs (the program would get it too); with Super: consumed.
                c.simulateButton(side, true)
                c.simulateButton(side, false)
                c.simulateKey(superKey, true)
                c.simulateButton(side, true)
                c.simulateButton(side, false)
                // The side wheel with Super: a binding. Alone: the program's.
                c.simulateSideScroll(1)
                c.simulateKey(superKey, false)
                c.simulateSideScroll(1)
                assertEquals(listOf("side", "super-side", "wheel-right"), log)
                log.clear()

                // A press alone: a click; held and moved: a way, and the pointer stood still.
                c.simulateButton(task, true)
                c.simulateButton(task, false)
                assertEquals(listOf("click"), log)
                log.clear()
                c.simulateButton(task, true)
                c.simulateMotion(-100.0, 5.0)
                assertEquals(200.0, d.pointerX)
                c.simulateButton(task, false)
                assertEquals(listOf("left"), log)
                c.simulateMotion(20.0, 0.0)
                assertEquals(220.0, d.pointerX)
            }
        }
    }

    @Test
    fun `a Super tap is not told after Super plus a side wheel`() {
        val log = ArrayList<String>()
        withNewm(settings(log) + ("key_bindings" to { _: Layout -> listOf<Pair<String, () -> Unit>>("L-" to { log += "tap" }) })) { t ->
            t.onLoop {
                t.caulis.simulateKey(superKey, true)
                t.caulis.simulateSideScroll(1)
                t.caulis.simulateKey(superKey, false)
                assertEquals(listOf("wheel-right"), log)
            }
        }
    }

    @Test
    fun `the radial menu - lazy, flick, release, wheel, click, escape, the lock`() {
        val log = ArrayList<String>()
        val items = listOf("up" to "up", "right" to "right", "down" to "down", "left" to "left").map { (l, w) -> mapOf("label" to l, "run" to runs(log, w)) }
        withNewm(settings(log, "radial" to mapOf("items" to items, "show_delay_ms" to 60_000L))) { t ->
            t.onLoop {
                val c = t.caulis
                val m = t.layout.mouse
                assertNull(m.radial, "nothing exists before it is opened")
                c.simulatePointer(400.0, 300.0)
                // A flick: no widget is ever made (the delay did not pass); it acts on letting go.
                c.simulateButton(276, true)
                val menu = m.radial!!
                assertTrue(menu.isOpen)
                c.simulateMotion(60.0, 3.0)
                assertEquals(1, menu.selected)
                assertEquals(400.0, c.desktop.pointerX, "the pointer stands still")
                c.simulateButton(276, false)
                assertFalse(menu.isOpen)
                assertEquals(listOf("right"), log)
                assertFalse(menu.fade.visible)
                log.clear()

                // Let go in the middle: open; the wheel chooses, a click acts; its release is nobody's.
                c.simulateButton(276, true)
                c.simulateButton(276, false)
                assertTrue(menu.isOpen)
                assertTrue(menu.fade.shown)
                c.simulateScroll(1)
                assertEquals(0, menu.selected)
                c.simulateScroll(1)
                assertEquals(1, menu.selected)
                c.simulateScroll(-1)
                assertEquals(0, menu.selected)
                c.simulateButton(272, true)
                assertEquals(listOf("up"), log)
                assertFalse(menu.isOpen)
                c.simulateButton(272, false)
                log.clear()

                // Escape: nothing done. A right click: nothing done.
                menu.toggle()
                c.simulateKey(1, true)
                c.simulateKey(1, false)
                assertFalse(menu.isOpen)
                menu.toggle()
                c.simulateButton(273, true)
                c.simulateButton(273, false)
                assertFalse(menu.isOpen)
                assertEquals(emptyList(), log)

                // The lock closes it, and it does not open behind one.
                menu.toggle()
                assertTrue(menu.isOpen)
                t.layout.ensureLocked(anim = false)
                assertFalse(menu.isOpen)
                menu.toggle()
                assertFalse(menu.isOpen)
            }
        }
    }

    @Test
    fun `the sectors, each way`() {
        assertEquals(-1, RadialGeometry.sectorAt(5.0, 5.0, 8, 24.0))
        assertEquals(0, RadialGeometry.sectorAt(0.0, -50.0, 8, 24.0))
        assertEquals(1, RadialGeometry.sectorAt(50.0, -50.0, 8, 24.0))
        assertEquals(2, RadialGeometry.sectorAt(50.0, 0.0, 8, 24.0))
        assertEquals(4, RadialGeometry.sectorAt(0.0, 50.0, 8, 24.0))
        assertEquals(6, RadialGeometry.sectorAt(-50.0, 0.0, 8, 24.0))
        assertEquals(0, RadialGeometry.sectorAt(-5.0, -50.0, 8, 24.0))
        assertEquals(3, RadialGeometry.sectorAt(-50.0, 0.0, 4, 24.0))
        for (n in 4..8) for (i in 0 until n) {
            val (x, y) = RadialGeometry.wayTo(i, n, 60.0)
            assertEquals(i, RadialGeometry.sectorAt(x, y, n, 24.0))
        }
        // Near an edge it moves inside the monitor; a monitor too small: the middle.
        val area = dev.caulis.geometry.Rect(0, 0, 1000, 500)
        assertEquals(154.0 to 154.0, RadialGeometry.middle(10.0, 20.0, 154.0, area))
        assertEquals(300.0 to 250.0, RadialGeometry.middle(10.0, 20.0, 300.0, area))
    }

    @Test
    fun `input watch names buttons and hides what is typed`() {
        val w = InputWatch()
        w.button(275, true, Mod.LOGO, true)
        w.button(275, false, 0, true)
        w.wheel(false, -0.5, 0, false)
        w.key(30, true) // A
        w.key(30, false)
        w.key(148, true) // XF86Launch1
        val lines = w.take()
        assertEquals("Super+MouseSide (BTN_SIDE, 275): pressed, taken by a binding", lines[0])
        assertEquals("MouseSide (BTN_SIDE, 275): let go", lines[1])
        assertEquals("WheelLeft: 0.50 of a step, goes to the program", lines[2])
        assertEquals("a key of the keyboard: pressed (its name is not shown)", lines[3])
        assertEquals("the key XF86Launch1: pressed", lines[4])
        assertEquals(5, lines.size)
        assertTrue(w.take().isEmpty())
    }
}
