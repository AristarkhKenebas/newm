package newm

import dev.caulis.wm.Caulis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** newm's daily rules, one test a rule, with real windows on the new defaults (screens of four, a grid). */
@OptIn(dev.caulis.log.InternalCaulisApi::class)
class ErgonomicsTest {
    private val onScreens = mapOf("screens" to mapOf("enabled" to true))

    private fun T.cell(title: String) = onLoop { layout.state.viewState(layout.viewOf(window(title))!!).screen }

    private fun T.press(action: String, vararg args: String) {
        onLoop { KeyActions.byName(action)!!.run(layout, args.toList()) }
        settle()
    }

    @Test
    fun `five windows - a whole, halves, quarters, and the fifth on a new screen`() = withNewm(onScreens) { t ->
        t.open("a")
        t.eventually { assertEquals(listOf(0.0, 0.0, 1.0, 1.0), t.tile("a")) }
        t.open("b")
        t.eventually { assertEquals(listOf(0.0, 0.0, 0.5, 1.0), t.tile("a")); assertEquals(listOf(0.5, 0.0, 0.5, 1.0), t.tile("b")) }
        t.open("c")
        t.open("d")
        t.eventually { assertEquals(0.5, t.tile("d")[2]); assertEquals(0.5, t.tile("d")[3]) }
        assertEquals(Cell(0, 0), t.cell("d"))
        t.open("e")
        t.eventually { assertEquals(Cell(1, 0), t.cell("e")); assertEquals(listOf(1.0, 0.0, 1.0), t.view()); assertEquals("e", t.focused()) }
    }

    @Test
    fun `walking past the last window - one step onto an empty screen, a new window makes it, left alone nothing stays`() = withNewm(onScreens) { t ->
        t.open("a")
        t.press("focus-right")
        t.eventually { assertEquals(listOf(1.0, 0.0, 1.0), t.view()); assertNull(t.focused()) }
        // (One step: never further out.)
        t.press("focus-right")
        t.eventually { assertEquals(listOf(1.0, 0.0, 1.0), t.view()) }
        // Back, with nothing left of it; and to the left too.
        t.press("focus-left")
        t.eventually { assertEquals("a", t.focused()); assertEquals(listOf(0.0, 0.0, 1.0), t.view()) }
        t.press("focus-left")
        t.eventually { assertEquals(listOf(-1.0, 0.0, 1.0), t.view()); assertNull(t.focused()) }
        t.open("b")
        t.eventually { assertEquals(Cell(-1, 0), t.cell("b")); assertEquals("b", t.focused()); assertEquals(Cell(0, 0), t.cell("a")) }
        t.eventually { assertEquals(listOf(-1.0, 0.0, 1.0), t.view()) }
    }

    @Test
    fun `walkOntoEmpty off - no window that way, nothing moves`() = withNewm(mapOf("screens" to mapOf("enabled" to true, "walk_onto_empty" to false))) { t ->
        t.open("a")
        t.press("focus-right")
        t.eventually { assertEquals("a", t.focused()); assertEquals(listOf(0.0, 0.0, 1.0), t.view()) }
    }

    @Test
    fun `Super+Z - the whole screen and back, ending by itself when the screen changes or a neighbour is focused`() = withNewm(onScreens) { t ->
        t.open("a")
        t.open("b")
        t.press("maximize-window")
        t.eventually { assertEquals(listOf(0.0, 0.0, 1.0, 1.0), t.tile("b")); assertEquals(listOf(0.0, 0.0, 0.5, 1.0), t.tile("a")) }
        t.press("maximize-window")
        t.eventually { assertEquals(listOf(0.5, 0.0, 0.5, 1.0), t.tile("b")) }
        // A new window on the screen.
        t.press("maximize-window")
        t.open("c")
        t.eventually { assertEquals(0.5, t.tile("b")[2]); assertEquals(0.5, t.tile("c")[3]) }
        // A neighbour focused.
        t.press("maximize-window")
        t.eventually { assertEquals(listOf(0.0, 0.0, 1.0, 1.0), t.tile("c")) }
        t.focus("a")
        t.eventually { assertEquals(0.5, t.tile("c")[2]) }
    }

    @Test
    fun `maximizeEndsOnFocus off - the window stays whole`() = withNewm(mapOf("screens" to mapOf("enabled" to true, "maximize_ends_on_focus" to false))) { t ->
        t.open("a")
        t.open("b")
        t.press("maximize-window")
        t.focus("a")
        t.settle()
        t.eventually { assertEquals(listOf(0.0, 0.0, 1.0, 1.0), t.tile("b")) }
    }

