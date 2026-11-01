package newm

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Screens as a grid (screens { overflow = "grid" }, the default): on paper, and with real windows at exact places. */
class ScreensGridTest {
    private val KEY_LEFTALT = 56

    // (These count on two windows a screen, in columns; the new defaults: ErgonomicsTest.)
    @BeforeTest
    fun settings() = Config.loadConfig(mapOf("screens" to mapOf("windows_per_screen" to 2, "layout" to "columns")))

    @AfterTest
    fun reset() = Config.loadConfig(emptyMap())

    // A workspace of a 1920x1080 monitor; each entry a screen: its place and its windows' handles.
    private fun wall(vararg screens: Pair<Cell, List<Int>>): WorkspaceState {
        val ws = WorkspaceState(Workspace(null, 0, 0, 1920, 1080), i = 0.0, j = 0.0, size = 1.0)
        for ((cell, windows) in screens) for ((slot, h) in windows.withIndex()) ws.viewStates[h] = ViewState(isTiled = true, screen = cell, slot = slot, w = 1.0, h = 1.0)
        ws.tileScreens()
        return ws
    }

    private fun WorkspaceState.cells() = readScreens().associate { it.cell to it.windows.toList() }

    private fun WorkspaceState.place(h: Int) = viewStates.getValue(h).let { listOf(it.i, it.j, it.w, it.h) }

    private fun load(vararg s: Pair<String, Any?>) = Config.loadConfig(mapOf("screens" to mapOf("windows_per_screen" to 2, "layout" to "columns", *s)))

    @Test
    fun `new screens grow into a near-square around the focused one, not a row`() {
        val taken = arrayListOf(Cell(0, 0))
        var at = Cell(0, 0)
        val grown = List(8) {
            at = Placement.freeCellNear(taken, at) // (the new window is focused, the next one opens next to it)
            taken += at
            at
        }
        assertEquals(listOf(Cell(1, 0), Cell(1, 1), Cell(0, 1), Cell(0, 2), Cell(1, 2), Cell(2, 2), Cell(2, 1), Cell(2, 0)), grown)
    }

    @Test
    fun `a focused screen in the middle with all sides taken - the nearest free place`() {
        val cross = listOf(Cell(0, 0), Cell(1, 0), Cell(-1, 0), Cell(0, 1), Cell(0, -1))
        assertEquals(Cell(1, 1), Placement.freeCellNear(cross, Cell(0, 0)))
    }

    @Test
    fun `compact takes a neighbour with room on every side before a new screen`() {
        val below = mutableListOf(Screen(null, mutableListOf(1, 2), Cell(0, 0)), Screen(null, mutableListOf(3), Cell(0, 1)))
        Placement.placeOnScreens(below, 0, 1, 9, Cell(0, 0))
        assertEquals(listOf(9, 3), below[1].windows, "going on: its first place")
        val above = mutableListOf(Screen(null, mutableListOf(3), Cell(0, -1)), Screen(null, mutableListOf(1, 2), Cell(0, 0)))
        Placement.placeOnScreens(above, 1, 1, 9, Cell(0, 0))
        assertEquals(listOf(3, 9), above[0].windows, "going back: its last place")
    }

    @Test
    fun `too many windows on a screen overflow next to it, in the grid`() {
        load("windows_per_screen" to 1)
        val ws = wall(Cell(0, 0) to listOf(1, 2, 3))
        assertEquals(mapOf(Cell(0, 0) to listOf(1), Cell(1, 0) to listOf(2), Cell(1, 1) to listOf(3)), ws.cells().toSortedMap(Screens.READING))
    }

