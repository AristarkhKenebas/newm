package newm

import dev.caulis.log.Log
import dev.caulis.wm.Caulis
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `newm cmd log`, log { }, the bug report and the hints under failures. */
class LogCommandsTest {

    @AfterTest
    fun reset() {
        Log.areaLevels().keys.forEach(Log::clearLevel)
        Log.level = Log.PROBLEMS
    }

    @Test
    fun `levels change as area=level and the old way`() {
        assertNull(logCommand("input=3 bar=2"))
        assertEquals(3, Log.levelOf("input"))
        assertEquals(2, Log.levelOf("bar"))
        assertNull(logCommand("focus 3"))
        assertEquals(3, Log.levelOf("focus"))
        assertNull(logCommand("focus reset"))
        assertEquals(1, Log.levelOf("focus"))
        assertNull(logCommand("all=2"))
        assertEquals(2, Log.level)
        assertTrue("bar=2" in logCommand("levels")!!)
        logCommand("reset")
        assertTrue(Log.areaLevels().isEmpty())
    }

    @Test
    fun `a wrong level or area is answered, nothing changes`() {
        assertTrue("0, 1, 2 or 3" in logCommand("input=9")!!)
        assertEquals(1, Log.levelOf("input"))
        assertTrue("area=level" in logCommand("input=3 nonsense")!!)
        assertTrue("no part" in logCommand("nosucharea=3")!!.lowercase())
    }

    @Test
    fun `log section reaches Caulis, from the DSL and as data`() {
        val caulis = Caulis()
        val config = NewmConfig(caulis)
        config.log { fileLimitMb = 3; fileKeep = 1; fileLevel = 1; crashReports = false; crashReportLines = 50; crashReportsKept = 2; crashCard = false; level = 2; areas = mapOf("focus" to 3) }
        applyLogSection(caulis, config.values)
        assertEquals(3L * 1024 * 1024, caulis.logFileLimitBytes)
        assertEquals(1, caulis.logFileKeep)
        assertEquals(1, caulis.logFileLevel)
        assertFalse(caulis.crashReports)
        assertEquals(50, caulis.crashReportLines)
        assertEquals(2, caulis.crashReportsKept)
        assertNull(caulis.crashNotice)
        assertEquals(2, caulis.logLevel)
        assertEquals(3, Log.levelOf("focus"))
        // A reload without the area takes it away.
        applyLogSection(caulis, emptyMap())
        assertEquals(1, Log.levelOf("focus"))
        assertEquals(2, caulis.logFileLevel)
        assertNotNull(caulis.crashNotice)
        val data = DataConfig.settings(mapOf("log" to mapOf("file_keep" to 5)), caulis, "config.json")
        applyLogSection(caulis, data.first)
        assertEquals(5, caulis.logFileKeep)
    }

    @Test
    fun `a wrong value in log section is skipped`() {
        val caulis = Caulis()
        applyLogSection(caulis, mapOf("log" to mapOf("file_level" to 7, "file_keep" to "many")))
        assertEquals(2, caulis.logFileKeep)
        assertEquals(0, caulis.logFileLevel)
    }

    @Test
    fun `the report has no titles, secrets or names, with no newm running too`() {
        val home = System.getProperty("user.home")
        val file = LogFiles.current()
        Files.createDirectories(file.parent)
        Files.writeString(file, """
            12:00:00.000     1.000 I windows  Opened Window("My bank", firefox)
            12:00:00.100     1.100 I network  Connecting to Wi-Fi "Cafe Net"
            12:00:00.200     1.200 W autostart foo --password hunter2 in $home/secret-folder
            12:00:00.300     1.300 E config   colors.source "nonsense" is not a colour
        """.trimIndent() + "\n")
        try {
            val data = Json.write(mapOf("facts" to mapOf("GPU" to "Test GPU"), "levels" to "1 {}", "titles" to listOf("Open Title"), "state" to "Window(\"Open Title\", foot)\nOpen Title again"))
            for (text in listOf(reportText(data, false), reportText(null, false))) {
                for (gone in listOf("My bank", "Cafe Net", "hunter2", home)) assertFalse(gone in text, "$gone in:\n$text")
                assertTrue("JDK: " in text && "Kernel: " in text && "nonsense" in text && "~/secret-folder" in text, text)
            }
            val running = reportText(data, false)
            assertFalse("Open Title" in running, running)
            assertTrue("GPU: Test GPU" in running && "newm running: yes" in running)
            assertTrue("newm running: no" in reportText(null, false))
            val written = writeReport(running, Files.createTempDirectory("reports"))
            assertEquals("rw-------", java.nio.file.attribute.PosixFilePermissions.toString(Files.getPosixFilePermissions(written)))
        } finally {
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun `of a Java crash file only the head and the stacks are taken`() {
        // (Not named as Java names them, and not in /tmp: a real newm would take it for a crash.)
        val file = Files.createTempDirectory("java-crash").resolve("crash.log")
        Files.writeString(file, """
            # A fatal error has been detected
            # Problematic frame: C [libfoo.so+0x10]
            Command Line: -Dsecret=1 newm.MainKt
            Native frames:
            C  [libfoo.so+0x10] crash
            siginfo: si_signo: 11
            Registers:
            RAX=0x1 memory contents
            Environment Variables:
            PASSWORD=hunter2
        """.trimIndent())
        val brief = LogFiles.nativeCrashBrief(file)
        assertTrue("libfoo.so" in brief)
        for (gone in listOf("Command Line", "RAX", "PASSWORD", "hunter2")) assertFalse(gone in brief, brief)
    }

    @Test
    fun `frequent mistakes have a hint with words in Russian`() {
        val mistakes = listOf(
            "config.kts:12:5: Unresolved reference 'foo'", "Expecting '}'", "Assignment type mismatch: actual type is Int",
            "config.json: Unexpected character at 3", "\"blue\" is not a colour", "\"Foo+\" is not a key combination", "/x/y cannot be read: NoSuchFileException",
        )
        for (mistake in mistakes) {
            val hint = assertNotNull(ConfigHints.hint(mistake), mistake)
            assertTrue(hint in newm.bar.RU, "no Russian for: $hint")
        }
        assertNull(ConfigHints.hint("all is well"))
        assertTrue("newm cmd log problems" in ConfigHints.cardHint("all is well"))
    }
}
