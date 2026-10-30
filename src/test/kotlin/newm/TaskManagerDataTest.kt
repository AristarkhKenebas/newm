package newm

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The task manager: what is read from /proc, the table, what may be ended. */
class TaskManagerDataTest {

    private val statLine = "1234 (my (odd) name) S 77 1234 1234 0 -1 4194304 1 2 3 4 500 250 0 0 20 0 3 0 98765 123456789 2000 18446744073709551615 0 0"

    @Test
    fun `a stat line, whatever the name holds`() {
        val s = assertNotNull(ProcFiles.stat(statLine))
        assertEquals(1234, s.pid)
        assertEquals("my (odd) name", s.name)
        assertEquals(77, s.parent)
        assertEquals(750, s.ticks)
        assertEquals(98765, s.started)
        assertEquals(2000, s.rssPages)
        assertNull(ProcFiles.stat("nonsense"))
        assertNull(ProcFiles.stat("12 (x) S 1"))
    }

    @Test
    fun `the processors and the memory`() {
        assertEquals(165L to 110L, ProcFiles.cpuLine("cpu  10 5 20 100 10 5 5 10 7 3"))
        assertNull(ProcFiles.cpuLine("cpu0 1 2 3 4 5"))
        assertEquals((1000L * 1024) to (600L * 1024), ProcFiles.memory("MemTotal:  1000 kB\nMemFree: 100 kB\nMemAvailable:  400 kB\n"))
        assertNull(ProcFiles.memory("MemTotal: 1 kB\n"))
        assertEquals("firefox", ProcFiles.programName("/usr/lib/firefox/firefox\u0000--secret\u0000".toByteArray()))
        assertNull(ProcFiles.programName(ByteArray(0)))
    }

    private fun row(pid: Long, name: String, cpu: Float = 0f, memory: Long = 0, parent: Long = 1, uid: Int? = 1000) = ProcessRow(pid, parent, name, uid, cpu, memory, pid * 10)

    @Test
    fun `the table sorts and searches`() {
        val rows = listOf(row(3, "beta", 5f, 10), row(1, "Alpha", 50f, 5), row(2, "gamma", 5f, 99))
        assertEquals(listOf(1L, 2L, 3L), TaskTable.shown(rows, "", TaskTable.CPU, true).map { it.pid })
        assertEquals(listOf(2L, 3L, 1L), TaskTable.shown(rows, "", TaskTable.MEMORY, true).map { it.pid })
        assertEquals(listOf(1L, 3L, 2L), TaskTable.shown(rows, "", TaskTable.NAME, false).map { it.pid })
        assertEquals(listOf(1L), TaskTable.shown(rows, "ALP", TaskTable.CPU, true).map { it.pid })
        assertEquals(listOf(3L), TaskTable.shown(rows, "3", TaskTable.CPU, true).map { it.pid })
    }

    @Test
    fun `what may not be ended`() {
        val session = row(10, "login-shell")
        val own = row(20, "java", parent = 10)
        val child = row(30, "foot", parent = 20)
        val other = row(40, "sshd", uid = 0)
        val rows = listOf(session, own, child, other, row(1, "init", parent = 0, uid = 0))
        assertNull(TaskTable.whyNot(child, 20, 1000, rows))
        assertNotNull(TaskTable.whyNot(own, 20, 1000, rows))
        assertNotNull(TaskTable.whyNot(session, 20, 1000, rows))
        assertNotNull(TaskTable.whyNot(other, 20, 1000, rows))
        assertNotNull(TaskTable.whyNot(rows.last(), 20, 1000, rows))
        assertEquals(setOf(10L, 1L), TaskTable.ancestors(20, rows))
        // A ring does not hang it.
        assertEquals(setOf(2L, 1L), TaskTable.ancestors(1, listOf(row(1, "a", parent = 2), row(2, "b", parent = 1))))
    }

    @Test
    fun `ending asks only the very process shown`() {
        // (A process of this test's own.)
        val p = ProcessBuilder("sleep", "60").start()
        try {
            val pid = p.pid()
            val started = assertNotNull(processStartTime(pid))
            val shown = ProcessRow(pid, 1, "sleep", null, 0f, 0, started)
            assertFalse(TaskTable.end(shown.copy(started = started + 1), false, ::processStartTime))
            assertTrue(p.isAlive)
            assertTrue(TaskTable.end(shown, false, ::processStartTime))
            assertTrue(p.waitFor(5, java.util.concurrent.TimeUnit.SECONDS))
        } finally {
            p.destroyForcibly()
        }
    }

    @Test
    fun `a look at a pretend proc, shares between looks`() {
        val proc = Files.createTempDirectory("proc")
        Files.writeString(proc.resolve("meminfo"), "MemTotal: 1000 kB\nMemAvailable: 500 kB\n")
        fun at(total: Long, ticks: Long) {
            Files.writeString(proc.resolve("stat"), "cpu  $total 0 0 ${1000 + total} 0 0 0 0\n")
            Files.createDirectories(proc.resolve("42"))
            Files.writeString(proc.resolve("42/stat"), "42 (worker) R 1 42 42 0 -1 0 0 0 0 0 $ticks 0 0 0 20 0 1 0 5 100 7 0")
        }
        val sampler = ProcessSampler(proc)
        at(100, 10)
        assertEquals(0f, sampler.sample(100, false).rows.single().cpu)
        at(200, 60)
        val s = sampler.sample(100, false)
        // 50 of the 200 ticks that passed (100 busy, 100 idle): a quarter; half the machine busy.
        assertEquals(25f, s.rows.single().cpu)
        assertEquals(50f, s.cpu)
        assertEquals(7 * 4096, s.rows.single().memory)
        assertEquals(500 * 1024, s.memoryUsed)
        assertEquals(0, sampler.sample(0, false).rows.size)
    }
}
