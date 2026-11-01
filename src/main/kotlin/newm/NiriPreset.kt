package newm

import dev.caulis.log.Logger

private val log = Logger("config")

/**
 * `preset = "niri"`: newm as someone coming from niri knows it, its numbers and keys taken from
 * niri's documentation (no text or code of it): scrolling columns, a stack of walls per monitor,
 * its animations and look. Everything is only a default below the configuration: what it sets
 * itself wins, a key of its own too. Other presets and configurations see nothing of this.
 */
internal object NiriPreset {

    private fun spring(ratio: Double, stiffness: Double) = mapOf("spring" to mapOf("stiffness" to stiffness, "damping" to 2 * ratio * Math.sqrt(stiffness), "mass" to 1.0))

    /** niri's defaults in newm's names. */
    val SETTINGS: Map<String, Any?> = mapOf(
        "screens" to mapOf("enabled" to false),
        "mouse" to mapOf("defaults" to false),
        "columns" to mapOf(
            "enabled" to true, "gaps" to 16.0, "default_width" to 0.5, "preset_widths" to listOf(1.0 / 3, 0.5, 2.0 / 3),
            "preset_heights" to listOf(1.0 / 3, 0.5, 2.0 / 3), "center_focused" to "never", "always_center_single" to false,
        ),
        "gestures" to mapOf("wall_swipe" to ""),
        "walls" to mapOf("back_and_forth" to false, "order" to "stack", "style" to "slide-vertical", "digits" to "walls", "empty_below" to true, "on_other_monitor" to "focus-monitor"),
        // (Half the gap around each window: a gap between two, and with the edge the columns' own half.)
        "view" to mapOf("padding" to 8.0, "corner_radius" to 0.0, "fade" to true),
        "corner_radius" to 0,
        "focus" to mapOf("enabled" to true, "width" to 4.0, "distance" to 4.0, "color" to "#7fc8ff", "urgent_color" to "#9b0000", "animate_on_change" to false),
        "animations" to mapOf(
            "preset" to "newm",
            "curves" to mapOf("ease-out-expo" to mapOf("bezier" to listOf(0.16, 1.0, 0.3, 1.0)), "ease-out-quad" to mapOf("bezier" to listOf(0.25, 0.46, 0.45, 0.94))),
            "walls" to mapOf("curve" to spring(1.0, 1000.0)),
            "camera" to mapOf("curve" to spring(1.0, 800.0)),
            "windowsMove" to mapOf("curve" to spring(1.0, 800.0)),
            "fullscreen" to mapOf("curve" to spring(1.0, 800.0)),
            "overview" to mapOf("curve" to spring(1.0, 800.0)),
            "windowsIn" to mapOf("millis" to 150, "curve" to "ease-out-expo"),
            "windowsOut" to mapOf("millis" to 150, "curve" to "ease-out-quad"),
        ),
    )

