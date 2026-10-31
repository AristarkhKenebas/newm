package newm

import dev.caulis.core.input.KeyBindings
import dev.caulis.core.input.PointerBindings
import dev.caulis.log.Logger

private val log = Logger("mouse")

/**
 * `newm cmd input watch`: says what the mouse sends, to see which button is which (and whether a
 * button sends anything at all). Lines wait here until the command asks for them; none goes to the
 * log. Of the keyboard only the special keys are named (a laptop's, media keys, F13 and above: what
 * a mouse's software can be told to send); a typing key is only said to have been pressed, and
 * nothing is heard at all while the screen is locked.
 */
internal class InputWatch {
    private val lines = ArrayDeque<String>()

    // When it was last asked (a command gone away: the watch ends by itself).
    var askedAt = System.nanoTime()
        private set

    private fun add(line: String) {
        if (lines.size >= MAX_LINES) lines.removeFirst()
        lines.addLast(line)
    }

    fun button(code: Int, pressed: Boolean, mods: Int, taken: Boolean) {
        if (pressed) add("${modifierWords(mods)}${PointerBindings.describe(code)}: pressed, ${if (taken) "taken by a binding" else "not bound here"}")
        else add("${PointerBindings.describe(code)}: let go")
    }

    fun wheel(vertical: Boolean, steps: Double, mods: Int, taken: Boolean) {
        val name = when {
            vertical -> if (steps < 0) "WheelUp" else "WheelDown"
            else -> if (steps < 0) "WheelLeft" else "WheelRight"
        }
        add("${modifierWords(mods)}$name: ${String.format(java.util.Locale.ROOT, "%.2f", Math.abs(steps))} of a step, ${if (taken) "taken by a binding" else "goes to the program"}")
    }

    fun key(code: Int, pressed: Boolean) {
        if (!pressed) return
        val special = code >= FIRST_NAMED_KEY && code !in 0x100..0x2ff
        add(if (special) "the key ${KeyBindings.nameOf(code) ?: "with code $code"}: pressed" else "a key of the keyboard: pressed (its name is not shown)")
    }

    /** What came since it last asked. */
    fun take(): List<String> {
        askedAt = System.nanoTime()
        return lines.toList().also { lines.clear() }
    }

    val abandoned: Boolean get() = System.nanoTime() - askedAt > ABANDONED_NANOS

    companion object {
        private const val MAX_LINES = 256
        private const val ABANDONED_NANOS = 5_000_000_000L

        // (Below this are the keys that type. From here: media keys, F13 to F24, XF86 ones.)
        private const val FIRST_NAMED_KEY = 113
    }
}

/** `newm cmd input watch`'s other end: "start", "poll" (the lines so far), "stop". */
internal fun Layout.inputCommand(arg: String?): String? {
    val word = arg?.trim().orEmpty()
    // (Not behind a lock: what is typed there is nobody's business.)
    if (isLocked()) {
        mouse.watch = null
        return "locked"
    }
    when (word) {
        "start", "watch" -> {
            if (mouse.watch == null) log.info { "input watch on" }
            mouse.watch = InputWatch()
            return "watching"
        }
        "poll" -> {
            val w = mouse.watch ?: InputWatch().also { mouse.watch = it }
            return w.take().joinToString("\n")
        }
        "stop" -> {
            if (mouse.watch != null) log.info { "input watch off" }
            mouse.watch = null
            return null
        }
    }
    return "input watch: says which mouse buttons are pressed (Ctrl+C ends it)"
}
