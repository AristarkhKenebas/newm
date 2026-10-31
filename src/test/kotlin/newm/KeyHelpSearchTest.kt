package newm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The keys' help without a screen: finding, its rows and groups, its size, a key pressed, lines from outside. */
class KeyHelpSearchTest {
    private val close = KeyHelpEntry(KeyHelpGroup.WINDOWS, listOf("Super+Q"), "Close the window")
    private val left = KeyHelpEntry(KeyHelpGroup.WINDOWS, listOf("Super+Left", "Super+H"), "Window to the left")
    private val terminal = KeyHelpEntry(KeyHelpGroup.PROGRAMS, listOf("Super+Return"), "Open a terminal")
    private val menu = KeyHelpEntry(KeyHelpGroup.LAUNCHER, listOf("Escape"), "Close")
    private val all = listOf(terminal, close, left, menu)

    @Test
    fun `a key named exactly comes first, and any word of it finds it`() {
        assertEquals(listOf(close), keyHelpSearch(all, "Super+Q"))
        assertEquals(listOf(left), keyHelpSearch(all, "super h"))
        assertTrue(keyHelpMatches(close, "SUPER"))
        assertFalse(keyHelpMatches(close, "shift"))
    }

    @Test
    fun `words are found, a word on the other layout and a letter wrong too`() {
        assertEquals(close, keyHelpSearch(all, "close").first { it.group == KeyHelpGroup.WINDOWS })
        assertTrue(keyHelpMatches(terminal, "еуктштфд"), "terminal typed on the Russian layout")
        assertTrue(keyHelpMatches(terminal, "termnial"), "two letters swapped")
    }

    @Test
    fun `one letter finds only keys and starts of words`() {
        assertTrue(keyHelpMatches(close, "q"))
        assertFalse(keyHelpMatches(terminal, "q"))
    }

    @Test
    fun `the best group comes first, a group stays together`() {
        val found = keyHelpSearch(all, "close")
        assertEquals(found.map { it.sectionTitle }.distinct().size, found.map { it.sectionTitle }.zipWithNext().count { it.first != it.second } + 1)
        assertEquals(all, keyHelpSearch(all, "  "), "nothing typed: all, as they are")
    }

    @Test
    fun `rows, groups and going through them`() {
        val rows = keyHelpRows(all)
        assertEquals(KeyHelpRow.Title("Programs"), rows[0])
        assertEquals(listOf(0, 1, 2, 3), rows.filterIsInstance<KeyHelpRow.Line>().map { it.index })
        val sections = keyHelpSections(rows)
        assertEquals(listOf("Programs" to 1, "Windows" to 2, "In the launcher" to 1), sections.map { it.title to it.count })
        assertEquals(listOf(false, false, true), sections.map { it.inside })
        assertEquals(1, keyHelpNextSection(sections, 0, 1))
        assertEquals(3, keyHelpNextSection(sections, 2, 1))
        assertEquals(0, keyHelpNextSection(sections, 3, 1), "round")
        assertEquals(3, keyHelpNextSection(sections, 0, -1), "round the other way")
        assertEquals(0, keyHelpNextSection(emptyList(), 5, 1))
    }

    @Test
    fun `it fits every screen`() {
        for ((w, h) in listOf(3840 to 2160, 1920 to 1080, 1366 to 768, 960 to 540, 800 to 600, 640 to 360, 320 to 240, 100 to 80)) {
            val (pw, ph) = keyHelpSize(w, h, 900, 820, 24)
            assertTrue(pw in 1..w && ph in 1..h, "$pw x $ph in $w x $h")
        }
        assertEquals(900 to 820, keyHelpSize(1920, 1080, 900, 820, 24))
        assertEquals(592 to 324, keyHelpSize(640, 360, 900, 820, 24))
    }

    @Test
    fun `its shape follows its size`() {
        assertEquals(KeyHelpShape(sideList = true, stacked = false, hints = true), keyHelpShape(872, 790, 620, 440))
        assertEquals(KeyHelpShape(sideList = false, stacked = false, hints = false), keyHelpShape(500, 340, 620, 440))
        assertEquals(KeyHelpShape(sideList = false, stacked = true, hints = true), keyHelpShape(400, 500, 620, 440))
    }

    @Test
    fun `a key pressed in newm's notation`() {
        assertEquals("L-S-h", keyHelpComboOf("H", Mod.LOGO or Mod.SHIFT))
        assertEquals("L-C-Left", keyHelpComboOf("Left", Mod.LOGO or Mod.CTRL))
        assertNull(keyHelpComboOf("Shift_L", Mod.LOGO))
        assertNull(keyHelpComboOf("Control_R", Mod.LOGO))
        assertEquals("Super+Shift+H", keyHelpWords(keyHelpComboOf("h", Mod.LOGO or Mod.SHIFT)!!))
    }

    @Test
    fun `caps are short, the words stay for searching`() {
        assertEquals("Super+←", keyHelpCapText("Super+Left"))
        assertEquals("Esc", keyHelpCapText("Escape"))
        assertEquals(keyHelpKeyText("3 fingers"), keyHelpCapText("3 fingers"))
    }

    @Test
    fun `lines from outside come under their own group and go away again`() {
        val added = KeyHelpRegistry.add("test") { listOf(KeyHelpLine("tmux", listOf("Ctrl+B C"), "New tab")) }
        try {
            val own = keyHelpOwnLines().single()
            assertEquals("tmux", own.sectionTitle)
            assertEquals(KeyHelpGroup.OWN, own.group)
        } finally {
            added.close()
        }
        assertEquals(emptyList(), keyHelpOwnLines())
        // One that fails is left out.
        val bad = KeyHelpRegistry.add("bad") { error("no") }
        try { assertEquals(emptyList(), keyHelpOwnLines()) } finally { bad.close() }
    }

    @Test
    fun `groups can be hidden, by name or title`() {
        assertEquals(listOf(terminal, close, left), keyHelpVisible(all, listOf("launcher")))
        assertEquals(listOf(close, left, menu), keyHelpVisible(all, listOf("programs")))
    }

    @Test
    fun `Enter never does what is left out, nor the help itself`() {
        assertFalse(keyHelpMayRun("logout"))
        assertFalse(keyHelpMayRun("key-help"))
        assertTrue(keyHelpMayRun("close-window"))
        assertTrue(keyHelpMayRun(null))
    }

    @Test
    fun `the settings come through config json`() {
        val (s, problems) = DataConfig.settings(mapOf("keys_help" to mapOf("width" to 700, "lines" to listOf(mapOf("section" to "tmux", "what" to "New tab", "keys" to listOf("Ctrl+B C"))))), dev.caulis.wm.Caulis(), "config.json")
        assertEquals(emptyList(), problems)
        Config.loadConfig(s)
        try {
            assertEquals(700, confKeyHelpWidth())
            assertEquals("tmux", keyHelpOwnLines().single().sectionTitle)
        } finally {
            Config.loadConfig(emptyMap())
        }
    }
}
