package newm

import dev.caulis.log.Logger

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.nio.file.Files
import java.nio.file.Path
import newm.ui.kit.*

// The programs of the launcher: what a .desktop file says.

private val log = Logger("panels")

/** A program as the desktop knows it (a .desktop file): its name, what it says, how to start it. */
data class DesktopApp(
    val name: String, val comment: String, val command: String, val keywords: String, val icon: String = "", val id: String = "",
    /** An entry of the configuration (launcher { entries { } }): what it does instead of a command. */
    val run: ((Layout) -> Unit)? = null,
    /** Its XDG categories ("Network", "WebBrowser"): the launcher's categories view groups by them. */
    val categories: List<String> = emptyList(),
    /**
     * What it is: "app" (a program), "entry" (of the configuration), "action" (newm's, as Logo+L
     * locks), "file" (used lately), "calc" (a sum worked out), "command" (typed after ">").
     */
    val kind: String = "app",
    /** The .desktop file it came from ("" when none): its actions are read from there when its panel opens. */
    val file: String = "",
) {
    companion object {
        /** The programs installed (applications folders of XDG_DATA_HOME and XDG_DATA_DIRS; the user's first). */
        fun installed(): List<DesktopApp> {
            val home = System.getenv("HOME") ?: System.getProperty("user.home")
            val dataHome = System.getenv("XDG_DATA_HOME") ?: "$home/.local/share"
            val dataDirs = (System.getenv("XDG_DATA_DIRS") ?: "/usr/local/share:/usr/share").split(':')
            val seen = HashSet<String>()
            val apps = ArrayList<DesktopApp>()
            for (dir in listOf(dataHome) + dataDirs + "/var/lib/flatpak/exports/share" + "$home/.local/share/flatpak/exports/share") {
                val folder = Path.of(dir, "applications")
                if (!Files.isDirectory(folder)) continue
                Files.walk(folder).use { files ->
                    for (file in files.filter { it.toString().endsWith(".desktop") }.toList()) {
                        val id = folder.relativize(file).toString().replace('/', '-')
                        if (!seen.add(id)) continue
                        parse(file)?.copy(id = id.removeSuffix(".desktop"), file = file.toString())?.let(apps::add)
                    }
                }
            }
            log.info { "${apps.size} programs for the launcher" }
            return apps.sortedBy { it.name.lowercase() }
        }

        // A .desktop file's [Desktop Entry], or null for one not to show.
        private fun parse(file: Path): DesktopApp? = try {
            val entry = HashMap<String, String>()
            var inEntry = false
            for (line in Files.readAllLines(file)) {
                val t = line.trim()
                if (t.startsWith("[")) {
                    inEntry = t == "[Desktop Entry]"
                    continue
                }
                if (!inEntry || '=' !in t || t.startsWith("#")) continue
                entry.putIfAbsent(t.substringBefore('=').trim(), t.substringAfter('=').trim())
            }
            val show = entry["Type"] == "Application" && entry["NoDisplay"] != "true" && entry["Hidden"] != "true"
            val exec = entry["Exec"]
            if (!show || exec == null) {
                null
            } else {
                // %f, %U and the like: nothing to open, so left out.
                var command = exec.replace(Regex("%[fFuUdDnNickvm]"), "").trim()
                if (entry["Terminal"] == "true") command = "${defaultTerminal()} -e $command"
                // The words found besides the name: its keywords and kind ("Web Browser"), also in the
                // system's language (Name[ru]=…, Keywords[ru]=…): "браузер" finds Firefox.
                val language = java.util.Locale.getDefault().language
                val words = listOfNotNull(entry["Keywords"], entry["GenericName"], entry["Name[$language]"], entry["GenericName[$language]"], entry["Keywords[$language]"])
                    .joinToString(" ") { it.replace(';', ' ') }.trim()
                DesktopApp(entry["Name"] ?: file.fileName.toString().removeSuffix(".desktop"), entry["Comment"] ?: entry["GenericName"] ?: "", command, words, entry["Icon"] ?: "",
                    categories = entry["Categories"].orEmpty().split(';').filter { it.isNotBlank() })
            }
        } catch (_: Exception) {
            null
        }

        /**
         * The programs for what was typed: names first (those starting with it first), then words,
         * then a word's first letters, then (launcher { typos }) with a letter or two wrong; typed on
         * the other keyboard layout too ("ашкуащч" is "firefox"). See [LauncherSearch.score].
         */
        fun matching(apps: List<DesktopApp>, query: String, typos: Int = 1): List<DesktopApp> {
            if (query.isBlank()) return apps
            return apps.mapNotNull { app -> LauncherSearch.score(app.name, app.keywords + " " + app.comment, app.command, query, typos)?.let { it to app } }
                .sortedWith(compareBy({ it.first }, { it.second.name.length })).map { it.second }
        }
    }
}
