package newm

import dev.caulis.core.input.KeyBindings

// config.kts: the mouse's bindings and the radial menu (see NewmDsl.kt), and the same from config.json and config.lua.

// What a binding keeps so far (several ways to use one button add up).
@Suppress("UNCHECKED_CAST")
private fun MouseSection.spec(combination: String): MutableMap<String, Any?> {
    // (Read now: a name not known says so on the screen, with the combination.)
    KeyBindings.parse(combination)
    val all = nested("bindings")
    return (all[combination] as? MutableMap<String, Any?>) ?: LinkedHashMap<String, Any?>().also { all[combination] = it }
}

private fun named(where: String, action: String, args: Array<out String>): Pair<(Layout) -> Unit, String> {
    val named = KeyActions.byName(action) ?: throw IllegalArgumentException("$where: there is no action \"$action\" (there are: ${KeyActions.names()})")
    val list = args.toList()
    return { l: Layout -> named.run(l, list) } to named.description
}

private fun MutableMap<String, Any?>.options(pass: Boolean?, cooldownMillis: Long?, description: String?) {
    pass?.let { this["pass"] = it }
    cooldownMillis?.let { this["cooldown_ms"] = it }
    description?.let { this["description"] = it }
}

/**
 * A mouse button or wheel and an action by name: `bind("Super+WheelLeft", "previous-screen")`,
 * `bind("Super+ThumbBack", "launch", "foot")`, any button: `bind("Alt+BTN_TASK", ...)`,
 * `bind("mouse:0x115", ...)`. With [pass] the program under the pointer gets the press as well (false: only newm).
 */
fun MouseSection.bind(combination: String, action: String, vararg args: String, pass: Boolean? = null, cooldownMillis: Long? = null, description: String? = null) {
    val (run, words) = named("bind(\"$combination\")", action, args)
    spec(combination).apply { this["press"] = run; options(pass, cooldownMillis, description ?: words) }
}

/** The same with code of your own. */
fun MouseSection.on(combination: String, description: String? = null, pass: Boolean? = null, cooldownMillis: Long? = null, action: Layout.() -> Unit) {
    spec(combination).apply { this["press"] = { l: Layout -> l.action() }; options(pass, cooldownMillis, description) }
}

/** A press and release with no movement in between: `click("WheelClick", "overview")`. */
fun MouseSection.click(combination: String, action: String, vararg args: String, pass: Boolean? = null, description: String? = null) {
    val (run, words) = named("click(\"$combination\")", action, args)
    spec(combination).apply { this["click"] = run; options(pass, null, description ?: words) }
}

/** Runs when the button stays down [millis]: `longPress("WheelClick", "launcher")`. */
fun MouseSection.longPress(combination: String, action: String, vararg args: String, millis: Long = 500, pass: Boolean? = null, description: String? = null) {
    val (run, words) = named("longPress(\"$combination\")", action, args)
    spec(combination).apply { this["long_press"] = run; this["long_press_ms"] = millis; options(pass, null, description ?: words) }
}

/** Runs when the button is let go. */
fun MouseSection.release(combination: String, action: String, vararg args: String, pass: Boolean? = null, description: String? = null) {
    val (run, words) = named("release(\"$combination\")", action, args)
    spec(combination).apply { this["release"] = run; options(pass, null, description ?: words) }
}

/**
 * A button held and moved, as a kind of binding of its own:
 * `gesture("MouseTask") { left("previous-screen"); right("next-screen"); click("overview") }`.
 */
fun MouseSection.gesture(combination: String, configure: MouseGesture.() -> Unit) {
    spec(combination).let { MouseGesture(it, combination).configure() }
}

/** A mouse { }'s binding is no more (one of newm's usual ones, too). */
fun MouseSection.unbind(combination: String) {
    KeyBindings.parse(combination)
    nested("bindings")[combination] = null
}

/** What the ways of a button held and moved do. */
class MouseGesture internal constructor(private val spec: MutableMap<String, Any?>, private val combination: String) {
    private fun way(key: String, action: String, args: Array<out String>) {
        spec[key] = named("gesture(\"$combination\").$key", action, args).first
    }

    fun left(action: String, vararg args: String) = way("left", action, args)
    fun right(action: String, vararg args: String) = way("right", action, args)
    fun up(action: String, vararg args: String) = way("up", action, args)
    fun down(action: String, vararg args: String) = way("down", action, args)

    /** The button pressed and let go without going anywhere. */
    fun click(action: String, vararg args: String) = way("click", action, args)

    /** How far (units) it goes before a way counts (40). */
    var threshold: Double?
        get() = spec["threshold"] as Double?
        set(value) { spec["threshold"] = value }

    /** The action again after each so many further units (0: once per hold). */
    var repeatEvery: Double?
        get() = spec["repeat_every"] as Double?
        set(value) { spec["repeat_every"] = value }

    /** The pointer stays where it is while the button is held (true). */
    var freezePointer: Boolean?
        get() = spec["freeze_pointer"] as Boolean?
        set(value) { spec["freeze_pointer"] = value }

    /** The program under the pointer gets the press as well (false). */
    var pass: Boolean?
        get() = spec["pass"] as Boolean?
        set(value) { spec["pass"] = value }
}

