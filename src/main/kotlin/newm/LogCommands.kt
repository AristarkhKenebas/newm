package newm

import dev.caulis.log.Log
import dev.caulis.log.Logger
import dev.caulis.wm.Caulis

private val log = Logger("config")

// newm's own areas of the log, besides Caulis' (Log.AREAS).
private val NEWM_AREAS = listOf(
    "view", "state", "walls", "special", "bar", "panels", "tray", "network", "bluetooth", "media", "power", "quick",
    "launcher", "taskmanager", "notifications", "auth", "wallpaper", "warmup", "mouse", "widgets", "install",
)

/** log { }: how much the log says, how big its file may get, what a crash report takes along. */
class LogSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** How much is said: 0 nearly nothing, 1 problems (the default), 2 what happens, 3 every step. CAULIS_LOG wins. */
    var level by setting<Int>("level")

    /** Some areas in more detail: mapOf("input" to 3). `newm cmd log levels` lists them. */
    var areas by setting<Map<String, Int>>("areas")

    /** The log file moves aside when it has this many megabytes (16 by default; 0: no limit). */
    var fileLimitMb by setting<Int>("file_limit_mb")

    /** How many files moved aside stay until the next start (2 by default). */
    var fileKeep by setting<Int>("file_keep")

    /** The file has at least this level, whatever the console has (2 by default: what happens too). */
    var fileLevel by setting<Int>("file_level")

    /** A report in ~/.local/state/newm/crashes when something stops newm (true by default). */
    var crashReports by setting<Boolean>("crash_reports")

    /** How many lines of the log a report takes along (200 by default). */
    var crashReportLines by setting<Int>("crash_report_lines")

    /** How many reports stay (10 by default). */
    var crashReportsKept by setting<Int>("crash_reports_kept")

    /** A card at the next start tells of the report (true by default). */
    var crashCard by setting<Boolean>("crash_card")
}

// The areas log { areas } set last: a reload without one takes it away again.
private val areasSet = LinkedHashSet<String>()

/** log { } of the configuration as Caulis' settings. A wrong value is said and skipped. */
internal fun applyLogSection(caulis: Caulis, settings: Map<String, Any?>) {
    val section = settings["log"] as? Map<*, *> ?: emptyMap<String, Any?>()
    fun <T> given(name: String, default: T, take: (T) -> Unit) {
        try {
            @Suppress("UNCHECKED_CAST")
            take((section[name] as T?) ?: default)
        } catch (e: IllegalArgumentException) {
            log.warn("log.$name: ${e.message}")
        } catch (e: ClassCastException) {
            log.warn("log.$name: \"${section[name]}\" is not of the right kind: $e")
        }
    }
    // (JSON and Lua give numbers as they please.)
    fun number(name: String, default: Int, take: (Int) -> Unit) = given<Number>(name, default) { take(it.toInt()) }
    number("level", 1) { caulis.logLevel = it }
    number("file_limit_mb", 16) { caulis.logFileLimitBytes = it * 1024L * 1024L }
    number("file_keep", 2) { caulis.logFileKeep = it }
    number("file_level", 2) { caulis.logFileLevel = it }
    given("crash_reports", true) { caulis.crashReports = it }
    number("crash_report_lines", 200) { caulis.crashReportLines = it }
    number("crash_reports_kept", 10) { caulis.crashReportsKept = it }
    val card = section["crash_card"] != false
    caulis.crashNotice = if (card) newm.bar.tr("Something went wrong last time, and newm kept a report: {file}\nnewm cmd report makes one ready to send.") else null
    dev.caulis.log.CrashReports.fact("newm", NEWM_VERSION)
    val areas = (section["areas"] as? Map<*, *>).orEmpty()
    for (gone in areasSet - areas.keys.map { it.toString() }.toSet()) Log.clearLevel(gone)
    areasSet.clear()
    for ((area, level) in areas) {
        val value = (level as? Number)?.toInt()
        if (value == null || value !in 0..3) {
            log.warn("log.areas: the level of \"$area\" is 0, 1, 2 or 3, not \"$level\"")
            continue
        }
        if (!known(area.toString())) log.warn("log.areas: there is no area \"$area\" (`newm cmd log levels` lists them)")
        Log.setLevel(area.toString(), value)
        areasSet += area.toString()
    }
    caulis.applyLogging()
}

private fun known(area: String) = area in Log.AREAS || area in NEWM_AREAS || area.startsWith("plugin-")

/**
 * The running newm's side of `newm cmd log`: "levels", or levels to change, "input=3 bar=2",
 * "input=reset", "all=2", "reset" ("input 3" and "input reset" as before). Null: all done.
 */
