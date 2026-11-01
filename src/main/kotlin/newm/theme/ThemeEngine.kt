package newm.theme

import dev.caulis.log.Logger
import newm.Json
import newm.bar.ThemeFolders
import newm.bar.ThemePalette
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val log = Logger("colors")

/** A theme cannot be given to a program, for a reason worth saying: nothing was done to that program. */
internal class Refused(message: String) : Exception(message)

/**
 * `newm theme`: a palette carried to a user's programs, and back. Nothing happens unless asked.
 * Each program gets a new file of its own in its own theme place; a line in a file of the user's only
 * if the program needs one, added once, with a backup, written down in the manifest; going back
 * removes exactly that. A program is done whole or not at all. [base] is the configuration's folder.
 */
internal class ThemeEngine(private val places: ThemePlaces, private val say: (String) -> Unit, private val base: Path = places.config.resolve("newm")) {
    private val stateDir = places.state.resolve("newm/theme")
    private val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss"))

    private fun manifest() = ThemeManifest(stateDir.resolve("manifest.json"))

    // --- the templates ---------------------------------------------------------------------------

    // The text of a template for [app]: a theme folder's own only if it is data and passes the check,
    // else the one that comes with newm. Any palette themes every program this way.
    private fun template(theme: String, app: ThemeApp, name: String): String {
        val own = if (app.code || name.endsWith("-package.json")) null else ThemeFolders.folder(theme, base)?.resolve("apps")?.resolve(name)?.takeIf { Files.isRegularFile(it) }?.let(Files::readString)
        if (own != null) {
            val problem = check(app, own)
            if (problem == null) return own
            throw Refused("the theme's own apps/$name is not only colours ($problem)")
        }
        return ThemeEngine::class.java.getResourceAsStream("/newm/templates/themes/$BASE_THEME/apps/$name")?.use { String(it.readAllBytes()) }
            ?: throw Refused("newm has no template $name")
    }

