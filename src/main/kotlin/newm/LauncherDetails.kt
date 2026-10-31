package newm

import dev.caulis.log.Logger
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val log = Logger("launcher")

// launcher { details = true; detailKinds = listOf("app", "file"); openWithMost = 6; photoTypes = listOf(...) }
private val confDetails = configuredValue("panels.launcher.details", true)
private val confDetailKinds = configuredValue("panels.launcher.detail_kinds", listOf("app", "file", "calc"))
private val confOpenWithMost = configuredValue("panels.launcher.open_with_most", 6)
private val confPhotoTypes = configuredValue("panels.launcher.photo_types", listOf("jpg", "jpeg", "png", "webp", "gif", "bmp"))
private val confProviders = configuredValue("panels.launcher.detail_providers", emptyMap<String, Any?>())

/** Something the detail panel of a launcher result can do: a line in its list of actions. */
class LauncherDetailAction(val name: String, val comment: String = "", val run: (Layout) -> Unit)

/**
 * What a result of the launcher shows when Right opens its panel: words, facts, what can be done
 * with it, a picture. Plain data: a provider of the configuration needs no Compose for it.
 */
class LauncherDetail(
    val title: String,
    val subtitle: String = "",
    /** A picture file shown small at the top (decoded away from the compositor's thread, as big as launcher { previewSize }). */
    val picture: Path? = null,
    /** Lines of name and value ("Size" to "2 MB"). */
    val facts: List<Pair<String, String>> = emptyList(),
    val actions: List<LauncherDetailAction> = emptyList(),
)

/**
 * How a kind of result declares its panel: `launcher { detail("file") { result -> LauncherDetail(...) } }`,
 * or the built-in ones for "app" and "file". Called away from the compositor's thread, so it may
 * read files; null: no panel for this result.
 */
fun interface LauncherDetailProvider {
    fun detail(result: DesktopApp): LauncherDetail?
}

/** The panels of the launcher's results: the configuration's providers first, then newm's. */
internal object LauncherDetails {

    /** Whether a result of [kind] has a panel at all (asked on each key: looks at nothing but the settings). */
    fun available(kind: String): Boolean = confDetails() && (kind in confDetailKinds() || kind in confProviders() || newm.plugins.PluginRegistry.panels.containsKey(kind) || LauncherProviders.detailOf(kind) != null)

    /** The panel of [result]; on any thread but the compositor's. */
    fun of(result: DesktopApp, clipboard: (Layout, String) -> Unit, apps: List<DesktopApp>): LauncherDetail? {
        newm.plugins.PluginRegistry.panels[result.kind]?.detail(result)?.let { return it }
        val own = confProviders()[result.kind]
        if (own != null) {
            val provider = own as? LauncherDetailProvider
            if (provider == null) log.warn("launcher { detail(\"${result.kind}\") }: not a provider")
            val made = runCatching { provider?.detail(result) }.onFailure { log.warn("A detail provider of the configuration failed: $it") }.getOrNull()
            if (made != null) return made
        }
        LauncherProviders.detailOf(result.kind)?.let { provider ->
            return runCatching { provider(result) }.onFailure { log.warn("A provider's panel failed: $it") }.getOrNull()
        }
        if (result.kind !in confDetailKinds()) return null
        return runCatching {
            when (result.kind) {
                "file" -> fileDetail(result, clipboard, apps)
                "app" -> programDetail(result)
                "calc" -> sumDetail(result, clipboard)
                else -> null
            }
        }.onFailure { log.warn("A result's details cannot be read: $it") }.getOrNull()
    }

