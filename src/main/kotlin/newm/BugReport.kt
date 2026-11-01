package newm

import dev.caulis.log.CrashReports
import dev.caulis.log.Log
import dev.caulis.log.Redactor
import java.nio.file.Files
import java.nio.file.Path

// How much of each log a report takes along.
private const val LOG_LINES = 400
private const val OLD_LOG_LINES = 150
private const val CRASH_LINES = 500

/** The running newm's part of a bug report (asked by `newm cmd report`), as JSON. */
internal fun Layout.reportData(): String {
    val desktop = desktopOrNull()
    return Json.write(
        mapOf(
            "facts" to CrashReports.facts(),
            "levels" to "${Log.level} ${Log.areaLevels()}",
            // (Only to take them out of the report: they are not written down.)
            "titles" to desktop?.allWindows?.map { it.title }.orEmpty(),
            "state" to desktop?.describe(),
        ),
    )
}

/**
 * `newm cmd report [with-config] [-]`: gathers what a bug report needs in one file, with
 * secrets, home folders, user and computer names, window titles and Wi-Fi names taken out
 * ([Redactor]). Works with no newm running: that may be why you need it.
 */
internal fun bugReport(args: List<String>, ask: (String, String?) -> String?) {
    val text = reportText(ask("report-data", null), withConfig = "with-config" in args)
    if ("-" in args) return println(text)
    val file = writeReport(text, LogFiles.reports())
    println("The report: $file")
    println("Look through it (it is plain text) before you send it, and add what you did and what you expected.")
    println("Bug reports go to https://github.com/AristarkhKenebas/newm/issues")
}

/** Writes [text] to a new file only you can read, in [folder]. */
internal fun writeReport(text: String, folder: Path): Path {
    Files.createDirectories(folder.parent)
    privateFolder(folder)
    val file = folder.resolve("newm-report-" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".txt")
    Files.deleteIfExists(file)
    Files.createFile(file, java.nio.file.attribute.PosixFilePermissions.asFileAttribute(java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")))
    Files.writeString(file, text)
    return file
}

/** The report's text, cleaned. [data]: the running newm's answer, or null when none runs. */
@Suppress("UNCHECKED_CAST")
internal fun reportText(data: String?, withConfig: Boolean): String {
    val running = data?.let { runCatching { Json.parseObject(it) }.getOrNull() }
    val titles = (running?.get("titles") as? List<*>).orEmpty().map { it.toString() }
    val body = buildString {
        append("# newm bug report\n\nWhat I did, what I expected, what happened instead: (please write this)\n")
        section("System") {
            val facts = java.util.TreeMap(CrashReports.facts())
            (running?.get("facts") as? Map<String, Any?>)?.forEach { (k, v) -> facts[k] = v.toString() }
            facts.putIfAbsent("newm", NEWM_VERSION)
            for ((name, value) in facts) append(name).append(": ").append(value).append('\n')
            append("newm running: ").append(if (running != null) "yes" else "no").append('\n')
            if (running != null) append("Log levels: ").append(running["levels"]).append('\n')
        }
        section("The configuration") { configFacts(withConfig) }
        LogFiles.crashList().lastOrNull()?.let { last ->
            section("The last crash report (of ${LogFiles.crashList().size}): ${last.fileName}") {
                lastLines(last, CRASH_LINES).forEach { append(it).append('\n') }
            }
        }
        (running?.get("state") as? String)?.let { state -> section("The state") { append(state).append('\n') } }
        section("The log") { lastLines(LogFiles.current(), LOG_LINES).forEach { append(it).append('\n') } }
        section("The log of the start before") { lastLines(LogFiles.previous(), OLD_LOG_LINES).forEach { append(it).append('\n') } }
    }
    return Redactor(titles).clean(body)
}

private inline fun StringBuilder.section(title: String, body: StringBuilder.() -> Unit) {
    append("\n## ").append(title).append('\n')
    body()
}

// Where the configuration is, of what kind; what it says only when asked (it may hold what is yours).
private fun StringBuilder.configFacts(withConfig: Boolean) {
    val folder = Path.of(System.getenv("XDG_CONFIG_HOME")?.takeIf { it.startsWith("/") } ?: "${System.getProperty("user.home")}/.config", "newm")
    val found = listOf("config.kts", "config.lua", "config.json", "config.py").map(folder::resolve).filter(Files::exists)
    if (found.isEmpty()) append("None in ").append(folder).append(" (newm's own, or the system's)\n")
    for (file in found) append(file).append(": ").append(Files.size(file)).append(" bytes\n")
    if (withConfig) {
        found.firstOrNull()?.let { file -> append("\n").append(Files.readString(file)).append('\n') }
    } else if (found.isNotEmpty()) {
        append("(What it says is left out; `newm cmd report with-config` adds it, as it may hold what is yours.)\n")
    }
}
