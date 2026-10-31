package newm

import dev.caulis.log.Logger
import java.nio.file.Files
import java.nio.file.Path
import newm.bar.tr

private val log = Logger("launcher")

// launcher { searchOff; hints; emojiPrefix; emojiFile; emojiPaste; findPrefix; findRoots; findSkip; findMost; settingsPrefix }
internal val confSearchOff = configuredValue("panels.launcher.search_off", emptyList<String>())
internal val confLauncherHints = configuredValue("panels.launcher.hints", true)
internal val confEmojiPrefix = configuredValue("panels.launcher.emoji_prefix", ":")
private val confEmojiFile = configuredValue("panels.launcher.emoji_file", "")
private val confEmojiPaste = configuredValue("panels.launcher.emoji_paste", false)
internal val confFindPrefix = configuredValue("panels.launcher.find_prefix", "/")
private val confFindRoots = configuredValue("panels.launcher.find_roots", listOf("~"))
private val confFindSkip = configuredValue("panels.launcher.find_skip", listOf("node_modules", "build", "target", "__pycache__", "venv"))
private val confFindMost = configuredValue("panels.launcher.find_most", 40_000)
private val confFindFound = configuredValue("panels.launcher.find_found", 200)
private val confEmojiMost = configuredValue("panels.launcher.emoji_most", 60)
private val confSettingsMost = configuredValue("panels.launcher.settings_most", 30)
internal val confSettingsPrefix = configuredValue("panels.launcher.settings_prefix", "?")

/** [text] on the clipboard. */
internal fun copyText(l: Layout, text: String) = l.caulis.clipboard.setClipboard(dev.caulis.core.TextOnClipboard(text))

private fun copyAction(words: String, text: String) = LauncherDetailAction(words, run = { l -> copyText(l, text) })

/** newm's own searches besides programs, each a plain provider as a plugin's would be. */
internal object LauncherBuiltins {
    /** Their names, as launcher { search } lists them. */
    val NAMES = listOf("units", "windows", "emoji", "find", "settings")

    private var done = false

    fun ensure() {
        if (done) return
        done = true
        LauncherProviders.register("units", "Conversion", detail = ::unitsDetail) { ask -> units(ask.text) }
        LauncherProviders.register("windows", "Windows", detail = ::windowDetail) { ask -> windows(ask.wm.forConfiguredLayout(), ask.text) }
        LauncherProviders.register("emoji", "Emoji", prefix = { confEmojiPrefix() }, detail = ::emojiDetail, released = { EmojiTable.drop() }) { ask -> emoji(ask.text) }
        LauncherProviders.register("find", "Files", prefix = { confFindPrefix() }, slow = true) { ask -> find(ask) }
        LauncherProviders.register("settings", "Settings", prefix = { confSettingsPrefix() }, slow = true, detail = ::settingDetail, released = { SettingsTable.drop() }) { ask -> settings(ask.text) }
    }

    private fun Shell.forConfiguredLayout(): Layout = this as Layout

    // --- units ----------------------------------------------------------------------------------

    fun units(text: String): List<DesktopApp> {
        val c = UnitConverter.read(text) ?: return emptyList()
        val shown = if (c.dimension == "base") c.text else "${c.text} ${c.to}"
        val from = if (c.dimension == "base") c.from else "${Calculator.format(c.amount)} ${c.from}"
        return listOf(DesktopApp("= $shown", "$from · " + tr("Enter copies it"), text, "", id = "units:", kind = "units", run = { l ->
            log.info { "A conversion's result copied" }
            copyText(l, c.text)
        }))
    }

    private fun unitsDetail(result: DesktopApp): LauncherDetail? {
        val c = UnitConverter.read(result.command) ?: return null
        return LauncherDetail(result.name, result.comment.substringBefore(" · "), actions = UnitConverter.others(c).map { copyAction(it, it.substringBefore(' ')) })
    }

    // --- windows --------------------------------------------------------------------------------

    fun windows(l: Layout, text: String): List<DesktopApp> {
        if (text.isBlank()) return emptyList()
        return l.views.values.filter { !it.isPanel() }.mapNotNull { v ->
            val title = v.title
            val app = v.appId
            LauncherSearch.score(title, app, "", text, 0)?.let { rank ->
                rank to DesktopApp(title.ifBlank { app }, app, "", "", icon = app, id = "windows:${v.handle}", kind = "windows", run = { lay -> lay.views[v.handle]?.let(lay::focusView) })
            }
        }.sortedBy { it.first }.map { it.second }
    }

