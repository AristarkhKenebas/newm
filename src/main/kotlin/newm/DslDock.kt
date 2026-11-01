package newm

// config.kts: the Dock (see Dock.kt), and in config.json / config.lua the same names in snake_case.

/** A text of the configuration in the system's language: `text { tr("Programs") }` (words newm knows; others as they are). */
fun tr(english: String): String = newm.bar.tr(english)

/** dock { }: a row of programs with icons at an edge of the screen; windows tile in what is left. */
class DockSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** The Dock at all (false: nothing of it exists). */
    var enabled by setting<Boolean>("enabled")

    /** Which edge: "bottom", "left" or "right". */
    var position by setting<String>("position")

    /** The icons' size (48), and made smaller by itself when they do not fit the screen. */
    var iconSize by setting<Int>("icon_size")

    /** How much bigger the icon under the pointer gets (1.5; 1.0: not at all), and over how many icons each way it fades (2.5). */
    var magnification by setting<Double>("magnification")
    var magnifyRange by setting<Double>("magnify_range")

    /** Between the icons (6), around them (7), between the Dock and the screen's edge (6); its corners (18). */
    var spacing by setting<Int>("spacing")
    var padding by setting<Int>("padding")
    var margin by setting<Int>("margin")
    var cornerRadius by setting<Int>("corner_radius")

    /** The programs always shown, by their app id or .desktop name, in this order: `listOf("foot", "firefox")`. */
    var pinned by setting<List<Any>>("pinned")

    /** The programs running that are not pinned come after those (true). */
    var showRunning by setting<Boolean>("show_running")

    /** Which windows count: "all" (of every wall) or "wall" (of the walls on a monitor now). */
    var scope by setting<String>("scope")

    /** How a running program shows: "dot", "dots" (one for each window, up to three), "line", "none". */
    var indicator by setting<String>("indicator")

    /** An icon bounces while its program starts (true), for at most so many seconds (5), so high (14). */
    var bounce by setting<Boolean>("bounce")
    var bounceSeconds by setting<Int>("bounce_seconds")
    var bounceHeight by setting<Int>("bounce_height")

    /** Out of sight until the pointer reaches the screen's edge (false): windows then use the whole screen. */
    var autoHide by setting<Boolean>("auto_hide")

    /** How long it stays after the pointer left (500 ms), how thick the edge that brings it back is (2). */
    var hideDelayMs by setting<Int>("hide_delay_ms")
    var edge by setting<Int>("edge")

    /** Windows keep out of its room (true; false: it floats above them). */
    var keepRoom by setting<Boolean>("keep_room")

    /** Which monitors: all (empty), or by name; "all" or "primary" (primaryOutput, else the first). */
    var outputs by setting<List<String>>("outputs")
    var showOn by setting<String>("show_on")
    var primaryOutput by setting<String>("primary_output")

    /** A program's name over its icon under the pointer (true). */
    var labels by setting<Boolean>("labels")

    /** Colours: "auto", "light", "dark"; the shelf, the words, the marks ("#RRGGBBAA"; unset: from the colours). */
    var theme by setting<String>("theme")
    var shelfColor by setting<String>("shelf_color")
    var textColor by setting<String>("text_color")
    var accentColor by setting<String>("accent_color")

    /**
     * What the buttons do on an icon: "focus-or-launch" (the window, the next window, or start it),
     * "new-window", "close", "menu" (its windows and more), "none". Usual: left, middle, right.
     */
    var click by setting<String>("click")
    var middleClick by setting<String>("middle_click")
    var rightClick by setting<String>("right_click")

    private fun added(): MutableList<Any> {
        @Suppress("UNCHECKED_CAST")
        val now = values["pinned"] as? List<Any>
        return (now as? MutableList<Any>) ?: ArrayList(now.orEmpty()).also { values["pinned"] = it }
    }

    /** A program with words, an icon or a command of its own: `pin("nvim", name = "Notes", command = "foot nvim")`. */
    fun pin(app: String, name: String? = null, icon: String? = null, command: String? = null) {
        added() += linkedMapOf("app" to app, "name" to name, "icon" to icon, "command" to command).filterValues { it != null }
    }

    /** Not a program, something to do: `item("Walls", icon = "grid_view") { toggleOverview() }`. */
    fun item(name: String, icon: String? = null, action: Layout.() -> Unit) {
        added() += linkedMapOf("name" to name, "icon" to icon, "action" to { l: Layout -> l.action() }).filterValues { it != null }
    }
}