    @Test
    fun `even-windows - sizes made by hand are gone`() = withNewm(onScreens) { t ->
        t.open("a")
        t.open("b")
        t.press("window-wider")
        t.eventually { assertTrue(t.tile("b")[2] != 0.5) }
        t.press("even-windows")
        t.eventually { assertEquals(listOf(0.5, 0.0, 0.5, 1.0), t.tile("b")) }
    }

    @Test
    fun `Super+Tab - back to the window before, across walls and screens`() = withNewm(onScreens) { t ->
        t.open("a")
        t.open("b")
        t.press("go-to-wall", "2")
        t.open("c")
        t.eventually { assertEquals(2, t.onLoop { t.layout.activeWorkspace().wallNumber }) }
        t.press("recent-window")
        t.eventually { assertEquals("b", t.focused()); assertEquals(1, t.onLoop { t.layout.activeWorkspace().wallNumber }) }
        t.press("recent-window")
        t.eventually { assertEquals("c", t.focused()); assertEquals(2, t.onLoop { t.layout.activeWorkspace().wallNumber }) }
    }

    @Test
    fun `Alt+Tab held - each press goes further back, the order counting once let go`() = withNewm(onScreens) { t ->
        t.open("a")
        t.open("b")
        t.open("c")
        val alt = Mod.ALT
        t.onLoop { t.layout.modifiers = alt }
        t.press("recent-window")
        t.eventually { assertEquals("b", t.focused()) }
        t.press("recent-window")
        t.eventually { assertEquals("a", t.focused()) }
        t.onLoop { t.layout.modifiers = 0; t.layout.onModifiers(0, alt) }
        t.press("recent-window")
        t.eventually { assertEquals("c", t.focused()) }
    }

    @Test
    fun `an arrow with two windows that way goes to the one focused last`() = withNewm(onScreens) { t ->
        t.open("a")
        t.open("b")
        t.open("c")
        // a: the left half; b and c: the right quarters.
        t.focus("c")
        t.focus("a")
        t.press("focus-right")
        t.eventually { assertEquals("c", t.focused()) }
        t.focus("b")
        t.focus("a")
        t.press("focus-right")
        t.eventually { assertEquals("b", t.focused()) }
    }

    @Test
    fun `a window closing - the focus goes to the one of its screen focused before it`() = withNewm(onScreens) { t ->
        t.open("a")
        val b = t.open("b")
        t.open("c")
        t.open("d")
        t.focus("a")
        t.focus("b")
        b.close()
        t.eventually { assertEquals("a", t.focused()) }
    }

    @Test
    fun `focusAfterClose nearest - as before`() = withNewm(mapOf("screens" to mapOf("enabled" to true), "windows" to mapOf("focus_after_close" to "nearest"))) { t ->
        t.open("a")
        t.open("b")
        val c = t.open("c")
        t.focus("a")
        t.focus("c")
        c.close()
        // (Below it is b, the nearest; the one focused before it was a.)
        t.eventually { assertEquals("b", t.focused()) }
    }

    @Test
    fun `a dialog floats over its window, a window of the same program without a parent goes below`() = withNewm(onScreens) { t ->
        val parent = t.open("main", "app")
        t.open("dialog", "app", parent = parent)
        t.eventually { assertFalse(t.onLoop { t.layout.state.viewState(t.layout.viewOf(t.window("dialog"))!!).isTiled }) }
        assertEquals(listOf(0.0, 0.0, 1.0, 1.0), t.tile("main"))
        t.open("viewer", "app")
        t.eventually { assertNotNull(t.cell("viewer")) }
        assertEquals(Cell(0, 0), t.cell("viewer"))
    }

    @Test
    fun `the digit of this wall goes back to the wall before, and off with the setting`() {
        withNewm(onScreens) { t ->
            t.open("a")
            t.press("go-to-digit", "3")
            t.eventually { assertEquals(3, t.onLoop { t.layout.activeWorkspace().wallNumber }) }
            t.press("go-to-digit", "3")
            t.eventually { assertEquals(1, t.onLoop { t.layout.activeWorkspace().wallNumber }) }
        }
        withNewm(onScreens + ("walls" to mapOf("back_and_forth" to false))) { t ->
            t.open("a")
            t.press("go-to-digit", "3")
            t.press("go-to-digit", "3")
            t.eventually { assertEquals(3, t.onLoop { t.layout.activeWorkspace().wallNumber }) }
        }
    }

