package newm

import dev.caulis.wm.Caulis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * newm's window management on a headless Caulis, with real windows: where windows open, how
 * the view zooms, swipes, the overview, fullscreen, resizing and closing — the tiles (i, j,
 * w, h) and the view (i, j, size) the original newm's algorithm gives (worked out by hand from
 * legacy/newm/layout.py and state.py, step by step, in the comments).
 */
@OptIn(dev.caulis.log.InternalCaulisApi::class)
class LayoutBarsAndSpecialsTest {

    // --- windows { newPlacement = "compact" } (the default)

    @Test
    fun `compact - four in a square, the bottom left focused - the new one goes beside it, nothing moves, no hole above`() = withNewm(emptyMap()) { t ->
        for (n in 1..4) t.open("w$n")
        val tiles = (1..4).associate { "w$it" to t.tile("w$it") }
        // Four windows opened one after the other: a 2 x 2 block, not a row.
        assertEquals(setOf(0.0, 1.0), tiles.values.map { it[0] }.toSet(), "two columns: $tiles")
        assertEquals(setOf(0.0, 1.0), tiles.values.map { it[1] }.toSet(), "two rows: $tiles")
        val bottomLeft = tiles.entries.first { it.value[0] == 0.0 && it.value[1] == 1.0 }.key
        t.focus(bottomLeft)
        val view = t.view()
        t.open("w5")
        t.eventually {
            for ((k, v) in tiles) assertEquals(v, t.tile(k), "$k stays where it was")
            val w5 = t.tile("w5")
            // Below it or left of it (right-of-focused put it right of it and moved the right column on: a hole above it).
            assertTrue(w5 == listOf(0.0, 2.0, 1.0, 1.0) || w5 == listOf(-1.0, 1.0, 1.0, 1.0), "beside the focused one: $w5")
            assertEquals("w5", t.focused())
        }
        val moved = t.view().zip(view).sumOf { (a, b) -> Math.abs(a - b) }
        assertTrue(moved <= 1.0 + 1e-6, "the view moves one tile at most: ${t.view()} from $view")
    }

    @Test
    fun `compact - a row of three, the middle one focused - the new one opens next to it, nothing moves`() = withNewm(RIGHT_OF_FOCUSED) { t ->
        t.open("w1")
        t.open("w2")
        t.open("w3")
        t.eventually { assertEquals(listOf(2.0, 0.0, 1.0, 1.0), t.tile("w3")) }
        t.onLoop { Config.loadConfig(mapOf("windows" to mapOf("new_placement" to "compact"), "screens" to mapOf("enabled" to false))) }
        t.focus("w2")
        val view = t.view()
        t.open("w4")
        t.eventually {
            assertEquals(listOf(0.0, 0.0, 1.0, 1.0), t.tile("w1"))
            assertEquals(listOf(1.0, 0.0, 1.0, 1.0), t.tile("w2"))
            assertEquals(listOf(2.0, 0.0, 1.0, 1.0), t.tile("w3"))
            val w4 = t.tile("w4")
            assertTrue(w4 == listOf(1.0, 1.0, 1.0, 1.0) || w4 == listOf(1.0, -1.0, 1.0, 1.0), "below or above the focused one: $w4")
        }
        val moved = t.view().zip(view).sumOf { (a, b) -> Math.abs(a - b) }
        assertTrue(moved <= 1.0 + 1e-6, "the view moves one tile at most: ${t.view()} from $view")
    }

    @Test
    fun `compact on screens - the focused screen full, the next one has room - the new window goes there, no screen moves on`() = withNewm(screens()) { t ->
        t.open("w1")
        t.open("w2")
        t.open("w3")
        t.eventually { assertEquals(listOf(1.0, 0.0, 1.0, 1.0), t.tile("w3")) }
        t.focus("w1")
        t.open("w4")
        t.eventually {
            assertEquals(listOf(0.0, 0.0, 0.5, 1.0), t.tile("w1"))
            assertEquals(listOf(0.5, 0.0, 0.5, 1.0), t.tile("w2"))
            assertEquals(listOf(1.0, 0.0, 0.5, 1.0), t.tile("w4"))
            assertEquals(listOf(1.5, 0.0, 0.5, 1.0), t.tile("w3"))
            assertEquals(listOf(1.0, 0.0, 1.0), t.view(), "one screen on")
        }
        t.assertCleanView()
    }

