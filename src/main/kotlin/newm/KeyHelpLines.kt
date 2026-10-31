package newm

import dev.caulis.log.Logger

private val log = Logger("keys")

/** A line of the keys' help from outside newm: under [section], its [keys] in words ("Ctrl+B C"), [what] they do. */
data class KeyHelpLine(val section: String, val keys: List<String>, val what: String)

/**
 * Lines the keys' help shows besides the bindings: a plugin's or a module's own. A plain list of
 * sources, each asked when the help opens (and not otherwise): keep it quick. [add] gives back
 * what takes it away again.
 */
object KeyHelpRegistry {
    private val sources = LinkedHashMap<String, () -> List<KeyHelpLine>>()

    /** Adds the lines of [name] (a name used again replaces them). */
    @Synchronized
    fun add(name: String, lines: () -> List<KeyHelpLine>): AutoCloseable {
        sources[name] = lines
        log.info { "Keys' help: lines of $name added" }
        return AutoCloseable { remove(name, lines) }
    }

    @Synchronized
    private fun remove(name: String, lines: () -> List<KeyHelpLine>) {
        if (sources[name] === lines) sources.remove(name)
    }

    /** Every source's lines now; one that fails is told in the log and left out. */
    @Synchronized
    internal fun lines(): List<KeyHelpLine> = sources.flatMap { (name, lines) ->
        runCatching { lines() }.onFailure { log.warn("Keys' help: the lines of $name failed: $it") }.getOrDefault(emptyList())
    }
}

/**
 * keysHelp { }: the keys' help (Logo+/). Its size, when the groups go beside the list, what Enter
 * and a key pressed do in it, and lines of your own ("keys of tmux").
 */
class KeyHelpSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** Its size at most, in desktop units (900 x 820); it is never closer to the screen's edges than [margin] (24). */
    var width by setting<Int>("width")
    var height by setting<Int>("height")
    var margin by setting<Int>("margin")

    /** From this width on the groups stand beside the list (620). Narrower, Tab still goes through them. */
    var sideListFrom by setting<Int>("side_list_from")

    /** With a list narrower than this, a line's keys stand under its words (440). */
    var stackBelow by setting<Int>("stack_below")

    /** A key with Super pressed while it is open finds that key's line and does nothing else (true). False: it closes the help. */
    var pressToFind by setting<Boolean>("press_to_find")

    /** Enter does what the chosen line says (true). */
    var enterRuns by setting<Boolean>("enter_runs")

    /** Actions Enter never does, by name (`listOf("logout")`). */
    var neverRun by setting<List<String>>("never_run")

    /** Groups left out: their names ("launcher", "chooser", "clipboard_history", "mouse", ...) or titles. */
    var hide by setting<List<String>>("hide")

    /** Seconds after closing until its scene goes and its memory is given back (5; 0: as any menu, keepHiddenMenusSeconds). */
    var releaseSeconds by setting<Int>("release_seconds")

    /** A line of your own: `line("tmux", "New tab", "Ctrl+B C")`. */
    fun line(section: String, what: String, vararg keys: String) {
        @Suppress("UNCHECKED_CAST")
        val lines = values.getOrPut("lines") { ArrayList<Map<String, Any?>>() } as MutableList<Map<String, Any?>>
        lines += mapOf("section" to section, "what" to what, "keys" to keys.toList())
    }
}

internal val confKeyHelpWidth = configuredValue("keys_help.width", 900)
internal val confKeyHelpHeight = configuredValue("keys_help.height", 820)
internal val confKeyHelpMargin = configuredValue("keys_help.margin", 24)
internal val confKeyHelpSideListFrom = configuredValue("keys_help.side_list_from", 620)
internal val confKeyHelpStackBelow = configuredValue("keys_help.stack_below", 440)
internal val confKeyHelpPressToFind = configuredValue("keys_help.press_to_find", true)
internal val confKeyHelpEnterRuns = configuredValue("keys_help.enter_runs", false)
private val confKeyHelpNeverRun = configuredValue("keys_help.never_run", listOf("logout"))
private val confKeyHelpHide = configuredValue("keys_help.hide", emptyList<String>())
internal val confKeyHelpRelease = configuredValue("keys_help.release_seconds", 5)
private val confKeyHelpLines = configuredValue("keys_help.lines", emptyList<Map<String, Any?>>())

/** The lines of keysHelp { line() } (config.json: lines = [ { section, what, keys } ]) and of [KeyHelpRegistry]. */
internal fun keyHelpOwnLines(): List<KeyHelpEntry> {
    val configured = confKeyHelpLines().mapNotNull { m ->
        val what = m["what"]?.toString() ?: return@mapNotNull null
        val keys = (m["keys"] as? List<*>)?.map { it.toString() } ?: listOfNotNull(m["keys"]?.toString())
        KeyHelpLine(m["section"]?.toString() ?: KeyHelpGroup.OWN.title, keys, what)
    }
    return (configured + KeyHelpRegistry.lines()).filter { it.keys.isNotEmpty() }
        .map { KeyHelpEntry(KeyHelpGroup.OWN, it.keys, it.what, section = it.section.takeIf { s -> s != KeyHelpGroup.OWN.title }) }
}

/** [entries] without the groups keysHelp { hide } names, and without what Enter may not run. */
internal fun keyHelpVisible(entries: List<KeyHelpEntry>, hide: List<String> = confKeyHelpHide()): List<KeyHelpEntry> {
    if (hide.isEmpty()) return entries
    val out = hide.map { it.trim().lowercase() }.toSet()
    return entries.filter { e -> e.group.name.lowercase() !in out && e.sectionTitle.lowercase() !in out }
}

/** Whether Enter may do the action called [action] (null: a function of the configuration). */
internal fun keyHelpMayRun(action: String?): Boolean = action != "key-help" && (action == null || action !in confKeyHelpNeverRun())