    @Test
    fun `a row or column left empty between others closes when a window went, a hole does not`() {
        load("windows_per_screen" to 1)
        val line = wall(Cell(0, 0) to listOf(1), Cell(0, 1) to listOf(2), Cell(0, 2) to listOf(3))
        line.viewStates.remove(2)
        line.pullBackScreens(Cell(0, 1))
        assertEquals(mapOf(Cell(0, 0) to listOf(1), Cell(0, 1) to listOf(3)), line.cells())
        assertEquals(listOf(0.0, 1.0, 1.0, 1.0), line.place(3))
        val block = wall(Cell(0, 0) to listOf(1), Cell(1, 0) to listOf(2), Cell(0, 1) to listOf(3), Cell(1, 1) to listOf(4))
        block.viewStates.remove(4)
        block.pullBackScreens(Cell(1, 1))
        assertEquals(mapOf(Cell(0, 0) to listOf(1), Cell(1, 0) to listOf(2), Cell(0, 1) to listOf(3)), block.cells())
    }

    @Test
    fun `pullBack compact - the screen below that fits moves in`() {
        load("windows_per_screen" to 2)
        val ws = wall(Cell(0, 0) to listOf(1, 2), Cell(0, 1) to listOf(3))
        ws.viewStates.remove(2)
        ws.pullBackScreens(Cell(0, 0))
        assertEquals(mapOf(Cell(0, 0) to listOf(1, 3)), ws.cells())
    }

    @Test
    fun `pullBack shift - in reading order over the rows`() {
        load("windows_per_screen" to 2, "pull_back_mode" to "shift")
        val ws = wall(Cell(0, 0) to listOf(1, 2), Cell(1, 0) to listOf(3, 4), Cell(0, 1) to listOf(5))
        ws.viewStates.remove(2)
        ws.pullBackScreens(Cell(0, 0))
        assertEquals(mapOf(Cell(0, 0) to listOf(1, 3), Cell(1, 0) to listOf(4, 5)), ws.cells())
    }

    @Test
    fun `let go above, below, left of the screens - a screen of its own there, in exact places`() {
        load("windows_per_screen" to 2, "layout" to "columns")
        val ws = wall(Cell(0, 0) to listOf(1, 2))
        ws.dropOnScreen(2, 0.5, 1.5)
        assertEquals(mapOf(Cell(0, 0) to listOf(1), Cell(0, 1) to listOf(2)), ws.cells())
        assertEquals(listOf(0.0, 1.0, 1.0, 1.0), ws.place(2))
        assertEquals(listOf(0.0, 0.0, 1.0, 1.0), ws.place(1))
        ws.dropOnScreen(2, 0.5, -0.5)
        // (Row 0 still has a window: above it is row -1, nothing moves.)
        assertEquals(mapOf(Cell(0, -1) to listOf(2), Cell(0, 0) to listOf(1)), ws.cells().toSortedMap(Screens.READING))
        assertEquals(listOf(0.0, -1.0, 1.0, 1.0), ws.place(2))
    }

    @Test
    fun `let go far away - the empty rows between close`() {
        load("windows_per_screen" to 2, "layout" to "columns")
        val ws = wall(Cell(0, 0) to listOf(1, 2))
        ws.dropOnScreen(2, 0.5, 3.5)
        assertEquals(mapOf(Cell(0, 0) to listOf(1), Cell(0, 1) to listOf(2)), ws.cells())
    }

    @Test
    fun `alone on its screen a window takes the screen along, its place stays one`() {
        load("windows_per_screen" to 1)
        val ws = wall(Cell(0, 0) to listOf(1), Cell(1, 0) to listOf(2))
        ws.dropOnScreen(2, 0.5, 1.5)
        assertEquals(mapOf(Cell(0, 0) to listOf(1), Cell(0, 1) to listOf(2)), ws.cells())
    }

    @Test
    fun `rows - let go in the lower half it goes below`() {
        load("windows_per_screen" to 4, "layout" to "rows")
        val ws = wall(Cell(0, 0) to listOf(1), Cell(1, 0) to listOf(2))
        ws.dropOnScreen(2, 0.5, 0.75)
        assertEquals(mapOf(Cell(0, 0) to listOf(1, 2)), ws.cells())
        assertEquals(listOf(0.0, 0.0, 1.0, 0.5), ws.place(1))
        assertEquals(listOf(0.0, 0.5, 1.0, 0.5), ws.place(2))
    }