    // --- special workspaces sent to by a rule

    @Test
    fun `a Caulis rule sends spotify into the special workspace music - never on the wall, shown when toggled`() =
        withNewm(emptyMap(), setup = { addRule { appId("spotify"); specialWorkspace = "music" } }) { t -> checkMusic(t, "Spotify") }

    @Test
    fun `a view rule sends spotify into the special workspace music - never on the wall, shown when toggled`() = withNewm(
        mapOf("view" to mapOf("rules" to { v: View -> if (v.appId.equals("spotify", ignoreCase = true)) mapOf("special_workspace" to "music") else null })),
    ) { t -> checkMusic(t, "spotify") }

    // A window with the app id [appId] opens: into "music", hidden; the wall's window and the view stay; toggled: shown.
    private fun checkMusic(t: T, appId: String) {
        t.open("w1")
        val tile = t.tile("w1")
        val view = t.view()
        t.client.window("player", appId, null).draw()
        // (Watched while it opens: never a view of newm's, the wall never moves.)
        val deadline = System.nanoTime() + 1_500_000_000
        while (System.nanoTime() < deadline) {
            t.onLoop {
                assertTrue(t.layout.viewsNow().none { it.title == "player" }, "the player never on the wall")
            }
            assertEquals(tile, t.tile("w1"))
            t.client.roundtrips(1)
        }
        t.eventually {
            t.onLoop {
                val w = t.caulis.desktop.allWindows.first { it.title == "player" }
                val pad = t.caulis.desktop.scratchpadOf(w)
                assertEquals("music", pad?.name, "in the special workspace music")
                assertFalse(pad!!.shown, "hidden until shown")
            }
        }
        assertEquals(tile, t.tile("w1"))
        assertEquals(view, t.view())
        assertEquals("w1", t.focused(), "the focus stays")
        t.onLoop { t.layout.toggleSpecialWorkspace("music") }
        t.eventually { t.onLoop { assertTrue(t.caulis.desktop.scratchpadOf(t.caulis.desktop.allWindows.first { it.title == "player" })!!.shown, "shown") } }
        assertEquals(tile, t.tile("w1"))
    }

    // --- special workspaces by keys and the mouse

    // The window [title] has a view of newm's on the wall now (placed in the layout).
    private fun T.onWall(title: String): Boolean = onLoop {
        val w = caulis.desktop.allWindows.firstOrNull { it.title == title } ?: return@onLoop false
        caulis.desktop.scratchpadOf(w) == null && layout.viewOf(w)?.let { layout.state.findViewOrNull(it) } != null
    }

    private fun T.specialShown(name: String): Boolean = onLoop { caulis.desktop.monitors.any { caulis.desktop.shownSpecialOn(it)?.name == name } }

    private fun T.inSpecial(title: String): String? = onLoop {
        caulis.desktop.allWindows.firstOrNull { it.title == title }?.let { caulis.desktop.scratchpadOf(it)?.name }
    }

    @Test
    fun `a window moved into the special workspace by mistake comes back out by keys - a view again, compact, focused`() = withNewm(emptyMap()) { t ->
        t.open("w1")
        t.open("w2")
        t.open("chat")
        val w1 = t.tile("w1")
        val w2 = t.tile("w2")
        t.onLoop { t.layout.moveToSpecialWorkspace("music") }
        t.eventually {
            assertEquals("music", t.inSpecial("chat"))
            assertFalse(t.onWall("chat"), "its view left the wall")
            assertEquals("chat", t.focused(), "it keeps the focus in there")
        }
        t.settle()
        t.onLoop { t.layout.moveOutOfSpecialWorkspace() }
        t.eventually {
            assertEquals(null, t.inSpecial("chat"))
            assertTrue(t.onWall("chat"), "a view on the wall again")
            assertEquals("chat", t.focused())
            assertFalse(t.specialShown("music"), "the empty special workspace hides")
        }
        t.settle()
        assertEquals(w1, t.tile("w1"), "the others stay")
        assertEquals(w2, t.tile("w2"), "the others stay")
        val chat = t.tile("chat")
        assertEquals(listOf(1.0, 1.0), chat.drop(2), "one tile: $chat")
        assertTrue(chat.take(2) != w1.take(2) && chat.take(2) != w2.take(2), "a free tile: $chat")
        assertTrue(Math.abs(chat[0] - w2[0]) + Math.abs(chat[1] - w2[1]) <= 1.0 + 1e-6, "next to the window focused before (w2 at $w2): $chat")
    }

