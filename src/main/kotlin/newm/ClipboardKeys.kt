package newm

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import dev.caulis.log.Logger
import newm.ui.kit.*

// The clipboard's keys: sending a paste as keys, and which layout they go by.

private val log = Logger("clipboard")

/** The evdev codes of a combination in newm's notation ("C-S-v": Ctrl, Shift, V), modifiers first; null if a key is not known. */
internal fun evdevCodes(combo: String): List<Int>? {
    val parts = combo.trim().split('-')
    val mods = parts.dropLast(1).map { EVDEV_MODIFIERS[it] ?: return null }
    var name = parts.last()
    val shift = name.length == 1 && name[0].isUpperCase()
    name = name.lowercase()
    val key = when {
        name.length == 1 && name[0] in EVDEV_LETTERS -> 16 + EVDEV_LETTERS.indexOf(name[0])
        name.length == 1 && name[0] in EVDEV_LETTERS2 -> 30 + EVDEV_LETTERS2.indexOf(name[0])
        name.length == 1 && name[0] in EVDEV_LETTERS3 -> 44 + EVDEV_LETTERS3.indexOf(name[0])
        name == "insert" -> 110
        name == "return" -> 28
        else -> return null
    }
    return (mods + (if (shift && 42 !in mods) listOf(42) else emptyList()) + key)
}

/**
 * Presses and lets go [combo] (newm's notation: "C-S-v") as a keyboard would, by the keys' codes.
 * With [onLatinLayout], while the layout in use is of another script (Russian, Greek) the keys go
 * in the first Latin layout ("us" of "us,ru"), and the layout in use comes back right after:
 * programs that match their shortcuts in the layout in use only (Alacritty) paste then too. The
 * letter is the key that types it in that layout (on Dvorak V is not where a US keyboard has it).
 * False if [combo] cannot be sent.
 */
internal fun sendKeys(caulis: dev.caulis.wm.Caulis, combo: String, onLatinLayout: Boolean): Boolean {
    val codes = evdevCodes(combo)?.toMutableList() ?: return false
    val now = caulis.keyboardLayoutNow
    val layout = if (onLatinLayout) latinLayout(caulis, now) else now
    val letter = combo.trim().substringAfterLast('-').lowercase().singleOrNull()?.takeIf { it in 'a'..'z' }
    if (letter != null) keyTyping(caulis, letter, layout)?.let { codes[codes.size - 1] = it }
    if (layout != now) {
        log.trace { "The paste keys go in layout $layout (layout $now is not Latin)" }
        caulis.switchKeyboardLayout(layout)
    }
    try {
        codes.forEach { caulis.simulateKey(it, true) }
        codes.reversed().forEach { caulis.simulateKey(it, false) }
    } finally {
        if (layout != now) caulis.switchKeyboardLayout(now)
    }
    return true
}

// The layout in use if its letter keys type Latin letters, else the first one whose do (us of
// "us,ru"); none: the one in use.
internal fun latinLayout(caulis: dev.caulis.wm.Caulis, now: Int): Int {
    fun latin(layout: Int) = caulis.keyText(KEY_A, false, layout)?.singleOrNull()?.let { it in 'a'..'z' } == true
    if (latin(now)) return now
    return caulis.keyboardLayoutNames.indices.firstOrNull(::latin) ?: now
}

// The key that types [letter] in [layout]: its place on a US keyboard if it does there.
internal fun keyTyping(caulis: dev.caulis.wm.Caulis, letter: Char, layout: Int): Int? {
    val usual = evdevCodes(letter.toString())?.singleOrNull()
    if (usual != null && caulis.keyText(usual, false, layout) == letter.toString()) return usual
    return (1..0xff).firstOrNull { caulis.keyText(it, false, layout) == letter.toString() } ?: usual
}