    @Test
    fun `grid - let go in the lower half it goes below, in the upper half beside`() {
        load("windows_per_screen" to 4, "layout" to "grid")
        val below = wall(Cell(0, 0) to listOf(1), Cell(1, 0) to listOf(2))
        below.dropOnScreen(2, 0.25, 0.8)
        assertEquals(mapOf(Cell(0, 0) to listOf(1, 2)), below.cells())
        assertEquals(listOf(0.0, 0.0, 1.0, 0.5), below.place(1))
        assertEquals(listOf(0.0, 0.5, 1.0, 0.5), below.place(2))
        val beside = wall(Cell(0, 0) to listOf(1), Cell(1, 0) to listOf(2))
        beside.dropOnScreen(2, 0.75, 0.2)
        assertEquals(listOf(0.0, 0.0, 0.5, 1.0), beside.place(1))
        assertEquals(listOf(0.5, 0.0, 0.5, 1.0), beside.place(2))
    }

    @Test
    fun `grid - below on the screen's own windows, a small drag changes nothing, and back beside from the middle`() {
        load("windows_per_screen" to 4, "layout" to "grid")
        val ws = wall(Cell(0, 0) to listOf(1, 2))
        // (Its middle hardly moved: a click, a little slip.)
        ws.dropOnScreen(2, 0.75, 0.55)
        assertEquals(listOf(0.5, 0.0, 0.5, 1.0), ws.place(2))
        ws.dropOnScreen(2, 0.75, 0.8)
        assertEquals(listOf(0.0, 0.5, 1.0, 0.5), ws.place(2))
        assertEquals(listOf(0.0, 0.0, 1.0, 0.5), ws.place(1))
        ws.dropOnScreen(2, 0.75, 0.5)
        assertEquals(listOf(0.5, 0.0, 0.5, 1.0), ws.place(2), "side by side again")
    }

    @Test
    fun `grid - third window let go low, on either side`() {
        load("windows_per_screen" to 4, "layout" to "grid")
        // Right: the grid has a place there as it is.
        val right = wall(Cell(0, 0) to listOf(1, 2), Cell(1, 0) to listOf(3))
        right.dropOnScreen(3, 0.75, 0.8)
        assertEquals(listOf(0.5, 0.5, 0.5, 0.5), right.place(3))
        assertEquals(listOf(0.0, 0.0, 0.5, 1.0), right.place(1))
        // Left: only the grid filling its rows first has.
        val left = wall(Cell(0, 0) to listOf(1, 2), Cell(1, 0) to listOf(3))
        left.dropOnScreen(3, 0.25, 0.8)
        assertEquals(listOf(0.0, 0.5, 0.5, 0.5), left.place(3))
    }

    @Test
    fun `dropBelowFrom more than 1 - never, as before`() {
        load("windows_per_screen" to 4, "layout" to "grid", "drop_below_from" to 2.0)
        val ws = wall(Cell(0, 0) to listOf(1), Cell(1, 0) to listOf(2))
        ws.dropOnScreen(2, 0.75, 0.9)
        assertEquals(listOf(0.5, 0.0, 0.5, 1.0), ws.place(2))
    }

    @Test
    fun `a grid turned by a drop is the usual one again when one window is left`() {
        load("windows_per_screen" to 4, "layout" to "grid")
        val ws = wall(Cell(0, 0) to listOf(1, 2))
        ws.dropOnScreen(2, 0.75, 0.8)
        assertEquals(Screens.GRID_ROWS, ws.pageLayouts[Cell(0, 0)])
        ws.viewStates.remove(2)
        ws.tileScreens()
        assertEquals(null, ws.pageLayouts[Cell(0, 0)])
    }

    @Test
    fun `one line of screens stays as it was - across it nothing, no gaps`() {
        load("overflow" to "right", "windows_per_screen" to 2, "layout" to "columns")
        val ws = wall(Cell(0, 0) to listOf(1, 2), Cell(1, 0) to listOf(3))
        ws.dropOnScreen(2, 0.5, 1.5)
        assertEquals(mapOf(Cell(0, 0) to listOf(1, 2), Cell(1, 0) to listOf(3)).mapValues { it.value.toSet() }, ws.cells().mapValues { it.value.toSet() })
    }

