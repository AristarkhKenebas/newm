package newm

import dev.caulis.log.Logger
import java.nio.file.Files
import java.nio.file.Path

private val log = Logger("config")

/**
 * niri's config.kdl in newm's settings: niri { configKdl = "~/.config/niri/config.kdl" }, or
 * `newm cmd niri-import [file]` to see what is taken. The main settings: layout, keys, animations,
 * spawn-at-startup, environment, simple input settings and outputs. What is not known is left out
 * and said in the log; custom shaders cannot be taken (they are written for niri).
 */
internal object NiriImport {
    class Result(val settings: Map<String, Any?>, val taken: List<String>, val left: List<String>)

    fun settingsOfFile(path: String): Map<String, Any?> {
        val file = expand(path)
        return try {
            val r = read(text(file), file.parent)
            log.info { "$file: ${r.taken.size} settings taken from niri's configuration" }
            for (l in r.left) log.warn("$file: not taken: $l")
            r.settings
        } catch (e: Exception) {
            log.warn("$file could not be read as niri's configuration: ${e.message}")
            emptyMap()
        }
    }

    fun text(file: Path): String {
        if (!Files.isRegularFile(file)) throw java.io.IOException("not a file")
        val size = Files.size(file)
        if (size > MOST_BYTES) throw java.io.IOException("$size bytes, more than a configuration has ($MOST_BYTES at most)")
        return Files.readString(file)
    }

    private fun shellWord(word: String): String = if (word.isNotEmpty() && word.all { it.isLetterOrDigit() || it in "_@%+=:,./-" }) word else shellQuoted(word)

    private const val MOST_BYTES = 1L shl 20

    fun expand(path: String): Path = if (path.startsWith("~/")) Path.of(System.getProperty("user.home"), path.drop(2)) else Path.of(path)

    fun read(text: String, dir: Path? = null): Result {
        val taken = ArrayList<String>()
        val left = ArrayList<String>()
        val out = LinkedHashMap<String, Any?>()
        val columns = LinkedHashMap<String, Any?>()
        val focus = LinkedHashMap<String, Any?>()
        val animations = LinkedHashMap<String, Any?>()
        val keys = ArrayList<Triple<String, String, List<String>>>()
        fun put(what: String, map: MutableMap<String, Any?>, key: String, value: Any?) {
            if (value != null) {
                map[key] = value
                taken += what
            }
        }
        fun visit(nodes: List<Kdl.Node>) {
            for (n in nodes) when (n.name) {
                "include" -> {
                    val inc = n.arg()?.toString()?.let { if (it.startsWith("~/") || it.startsWith("/")) expand(it) else dir?.resolve(it) }
                    if (inc != null && Files.isRegularFile(inc)) visit(Kdl.parse(text(inc))) else left += "include ${n.arg()}"
                }
                "layout" -> layout(n, columns, focus, ::put, left)
                "binds" -> for (b in n.children) bind(b, keys, left)
                "animations" -> animationsOf(n, animations, ::put, left)
                "spawn-at-startup" -> {
                    val cmd = n.args.joinToString(" ") { shellWord(it.toString()) }
                    @Suppress("UNCHECKED_CAST")
                    (out.getOrPut("niri_startup") { ArrayList<String>() } as MutableList<String>) += cmd
                    taken += "spawn-at-startup"
                }
                "spawn-sh-at-startup" -> {
                    @Suppress("UNCHECKED_CAST")
                    (out.getOrPut("niri_startup") { ArrayList<String>() } as MutableList<String>) += n.arg().toString()
                    taken += "spawn-sh-at-startup"
                }
                "input" -> input(n, out, ::put, left)
                "output" -> output(n, out, ::put)
                "environment" -> {
                    val env = n.children.associate { it.name to it.arg()?.toString() }
                    put("environment", out, "env", env)
                }
                else -> left += n.name
            }
        }
        visit(Kdl.parse(text))
        if (columns.isNotEmpty()) out["columns"] = columns
        if (focus.isNotEmpty()) out["focus"] = focus
        if (animations.isNotEmpty()) out["animations"] = animations
        if (keys.isNotEmpty()) out["niri_keys"] = keys
        return Result(out, taken, left)
    }

    private fun proportion(n: Kdl.Node?): Double? = (n?.child("proportion")?.arg() as? Number)?.toDouble() ?: (n?.child("fixed")?.arg() as? Number)?.toDouble()