internal fun logCommand(arg: String?): String? {
    val words = arg.orEmpty().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty() || words == listOf("levels") || words == listOf("areas")) return logLevelsText()
    if (words == listOf("reset")) {
        Log.areaLevels().keys.forEach(Log::clearLevel)
        log.info { "newm cmd log: every area back to the level of all" }
        return logLevelsText()
    }
    // The old way: log input 3, log input reset.
    val pairs = if (words.size == 2 && '=' !in words[0] && '=' !in words[1]) listOf(words[0] to words[1])
    else words.map { word -> if ('=' in word) word.substringBefore('=') to word.substringAfter('=') else return "\"$word\": say it as area=level, such as input=3" }
    val said = ArrayList<String>()
    for ((area, level) in pairs) {
        if (!area.matches(AREA_NAME)) return "\"$area\" cannot be an area of the log"
        if (level == "reset" && area != "all") {
            Log.clearLevel(area)
        } else {
            val value = level.toIntOrNull()?.takeIf { it in 0..3 } ?: return "$area: a level is 0, 1, 2 or 3 (or reset), not \"$level\""
            if (area == "all") Log.level = value else Log.setLevel(area, value)
            if (area != "all" && !known(area)) said += "(No part of newm logs as \"$area\" that newm knows of. `newm cmd log levels` lists the areas.)"
        }
        log.info { "newm cmd log: $area=$level" }
    }
    return said.joinToString("\n").ifEmpty { null }
}

private val AREA_NAME = Regex("[a-z][a-z0-9-]*")

private fun logLevelsText(): String = buildString {
    append("All areas: ").append(Log.level).append(" (0 nearly nothing, 1 problems, 2 what happens, 3 every step)\n")
    val own = Log.areaLevels()
    if (own.isNotEmpty()) append("With a level of their own: ").append(own.entries.joinToString { "${it.key}=${it.value}" }).append('\n')
    Log.file?.let { append("The file: ").append(it).append(" (has at least level ").append(Log.fileLevel).append(")\n") }
    append("\nThe areas:\n")
    for ((area, what) in Log.AREAS) append("  ").append(area.padEnd(WIDTH)).append(what).append('\n')
    append("  ").append(NEWM_AREAS.joinToString()).append("\n  plugin-<id>: each plugin\n")
    append("\nnewm cmd log input=3   one area in detail; input=reset, reset: back; all=2: all of them")
}

private const val WIDTH = 13

/** `newm cmd log ...` on this side: the file's lines are read here (also with no newm running), the rest asked of newm. */
internal fun logClient(args: List<String>, ask: (String, String?) -> String?) {
    val first = args.firstOrNull()
    when {
        first == null -> tail(DEFAULT_TAIL, problemsOnly = false)
        first == "tail" -> tail(args.getOrNull(1)?.toIntOrNull() ?: DEFAULT_TAIL, problemsOnly = false)
        first.toIntOrNull() != null -> tail(first.toInt(), problemsOnly = false)
        first == "problems" -> tail(args.getOrNull(1)?.toIntOrNull() ?: DEFAULT_TAIL, problemsOnly = true)
        first == "follow" || first == "-f" -> follow()
        first == "path" -> println(LogFiles.current())
        else -> println(ask("log", args.joinToString(" ")) ?: "No newm answers, and levels are of a running newm. To start with some: CAULIS_LOG=\"1,input=3\" newm")
    }
}

private const val DEFAULT_TAIL = 40
private val PROBLEM_LINE = Regex("^\\S+\\s+\\S+ [FEW] ")

private fun tail(count: Int, problemsOnly: Boolean) {
    var file = LogFiles.current()
    if (!java.nio.file.Files.exists(file)) file = LogFiles.previous()
    if (!java.nio.file.Files.exists(file)) return println("No log yet: $file")
    System.err.println("($file)")
    val lines = lastLines(file, if (problemsOnly) Int.MAX_VALUE else count)
    (if (problemsOnly) problemsOf(lines).takeLast(count) else lines).forEach(::println)
}

// The problem lines, each with the stack that follows it.
private fun problemsOf(lines: List<String>): List<String> {
    var keeping = false
    return lines.filter { line ->
        keeping = if (line.isNotEmpty() && line[0].isDigit()) PROBLEM_LINE.containsMatchIn(line) else keeping
        keeping
    }
}

// The file's new lines as they come, also when it was moved aside or begun anew.
private fun follow() {
    val file = LogFiles.current()
    System.err.println("($file; Ctrl+C ends this)")
    lastLines(file, DEFAULT_TAIL).forEach(::println)
    var at = if (java.nio.file.Files.exists(file)) java.nio.file.Files.size(file) else 0L
    while (true) {
        Thread.sleep(FOLLOW_MILLIS)
        val size = if (java.nio.file.Files.exists(file)) java.nio.file.Files.size(file) else 0L
        if (size < at) at = 0
        if (size > at) {
            java.io.RandomAccessFile(file.toFile(), "r").use { f ->
                f.seek(at)
                val bytes = ByteArray((size - at).toInt())
                f.readFully(bytes)
                print(String(bytes, Charsets.UTF_8))
            }
            at = size
        }
    }
}

private const val FOLLOW_MILLIS = 300L
