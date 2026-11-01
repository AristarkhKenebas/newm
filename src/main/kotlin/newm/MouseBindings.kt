package newm

import dev.caulis.core.input.KeyBindings
import dev.caulis.core.input.PointerBindings
import dev.caulis.log.Logger

private val log = Logger("mouse")

// mouse { bindings }: combination → what it does (see MouseSection's functions, or the guide's Mouse page).
private val confMouseBindings = configuredValue<Map<String, Any?>>("mouse.bindings", emptyMap())
// mouse { defaults = false }: none of newm's usual mouse bindings (the side wheel and the thumb buttons with Super).
private val confMouseDefaults = configuredValue("mouse.defaults", true)

/** The keys a binding of mouse { bindings } can have: each a way of it being used, and how it behaves. */
internal val MOUSE_BINDING_ACTIONS = listOf("press", "release", "click", "long_press", "left", "right", "up", "down")
internal val MOUSE_BINDING_KEYS = MOUSE_BINDING_ACTIONS + listOf("action", "pass", "while_locked", "cooldown_ms", "long_press_ms", "threshold", "repeat_every", "freeze_pointer", "description")

/**
 * newm's usual mouse bindings, under what the configuration says. Alone the side wheel and the
 * thumb buttons stay the programs' (they scroll, they go back and forward); with Super they move
 * along the screens. All can be changed or taken away: mouse { unbind(...) }, mouse { defaults = false }.
 */
internal val MOUSE_DEFAULTS: Map<String, Map<String, Any?>> = run {
    fun a(name: String, cooldown: Long = 0): Map<String, Any?> = buildMap {
        val action = KeyActions.byName(name)!!
        put("press", { l: Layout -> action.run(l, emptyList()) })
        put("description", action.description)
        if (cooldown > 0) put("cooldown_ms", cooldown)
    }
    // (150 ms between steps: a free-spinning wheel does not race through every screen.)
    linkedMapOf(
        "Super+WheelUp" to a("previous-screen", 150),
        "Super+WheelDown" to a("next-screen", 150),
        "Super+Shift+WheelUp" to a("window-to-previous-screen", 150),
        "Super+Shift+WheelDown" to a("window-to-next-screen", 150),
        "Super+Ctrl+WheelUp" to a("zoom-in", 150),
        "Super+Ctrl+WheelDown" to a("zoom-out", 150),
        "Super+WheelClick" to a("maximize-window"),
        "Super+WheelLeft" to a("previous-screen", 150),
        "Super+WheelRight" to a("next-screen", 150),
        "Super+Shift+WheelLeft" to a("window-to-previous-screen", 150),
        "Super+Shift+WheelRight" to a("window-to-next-screen", 150),
        "Super+Ctrl+WheelLeft" to a("window-narrower", 80),
        "Super+Ctrl+WheelRight" to a("window-wider", 80),
        "Super+ThumbBack" to a("previous-wall"),
        "Super+ThumbForward" to a("next-wall"),
    )
}

/**
 * The mouse in newm: the bindings of mouse { }, fed from the layout's input before the gestures,
 * so a binding wins over them. Runs on the compositor's thread.
 */
internal class MouseBindings(private val layout: Layout) {
    val bindings = PointerBindings()

    /** The debug tool's listener (`newm cmd input watch`), while it is on. */
    var watch: InputWatch? = null
        get() {
            // (Its command gone, it ends by itself.)
            if (field?.abandoned == true) field = null
            return field
        }

    /** The button whose press runs an action just now (a menu opened by it follows that button). */
    var pressing: Int? = null
        private set

    /** The radial menu (nothing of it exists until it is first opened). */
    var radial: RadialMenu? = null
        private set

    fun radialMenu(): RadialMenu = radial ?: RadialMenu(layout).also { radial = it }

    // Buttons whose press a menu took: their release is not for anyone.
    private val eaten = HashSet<Int>()

    /** Binds what the configuration says now. */
    fun apply() {
        bindings.clear()
        bindings.schedule = { millis, task -> layout.caulis.after(millis) { task() } }
        bindings.onFailure = { e -> log.error("A mouse binding failed", e) }
        val given = confMouseBindings()
        val all = LinkedHashMap<String, Any?>()
        if (confMouseDefaults()) all.putAll(MOUSE_DEFAULTS)
        all.putAll(given)
        var count = 0
        for ((combination, spec) in all) {
            try {
                if (spec == null || spec == false) continue
                @Suppress("UNCHECKED_CAST")
                bind(combination, spec as Map<String, Any?>)
                count++
            } catch (e: IllegalArgumentException) {
                log.warn("mouse: ${e.message}")
            }
        }
        // (An unbound default stays unbound: "Win+WheelLeft" and "Super+WheelLeft" are one.)
        for ((combination, spec) in given) if (spec == null || spec == false) runCatching { bindings.unbind(combination) }.onFailure { log.warn("mouse: \"$combination\" cannot be unbound: ${it.message}") }
        log.info { "$count mouse bindings" }
    }