    private fun layout(n: Kdl.Node, columns: MutableMap<String, Any?>, focus: MutableMap<String, Any?>, put: (String, MutableMap<String, Any?>, String, Any?) -> Unit, left: MutableList<String>) {
        for (c in n.children) when (c.name) {
            "gaps" -> put("gaps", columns, "gaps", (c.arg() as? Number)?.toDouble())
            "center-focused-column" -> put(c.name, columns, "center_focused", c.arg()?.toString())
            "always-center-single-column" -> put(c.name, columns, "always_center_single", true)
            "default-column-width" -> put(c.name, columns, "default_width", proportion(c))
            "preset-column-widths" -> put(c.name, columns, "preset_widths", c.children.mapNotNull { (it.arg() as? Number)?.toDouble() })
            "preset-window-heights" -> put(c.name, columns, "preset_heights", c.children.mapNotNull { (it.arg() as? Number)?.toDouble() })
            "focus-ring" -> {
                if (c.flag("off")) put("focus-ring off", focus, "enabled", false)
                put("focus-ring width", focus, "width", (c.child("width")?.arg() as? Number)?.toDouble())
                put("focus-ring active-color", focus, "color", c.child("active-color")?.arg()?.toString())
                put("focus-ring urgent-color", focus, "urgent_color", c.child("urgent-color")?.arg()?.toString())
            }
            else -> left += "layout: ${c.name}"
        }
    }

    private fun animationsOf(n: Kdl.Node, out: MutableMap<String, Any?>, put: (String, MutableMap<String, Any?>, String, Any?) -> Unit, left: MutableList<String>) {
        val names = mapOf(
            "workspace-switch" to "walls", "horizontal-view-movement" to "camera", "window-movement" to "windowsMove", "window-resize" to "windowsMove",
            "window-open" to "windowsIn", "window-close" to "windowsOut", "overview-open-close" to "overview",
        )
        for (c in n.children) {
            if (c.name == "off") {
                put("animations off", out, "enabled", false)
                continue
            }
            val to = names[c.name]
            if (to == null) {
                if (c.name != "slowdown") left += "animations: ${c.name}" else left += "animations: slowdown (animations { millis } per animation instead)"
                continue
            }
            if (c.flag("off")) {
                put(c.name, out, to, mapOf("enabled" to false))
                continue
            }
            val entry = LinkedHashMap<String, Any?>()
            c.child("spring")?.let { sp ->
                val k = (sp.props["stiffness"] as? Number)?.toDouble() ?: 800.0
                val ratio = (sp.props["damping-ratio"] as? Number)?.toDouble() ?: 1.0
                entry["curve"] = mapOf("spring" to mapOf("stiffness" to k, "damping" to 2 * ratio * Math.sqrt(k), "mass" to 1.0))
            }
            (c.child("duration-ms")?.arg() as? Number)?.let { entry["millis"] = it.toInt() }
            c.child("curve")?.arg()?.toString()?.let { curve -> entry["curve"] = when (curve) { "ease-out-expo", "ease-out-quad", "linear" -> curve; else -> "ease-out" } }
            if (c.child("custom-shader") != null) left += "animations: ${c.name}: custom-shader (written for niri)"
            put(c.name, out, to, entry)
        }
    }

    private val ACTIONS = mapOf(
        "show-hotkey-overlay" to "key-help", "close-window" to "close-window", "toggle-overview" to "overview", "quit" to "logout",
        "focus-column-left" to "focus-column-left", "focus-column-right" to "focus-column-right", "focus-window-up" to "focus-window-up", "focus-window-down" to "focus-window-down",
        "move-column-left" to "move-column-left", "move-column-right" to "move-column-right", "move-window-up" to "move-window-in-column-up", "move-window-down" to "move-window-in-column-down",
        "focus-column-first" to "focus-column-first", "focus-column-last" to "focus-column-last", "move-column-to-first" to "move-column-to-first", "move-column-to-last" to "move-column-to-last",
        "focus-monitor-left" to "focus-monitor-left", "focus-monitor-right" to "focus-monitor-right", "focus-monitor-up" to "focus-monitor-up", "focus-monitor-down" to "focus-monitor-down",
        "move-column-to-monitor-left" to "window-to-monitor-left", "move-column-to-monitor-right" to "window-to-monitor-right", "move-column-to-monitor-up" to "window-to-monitor-up", "move-column-to-monitor-down" to "window-to-monitor-down",
        "focus-workspace-down" to "next-wall", "focus-workspace-up" to "previous-wall", "move-column-to-workspace-down" to "column-to-wall-down", "move-column-to-workspace-up" to "column-to-wall-up",
        "move-workspace-down" to "move-wall-down", "move-workspace-up" to "move-wall-up", "focus-workspace" to "go-to-digit", "move-column-to-workspace" to "window-to-digit",
        "consume-or-expel-window-left" to "consume-or-expel-left", "consume-or-expel-window-right" to "consume-or-expel-right", "consume-window-into-column" to "consume-into-column", "expel-window-from-column" to "expel-from-column",
        "switch-preset-column-width" to "next-column-width", "switch-preset-column-width-back" to "previous-column-width", "switch-preset-window-height" to "next-window-height", "reset-window-height" to "reset-window-height",
        "maximize-column" to "maximize-column", "fullscreen-window" to "fullscreen", "maximize-window-to-edges" to "fit-window", "expand-column-to-available-width" to "expand-column",
        "center-column" to "center-column", "center-visible-columns" to "center-visible-columns", "set-column-width" to "column-width", "set-window-height" to "window-height",
        "toggle-window-floating" to "float", "screenshot" to "screenshot", "screenshot-screen" to "screenshot-screen", "screenshot-window" to "screenshot-window",
    )