    @Test
    fun `session files - col and row, and files from before the grid`() {
        assertEquals(Cell(2, -1), savedScreen(mapOf("col" to 2, "row" to -1, "page" to 7)))
        assertEquals(null, savedScreen(mapOf("col" to null, "row" to null)))
        // From before: a number along the line.
        assertEquals(Cell(3, 0), savedScreen(mapOf("page" to 3.0)))
        assertEquals(null, savedScreen(mapOf("page" to -1)))
        load("overflow" to "down")
        assertEquals(Cell(0, 3), savedScreen(mapOf("page" to 3)))
    }

    // --- with real windows ------------------------------------------------------------------------

    private val settings = mapOf("screens" to mapOf("enabled" to true, "windows_per_screen" to 1))

    // Four windows of one each: w1 at 0,0, w2 at 1,0, w3 at 1,1, w4 at 0,1.
    private fun T.block() {
        open("w1"); open("w2"); open("w3"); open("w4")
        eventually {
            assertEquals(listOf(0.0, 0.0, 1.0, 1.0), tile("w1"))
            assertEquals(listOf(1.0, 0.0, 1.0, 1.0), tile("w2"))
            assertEquals(listOf(1.0, 1.0, 1.0, 1.0), tile("w3"))
            assertEquals(listOf(0.0, 1.0, 1.0, 1.0), tile("w4"))
            assertEquals(listOf(0.0, 1.0, 1.0), view())
        }
        assertCleanView()
    }

    @Test
    fun `new windows make a square, Super+arrows go around it`() = withNewm(settings) { t ->
        t.block()
        t.onLoop { t.layout.move(0, -1) }
        t.eventually { assertEquals("w1", t.focused()); assertEquals(listOf(0.0, 0.0, 1.0), t.view()) }
        t.onLoop { t.layout.move(1, 0) }
        t.eventually { assertEquals("w2", t.focused()); assertEquals(listOf(1.0, 0.0, 1.0), t.view()) }
        t.onLoop { t.layout.move(0, 1) }
        t.eventually { assertEquals("w3", t.focused()); assertEquals(listOf(1.0, 1.0, 1.0), t.view()) }
        t.assertCleanView()
    }

    @Test
    fun `Super+Shift+arrows move a window onto the screen above and below, a screen of its own past the edge`() =
        withNewm(mapOf("screens" to mapOf("enabled" to true, "windows_per_screen" to 2, "layout" to "columns"))) { t ->
            t.open("w1")
            t.open("w2")
            t.onLoop { t.layout.moveFocusedView(0, 1) }
            t.eventually {
                assertEquals(listOf(0.0, 1.0, 1.0, 1.0), t.tile("w2"))
                assertEquals(listOf(0.0, 0.0, 1.0, 1.0), t.tile("w1"))
                assertEquals(listOf(0.0, 1.0, 1.0), t.view())
            }
            t.assertCleanView()
            // Back up: onto w1's screen, at its end.
            t.onLoop { t.layout.moveFocusedView(0, -1) }
            t.eventually {
                assertEquals(listOf(0.0, 0.0, 0.5, 1.0), t.tile("w1"))
                assertEquals(listOf(0.5, 0.0, 0.5, 1.0), t.tile("w2"))
            }
            // Up again: past the edge, above; nothing else moves.
            t.onLoop { t.layout.moveFocusedView(0, -1) }
            t.eventually {
                assertEquals(listOf(0.0, -1.0, 1.0, 1.0), t.tile("w2"))
                assertEquals(listOf(0.0, 0.0, 1.0, 1.0), t.tile("w1"))
                assertEquals(listOf(0.0, -1.0, 1.0), t.view())
            }
        }

