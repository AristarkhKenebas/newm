package newm

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import dev.caulis.log.Logger
import java.nio.file.Files
import java.nio.file.Path
import newm.ui.kit.*

// The launcher's parts besides its panel: its keys, its control, what was started how often.

private val log = Logger("launcher")

/** The launcher's view now: "list", "grid" or "categories" (anything else: list). */
internal fun launcherView(): String = confView().trim().lowercase().takeIf { it in setOf("list", "grid", "categories") } ?: "list"

/**
 * What a key of `launcher { keys { "C-n" { next() } } }` can do: choose the next or the
 * previous entry, the first or the last, start the chosen one, run what was typed as a
 * command, close the launcher.
 */
class LauncherControl internal constructor(
    private val step: (Int) -> Unit,
    private val jump: (Boolean) -> Unit,
    private val startChosen: () -> Unit,
    private val runText: () -> Unit,
    private val closeIt: () -> Unit,
    private val showDetails: () -> Unit = {},
    private val closeDetails: () -> Unit = {},
) {
    fun next() = step(1)
    fun previous() = step(-1)
    fun first() = jump(true)
    fun last() = jump(false)
    fun start() = startChosen()
    fun runTyped() = runText()
    fun close() = closeIt()
    /** The chosen result's detail panel opens (or closes): see launcher { details }. */
    fun details() = showDetails()
    fun back() = closeDetails()

    companion object {
        /** A launcher action by its name in config.json / config.lua ("next", "previous", "run_typed", ...), or null. */
        fun byName(name: String): ((LauncherControl) -> Unit)? = when (name.trim().replace('-', '_').lowercase()) {
            "next", "down" -> { c -> c.next() }
            "previous", "prev", "up" -> { c -> c.previous() }
            "first" -> { c -> c.first() }
            "last" -> { c -> c.last() }
            "start", "choose" -> { c -> c.start() }
            "run_typed", "runtyped", "run" -> { c -> c.runTyped() }
            "close", "exit" -> { c -> c.close() }
            "details" -> { c -> c.details() }
            "back" -> { c -> c.back() }
            else -> null
        }
    }
}

/** Whether the key event [e] is [combo] in newm's notation ("C-n", "C-S-Tab", "A-j"; "C-N" is "C-S-n"). */
internal fun keyEventIs(combo: String, e: androidx.compose.ui.input.key.KeyEvent): Boolean {
    val parts = combo.trim().split('-')
    if (parts.isEmpty() || parts.last().isEmpty()) return false
    val mods = parts.dropLast(1).toMutableSet()
    var name = parts.last()
    if (name.length == 1 && name[0].isLetter() && name != name.lowercase()) {
        mods += "S"
        name = name.lowercase()
    }
    val key = composeKeyOf(name) ?: return false
    return e.key == key && e.isCtrlPressed == ("C" in mods) && e.isShiftPressed == ("S" in mods) &&
        e.isAltPressed == ("A" in mods || "1" in mods) && e.isMetaPressed == ("L" in mods)
}

internal val LETTER_KEYS = listOf(Key.A, Key.B, Key.C, Key.D, Key.E, Key.F, Key.G, Key.H, Key.I, Key.J, Key.K, Key.L, Key.M,
    Key.N, Key.O, Key.P, Key.Q, Key.R, Key.S, Key.T, Key.U, Key.V, Key.W, Key.X, Key.Y, Key.Z)

internal val DIGIT_KEYS = listOf(Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)

// A key's name (xkb's, as in keys { }) as Compose knows it.
internal fun composeKeyOf(name: String): Key? = when {
    name.length == 1 && name[0] in 'a'..'z' -> LETTER_KEYS[name[0] - 'a']
    name.length == 1 && name[0] in '0'..'9' -> DIGIT_KEYS[name[0] - '0']
    else -> when (name.lowercase()) {
        "tab" -> Key.Tab
        "return", "enter" -> Key.Enter
        "escape", "esc" -> Key.Escape
        "up" -> Key.DirectionUp
        "down" -> Key.DirectionDown
        "left" -> Key.DirectionLeft
        "right" -> Key.DirectionRight
        "home" -> Key.MoveHome
        "end" -> Key.MoveEnd
        "prior", "page_up", "pageup" -> Key.PageUp
        "next", "page_down", "pagedown" -> Key.PageDown
        "delete" -> Key.Delete
        "backspace" -> Key.Backspace
        "space" -> Key.Spacebar
        else -> null
    }
}