    @Test
    fun `four fingers sideways go along the walls, up and down stay the zoom, and off with the setting`() {
        withNewm(onScreens) { t ->
            t.open("a")
            t.fingers("swipe-4", -0.4, 0.0)
            t.eventually { assertEquals(2, t.onLoop { t.layout.activeWorkspace().wallNumber }) }
            t.fingers("swipe-4", 0.4, 0.0)
            t.eventually { assertEquals(1, t.onLoop { t.layout.activeWorkspace().wallNumber }) }
            assertEquals(1.0, t.view()[2])
            t.fingers("swipe-4", 0.0, -0.4)
            t.eventually { assertTrue(t.view()[2] > 1.0, "zoomed out: ${t.view()}") }
        }
        withNewm(onScreens + ("gestures" to mapOf("wall_swipe" to ""))) { t ->
            t.open("a")
            t.fingers("swipe-4", -0.4, 0.0)
            t.settle()
            assertEquals(1, t.onLoop { t.layout.activeWorkspace().wallNumber })
        }
    }

    @Test
    fun `Super and the wheel go along the screens, without a tap of Super`() = withNewm(onScreens) { t ->
        repeat(5) { t.open("w$it") }
        t.eventually { assertEquals(listOf(1.0, 0.0, 1.0), t.view()) }
        t.onLoop { t.layout.modifiers = Mod.LOGO; t.layout.mouse.scroll(true, -1.0) }
        t.eventually { assertEquals(listOf(0.0, 0.0, 1.0), t.view()) }
        t.onLoop { t.layout.modifiers = 0 }
    }

    @Test
    fun `next-layout says its name, and without screens puts two side by side`() {
        withNewm(onScreens) { t ->
            t.open("a")
            t.open("b")
            t.press("next-layout")
            t.eventually { assertEquals(listOf(0.5, 0.0, 0.5, 1.0), t.tile("b")) } // (columns, after the grid)
            t.press("next-layout")
            t.eventually { assertEquals(listOf(0.0, 0.5, 1.0, 0.5), t.tile("b")) } // (rows)
        }
        withNewm(emptyMap()) { t ->
            t.open("a")
            t.open("b")
            t.press("next-layout")
            t.eventually { assertEquals(2.0, t.tile("b")[3]) }
        }
    }

    @Test
    fun `the keyboard's next layout goes round`() = withNewm(mapOf("screens" to mapOf("enabled" to true)), { keyboardLayouts = "us,ru" }) { t ->
        val before = t.onLoop { t.caulis.keyboardLayoutNow }
        t.press("next-keyboard-layout")
        t.eventually { assertTrue(t.onLoop { t.caulis.keyboardLayoutNow } != before) }
    }

    @Test
    fun `the keys go by position - Super+Z is the same on the Russian layout`() = withNewm(
        mapOf("screens" to mapOf("enabled" to true), "key_bindings" to { l: Layout -> listOf("L-z" to { l.toggleMaximize() }) }),
        { keyboardLayouts = "us,ru" },
    ) { t ->
        t.open("a")
        t.open("b")
        t.onLoop { t.caulis.switchKeyboardLayout(1) }
        val superKey = 125
        val z = 44
        t.onLoop {
            t.caulis.simulateKey(superKey, true)
            t.caulis.simulateKey(z, true)
            t.caulis.simulateKey(z, false)
            t.caulis.simulateKey(superKey, false)
        }
        t.eventually { assertEquals(listOf(0.0, 0.0, 1.0, 1.0), t.tile("b")) }
    }

    @Test
    fun `settings reach config files by their snake_case names`() {
        val (s, problems) = DataConfig.settings(linkedMapOf(
            "screens" to linkedMapOf("walk_onto_empty" to false, "walk_hint" to false, "layout_hint" to false, "maximize_ends_on_focus" to false),
            "windows" to linkedMapOf("focus_after_close" to "nearest", "focus_remembers" to false, "child_placement" to "auto"),
            "gestures" to linkedMapOf("wall_swipe" to "swipe-3"),
        ), Caulis(), "config.json")
        assertEquals(emptyList(), problems)
        @Suppress("UNCHECKED_CAST")
        assertEquals(false, (s["screens"] as Map<String, Any?>)["walk_onto_empty"])
    }
}