    private fun windowDetail(result: DesktopApp): LauncherDetail {
        val handle = result.id.removePrefix("windows:").toIntOrNull()
        fun act(words: String, then: Layout.() -> Unit) = LauncherDetailAction(tr(words), run = { l ->
            l.views[handle]?.let { l.focusView(it); l.then() }
        })
        return LauncherDetail(result.name, result.comment, facts = listOf(tr("Program") to result.comment), actions = listOf(
            act("Go to it") { },
            act("Fullscreen, and back") { toggleFullscreen() },
            act("Float, and back") { toggleFocusedViewFloating() },
            act("Close the window") { closeFocusedView() },
        ))
    }

    // --- emoji ----------------------------------------------------------------------------------

    fun emoji(text: String): List<DesktopApp> {
        val words = text.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return EmojiTable.rows().asSequence().filter { row -> words.all { w -> LauncherSearch.variants(w).any { it in row.words } } }.take(confEmojiMost()).map { row ->
            DesktopApp(row.words.substringBefore(',').ifBlank { row.emoji }, row.words.substringAfter(',', "").trim(), row.emoji, "", id = "emoji:${row.emoji}", kind = "emoji", run = { l -> emojiChosen(l, row.emoji) })
        }.toList()
    }

    private fun emojiChosen(l: Layout, emoji: String) {
        log.info { "An emoji copied" }
        copyText(l, emoji)
        if (confEmojiPaste()) l.clipboardHistory.paste()
    }

    private fun emojiDetail(result: DesktopApp): LauncherDetail {
        val code = result.command.codePoints().toArray().joinToString(" ") { "U+%04X".format(it) }
        return LauncherDetail(result.command, result.name, facts = listOf(tr("Code") to code), actions = listOf(copyAction(tr("Copy it"), result.command), copyAction(tr("Copy the code"), code)))
    }

    // --- files ----------------------------------------------------------------------------------

    private fun find(ask: LauncherAsk): List<DesktopApp> {
        val home = (System.getenv("HOME") ?: System.getProperty("user.home")).orEmpty().trimEnd('/')
        val roots = confFindRoots().map { Path.of(if (it == "~" || it.startsWith("~/")) home + it.drop(1) else it) }
        val quoted = confOpenWith()
        return FileFinder.find(roots, ask.text, confFindSkip().toSet(), confFindMost(), confFindFound(), ask.cancelled).sortedBy { it.fileName.toString().length }.take(confPerKind().coerceAtLeast(1) * 4).map { p ->
            val folder = p.parent?.toString().orEmpty()
            DesktopApp(p.fileName.toString(), if (home.isNotEmpty() && folder.startsWith(home)) "~" + folder.removePrefix(home) else folder, p.toString(), "", id = "file:$p", kind = "file",
                run = { l -> l.launch("$quoted ${shellQuoted(p.toString())}") })
        }
    }

    // --- settings -------------------------------------------------------------------------------

    fun settings(text: String): List<DesktopApp> {
        if (text.isBlank()) return emptyList()
        return SettingsTable.rows().mapNotNull { row ->
            LauncherSearch.score(row.name, "${row.section} ${row.words}", "", text, 1)?.let { it to row }
        }.sortedBy { it.first }.take(confSettingsMost()).map { (_, row) ->
            DesktopApp(if (row.section.isEmpty()) row.name else "${row.section} › ${row.name}", row.words, row.snippet(), row.default, id = "settings:${row.section}.${row.name}", kind = "settings", run = { l ->
                log.info { "A setting's line copied" }
                copyText(l, row.snippet())
            })
        }
    }

    private fun settingDetail(result: DesktopApp): LauncherDetail {
        val home = System.getenv("HOME") ?: System.getProperty("user.home")
        val config = (System.getenv("XDG_CONFIG_HOME")?.takeIf { it.startsWith("/") } ?: "$home/.config") + "/newm/config.kts"
        return LauncherDetail(result.name, result.comment, facts = listOf(tr("Default") to result.keywords), actions = listOf(
            copyAction(tr("Copy the line"), result.command),
            LauncherDetailAction(tr("Open the configuration"), run = { l -> l.launch("${confOpenWith()} ${shellQuoted(config)}") }),
        ))
    }
}