    // What of a theme folder's template is more than data (null: nothing).
    private fun check(app: ThemeApp, text: String): String? {
        val allowed = app.allowed ?: return "this program's theme can only come from newm"
        return when (allowed) {
            JSON_ONLY -> runCatching { Json.parse(PLACEHOLDER.replace(text, "0")) }.exceptionOrNull()?.let { "not JSON" }
            XML_ONLY -> if ("<!DOCTYPE" in text.replace("""<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">""", "") || "<!ENTITY" in text) "a DOCTYPE or an ENTITY" else null
            else -> text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("/*") }
                .firstOrNull { !allowed.matches(PLACEHOLDER.replace(it) { m -> filler(m.value) }) }?.let { "the line \"${it.take(60)}\"" }
        }
    }

    private fun filler(placeholder: String) = when {
        ".hex" in placeholder -> "000000"
        "/" in placeholder -> "#00000000"
        else -> "#000000"
    }

    private fun installed(app: ThemeApp) = app.programs.any(places::has) || app.folder?.let(Files::isDirectory) == true

    // --- apply ---------------------------------------------------------------------------------------

    /** What going ahead means for one program. */
    private inner class Plan(val app: ThemeApp, val writes: List<Pair<Path, String>>, val changes: List<Change>)

    private inner class Change(val file: Path, val text: String, val done: Done, val existed: Boolean)

    /** Applies [themeName] to the programs in [only] (null: all installed, but those only for asking). Returns 0, or 1 if a program was refused. */
    fun apply(themeName: String, only: Set<String>?, dryRun: Boolean, force: Boolean): Int {
        val palette = ThemeFolders.palette(themeName, base) ?: throw Refused("there is no theme \"$themeName\" with a palette that can be read (newm's own: ${ThemeFolders.BUILT_IN.joinToString()}; yours: ${base.resolve("themes")}/<name>/palette.toml)")
        if (palette.name != themeName) throw Refused("the palette in the folder $themeName says its name is ${palette.name}")
        val apps = themeApps(themeName, places)
        only?.filter { n -> apps.none { it.name == n } }?.takeIf { it.isNotEmpty() }?.let { throw Refused("no such program: ${it.joinToString()} (known: ${apps.joinToString { a -> a.name }})") }
        val manifest = manifest()
        if (manifest.theme != null && manifest.theme != themeName && manifest.apps.isNotEmpty()) {
            say("Another theme (${manifest.theme}) is applied: going back from it first.")
            if (!dryRun) revert(only?.let { s -> s.filter { it in manifest.apps }.toSet() }, false, force)
        }
        val state = manifest()
        var status = 0
        for (app in apps) {
            if (only != null && app.name !in only) continue
            if (only == null && app.optional) {
                if (installed(app)) say("  ${app.name}: left out; only when asked: --only ${app.name}")
                continue
            }
            if (!installed(app)) {
                say("  ${app.name}: not installed, skipped")
                continue
            }
            try {
                val plan = plan(app, themeName, palette, state, force)
                if (plan.writes.isEmpty() && plan.changes.isEmpty()) {
                    say("  ${app.name}: already so")
                    notes(app)
                    continue
                }
                if (dryRun) {
                    say("  ${app.name}: would do")
                    plan.writes.forEach { (file, _) -> say("    write ${places.tilde(file)}") }
                    plan.changes.forEach { say("    ${if (it.existed) "change (with a backup)" else "make"} ${places.tilde(it.file)}: ${it.done.lines.ifEmpty { listOfNotNull(it.done.new) }.joinToString(" / ") { line -> line.trim() }.take(120)}") }
                } else {
                    carry(plan, state, themeName)
                    say("  ${app.name}: done (${plan.writes.size} of its own, ${plan.changes.size} changed)")
                }
                notes(app)
            } catch (e: java.io.IOException) {
                say("  ${app.name}: stopped half way, ${e.message}; `newm theme revert ${app.name}` goes back")
                log.warn("newm theme: ${app.name}: $e")
                status = 1
            } catch (e: Refused) {
                say("  ${app.name}: left alone, ${e.message}")
                log.info { "newm theme: ${app.name} left alone: ${e.message}" }
                status = 1
            }
        }
        if (!dryRun) {
            if (state.apps.isNotEmpty()) state.theme = themeName
            state.save()
            for (app in apps) if ((only == null && !app.optional || only != null && app.name in only) && app.name in state.apps) runAfter(app)
        }
        return status
    }

    private fun notes(app: ThemeApp) {
        app.note?.let { say("    note: $it") }
    }

    private fun plan(app: ThemeApp, theme: String, palette: ThemePalette, manifest: ThemeManifest, force: Boolean): Plan {
        val before = manifest.apps[app.name].orEmpty()
        val writes = ArrayList<Pair<Path, String>>()
        for (new in app.files) {
            val text = palette.fill(template(theme, app, new.template))
            ThemeFiles.whyNotWritable(new.target)?.let { throw Refused("${places.tilde(new.target)}: $it") }
            val now = ThemeFiles.sha256(new.target)
            val ours = before.firstOrNull { it.kind == Done.FILE && it.path == new.target.toString() }
            when {
                now == ThemeFiles.sha256(text) && ours != null -> continue
                now == null -> {}
                ours == null && !force -> throw Refused("${places.tilde(new.target)} is there and is not newm's (--force writes over it)")
                ours != null && ours.sha256 != now && !force -> throw Refused("${places.tilde(new.target)} was changed since (--force writes over it)")
            }
            writes += new.target to text
        }
        val changes = ArrayList<Change>()
        // (Several changes to one file: each on what the one before leaves.)
        val texts = HashMap<Path, String?>()
        for (edit in app.edits) {
            val current = texts.getOrPut(edit.file) { readIfThere(edit.file) }
            ThemeFiles.whyNotWritable(edit.file)?.let { reason ->
                if (!alreadyDone(edit, current)) throw Refused("${places.tilde(edit.file)}: $reason")
            }
            app.ownColors?.let { (file, words) ->
                val original = if (file == edit.file) readIfThere(file) else null
                if (original != null && words.containsMatchIn(original) && !alreadyDone(edit, original)) {
                    if (app.ownColorsNote == "REFUSE") throw Refused("${places.tilde(file)} already has one of its own")
                    say("    note: ${app.ownColorsNote}")
                }
            }
            val change = change(app, theme, palette, edit, current) ?: continue
            texts[edit.file] = change.text
            changes += change
        }
        return Plan(app, writes, changes)
    }

    private fun readIfThere(file: Path): String? = if (Files.isRegularFile(ThemeFiles.real(file))) Files.readString(ThemeFiles.real(file)) else null

    private fun alreadyDone(edit: Edit, text: String?) = text != null && edit is Edit.Lines && edit.present.containsMatchIn(text)

    // The change [edit] means on [current] (null: nothing needs changing).
    private fun change(app: ThemeApp, theme: String, palette: ThemePalette, edit: Edit, current: String?): Change? {
        val path = edit.file.toString()
        val existed = current != null
        return when (edit) {
            is Edit.Lines -> {
                if (current != null && edit.present.containsMatchIn(current)) return null
                val lines = edit.lines.flatMap { line ->
                    if (line.startsWith(TEMPLATE_LINE)) palette.fill(template(theme, app, line.removePrefix(TEMPLATE_LINE))).trimEnd().lines() else listOf(line)
                }
                alacrittyImport(edit, lines, current)?.let { return it }
                val text = current ?: ""
                val where = edit.where
                val after = edit.after
                val out: String
                var addedNewline = false
                var added = lines
                when {
                    where == Edit.Where.TOP -> out = lines.joinToString("\n", postfix = "\n") + text
                    where == Edit.Where.AFTER && after != null && text.lines().any { after.matches(it) } -> {
                        val all = text.split("\n").toMutableList()
                        all.addAll(all.indexOfFirst { after.matches(it) } + 1, lines)
                        out = all.joinToString("\n")
                    }
                    else -> {
                        if (where == Edit.Where.AFTER) added = listOf("[general]") + lines
                        addedNewline = text.isNotEmpty() && !text.endsWith("\n")
                        out = text + (if (addedNewline) "\n" else "") + added.joinToString("\n", postfix = "\n")
                    }
                }
                Change(edit.file, out, Done(Done.LINES, path, lines = added, addedNewline = addedNewline, createdFile = !existed, before = current?.let(ThemeFiles::sha256)), existed)
            }
            is Edit.Line -> {
                val text = current ?: ""
                val all = text.split("\n").toMutableList()
                val at = all.indexOfFirst { edit.matches.matches(it) }
                if (at >= 0 && all[at] == edit.line) return null
                if (at >= 0) {
                    val old = all[at]
                    all[at] = edit.line
                    Change(edit.file, all.joinToString("\n"), Done(Done.LINE, path, old = old, new = edit.line, before = current?.let(ThemeFiles::sha256)), existed)
                } else {
                    Change(edit.file, edit.line + "\n" + text, Done(Done.LINE, path, new = edit.line, createdFile = !existed, before = current?.let(ThemeFiles::sha256)), existed)
                }
            }
            is Edit.JsonKey -> {
                val value = palette.fill(edit.value)
                val text = current ?: EMPTY_JSON
                try {
                    val span = Jsonc.find(text, edit.key)
                    if (span != null) {
                        val old = text.substring(span.start, span.end)
                        if (old == value) return null
                        Change(edit.file, text.replaceRange(span.start, span.end, value), Done(Done.JSON_KEY, path, old = old, new = value, key = edit.key, before = current?.let(ThemeFiles::sha256)), existed)
                    } else {
                        val (at, line) = Jsonc.insertion(text, edit.key, value)
                        Change(edit.file, text.substring(0, at) + line + text.substring(at), Done(Done.JSON_KEY, path, new = value, key = edit.key, lines = listOf(line), createdFile = !existed, before = current?.let(ThemeFiles::sha256)), existed)
                    }
                } catch (e: IllegalArgumentException) {
                    throw Refused("${places.tilde(edit.file)} cannot be read as JSON: ${e.message}")
                }
            }
            is Edit.JsonListEntry -> {
                // (No list yet: the editor finds the folder by itself.)
                val text = current ?: return null
                if ("\"${edit.id}\"" in text) return null
                val close = text.lastIndexOf(']')
                if (close < 0) throw Refused("${places.tilde(edit.file)} is not a list")
                val empty = text.substring(0, close).trimEnd().endsWith("[")
                val piece = (if (empty) "" else ",") + edit.entry
                Change(edit.file, text.substring(0, close) + piece + text.substring(close), Done(Done.JSON_ENTRY, path, new = piece, key = edit.id, before = ThemeFiles.sha256(text)), existed)
            }
        }
    }

    // Alacritty's list of imports, if the file has one: ours goes in it, first (what comes later wins).
    private fun alacrittyImport(edit: Edit.Lines, lines: List<String>, current: String?): Change? {
        if (current == null || edit.where != Edit.Where.AFTER) return null
        val all = current.split("\n")
        val at = all.indexOfFirst { Regex("""^\s*import\s*=""").containsMatchIn(it) }
        if (at < 0) return null
        val ours = Regex("""\[(".*")]""").find(lines.last())!!.groupValues[1]
        val old = all[at]
        val single = Regex("""^(\s*import\s*=\s*\[)(.*)]\s*$""").find(old)
        val new = if (single != null) {
            single.groupValues[1] + ours + (if (single.groupValues[2].isBlank()) "" else ", " + single.groupValues[2].trim()) + "]"
        } else {
            "$old\n$ours,"
        }
        val text = (all.take(at) + new + all.drop(at + 1)).joinToString("\n")
        return Change(edit.file, text, Done(Done.LINE, edit.file.toString(), old = old, new = new, before = ThemeFiles.sha256(current)), true)
    }

    private fun carry(plan: Plan, manifest: ThemeManifest, theme: String) {
        val record = manifest.apps.getOrPut(plan.app.name) { ArrayList() }
        for ((file, text) in plan.writes) {
            val folders = ThemeFiles.write(file, text)
            val old = record.firstOrNull { it.kind == Done.FILE && it.path == file.toString() }
            if (old != null) record -= old
            record += Done(Done.FILE, file.toString(), sha256 = ThemeFiles.sha256(text), folders = (old?.folders.orEmpty()) + folders.map { it.toString() })
        }
        // (Backups first, all of them: then nothing can go half way for lack of room.)
        val backups = HashMap<Path, String?>()
        for (change in plan.changes) {
            val real = ThemeFiles.real(change.file)
            if (Files.isRegularFile(real) && real !in backups) {
                val copy = stateDir.resolve("backups").resolve(stamp).resolve(plan.app.name).resolve(change.file.fileName.toString())
                Files.createDirectories(copy.parent)
                Files.copy(real, copy, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                backups[real] = copy.toString()
            }
        }
        for (change in plan.changes) {
            val folders = ThemeFiles.write(change.file, change.text)
            val d = change.done
            record += Done(d.kind, d.path, ThemeFiles.sha256(change.text), d.lines, d.old, d.new, d.key, d.addedNewline, d.createdFile, backups[ThemeFiles.real(change.file)], d.before, folders.map { it.toString() })
        }
        log.info { "newm theme: $theme applied to ${plan.app.name}" }
    }

    private fun runAfter(app: ThemeApp) {
        for (command in app.after) {
            if (!places.has(command.program)) continue
            val program = places.path.map { it.resolve(command.program) }.first { Files.isExecutable(it) }
            try {
                val process = ProcessBuilder(listOf(program.toString()) + command.arguments).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
                if (!process.waitFor(60, java.util.concurrent.TimeUnit.SECONDS)) process.destroyForcibly()
                else if (process.exitValue() != 0) say("    note: ${command.program} ${command.arguments.joinToString(" ")} ended with ${process.exitValue()}")
            } catch (e: java.io.IOException) {
                say("    note: ${command.program} cannot be run: ${e.message}")
            }
        }
    }

    // --- revert --------------------------------------------------------------------------------------

    /** Back from what was applied to [only] (null: everything). Returns 0, or 1 if something had to stay. */
    fun revert(only: Set<String>?, dryRun: Boolean, force: Boolean): Int {
        val manifest = manifest()
        if (manifest.apps.isEmpty()) {
            say("Nothing was applied.")
            return 0
        }
        var status = 0
        val apps = manifest.theme?.let { themeApps(it, places) }.orEmpty()
        for (name in manifest.apps.keys.toList()) {
            if (only != null && name !in only) continue
            val left = ArrayList<Done>()
            val folders = ArrayList<String>()
            for (done in manifest.apps.getValue(name).asReversed()) {
                val kept = if (dryRun) dryUndo(done) else undo(done, force)
                if (kept) left.add(0, done) else folders += done.folders
                if (kept) status = 1
            }
            if (dryRun) {
                say("  $name: would go back")
                continue
            }
            folders.distinct().sortedByDescending { it.length }.forEach { folder ->
                val dir = Path.of(folder)
                if (Files.isDirectory(dir) && Files.list(dir).use { it.findFirst().isEmpty }) Files.delete(dir)
            }
            if (left.isEmpty()) manifest.apps -= name else manifest.apps[name] = left
            say("  $name: ${if (left.isEmpty()) "back as it was" else "partly back; ${left.size} left, see above"}")
            apps.firstOrNull { it.name == name }?.let(::runAfter)
        }
        if (!dryRun) {
            manifest.save()
            log.info { "newm theme: went back" }
        }
        return status
    }

    private fun dryUndo(done: Done): Boolean {
        say("    ${if (done.kind == Done.FILE || done.createdFile) "remove" else "undo in"} ${places.tilde(Path.of(done.path))}")
        return false
    }

    // Undoes one thing. True: it has to stay (said why).
    private fun undo(done: Done, force: Boolean): Boolean {
        val file = Path.of(done.path)
        val real = ThemeFiles.real(file)
        if (!Files.exists(real)) {
            say("    ${places.tilde(file)} is gone already")
            return false
        }
        ThemeFiles.whyNotWritable(file)?.let {
            say("    ${places.tilde(file)} stays: $it")
            return true
        }
        if (done.kind == Done.FILE) {
            if (ThemeFiles.sha256(real) != done.sha256 && !force) {
                say("    ${places.tilde(file)} was changed since: it stays (--force removes it)")
                return true
            }
            Files.delete(real)
            return false
        }
        val text = Files.readString(real)
        val back = when (done.kind) {
            Done.LINES -> withoutLines(text, done)
            Done.LINE -> withOldLine(text, done)
            Done.JSON_KEY -> withOldKey(text, done)
            Done.JSON_ENTRY -> text.replace(done.new!!, "").takeIf { done.new in text } ?: withoutEntry(text, done)
            else -> null
        }
        if (back == null) {
            say("    ${places.tilde(file)}: what newm put there is not there any more; it stays as it is")
            return false
        }
        if (done.createdFile && (back.isBlank() || back == EMPTY_JSON)) {
            Files.delete(real)
            return false
        }
        ThemeFiles.write(file, back)
        if (done.before != null && ThemeFiles.sha256(back) != done.before) say("    ${places.tilde(file)}: your later changes are kept")
        return false
    }

    private fun withoutLines(text: String, done: Done): String? {
        val all = text.split("\n").toMutableList()
        val at = (0..all.size - done.lines.size).firstOrNull { i -> done.lines.indices.all { all[i + it] == done.lines[it] } } ?: return null
        repeat(done.lines.size) { all.removeAt(at) }
        val out = all.joinToString("\n")
        return if (done.addedNewline && out.endsWith("\n")) out.dropLast(1) else out
    }

    private fun withOldLine(text: String, done: Done): String? {
        if (done.new!! !in text) return null
        val whole = text.split("\n").toMutableList()
        val parts = done.new.split("\n")
        val at = (0..whole.size - parts.size).firstOrNull { i -> parts.indices.all { whole[i + it] == parts[it] } } ?: return null
        repeat(parts.size) { whole.removeAt(at) }
        done.old?.let { whole.add(at, it) }
        return whole.joinToString("\n")
    }

    private fun withOldKey(text: String, done: Done): String? {
        val span = try {
            Jsonc.find(text, done.key!!)
        } catch (_: IllegalArgumentException) {
            null
        } ?: return null
        if (text.substring(span.start, span.end) != done.new) return null
        if (done.old != null) return text.replaceRange(span.start, span.end, done.old)
        val line = done.lines.firstOrNull() ?: return null
        return if (line in text) text.replaceFirst(line, "") else null
    }

    // The editor wrote the list anew: the entry found by its id.
    @Suppress("UNCHECKED_CAST")
    private fun withoutEntry(text: String, done: Done): String? {
        val list = runCatching { Json.parse(text) as List<Map<String, Any?>> }.getOrNull() ?: return null
        val rest = list.filter { (it["identifier"] as? Map<String, Any?>)?.get("id") != done.key }
        return if (rest.size == list.size) null else Json.write(rest)
    }

    // --- status --------------------------------------------------------------------------------------

    fun status(theme: String): Int {
        val manifest = manifest()
        say(if (manifest.apps.isEmpty()) "Nothing applied. Theme by your configuration: $theme" else "Applied: ${manifest.theme}")
        for (app in themeApps(manifest.theme ?: theme, places)) {
            val done = manifest.apps[app.name]
            val state = when {
                done != null -> {
                    // (What was last done to each file says how it should be.)
                    val changed = done.groupBy { it.path }.values.map { it.last() }.filter { it.sha256 != ThemeFiles.sha256(ThemeFiles.real(Path.of(it.path))) }
                    if (changed.isEmpty()) "applied" else "applied; changed since: " + changed.joinToString { places.tilde(Path.of(it.path)) }
                }
                !installed(app) -> "not installed"
                app.optional -> "not applied (only when asked: --only ${app.name})"
                else -> "not applied"
            }
            say("  ${app.name.padEnd(10)} $state")
        }
        return 0
    }

    companion object {
        /** The theme whose templates any other falls back to. */
        const val BASE_THEME = "orrery"

        private const val EMPTY_JSON = "{\n}\n"

        private val PLACEHOLDER = Regex("""\{\{[^}]*}}""")
    }
}