    private fun fileDetail(result: DesktopApp, clipboard: (Layout, String) -> Unit, apps: List<DesktopApp>): LauncherDetail {
        val path = Path.of(result.command)
        val tr: (String) -> String = { newm.bar.tr(it) }
        val facts = ArrayList<Pair<String, String>>()
        val mime = runCatching { Files.probeContentType(path) }.getOrNull()
        val attributes = runCatching { Files.readAttributes(path, java.nio.file.attribute.BasicFileAttributes::class.java) }.getOrNull()
        facts += tr("Folder") to result.comment
        if (attributes != null) {
            if (!attributes.isDirectory) facts += tr("Size") to sizeWords(attributes.size())
            facts += tr("Modified") to DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(attributes.lastModifiedTime().toMillis()))
        }
        if (mime != null) facts += tr("Type") to mime
        val openers = if (mime == null) emptyList() else DesktopFiles.openersOf(mime, confOpenWithMost(), apps)
        val quoted = shellQuoted(path.toString())
        val actions = ArrayList<LauncherDetailAction>()
        actions += LauncherDetailAction(tr("Open"), run = { l -> l.launch("${confOpenWith()} $quoted") })
        for (app in openers) {
            val command = DesktopFiles.commandFor(app, path.toString()) ?: continue
            actions += LauncherDetailAction(tr("Open with %s").replace("%s", newm.bar.verbatim(app.name)), run = { l -> l.launch(command) })
        }
        val folder = path.parent
        if (folder != null) actions += LauncherDetailAction(tr("Show the folder"), run = { l -> l.launch("${confOpenWith()} ${shellQuoted(folder.toString())}") })
        actions += LauncherDetailAction(tr("Copy the path"), run = { l -> clipboard(l, path.toString()) })
        return LauncherDetail(result.name, result.comment, picture = path.takeIf { isPhoto(it.toString()) }, facts = facts, actions = actions)
    }

    // A sum's result in other forms: whole numbers in the other bases, the rest rounded; each copied by Enter.
    private fun sumDetail(result: DesktopApp, clipboard: (Layout, String) -> Unit): LauncherDetail {
        val value = result.name.removePrefix("= ")
        val number = value.toDoubleOrNull()
        val forms = ArrayList<String>()
        forms += value
        if (number != null && number == Math.rint(number) && kotlin.math.abs(number) < 1e15) {
            for (base in listOf(16, 8, 2)) forms += UnitConverter.baseText(number.toLong(), base)
        } else if (number != null) {
            forms += String.format(java.util.Locale.ROOT, "%.2f", number)
            forms += String.format(java.util.Locale.ROOT, "%e", number)
        }
        return LauncherDetail(result.name, "", actions = forms.map { f -> LauncherDetailAction(f, run = { l -> clipboard(l, f) }) })
    }

    private fun programDetail(result: DesktopApp): LauncherDetail {
        val tr: (String) -> String = { newm.bar.tr(it) }
        val groups = result.file.takeIf { it.isNotEmpty() }?.let { DesktopFiles.groups(Files.readAllLines(Path.of(it))) }.orEmpty()
        val facts = ArrayList<Pair<String, String>>()
        if (result.categories.isNotEmpty()) facts += tr("Categories") to result.categories.joinToString(", ")
        if (result.command.isNotBlank()) facts += tr("Command") to result.command
        val actions = ArrayList<LauncherDetailAction>()
        actions += LauncherDetailAction(tr("Start"), run = { l -> l.launchApp(result.command) })
        for (action in DesktopFiles.actionsOf(groups, java.util.Locale.getDefault().language)) {
            actions += LauncherDetailAction(newm.bar.verbatim(action.first), run = { l -> l.launchApp(action.second) })
        }
        return LauncherDetail(result.name, result.comment, facts = facts, actions = actions)
    }

    /** Whether [path] is a picture by its ending (launcher { photoTypes }). */
    fun isPhoto(path: String): Boolean = path.substringAfterLast('.', "").lowercase() in confPhotoTypes().map { it.lowercase() }

    /** [bytes] in words: "812 B", "1.4 MB". */
    fun sizeWords(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = listOf("KB", "MB", "GB", "TB")
        var v = bytes.toDouble()
        var at = -1
        while (v >= 1024 && at < units.size - 1) { v /= 1024; at++ }
        return String.format(java.util.Locale.ROOT, if (v < 10) "%.1f %s" else "%.0f %s", v, units[at])
    }
}

/** What newm reads of .desktop files for the panels: the actions of a program, who opens a type of file. Pure parts are tested. */
internal object DesktopFiles {