    @Test
    fun `from-special-workspace with the special workspace hidden brings its last focused window back`() = withNewm(emptyMap()) { t ->
        t.open("w1")
        t.open("chat")
        t.onLoop { t.layout.moveToSpecialWorkspace("music") }
        t.eventually { assertEquals("music", t.inSpecial("chat")) }
        t.onLoop { t.layout.toggleSpecialWorkspace("music") }
        t.eventually { assertEquals("w1", t.focused()) }
        t.settle()
        t.onLoop { t.layout.moveOutOfSpecialWorkspace() }
        t.eventually {
            assertEquals(null, t.inSpecial("chat"))
            assertTrue(t.onWall("chat"))
            assertEquals("chat", t.focused())
        }
    }

    @Test
    fun `special-workspace from the overview leaves the overview and shows it`() = withNewm(emptyMap()) { t ->
        t.open("w1")
        t.open("player")
        t.onLoop { t.layout.moveToSpecialWorkspace("music", silent = true) }
        t.eventually { assertEquals("music", t.inSpecial("player")) }
        t.settle()
        t.onLoop { t.layout.toggleOverview() }
        t.eventually { assertTrue(t.onLoop { t.layout.overviewShown() }) }
        t.settle()
        t.onLoop { t.layout.toggleSpecialWorkspace("music") }
        t.eventually {
            assertFalse(t.onLoop { t.layout.overviewShown() }, "the overview ends")
            assertTrue(t.specialShown("music"), "shown")
        }
        // (And it stays: nothing hides it again a moment later.)
        Thread.sleep(500)
        t.client.roundtrips(2)
        assertTrue(t.specialShown("music"), "still shown")
        assertEquals("player", t.focused())
    }

    @Test
    fun `Super+drag a window of the shown special workspace onto the wall brings it out - inside, back to its tile`() =
        withNewm(mapOf("gesture_bindings" to mapOf("move_resize" to listOf(null, "move-1", "swipe-2")))) { t ->
            t.open("w1")
            t.open("chat")
            t.onLoop { t.layout.moveToSpecialWorkspace("music") }
            t.eventually { assertTrue(t.specialShown("music")) }
            t.settle()
            // Drags the window by (dx, dy) pixels from its middle; returns where it was meanwhile.
            fun drag(dx: Double, dy: Double): Pair<Int, Int> {
                val (x, y) = t.onLoop {
                    val w = t.caulis.desktop.allWindows.first { it.title == "chat" }
                    val cx = w.x + w.visibleRect.width / 2.0
                    val cy = w.y + w.visibleRect.height / 2.0
                    t.caulis.desktop.pointerMoved(0, cx, cy)
                    cx to cy
                }
                val g = NewmGesture("move-1")
                assertTrue(t.onLoop { t.layout.gesture(g) }, "the drag is taken")
                val scale = t.onLoop { t.layout.dragScale() }
                val before = t.onLoop { t.caulis.desktop.allWindows.first { it.title == "chat" }.let { it.x to it.y } }
                t.onLoop { g.update(mapOf("delta_x" to dx / scale, "delta_y" to dy / scale, "delta2_s" to 0.0)) }
                // (The pointer goes along, as it would.)
                t.onLoop { t.caulis.desktop.pointerMoved(0, x + dx, y + dy) }
                val during = t.onLoop { t.caulis.desktop.allWindows.first { it.title == "chat" }.let { it.x to it.y } }
                assertEquals(before.first + Math.round(dx).toInt(), during.first, "it follows the pointer")
                t.onLoop { g.terminate() }
                t.settle()
                return during
            }
            // Within the special workspace: back to its tile.
            val tile = t.onLoop { t.caulis.desktop.allWindows.first { it.title == "chat" }.let { it.x to it.y } }
            drag(30.0, 20.0)
            t.eventually {
                assertEquals("music", t.inSpecial("chat"))
                assertEquals(tile, t.onLoop { t.caulis.desktop.allWindows.first { it.title == "chat" }.let { it.x to it.y } }, "back to its tile")
            }
            // Onto the dimmed wall left of it: out, a view of newm's, focused.
            val (left, middle) = t.onLoop {
                val area = t.caulis.desktop.specialWorkspaceArea(t.caulis.desktop.focusedMonitor)!!
                val w = t.caulis.desktop.allWindows.first { it.title == "chat" }
                area.x to w.x + w.visibleRect.width / 2.0
            }
            drag(left - 10.0 - middle, 0.0)
            t.eventually {
                assertEquals(null, t.inSpecial("chat"))
                assertTrue(t.onWall("chat"), "a view on the wall again")
                assertEquals("chat", t.focused())
            }
        }