/** radial { }: the menu in a circle at the pointer (the action "radial-menu"). */
class RadialSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** How far (units) the middle reaches, where nothing is chosen (24). */
    var deadZone by setting<Double>("dead_zone")

    /** The circle's size (units from its middle to its edge; 130). */
    var radius by setting<Double>("radius")

    /** Milliseconds before it is drawn: a quick flick chooses without showing anything (90; 0: at once). */
    var showDelayMillis by setting<Long>("show_delay_ms")

    /** Let go in the middle, it stays open for a click or the wheel (true; false: it closes). */
    var stayOpen by setting<Boolean>("stay_open")

    /** Seconds it is kept ready after closing, then its memory is let go (60). */
    var keepSeconds by setting<Int>("keep_seconds")

    /** An item, its action by name: `item("Terminal", "terminal", icon = "terminal")`; the first is on top, then clockwise. No items of yours: the usual eight. */
    fun item(label: String, action: String, vararg args: String, icon: String? = null) {
        items("items") += radialItemSpec(label, icon, named("radial item \"$label\"", action, args).first)
    }

    /** An item with code of your own. */
    fun item(label: String, icon: String? = null, action: Layout.() -> Unit) {
        items("items") += radialItemSpec(label, icon, { l: Layout -> l.action() })
    }

    /** Other items while a window of [appId] has the focus. */
    fun forApp(appId: String, configure: RadialSection.() -> Unit) {
        RadialSection(nested("apps", appId)).configure()
    }

    @Suppress("UNCHECKED_CAST")
    private fun items(key: String): MutableList<Map<String, Any?>> =
        (values[key] as? MutableList<Map<String, Any?>>) ?: ArrayList<Map<String, Any?>>().also { values[key] = it }
}

private fun radialItemSpec(label: String, icon: String?, run: (Layout) -> Unit): Map<String, Any?> = mapOf("label" to label, "icon" to icon, "run" to run)

/** mouse { } of config.json / config.lua: the bindings' actions made runnable, the rest as it is. */
internal fun mouseData(given: Map<*, *>, caulis: dev.caulis.wm.Caulis, name: String, problems: MutableList<String>): Map<String, Any?> {
    val out = LinkedHashMap<String, Any?>()
    for ((k, v) in given) {
        val key = k.toString()
        if (key != "bindings") {
            if (key !in MOUSE_KEYS) problems += "$name: mouse.$key: there is no such setting (there are: ${MOUSE_KEYS.joinToString()})"
            out[key] = v
            continue
        }
        val table = v as? Map<*, *> ?: run {
            problems += "$name: mouse.bindings is a table of combination = action"
            continue
        }
        val bindings = LinkedHashMap<String, Any?>()
        for ((combo, spec) in table) {
            val combination = combo.toString()
            val where = "$name: mouse.bindings[\"$combination\"]"
            try {
                KeyBindings.parse(combination)
            } catch (e: IllegalArgumentException) {
                problems += "$where: ${e.message}"
                continue
            }
            bindings[combination] = when (spec) {
                null, false -> null
                is Map<*, *> -> spec.entries.associate { (kk, vv) ->
                    val part = kk.toString()
                    if (part !in MOUSE_BINDING_KEYS) problems += "$where.$part: there is no such setting (there are: ${MOUSE_BINDING_KEYS.joinToString()})"
                    part to (if (part in MOUSE_BINDING_ACTIONS || part == "action") DataConfig.actionOf(vv, caulis, "$where.$part", problems) else vv)
                }
                else -> DataConfig.actionOf(spec, caulis, where, problems)?.let { mapOf("press" to it) }
            }
        }
        out[key] = bindings
    }
    return out
}

private val MOUSE_KEYS = listOf("super_move", "move_button", "resize_button", "bar_wheel_lines", "defaults", "bindings")
private val RADIAL_KEYS = listOf("dead_zone", "radius", "show_delay_ms", "stay_open", "keep_seconds", "items", "apps")

/** radial { } of config.json / config.lua: its items' actions made runnable. */
internal fun radialData(given: Map<*, *>, caulis: dev.caulis.wm.Caulis, name: String, problems: MutableList<String>): Map<String, Any?> {
    fun items(value: Any?, where: String): List<Map<String, Any?>> = (value as? List<*> ?: emptyList<Any?>().also { problems += "$where is a list of { label, action, icon }" }).mapNotNull { item ->
        val m = item as? Map<*, *>
        val label = m?.get("label")?.toString()
        val run = m?.let { DataConfig.actionOf(it["action"], caulis, "$where.$label", problems) }
        if (m == null || label == null) problems += "$where: an item is { label, action, icon }"
        if (label != null && run != null) radialItemSpec(label, m["icon"]?.toString(), run) else null
    }
    val out = LinkedHashMap<String, Any?>()
    for ((k, v) in given) {
        when (val key = k.toString()) {
            "items" -> out[key] = items(v, "$name: radial.items")
            "apps" -> out[key] = (v as? Map<*, *>)?.entries?.associate { (app, its) -> app.toString() to mapOf("items" to items(its, "$name: radial.apps.$app")) }
            else -> {
                if (key !in RADIAL_KEYS) problems += "$name: radial.$key: there is no such setting (there are: ${RADIAL_KEYS.joinToString()})"
                out[key] = v
            }
        }
    }
    return out
}