    @Suppress("UNCHECKED_CAST")
    private fun bind(combination: String, spec: Map<String, Any?>) {
        fun act(key: String): (() -> Unit)? = (spec[key] as? (Layout) -> Unit)?.let { run -> { run(layout) } }
        val options = PointerBindings.Options(
            pass = spec["pass"] == true,
            whileLocked = spec["while_locked"] == true,
            cooldownMillis = (spec["cooldown_ms"] as? Number)?.toLong()?.coerceAtLeast(0) ?: 0,
            description = spec["description"] as? String,
        )
        (act("press") ?: act("action"))?.let { bindings.press(combination, options, it) }
        act("release")?.let { bindings.release(combination, options, it) }
        act("click")?.let { bindings.click(combination, options, it) }
        act("long_press")?.let { bindings.longPress(combination, (spec["long_press_ms"] as? Number)?.toLong() ?: 500, options, it) }
        val ways = PointerBindings.Direction.entries.mapNotNull { d -> act(d.name.lowercase())?.let { d to it } }.toMap()
        if (ways.isNotEmpty()) {
            val usual = PointerBindings.GestureOptions()
            bindings.gesture(combination, ways, PointerBindings.GestureOptions(
                threshold = (spec["threshold"] as? Number)?.toDouble() ?: usual.threshold,
                repeatEvery = (spec["repeat_every"] as? Number)?.toDouble() ?: usual.repeatEvery,
                freezePointer = spec["freeze_pointer"] as? Boolean ?: usual.freezePointer,
            ), options)
        }
    }

    private fun held(): Set<KeyBindings.Modifier> = modifierSet(layout.modifiers)

    /** A button, before everything else that takes one; true: nobody else hears of it. */
    fun button(button: Int, pressed: Boolean): Boolean {
        val locked = layout.isLocked()
        radial?.takeIf { it.isOpen }?.let { menu ->
            val taken = menu.onButton(button, pressed)
            if (pressed && taken) eaten += button
            if (!pressed) {
                bindings.button(button, false, held())
                eaten -= button
                return true
            }
            if (taken) return true
        }
        if (!pressed && eaten.remove(button)) return true
        // (An overlay at work has the buttons; a press it should not see is the release's business.)
        if (pressed && layout.overlay != null) return report(button, pressed, false)
        pressing = if (pressed) button else null
        val taken = try {
            bindings.button(button, pressed, held(), locked = locked)
        } finally {
            pressing = null
        }
        if (pressed && taken) layout.keyProcessor.onOtherAction()
        return report(button, pressed, taken)
    }

    private fun report(button: Int, pressed: Boolean, taken: Boolean): Boolean {
        if (!layout.isLocked()) watch?.button(button, pressed, layout.modifiers, taken)
        return taken
    }

    /** The wheel; [steps] of a notch (negative: up or left), 0 for a touchpad's scroll. */
    fun scroll(vertical: Boolean, steps: Double): Boolean {
        if (layout.isLocked()) return false
        // (Scrolling with Super held is no tap of Super.)
        if (layout.modifiers != 0) layout.keyProcessor.onOtherAction()
        radial?.takeIf { it.isOpen }?.let { return it.onScroll(steps) }
        if (layout.overlay != null) return false
        val taken = bindings.scroll(vertical, Math.round(steps * 120).toInt(), held())
        if (steps != 0.0) watch?.wheel(vertical, steps, layout.modifiers, taken)
        return taken
    }

    /** The pointer moved; true: the movement is taken (it stays). */
    fun motion(dx: Double, dy: Double): Boolean {
        radial?.takeIf { it.isOpen }?.let { return it.onMotion(dx, dy) }
        return bindings.motion(dx, dy)
    }

    /** Everything held and open ends (the lock came, an overlay started). */
    fun cancel() {
        radial?.close()
    }

    /** What is bound, in words, for the keys' help. */
    fun described(): List<Pair<String, String>> = bindings.described()
}

/** The bits of [mods] (Mod) as Caulis's modifiers. */
internal fun modifierSet(mods: Int): Set<KeyBindings.Modifier> = buildSet {
    if (mods and Mod.SHIFT != 0) add(KeyBindings.Modifier.SHIFT)
    if (mods and Mod.CTRL != 0) add(KeyBindings.Modifier.CTRL)
    if (mods and Mod.ALT != 0) add(KeyBindings.Modifier.ALT)
    if (mods and Mod.LOGO != 0) add(KeyBindings.Modifier.SUPER)
}

/** The bits of [mods] in words: "Super+Shift+" ("" for none). */
internal fun modifierWords(mods: Int): String = buildString {
    if (mods and Mod.LOGO != 0) append("Super+")
    if (mods and Mod.CTRL != 0) append("Ctrl+")
    if (mods and Mod.ALT != 0) append("Alt+")
    if (mods and Mod.SHIFT != 0) append("Shift+")
}
