package newm

import java.nio.file.Files
import java.nio.file.Path

/** One process in the task manager. */
internal data class ProcessRow(
    val pid: Long, val parent: Long, val name: String, val uid: Int?,
    /** Its share of the processors since the last look, percent (of all of them). */
    val cpu: Float,
    /** Memory it holds now (resident), bytes. */
    val memory: Long,
    /** When it started (/proc's clock): a process is the same one only with the same number and this. */
    val started: Long,
)

/** A look at the machine: the processes and the whole. */
internal class ProcessSnapshot(val rows: List<ProcessRow>, val cpu: Float, val memoryUsed: Long, val memoryTotal: Long, val cores: Int)

/**
 * What the task manager reads from /proc. Only ever on a thread of its own, only while it shows:
 * nothing here runs on its own. Pure parsers, tested; [ProcessSampler] keeps what a share of the
 * processors needs (the ticks of the last look) and a bounded number of processes. Only each
 * command's own name is read, never its arguments (they may hold anything).
 */
internal object ProcFiles {

    class Stat(val pid: Long, val name: String, val parent: Long, val ticks: Long, val started: Long, val rssPages: Long)

    /** A line of /proc/PID/stat, or null. The name is in brackets and may hold spaces and brackets itself. */
    fun stat(line: String): Stat? {
        val open = line.indexOf('(')
        val close = line.lastIndexOf(')')
        if (open <= 0 || close < open || close + 2 >= line.length) return null
        val pid = line.substring(0, open).trim().toLongOrNull() ?: return null
        val f = line.substring(close + 2).split(' ')
        // (Counted from the state, field 3 of the file: f[0].)
        if (f.size < 22) return null
        val parent = f[1].toLongOrNull() ?: return null
        val ticks = (f[11].toLongOrNull() ?: return null) + (f[12].toLongOrNull() ?: return null)
        val started = f[19].toLongOrNull() ?: return null
        val rss = f[21].toLongOrNull() ?: return null
        return Stat(pid, line.substring(open + 1, close), parent, ticks, started, rss)
    }

    /** The first line of /proc/stat: all ticks, and those idle (idle and waiting). */
    fun cpuLine(line: String): Pair<Long, Long>? {
        if (!line.startsWith("cpu ")) return null
        val f = line.removePrefix("cpu ").trim().split(Regex(" +")).mapNotNull { it.toLongOrNull() }
        if (f.size < 5) return null
        // (guest and guest_nice are already in user and nice.)
        return f.take(8).sum() to f[3] + f[4]
    }

    /** /proc/meminfo: the total and what is used (all but what is available), bytes. */
    fun memory(text: String): Pair<Long, Long>? {
        var total = -1L
        var available = -1L
        for (line in text.lineSequence()) {
            if (line.startsWith("MemTotal:")) total = kb(line)
            else if (line.startsWith("MemAvailable:")) available = kb(line)
            if (total >= 0 && available >= 0) break
        }
        if (total < 0 || available < 0) return null
        return total * 1024 to (total - available) * 1024
    }

    private fun kb(line: String) = line.substringAfter(':').trim().substringBefore(' ').toLongOrNull() ?: -1L

    /** The program's name in /proc/PID/cmdline: its first word without the folder (null: none, a kernel thread). */
    fun programName(cmdline: ByteArray): String? {
        val end = cmdline.indexOf(0).let { if (it < 0) cmdline.size else it }
        if (end == 0) return null
        return String(cmdline, 0, end).substringAfterLast('/').takeIf { it.isNotEmpty() }
    }
}

internal class ProcessSampler(private val proc: Path = Path.of("/proc"), private val pageSize: Long = 4096) {
    private var lastTicks = HashMap<Long, Long>()
    private var lastTotal = 0L
    private var lastIdle = 0L
    // The longer names of commands, each read once (a comm is cut at 15 letters).
    private val longNames = HashMap<Pair<Long, Long>, String>()
    // Whose it is, read once for each (asking for a file's owner makes much garbage, hundreds of times each look).
    private val owners = HashMap<Pair<Long, Long>, Int?>()