    /** A .desktop file's [groups] by name: each a map of its keys. */
    fun groups(lines: List<String>): Map<String, Map<String, String>> {
        val out = LinkedHashMap<String, MutableMap<String, String>>()
        var at: MutableMap<String, String>? = null
        for (line in lines) {
            val t = line.trim()
            if (t.startsWith("[") && t.endsWith("]")) {
                at = out.getOrPut(t.substring(1, t.length - 1)) { LinkedHashMap() }
                continue
            }
            if (t.startsWith("#") || '=' !in t) continue
            at?.putIfAbsent(t.substringBefore('=').trim(), t.substringAfter('=').trim())
        }
        return out
    }

    /** The program's own actions ("New Window", "New Private Window"): name in [language] if it says, and the command. */
    fun actionsOf(groups: Map<String, Map<String, String>>, language: String): List<Pair<String, String>> {
        val listed = groups["Desktop Entry"]?.get("Actions").orEmpty().split(';').filter { it.isNotBlank() }
        return listed.mapNotNull { id ->
            val g = groups["Desktop Action $id"] ?: return@mapNotNull null
            val name = g["Name[$language]"] ?: g["Name"] ?: return@mapNotNull null
            val exec = g["Exec"] ?: return@mapNotNull null
            name to withoutFieldCodes(exec)
        }
    }

    private val CODE = Regex("%[a-zA-Z%]")

    /** An Exec line with nothing to open: its field codes left out. */
    fun withoutFieldCodes(exec: String): String = CODE.replace(exec) { if (it.value == "%%") "%" else "" }.trim().replace(Regex(" {2,}"), " ")

    /** An Exec line opening the file [path] (quoted for the shell: whatever its name, it stays one word). */
    fun execWithFile(exec: String, path: String): String {
        var used = false
        val uri = java.io.File(path).toURI().toString().replaceFirst("file:/", "file:///")
        val out = CODE.replace(exec) { m ->
            when (m.value) {
                "%f", "%F" -> { used = true; shellQuoted(path) }
                "%u", "%U" -> { used = true; shellQuoted(uri) }
                "%%" -> "%"
                else -> ""
            }
        }.trim().replace(Regex(" {2,}"), " ")
        return if (used) out else "$out ${shellQuoted(path)}"
    }

    private fun dataFolders(): List<String> {
        val home = System.getenv("HOME") ?: System.getProperty("user.home")
        return listOf(System.getenv("XDG_DATA_HOME") ?: "$home/.local/share") + (System.getenv("XDG_DATA_DIRS") ?: "/usr/local/share:/usr/share").split(':')
    }

    /** The ids of the programs for [mime] in a mimeinfo.cache's or mimeapps.list's [lines], in order. */
    fun idsFor(mime: String, lines: List<String>): List<String> {
        val prefix = "$mime="
        return lines.filter { it.startsWith(prefix) }.flatMap { it.removePrefix(prefix).split(';') }.filter { it.isNotBlank() }.map { it.removeSuffix(".desktop") }.distinct()
    }

    /** The programs that open [mime], the default first (mimeapps.list, then each mimeinfo.cache), at most [most]. */
    fun openersOf(mime: String, most: Int, apps: List<DesktopApp>): List<DesktopApp> {
        if (most <= 0) return emptyList()
        val home = System.getenv("HOME") ?: System.getProperty("user.home")
        val lists = listOf("${System.getenv("XDG_CONFIG_HOME") ?: "$home/.config"}/mimeapps.list") + dataFolders().map { "$it/applications/mimeinfo.cache" }
        val byId = apps.associateBy { it.id }
        val ids = LinkedHashSet<String>()
        for (list in lists) {
            val file = Path.of(list)
            // (Small files; one too big is not ours to read here.)
            if (!Files.isRegularFile(file) || Files.size(file) > (4L shl 20)) continue
            ids += idsFor(mime, Files.readAllLines(file))
            if (ids.size >= most * 3) break
        }
        return ids.mapNotNull(byId::get).take(most)
    }

    /** What starts [app] on the file [path]: its .desktop's Exec with the file in it, or null when it cannot be read. */
    fun commandFor(app: DesktopApp, path: String): String? {
        if (app.file.isEmpty()) return null
        val exec = runCatching { groups(Files.readAllLines(Path.of(app.file)))["Desktop Entry"]?.get("Exec") }.getOrNull() ?: return null
        return execWithFile(exec, path)
    }
}
