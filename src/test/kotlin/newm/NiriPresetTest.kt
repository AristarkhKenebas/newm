package newm

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** preset = "niri": the numbers of its documentation, its keys, config.kdl, and nothing changes for anyone else. */
class NiriPresetTest {
    @AfterTest
    fun reset() = Config.loadConfig(emptyMap())

    private val niri = mapOf<String, Any?>("preset" to "niri")

    @Test
    fun `presets - niri's values under the configuration, and none without it`() {
        Config.loadConfig(emptyMap())
        assertFalse(Columns.on())
        assertEquals(null, Config.lookup("walls.order"))
        Config.loadConfig(niri + ("columns" to mapOf("gaps" to 8.0)))
        assertTrue(Columns.on())
        assertEquals(8.0, Columns.gaps(), "what the configuration says wins")
        assertEquals("stack", Config.lookup("walls.order"))
        assertEquals(listOf(1.0 / 3, 0.5, 2.0 / 3), Columns.presetWidths())
    }

    @Test
    fun `every key of the table is an action there is`() {
        for ((combo, action, _) in NiriPreset.KEYS) assertNotNull(KeyActions.byName(action), "$combo: $action")
    }

    @Test
    fun `switch-preset-column-width - the first bigger by more than a hair, else the first, and back`() {
        val p = listOf(1.0 / 3, 0.5, 2.0 / 3)
        assertEquals(0.5, Columns.nextPreset(p, 1.0 / 3, 1, 0.001))
        assertEquals(1.0 / 3, Columns.nextPreset(p, 2.0 / 3, 1, 0.001))
        assertEquals(1.0 / 3, Columns.nextPreset(p, 0.5, -1, 0.001))
        assertEquals(2.0 / 3, Columns.nextPreset(p, 0.2, -1, 0.001))
    }

    @Test
    fun `columns open right of the focused one, half wide with gaps counted, the view moves only as needed`() = withNewm(niri) { t ->
        t.open("a")
        t.settle()
        val w = t.onLoop { t.layout.state.workspaceState(t.layout.workspaces[0]).usableWidth() }
        val half = (w - 16) * 0.5 / w
        assertEquals(Math.round(half * 100) / 100.0, t.tile("a")[2])
        t.open("b")
        t.eventually { assertEquals(Math.round(half * 100) / 100.0, t.tile("b")[0]) }
        // Two half columns in view: it stays at the start.
        t.eventually { assertEquals(0.0, t.view()[0], 0.02) }
        t.open("c")
        // The third: the least that shows it whole with its gap.
        t.eventually { assertEquals(Math.round(2 * half * 100) / 100.0, t.tile("c")[0]) }
        val g = 16.0 / w
        t.eventually { assertEquals(2 * half + (half - g / 2) + g + g / 2 - 1 - g / 2 + g / 2, t.onLoop { t.wsState().i }, 0.02) }
        // Back to the first: at its left edge with its padding.
        t.focus("a")
        t.eventually { assertEquals(0.0, t.onLoop { t.wsState().i }, 0.02) }
        // Between: b fits as it is, nothing moves.
        t.focus("b")
        t.eventually { assertEquals(0.0, t.onLoop { t.wsState().i }, 0.02) }
    }

    @Test
    fun `width presets, into a column and out, moved along the row`() = withNewm(niri) { t ->
        t.open("a")
        t.open("b")
        t.settle()
        t.onLoop { t.layout.nextColumnWidth(1) }
        t.eventually { t.onLoop { assertEquals(2.0 / 3, t.layout.state.viewState(t.layout.viewOf(t.window("b"))!!).colWidth, 1e-6) } }
        t.focus("a")
        t.onLoop { t.layout.consumeIntoColumn() }
        t.eventually { assertEquals(t.tile("a")[0], t.tile("b")[0], "in one column") }
        t.eventually { assertTrue(t.tile("b")[1] > t.tile("a")[1], "below it") }
        t.onLoop { t.layout.expelFromColumn() }
        t.eventually { assertTrue(t.tile("b")[0] > t.tile("a")[0], "out again") }
        t.onLoop { t.layout.moveColumn(1) }
        t.eventually { assertTrue(t.tile("a")[0] > t.tile("b")[0], "moved right") }
    }