    @Test
    fun `a window dragged with the mouse lands on the screen below`() = withNewm(
        mapOf("screens" to mapOf("enabled" to true, "windows_per_screen" to 2, "layout" to "columns"), "gesture_bindings" to mapOf("move_resize" to listOf("A", "move-1", "swipe-2"))),
    ) { t ->
        t.open("w1")
        t.open("w2")
        val ws = t.onLoop { t.layout.workspaces.first().let { it.width to it.height } }
        t.onLoop { t.caulis.simulatePointer(ws.first * 0.75, ws.second * 0.5) }
        // (A gesture's 1 is 2 screens: 0.4 takes its middle 0.8 of a screen down; let go with Alt.)
        t.onLoop { t.caulis.simulateKey(KEY_LEFTALT, true) }
        t.eventually { assertTrue(t.onLoop { t.layout.hasModifier("A") }, "Alt held") }
        t.fingers("move-1", 0.0, 0.4)
        t.onLoop { t.caulis.simulateKey(KEY_LEFTALT, false) }
        t.settle()
        t.eventually {
            assertEquals(listOf(0.0, 1.0, 1.0, 1.0), t.tile("w2"))
            assertEquals(listOf(0.0, 0.0, 1.0, 1.0), t.tile("w1"))
            assertEquals(listOf(0.0, 1.0, 1.0), t.view())
        }
        t.assertCleanView()
    }

    @Test
    fun `the overview shows the screens as they lie`() = withNewm(settings) { t ->
        t.block()
        t.onLoop { t.layout.toggleOverview() }
        t.eventually { assertEquals(listOf(-1.0, -1.0, 4.0), t.view()) }
        t.onLoop { t.layout.toggleOverview() }
        t.eventually { assertEquals(listOf(0.0, 1.0, 1.0), t.view()) }
    }

    @Test
    fun `swipes go every way on whole screens, never onto a place with no screen`() = withNewm(settings) { t ->
        t.open("w1"); t.open("w2"); t.open("w3")
        t.eventually { assertEquals(listOf(1.0, 1.0, 1.0), t.view()) }
        // Up: w2's screen. (j = 1 - 4 * delta_y: a quarter down is one screen up.)
        t.fingers("swipe-3", 0.0, 0.25)
        t.eventually { assertEquals(listOf(1.0, 0.0, 1.0), t.view()) }
        // Back down, then left: no screen at 0,1, the nearest there is (w1's: first in reading order).
        t.fingers("swipe-3", 0.0, -0.25)
        t.eventually { assertEquals(listOf(1.0, 1.0, 1.0), t.view()) }
        t.fingers("swipe-3", 0.25, 0.0)
        t.eventually { assertEquals(listOf(0.0, 0.0, 1.0), t.view()) }
    }

    @Test
    fun `the minimap's click goes to the screen there`() = withNewm(settings) { t ->
        t.block()
        t.onLoop { t.layout.minimapGoTo(t.layout.workspaces.first(), 1.5, 0.5) }
        t.eventually { assertEquals("w2", t.focused()); assertEquals(listOf(1.0, 0.0, 1.0), t.view()) }
        t.assertCleanView()
    }

    @Test
    fun `next screen goes in reading order over the rows`() = withNewm(settings) { t ->
        t.block()
        t.focus("w1")
        t.onLoop { t.layout.focusScreen(1) }
        t.eventually { assertEquals("w2", t.focused()) }
        t.onLoop { t.layout.focusScreen(1) }
        t.eventually { assertEquals("w4", t.focused()); assertTrue(t.view()[1] == 1.0) }
        t.onLoop { t.layout.focusScreen(1) }
        t.eventually { assertEquals("w3", t.focused()) }
    }

    @Test
    fun `all windows closed - the next one opens on the first screen`() = withNewm(settings) { t ->
        val a = t.open("w1")
        val b = t.open("w2")
        val c = t.open("w3")
        t.eventually { assertEquals(listOf(1.0, 1.0, 1.0), t.view()) }
        c.close(); b.close(); a.close()
        t.eventually { assertTrue(t.onLoop { t.layout.tiles().isEmpty() }) }
        t.settle()
        t.open("w4")
        t.eventually { assertEquals(listOf(0.0, 0.0, 1.0, 1.0), t.tile("w4")); assertEquals(listOf(0.0, 0.0, 1.0), t.view()) }
        t.assertCleanView()
    }
}