    /** niri's keys: the combination, the action and what it takes. */
    val KEYS: List<Triple<String, String, List<String>>> = buildList {
        fun k(keys: String, action: String, vararg args: String) = add(Triple(keys, action, args.toList()))
        k("Super+Shift+Slash", "key-help")
        k("Super+T", "terminal")
        k("Super+D", "launcher")
        k("Super+Alt+L", "lock")
        k("Super+O", "overview")
        k("Super+Q", "close-window")
        k("Alt+F4", "close-window")
        for ((dir, a, b) in listOf(Triple("Left", "H", "left"), Triple("Right", "L", "right"))) {
            k("Super+$dir", "focus-column-$b"); k("Super+$a", "focus-column-$b")
            k("Super+Ctrl+$dir", "move-column-$b"); k("Super+Ctrl+$a", "move-column-$b")
            k("Super+Shift+$dir", "focus-monitor-$b"); k("Super+Shift+$a", "focus-monitor-$b")
            k("Super+Shift+Ctrl+$dir", "window-to-monitor-$b"); k("Super+Shift+Ctrl+$a", "window-to-monitor-$b")
        }
        for ((dir, a, b) in listOf(Triple("Up", "K", "up"), Triple("Down", "J", "down"))) {
            k("Super+$dir", "focus-window-$b"); k("Super+$a", "focus-window-$b")
            k("Super+Ctrl+$dir", "move-window-in-column-$b"); k("Super+Ctrl+$a", "move-window-in-column-$b")
            k("Super+Shift+$dir", "focus-monitor-$b"); k("Super+Shift+$a", "focus-monitor-$b")
            k("Super+Shift+Ctrl+$dir", "window-to-monitor-$b"); k("Super+Shift+Ctrl+$a", "window-to-monitor-$b")
        }
        k("Super+Home", "focus-column-first"); k("Super+End", "focus-column-last")
        k("Super+Ctrl+Home", "move-column-to-first"); k("Super+Ctrl+End", "move-column-to-last")
        for ((a, b, dir) in listOf(Triple("PageDown", "U", "down"), Triple("PageUp", "I", "up"))) {
            val w = if (dir == "down") "next-wall" else "previous-wall"
            k("Super+$a", w); k("Super+$b", w)
            k("Super+Ctrl+$a", "column-to-wall-$dir"); k("Super+Ctrl+$b", "column-to-wall-$dir")
            k("Super+Shift+$a", "move-wall-$dir"); k("Super+Shift+$b", "move-wall-$dir")
        }
        for (n in 1..9) {
            k("Super+$n", "go-to-digit", "$n")
            k("Super+Ctrl+$n", "window-to-digit", "$n")
        }
        k("Super+BracketLeft", "consume-or-expel-left"); k("Super+BracketRight", "consume-or-expel-right")
        k("Super+Comma", "consume-into-column"); k("Super+Period", "expel-from-column")
        k("Super+R", "next-column-width"); k("Super+Shift+R", "previous-column-width")
        k("Super+Ctrl+Shift+R", "next-window-height"); k("Super+Ctrl+R", "reset-window-height")
        k("Super+F", "maximize-column"); k("Super+Shift+F", "fullscreen"); k("Super+M", "fit-window")
        k("Super+Ctrl+F", "expand-column")
        k("Super+C", "center-column"); k("Super+Ctrl+C", "center-visible-columns")
        k("Super+Minus", "column-width", "-10%"); k("Super+Equal", "column-width", "+10%")
        k("Super+Shift+Minus", "window-height", "-10%"); k("Super+Shift+Equal", "window-height", "+10%")
        k("Super+V", "float")
        k("Print", "screenshot"); k("Ctrl+Print", "screenshot-screen"); k("Alt+Print", "screenshot-window")
        k("Super+Shift+E", "logout"); k("Ctrl+Alt+Delete", "logout")
        k("BrightnessUp", "caulis", "brightness +5"); k("BrightnessDown", "caulis", "brightness -5")
        k("VolumeUp", "caulis", "volume +5"); k("VolumeDown", "caulis", "volume -5"); k("Mute", "caulis", "volume mute")
    }

    /** [settings] with `preset = "niri"` underneath, the keys of the configuration over niri's. */
    fun underlay(settings: Map<String, Any?>): Map<String, Any?> {
        val preset = settings["preset"] as? String ?: return settings
        if (preset != "niri") {
            if (preset != "newm") log.warn("preset = \"$preset\" is none of newm, niri: as newm")
            return settings
        }
        log.info { "Preset: niri" }
        // What config.kdl says lies between niri's defaults and this configuration.
        val imported = (settings["niri"] as? Map<*, *>)?.get("config_kdl")?.let { NiriImport.settingsOfFile(it.toString()) } ?: emptyMap()
        val out = LinkedHashMap(merged(merged(SETTINGS, imported), settings))
        val keys = (imported["niri_keys"] as? List<*>)?.filterIsInstance<Triple<String, String, List<String>>>()?.takeIf { it.isNotEmpty() } ?: KEYS
        @Suppress("UNCHECKED_CAST")
        val own = settings["key_bindings"] as? (Layout) -> List<Pair<String, () -> Unit>>
        val bound = keys.mapNotNull { (combo, action, args) -> KeyActions.byName(action)?.let { a -> Triple(KeyNotation.toNewm(combo), a, args) } }
        out["key_bindings"] = { layout: Layout ->
            val mine = own?.invoke(layout).orEmpty()
            val taken = mine.map { it.first }.toSet()
            bound.filter { it.first !in taken }.map { (combo, a, args) -> combo to { a.run(layout, args) } } + mine
        }
        out["key_help"] = bound.map { (combo, a, _) -> combo to a.description } + ((settings["key_help"] as? List<*>).orEmpty())
        out["key_actions"] = bound.associate { (combo, a, _) -> combo to a.name } + ((settings["key_actions"] as? Map<*, *>)?.entries?.associate { it.key.toString() to it.value.toString() }.orEmpty())
        return out
    }

    @Suppress("UNCHECKED_CAST")
    internal fun merged(under: Map<String, Any?>, over: Map<String, Any?>): Map<String, Any?> {
        val out = LinkedHashMap(under)
        for ((k, v) in over) {
            val below = out[k]
            out[k] = if (v is Map<*, *> && below is Map<*, *>) merged(below as Map<String, Any?>, v as Map<String, Any?>) else v
        }
        return out
    }
}