    @Test
    fun `a stack of walls - an empty one below, new one when it fills, digits by place, the view vertical`() = withNewm(niri) { t ->
        t.open("a")
        t.eventually { t.onLoop { assertEquals(2, t.layout.walls.stackOf(t.layout.workspaces[0]).size, "the empty one below") } }
        t.onLoop { t.layout.walls.step(1) }
        t.eventually { t.onLoop { assertTrue(t.layout.views(t.layout.workspaces[0]).isEmpty(), "on the empty one") } }
        t.open("b")
        t.eventually { t.onLoop { assertEquals(3, t.layout.walls.stackOf(t.layout.workspaces[0]).size) } }
        t.onLoop { t.layout.walls.digit(1) }
        t.eventually { assertEquals("a", t.focused()) }
        t.onLoop { t.layout.walls.digit(2) }
        t.eventually { assertEquals("b", t.focused()) }
    }

    @Test
    fun `fullscreen and back in a column`() = withNewm(niri) { t ->
        t.open("a")
        t.open("b")
        t.settle()
        val before = t.tile("b")
        t.onLoop { t.layout.toggleFullscreen(true) }
        t.eventually { assertEquals(1.0, t.tile("b")[2]) }
        t.onLoop { t.layout.toggleFullscreen(false) }
        t.eventually { assertEquals(before, t.tile("b")) }
    }

    @Test
    fun `a config kdl is read - settings, keys, what is not known said`() {
        val r = NiriImport.read(
            """
            // a comment
            layout {
                gaps 8
                center-focused-column "on-overflow"
                preset-column-widths { proportion 0.25; proportion 0.5; }
                default-column-width { proportion 0.75; }
                focus-ring { width 2; active-color "#ff0000"; }
                /- shadow { on }
                struts { left 4; }
            }
            binds {
                Mod+T hotkey-overlay-title="Term" { spawn "foot" "-e" "fish"; }
                Mod+P { spawn "sh" "-c" "grim -g \"$(slurp)\" - | wl-copy"; }
                Mod+Q repeat=false { close-window; }
                Mod+1 { focus-workspace 1; }
                Mod+Y { toggle-column-tabbed-display; }
                Mod+WheelScrollDown cooldown-ms=150 { focus-workspace-down; }
            }
            animations { workspace-switch { spring damping-ratio=1.0 stiffness=500 epsilon=0.0001; }
                window-open { duration-ms 200; curve "ease-out-expo"; }
            }
            spawn-at-startup "waybar"
            output "eDP-1" { scale 2.0; position x=0 y=0; mode "1920x1080@60.0"; }
            input { keyboard { xkb { layout "us,ru"; } repeat-rate 30; } workspace-auto-back-and-forth }
            hotkey-overlay { skip-at-startup; }
            """.trimIndent(),
        )
        val columns = r.settings["columns"] as Map<*, *>
        assertEquals(8.0, columns["gaps"])
        assertEquals("on-overflow", columns["center_focused"])
        assertEquals(listOf(0.25, 0.5), columns["preset_widths"])
        assertEquals(0.75, columns["default_width"])
        assertEquals("#ff0000", (r.settings["focus"] as Map<*, *>)["color"])
        @Suppress("UNCHECKED_CAST")
        val keys = r.settings["niri_keys"] as List<Triple<String, String, List<String>>>
        assertTrue(Triple("Super+T", "launch", listOf("foot -e fish")) in keys)
        assertTrue(Triple("Super+P", "launch", listOf("sh -c 'grim -g \"$(slurp)\" - | wl-copy'")) in keys, "$keys")
        assertTrue(Triple("Super+1", "go-to-digit", listOf("1")) in keys)
        for ((_, a, _) in keys) assertNotNull(KeyActions.byName(a), a)
        assertTrue(r.left.any { "toggle-column-tabbed-display" in it }, "said: ${r.left}")
        assertTrue(r.left.any { "struts" in it })
        assertTrue(r.left.any { "hotkey-overlay" in it })
        assertEquals(1920, ((r.settings["outputs"] as List<*>)[0] as Map<*, *>)["width"])
        assertEquals(listOf("waybar"), r.settings["niri_startup"])
        assertTrue((r.settings["animations"] as Map<*, *>).containsKey("walls"))
    }

    @Test
    fun `a mistake in a kdl file says its line`() {
        val e = runCatching { Kdl.parse("a {\n  b \"unclosed\n}") }.exceptionOrNull()
        assertTrue(e is Kdl.Problem && "line" in e.message!!, "$e")
    }
}