    private fun bind(b: Kdl.Node, keys: MutableList<Triple<String, String, List<String>>>, left: MutableList<String>) {
        val combo = b.name.replace("Mod+", "Super+").replace("Mod5+", "Mod5+").replace("Control+", "Ctrl+").replace("Page_Down", "PageDown").replace("Page_Up", "PageUp")
        if ("Wheel" in combo || "Touchpad" in combo || "MouseLeft" in combo) return run { left += "binds: $combo (wheel and touchpad keys: controls { })" }
        val a = b.children.firstOrNull() ?: return
        when (a.name) {
            "spawn" -> keys += Triple(combo, "launch", listOf(a.args.joinToString(" ") { shellWord(it.toString()) }))
            "spawn-sh" -> keys += Triple(combo, "launch", listOf(a.arg().toString()))
            else -> {
                val to = ACTIONS[a.name] ?: return run { left += "binds: $combo: ${a.name}" }
                keys += Triple(combo, to, a.args.map { it.toString() })
            }
        }
    }

    private fun input(n: Kdl.Node, out: MutableMap<String, Any?>, put: (String, MutableMap<String, Any?>, String, Any?) -> Unit, left: MutableList<String>) {
        for (c in n.children) when (c.name) {
            "focus-follows-mouse" -> put(c.name, out.nested("view"), "focus_follows_mouse", true)
            "workspace-auto-back-and-forth" -> put(c.name, out.nested("walls"), "back_and_forth", true)
            "warp-mouse-to-focus" -> put(c.name, out.nested("walls"), "warp_pointer", true)
            "keyboard" -> {
                val xkb = c.child("xkb")
                xkb?.child("layout")?.arg()?.let { put("xkb layout", out.nested("keyboard"), "layout", it.toString()) }
                xkb?.child("options")?.arg()?.let { put("xkb options", out.nested("keyboard"), "options", it.toString()) }
                (c.child("repeat-delay")?.arg() as? Number)?.let { put("repeat-delay", out.nested("keyboard"), "repeat_delay", it.toInt()) }
                (c.child("repeat-rate")?.arg() as? Number)?.let { put("repeat-rate", out.nested("keyboard"), "repeat_rate", it.toInt()) }
            }
            else -> left += "input: ${c.name}"
        }
    }

    private fun output(n: Kdl.Node, out: MutableMap<String, Any?>, put: (String, MutableMap<String, Any?>, String, Any?) -> Unit) {
        val name = n.arg()?.toString() ?: return
        if (n.flag("off")) return
        val o = linkedMapOf<String, Any?>("name" to name)
        (n.child("scale")?.arg() as? Number)?.let { o["scale"] = it.toDouble() }
        n.child("position")?.let { p ->
            (p.props["x"] as? Number)?.let { o["pos_x"] = it.toInt() }
            (p.props["y"] as? Number)?.let { o["pos_y"] = it.toInt() }
        }
        n.child("mode")?.arg()?.toString()?.let { mode ->
            Regex("""(\d+)x(\d+)(?:@([\d.]+))?""").matchEntire(mode)?.let { m ->
                o["width"] = m.groupValues[1].toInt()
                o["height"] = m.groupValues[2].toInt()
                m.groupValues[3].toDoubleOrNull()?.let { o["mHz"] = (it * 1000).toInt() }
            }
        }
        @Suppress("UNCHECKED_CAST")
        val list = out.getOrPut("outputs") { ArrayList<Map<String, Any?>>() } as MutableList<Map<String, Any?>>
        list += o
        put("output $name", LinkedHashMap(), "", o)
    }

    @Suppress("UNCHECKED_CAST")
    private fun MutableMap<String, Any?>.nested(name: String) = getOrPut(name) { LinkedHashMap<String, Any?>() } as MutableMap<String, Any?>
}