    @Test
    fun `windows in a special workspace look like the wall's - corners, focus border, padding, size`() = withNewm(
        mapOf("view" to mapOf("corner_radius" to 20.0, "padding" to 10.0), "focus" to mapOf("width" to 3.0), "special_workspace" to mapOf("gap" to 50, "size" to 0.8)),
    ) { t ->
        t.open("w1")
        t.open("chat")
        t.onLoop { t.layout.moveToSpecialWorkspace("music") }
        t.eventually { assertTrue(t.specialShown("music")) }
        t.settle()
        t.eventually {
            t.onLoop {
                val desktop = t.caulis.desktop
                val w = desktop.allWindows.first { it.title == "chat" }
                val fx = desktop.windowEffects(w)
                assertEquals(20, fx.cornerRadius, "view { cornerRadius }")
                assertEquals(3, fx.border?.width, "the focus border, as wide as focus { width }")
                // One window: the special workspace's area (gap 50, 0.8 of the rest, centred) less the padding around it.
                val monitor = desktop.focusedMonitor.usableArea
                val area = desktop.specialWorkspaceArea(desktop.focusedMonitor)!!
                assertEquals(Math.round((monitor.width - 100) * 0.8).toInt(), area.width, "size 0.8 inside the gap: $area of $monitor")
                assertEquals(area.x + 10, w.x, "padding left")
                assertEquals(area.y + 10, w.y, "padding above")
                assertEquals(area.width - 20 to area.height - 20, w.configuredSize, "padding all round")
                // The wall's windows are not touched (newm draws those).
                assertEquals(0, desktop.windowEffects(t.window("w1")).cornerRadius)
            }
        }
        // specialWorkspace { cornerRadius } of its own.
        t.onLoop {
            Config.loadConfig(mapOf("view" to mapOf("corner_radius" to 20.0, "padding" to 10.0), "special_workspace" to mapOf("corner_radius" to 4.0), "screens" to mapOf("enabled" to false)))
            t.layout.updateConfig()
        }
        t.eventually { assertEquals(4, t.onLoop { t.caulis.desktop.windowEffects(t.caulis.desktop.allWindows.first { it.title == "chat" }).cornerRadius }) }
    }

    @Test
    fun `a special workspace's own glow, worked out from the room to the screen's edge, or set, or as focus`() {
        fun softness(settings: Map<String, Any?>): Int? {
            var result: Int? = null
            withNewm(settings) { t ->
                t.open("w1")
                t.open("chat")
                t.onLoop { t.layout.moveToSpecialWorkspace("music") }
                t.eventually { assertTrue(t.specialShown("music")) }
                result = t.onLoop {
                    val w = t.caulis.desktop.allWindows.first { it.title == "chat" }
                    t.caulis.desktop.windowEffects(w).shadow?.takeIf { it != dev.caulis.core.Shadow.NONE }?.softness
                }
            }
            return result
        }
        val special = { glow: Double -> mapOf("special_workspace" to mapOf("glow_size" to glow, "gap" to 50, "padding" to 10.0)) }
        assertEquals(55, softness(special(-1.0)), "92% of the gap and the padding, 60")
        assertEquals(33, softness(special(33.0)), "as set")
        assertEquals(20, softness(special(0.0) + ("focus" to mapOf("glow_size" to 20.0))), "unset: as focus { glowSize }")
    }
}