/** Looks for files by name, near ones first, within bounds: never all of a big home. Pure of the launcher: tested with a folder. */
internal object FileFinder {
    /**
     * Files and folders under [roots] with every word of [query] in their name: folder by folder,
     * the nearest first, at most [mostSeen] names looked at and [mostFound] found; hidden ones and
     * those named in [skip] are not entered. Nothing is read but names. [cancelled]: stops at once.
     */
    fun find(roots: List<Path>, query: String, skip: Set<String>, mostSeen: Int, mostFound: Int, cancelled: () -> Boolean = { false }): List<Path> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val queue = ArrayDeque(roots)
        val out = ArrayList<Path>()
        var seen = 0
        while (queue.isNotEmpty() && seen < mostSeen && out.size < mostFound && !cancelled()) {
            val dir = queue.removeFirst()
            try {
                Files.newDirectoryStream(dir).use { names ->
                    for (p in names) {
                        if (++seen > mostSeen || cancelled()) break
                        val name = p.fileName.toString()
                        if (name.startsWith(".")) continue
                        val lower = name.lowercase()
                        if (words.all { it in lower }) out.add(p)
                        // (Links are not followed: no going round in circles, or out of the home.)
                        if (name !in skip && Files.isDirectory(p, java.nio.file.LinkOption.NOFOLLOW_LINKS)) queue.addLast(p)
                    }
                }
            } catch (_: java.io.IOException) {
                // (A folder not readable: the others are.)
            } catch (_: SecurityException) {
            }
        }
        return out.take(mostFound)
    }
}

/** The emoji and their words (a file of ours, launcher { emojiFile } first): read when first asked, let go when the launcher closes. */
internal object EmojiTable {
    class Row(val emoji: String, val words: String)

    private var rows: List<Row>? = null

    fun rows(): List<Row> = rows ?: load().also { rows = it }

    fun drop() { rows = null }

    /** Lines "😀 words, more words" ("#": a note). */
    fun parse(lines: Sequence<String>): List<Row> = lines.mapNotNull { line ->
        val t = line.trim()
        if (t.isEmpty() || t.startsWith("#") || ' ' !in t) null else Row(t.substringBefore(' '), t.substringAfter(' ').trim().lowercase())
    }.toList()

    private fun load(): List<Row> {
        val own = confEmojiFile().takeIf { it.isNotBlank() }?.let { f ->
            runCatching { Files.readAllLines(Path.of(f)) }.onFailure { log.warn("launcher { emojiFile }: cannot be read: $it") }.getOrNull()
        }.orEmpty()
        val ours = EmojiTable::class.java.getResourceAsStream("/newm/launcher-emoji.txt")?.bufferedReader()?.use { it.readLines() }.orEmpty()
        return parse((own + ours).asSequence()).distinctBy { it.emoji }.also { log.info { "${it.size} emoji read" } }
    }
}

/** The settings as the guide lists them (its settings page, in the jar): read when first searched, let go when the launcher closes. */
internal object SettingsTable {
    class Row(val section: String, val name: String, val default: String, val words: String) {
        /** A line for the configuration. */
        fun snippet(): String = if (section.isEmpty()) "$name = $default" else "$section { $name = $default }"
    }

    private var rows: List<Row>? = null

    fun rows(): List<Row> = rows ?: load().also { rows = it }

    fun drop() { rows = null }

    private val HEADING = Regex("""^#{2,3} `?([A-Za-z]+)(?:\(.*?\))? ?\{ ?\}""")
    private val ROW = Regex("""^\| `([A-Za-z_][A-Za-z0-9_]*)`[^|]*\|([^|]*)\|(.*)\|\s*$""")

    /** The rows of a guide's page: each table's first column under the section of the heading above it. */
    fun parse(lines: List<String>): List<Row> {
        var section = ""
        val out = ArrayList<Row>()
        for (line in lines) {
            if (line.startsWith("#")) {
                section = HEADING.find(line)?.groupValues?.get(1).orEmpty()
                continue
            }
            val m = ROW.find(line) ?: continue
            val default = m.groupValues[2].trim().trim('`')
            out += Row(section, m.groupValues[1], default.ifEmpty { "…" }, m.groupValues[3].replace("`", "").trim())
        }
        return out
    }

    private fun load(): List<Row> {
        val language = if (newm.bar.language() == "ru") "ru" else "en"
        val lines = SettingsTable::class.java.getResourceAsStream("/newm/docs/$language/settings.md")?.bufferedReader()?.use { it.readLines() }.orEmpty()
        return parse(lines).also { log.info { "${it.size} settings read for the search" } }
    }
}

/** How [base] and what the providers found go together: conversions first, windows after the programs, the rest last. */
internal fun mergedResults(base: List<DesktopApp>, extra: List<DesktopApp>): List<DesktopApp> {
    if (extra.isEmpty()) return base
    val top = extra.filter { it.kind == "units" }
    val windows = extra.filter { it.kind == "windows" }
    val rest = extra.filter { it.kind != "units" && it.kind != "windows" }
    val afterPrograms = base.indexOfLast { it.kind == "app" || it.kind == "entry" } + 1
    val calc = base.takeWhile { it.kind == "calc" }.size
    val at = maxOf(afterPrograms, calc)
    return base.take(calc) + top + base.subList(calc, at) + windows + base.drop(at) + rest
}
