package newm

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The launcher's searches besides programs: conversions, files by name, emoji, settings, the plain list of them. */
class LauncherProvidersTest {
    private fun app(kind: String, name: String = kind) = DesktopApp(name, "", "", "", kind = kind)

    @Test
    fun `conversions, English and Russian`() {
        assertEquals("6.213711922", UnitConverter.read("10 km to mi")?.text)
        assertEquals("22.22222222", UnitConverter.read("72 f in c")?.text)
        assertEquals("5000", UnitConverter.read("5 гб в мб")?.text)
        assertEquals("90", UnitConverter.read("1.5h to min")?.text)
        assertEquals("90", UnitConverter.read("1,5 часа в минутах")?.text)
        assertEquals("100", UnitConverter.read("100 km/h to км/ч")?.text)
        assertEquals("mi", UnitConverter.read("10 km")?.to, "a unit alone: its usual counterpart")
        assertEquals("0xff", UnitConverter.read("255 to hex")?.text)
        assertEquals("255", UnitConverter.read("0xff")?.text)
        assertEquals("1", UnitConverter.read("8 bit to B")?.text)
        assertEquals("125", UnitConverter.read("1 Kb to B")?.text, "Kb is kilobits")
        assertEquals("1000", UnitConverter.read("1 kb to B")?.text, "kb is kilobytes")
    }

    @Test
    fun `what is no conversion stays no conversion`() {
        for (t in listOf("firefox", "10", "2+2", "10 km to kg", "10 foo to bar", "7zip", "", "1 2 3")) assertNull(UnitConverter.read(t), t)
    }

    @Test
    fun `a conversion's other units for its panel`() {
        val others = UnitConverter.others(assertNotNull(UnitConverter.read("1 km to m")))
        assertTrue("1000 m" in others && "100000 cm" in others, others.toString())
        assertEquals(listOf("0xa", "10", "0o12", "0b1010"), UnitConverter.others(assertNotNull(UnitConverter.read("10 to hex"))))
    }

    @Test
    fun `files by name, near first, hidden and skipped not entered, bounded`() {
        val root = Files.createTempDirectory("find")
        try {
            Files.createDirectories(root.resolve("a/b"))
            Files.createDirectories(root.resolve(".hidden"))
            Files.createDirectories(root.resolve("node_modules"))
            for (f in listOf("a/b/report-old.txt", "report.txt", ".hidden/report.txt", "node_modules/report.txt")) Files.writeString(root.resolve(f), "")
            val found = FileFinder.find(listOf(root), "report", setOf("node_modules"), 1000, 10).map { root.relativize(it).toString() }
            assertEquals(listOf("report.txt", "a/b/report-old.txt"), found.filter { "node" !in it }.take(2))
            assertEquals(listOf("report.txt"), FileFinder.find(listOf(root), "report", setOf("node_modules"), 1000, 1).map { root.relativize(it).toString() })
            assertEquals(emptyList(), FileFinder.find(listOf(root), "report", emptySet(), 1000, 10, cancelled = { true }))
            assertEquals(emptyList(), FileFinder.find(listOf(root), "  ", emptySet(), 1000, 10))
            assertEquals(emptyList(), FileFinder.find(listOf(root.resolve("nowhere")), "x", emptySet(), 1000, 10))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `emoji are found in both languages, and let go`() {
        assertEquals("🔥", LauncherBuiltins.emoji("fire").first().command)
        assertEquals("🔥", LauncherBuiltins.emoji("огонь").first().command)
        assertTrue(EmojiTable.rows().size > 100)
        EmojiTable.drop()
        assertEquals("😀", EmojiTable.parse(sequenceOf("# a note", "", "😀 smile")).single().emoji)
    }

    @Test
    fun `settings are read from the guide's tables`() {
        val rows = SettingsTable.parse(listOf("## keysHelp { }", "| Setting | Default | Meaning |", "|---|---|---|", "| `width`, `height` | `900`, `820` | its size |", "| `enterRuns` | `true` | Enter does `it` |", "## Events", "| `x` | `1` | y |"))
        assertEquals(listOf("keysHelp", "keysHelp", ""), rows.map { it.section })
        assertEquals("keysHelp { enterRuns = true }", rows[1].snippet())
        assertEquals("Enter does it", rows[1].words)
        assertEquals("x = 1", rows[2].snippet())
        // The real pages are in the jar's resources.
        assertTrue(SettingsTable.rows().any { it.section == "keysHelp" && it.name == "pressToFind" })
        SettingsTable.drop()
    }

    @Test
    fun `results go together in their order`() {
        val base = listOf(app("calc"), app("app"), app("action"), app("file"))
        val merged = mergedResults(base, listOf(app("mine"), app("windows"), app("units")))
        assertEquals(listOf("calc", "units", "app", "windows", "action", "file", "mine"), merged.map { it.kind })
    }

    @Test
    fun `a provider's prefix keeps it apart, off stays off, and it can go away`() {
        val fast = LauncherProviders.register("mine", "Mine", prefix = { "!" }) { ask -> listOf(app("mine", ask.text)) }
        val plain = LauncherProviders.register("plain") { _ -> emptyList() }
        try {
            val all = LauncherProviders.list()
            assertEquals(listOf("mine" to "hello"), LauncherProviders.chosen(all, "!hello", emptySet()).map { it.first.name to it.second })
            assertTrue(LauncherProviders.chosen(all, "hello", emptySet()).none { it.first.name == "mine" })
            assertTrue(LauncherProviders.chosen(all, "hello", emptySet()).any { it.first.name == "plain" })
            assertTrue(LauncherProviders.chosen(all, "hello", setOf("plain")).none { it.first.name == "plain" })
            assertEquals("Mine", LauncherProviders.headingOf("mine"))
            assertEquals("Mine", app("mine").group)
        } finally {
            fast.close()
            plain.close()
        }
        assertTrue(LauncherProviders.list().none { it.name == "mine" })
    }

    @Test
    fun `a provider that fails costs nothing else`() {
        val bad = LauncherProviders.register("bad") { _ -> error("no") }
        try {
            val r = LauncherProviders.list().first { it.name == "bad" }
            assertEquals(emptyList(), LauncherProviders.ask(r, LauncherAsk("x", java.lang.reflect.Proxy.newProxyInstance(Shell::class.java.classLoader, arrayOf(Shell::class.java)) { _, _, _ -> null } as Shell)))
        } finally {
            bad.close()
        }
    }
}
