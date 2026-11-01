package newm

import dev.caulis.log.CrashReports
import dev.caulis.log.Logger
import dev.caulis.log.Redactor
import java.nio.file.Files
import java.nio.file.Path

private val log = Logger("crash")

/** Where newm keeps its log and reports: ~/.local/state/newm. */
internal object LogFiles {

    /** ~/.local/state/newm by its name alone (it may not be there). */
    fun folderPath(): Path {
        val state = System.getenv("XDG_STATE_HOME")?.takeIf { it.startsWith("/") }
            ?: "${System.getProperty("user.home")}/.local/state"
        return Path.of(state, "newm")
    }

    /** The folder, made if needed (only its user may read it: the log tells what was done); null if it cannot be. */
    fun folder(): Path? = try {
        privateFolder(folderPath())
    } catch (e: java.io.IOException) {
        System.err.println("newm's folder ${folderPath()} cannot be made: $e")
        null
    }

    /** The log's file now. CAULIS_LOG_FILE wins, as it does in Caulis. */
    fun current(): Path = System.getenv("CAULIS_LOG_FILE")?.takeIf { it.isNotBlank() }?.let(Path::of) ?: folderPath().resolve("newm.log")

    /** The last start's log. */
    fun previous(): Path = current().resolveSibling("${current().fileName}.old")

    fun crashes(): Path = folderPath().resolve("crashes")

    fun reports(): Path = folderPath().resolve("reports")

    /** The file for a start of newm, the last start's moved to newm.log.old (null if it cannot be made). */
    fun startLog(): Path? = try {
        val dir = folder() ?: throw java.io.IOException("no folder")
        val file = dir.resolve("newm.log")
        if (Files.exists(file)) Files.move(file, dir.resolve("newm.log.old"), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        // (Those moved aside by the size limit belonged to the last start.)
        for (n in 1..MAX_ROTATED) Files.deleteIfExists(dir.resolve("newm.log.$n"))
        file
    } catch (e: java.io.IOException) {
        System.err.println("newm's log file cannot be made: $e")
        null
    }

    /**
     * Java itself crashed last time (a crash in native code: it leaves an hs_err_pid file in
     * the folder newm ran in, else in /tmp): what it says of the crash becomes a report, so
     * the next start tells of it as of any other.
     */
    fun nativeCrashToReport() {
        val mark = crashes().resolve(".native-seen")
        val since = try {
            if (Files.exists(mark)) Files.getLastModifiedTime(mark).toMillis() else 0L
        } catch (_: java.io.IOException) {
            0L // (Taken as new: a report too many at worst.)
        }
        val found = nativeCrashFiles().filter { Files.getLastModifiedTime(it).toMillis() > since }.maxByOrNull { Files.getLastModifiedTime(it).toMillis() } ?: return
        try {
            privateFolder(Files.createDirectories(crashes().parent).resolve(crashes().fileName))
            val file = crashes().resolve("crash-" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "-native.txt")
            Files.createFile(file, java.nio.file.attribute.PosixFilePermissions.asFileAttribute(java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")))
            Files.writeString(file, "# Crash report\n\nWhat happened: Java crashed (in native code)\nThe whole file (it holds your environment and memory: do not send it): " + Redactor().clean(found.toString()) + "\n\n" + nativeCrashBrief(found))
            Files.writeString(mark, "")
            log.warn("Java crashed last time: a report of it is in $file")
        } catch (e: java.io.IOException) {
            log.warn("The report of Java's crash in $found cannot be written: $e")
        }
    }

    /** The hs_err_pid files of this user where Java leaves them, the newest first; only of the last month. */
    fun nativeCrashFiles(): List<Path> {
        val month = System.currentTimeMillis() - MONTH_MILLIS
        val own = System.getProperty("user.name")
        return listOf(Path.of(System.getProperty("user.home")), Path.of("/tmp"), Path.of(System.getProperty("user.dir"))).distinct().flatMap { dir ->
            try {
                Files.newDirectoryStream(dir, "hs_err_pid*.log").use { files ->
                    files.filter { Files.getOwner(it).name == own && Files.getLastModifiedTime(it).toMillis() > month }.toList()
                }
            } catch (e: java.io.IOException) {
                log.trace { "$dir cannot be searched for Java's crash files: $e" }
                emptyList()
            }
        }.sortedByDescending { Files.getLastModifiedTime(it).toMillis() }
    }

    /**
     * What an hs_err_pid file says of the crash, cleaned: its head and the stacks. Never the
     * rest: that part of the file has the memory's contents and the environment's variables.
     */
    fun nativeCrashBrief(file: Path): String {
        val lines = Files.readAllLines(file, Charsets.ISO_8859_1)
        // (siginfo and what follows it: registers, the stack's memory; further on the environment.)
        val end = lines.indexOfFirst { it.startsWith("siginfo:") || it.startsWith("Registers:") || it.contains("P R O C E S S") }.takeIf { it > 0 } ?: lines.size
        return Redactor().clean(lines.take(minOf(end, MAX_NATIVE_LINES)).filterNot { it.startsWith("Command Line:") }.joinToString("\n"))
    }

    private const val MAX_ROTATED = 100
    private const val MAX_NATIVE_LINES = 200
    private const val MONTH_MILLIS = 30L * 24 * 3600 * 1000

    /** The crash reports, the newest last. */
    fun crashList(): List<Path> = CrashReports.list(crashes())
}

/** The last [count] lines of [file] (at most the last 4 MB are read), empty if it cannot be read. */
internal fun lastLines(file: Path, count: Int): List<String> = try {
    java.io.RandomAccessFile(file.toFile(), "r").use { f ->
        val start = maxOf(0L, f.length() - TAIL_BYTES)
        f.seek(start)
        val bytes = ByteArray((f.length() - start).toInt())
        f.readFully(bytes)
        val lines = String(bytes, Charsets.UTF_8).lines().let { if (start > 0) it.drop(1) else it }.dropLastWhile { it.isEmpty() }
        lines.takeLast(count)
    }
} catch (_: java.io.IOException) {
    emptyList() // (Not there yet: nothing to show.)
}

private const val TAIL_BYTES = 4L * 1024 * 1024