    /** A look now, at most [most] processes. */
    fun sample(most: Int, perCore: Boolean): ProcessSnapshot {
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val (total, idle) = runCatching { ProcFiles.cpuLine(Files.newBufferedReader(proc.resolve("stat")).use { it.readLine().orEmpty() }) }.getOrNull() ?: (0L to 0L)
        val elapsed = total - lastTotal
        val busy = if (lastTotal > 0 && elapsed > 0) 100f * (elapsed - (idle - lastIdle)).toFloat() / elapsed else 0f
        val (memoryTotal, memoryUsed) = runCatching { ProcFiles.memory(Files.readString(proc.resolve("meminfo"))) }.getOrNull() ?: (0L to 0L)
        val rows = ArrayList<ProcessRow>()
        val ticks = HashMap<Long, Long>()
        val keep = HashSet<Pair<Long, Long>>()
        val folders = runCatching { Files.newDirectoryStream(proc) { p -> p.fileName.toString().let { n -> n.isNotEmpty() && n.all(Char::isDigit) } }.use { it.toList() } }.getOrDefault(emptyList())
        for (folder in folders) {
            if (rows.size >= most) break
            // (Gone between the listing and here: just not there any more.)
            val s = runCatching { ProcFiles.stat(Files.readString(folder.resolve("stat"))) }.getOrNull() ?: continue
            ticks[s.pid] = s.ticks
            val before = lastTicks[s.pid]
            var share = if (before != null && lastTotal > 0 && elapsed > 0) 100f * (s.ticks - before).coerceAtLeast(0).toFloat() / elapsed else 0f
            if (perCore) share *= cores
            val id = s.pid to s.started
            keep += id
            val name = if (s.name.length < 15) s.name else longNames.getOrPut(id) {
                runCatching { ProcFiles.programName(Files.readAllBytes(folder.resolve("cmdline"))) }.getOrNull()?.takeIf { it.startsWith(s.name) } ?: s.name
            }
            val uid = owners.getOrPut(id) { runCatching { Files.getAttribute(folder, "unix:uid") as Int }.getOrNull() }
            rows += ProcessRow(s.pid, s.parent, name, uid, share, s.rssPages * pageSize, s.started)
        }
        longNames.keys.retainAll(keep)
        owners.keys.retainAll(keep)
        lastTicks = ticks
        lastTotal = total
        lastIdle = idle
        return ProcessSnapshot(rows, busy.coerceIn(0f, 100f), memoryUsed, memoryTotal, cores)
    }
}

/** What the task manager's table does: sorted, searched; what may be ended. Pure. */
internal object TaskTable {
    const val NAME = "name"
    const val PID = "pid"
    const val CPU = "cpu"
    const val MEMORY = "memory"

    /** [rows] matching [search] (in the name or the number), sorted by [column]; the same order for equals (by number). */
    fun shown(rows: List<ProcessRow>, search: String, column: String, descending: Boolean): List<ProcessRow> {
        val q = search.trim().lowercase()
        val found = if (q.isEmpty()) rows else rows.filter { q in it.name.lowercase() || q in it.pid.toString() }
        val by: Comparator<ProcessRow> = when (column) {
            NAME -> compareBy { it.name.lowercase() }
            PID -> compareBy { it.pid }
            MEMORY -> compareBy { it.memory }
            else -> compareBy { it.cpu }
        }
        return found.sortedWith((if (descending) by.reversed() else by).thenBy { it.pid })
    }

    /** Why [row] may not be ended from here (English, through tr), or null when it may. */
    fun whyNot(row: ProcessRow, ownPid: Long, ownUid: Int?, rows: List<ProcessRow>): String? {
        if (row.pid <= 1) return "This one is the system itself"
        if (ownUid != null && row.uid != null && row.uid != ownUid) return "Another user's process"
        if (row.pid == ownPid) return "This is newm: quit it from its own menu"
        if (row.pid in ancestors(ownPid, rows)) return "newm runs inside it: ending it ends the session"
        return null
    }

    /** The processes [pid] runs inside, by number. */
    fun ancestors(pid: Long, rows: List<ProcessRow>): Set<Long> {
        val parents = rows.associate { it.pid to it.parent }
        val out = LinkedHashSet<Long>()
        var at = parents[pid] ?: return out
        // (Bounded: a list read at one moment could, in theory, hold a ring.)
        while (at > 0 && out.add(at) && out.size < 64) at = parents[at] ?: break
        return out
    }

    /**
     * Asks the process to end (SIGTERM; [force]: SIGKILL). Only the very one that was shown: its
     * number may be someone else's by now, then nothing is done. True if it was asked.
     */
    fun end(row: ProcessRow, force: Boolean, startedNow: (Long) -> Long?): Boolean {
        if (startedNow(row.pid) != row.started) return false
        val handle = ProcessHandle.of(row.pid).orElse(null) ?: return false
        return if (force) handle.destroyForcibly() else handle.destroy()
    }
}