/** How often each program was started from the launcher (~/.local/state/newm/launcher.json): the frequent ones come first. */
internal object LaunchCounts {
    /** How many of the programs started last are kept (launcher { recent } shows up to so many). */
    const val RECENT_KEPT = 24

    private val file: Path by lazy {
        val state = System.getenv("XDG_STATE_HOME")?.takeIf { it.startsWith("/") } ?: "${System.getenv("HOME") ?: System.getProperty("user.home")}/.local/state"
        Path.of(state, "newm", "launcher.json")
    }
    private val counts: MutableMap<String, Int> by lazy {
        try {
            Json.parseObject(Files.readString(file)).mapValuesTo(HashMap()) { (it.value as? Number)?.toInt() ?: 0 }
        } catch (_: java.nio.file.NoSuchFileException) {
            HashMap()
        } catch (e: Exception) {
            log.warn("The launcher's counts in $file cannot be read (they begin anew): $e")
            HashMap()
        }
    }

    fun of(app: DesktopApp): Int = if (!confRemember()) 0 else counts[app.id.ifEmpty { app.name }] ?: 0

    // The programs started last, newest first (~/.local/state/newm/launcher-recent.json; kept only with remember).
    private val recentFile: Path by lazy { file.resolveSibling("launcher-recent.json") }
    private val recentIds: MutableList<String> by lazy {
        try {
            Json.parseArray(Files.readString(recentFile)).mapNotNullTo(ArrayList()) { it as? String }
        } catch (_: java.nio.file.NoSuchFileException) {
            ArrayList()
        } catch (e: Exception) {
            log.warn("The launcher's recent list in $recentFile cannot be read (it begins anew): $e")
            ArrayList()
        }
    }

    /** The programs started last (their ids, newest first), at most [most]. */
    fun recent(most: Int): List<String> = if (!confRemember() || most <= 0) emptyList() else recentIds.take(most)

    fun started(app: DesktopApp) {
        // launcher { remember = false }: nothing written, nothing counted.
        if (!confRemember()) return
        val key = app.id.ifEmpty { app.name }
        counts[key] = (counts[key] ?: 0) + 1
        // (The newest first; only as many kept as could ever be shown.)
        recentIds.remove(key)
        recentIds.add(0, key)
        while (recentIds.size > RECENT_KEPT) recentIds.removeAt(recentIds.size - 1)
        try {
            privateFolder(file.parent)
            Files.writeString(recentFile, Json.write(recentIds))
            Files.writeString(file, Json.write(counts))
        } catch (e: Exception) {
            log.warn("The launcher's counts cannot be kept: $e")
        }
    }
}

// What the search finds now (launcher { search }): see [universalResults] and [LauncherProviders].
internal fun searchEverything(all: List<DesktopApp>, query: String, sources: Set<String>, files: List<RecentFile>, wm: Shell, slowFound: List<DesktopApp> = emptyList()): List<DesktopApp> {
    LauncherBuiltins.ensure()
    val chosen = LauncherProviders.chosen(LauncherProviders.list(), query, providersOff(sources))
    // After its prefix a provider is alone ("/report": only files).
    val alone = chosen.singleOrNull()?.takeIf { (p, _) -> !p.prefix().isNullOrEmpty() }
    val fast = chosen.filter { !it.first.slow }.flatMap { (p, text) -> LauncherProviders.ask(p, LauncherAsk(text, wm)) }
    if (alone != null) return fast + slowFound
    val base = universalResults(all, if ("actions" in sources) launcherActions() else emptyList(), files, query, sources,
        confTypos(), confPerKind(), confCommandPrefix(), confOpenWith(), copy = { l, text ->
            log.info { "The sum's result copied" }
            copyText(l, text)
        })
    // (A command typed: that alone.)
    if (base.singleOrNull()?.kind == "command") return base
    return mergedResults(base, (fast + slowFound).groupBy { it.kind }.values.flatMap { it.take(confPerKind().coerceAtLeast(1)) }) + newm.plugins.pluginLauncherResults(query)
}

// Those not to ask: named in searchOff, or newm's own left out of launcher { search }.
internal fun providersOff(sources: Set<String>): Set<String> =
    confSearchOff().map { it.trim().lowercase() }.toSet() + LauncherBuiltins.NAMES.filter { it !in sources }
