package newm

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.caulis.log.Logger
import dev.caulis.wm.Caulis
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path

private val log = Logger("lock")

// lock { layoutOnLock = "keep" }: "first" switches to the first keyboard layout (us of "us,ru")
// when the screen locks, and back to the one before after unlocking; "keep" leaves it (shown either way).
internal val confLayoutOnLock = configuredValue("panels.lock.layout_on_lock", "keep")
// lock { showPanels = false }: programs' panels (waybar, mako's pop-ups), menus and X11's
// unmanaged windows stay drawn while newm's own lock screen is up (true) — what they show may be
// private, so not by default (as newm's windows, which fade out).
internal val confShowPanels = configuredValue("panels.lock.show_panels", false)
// lock { revealButton = true }: an eye beside the password shows it while held.
internal val confRevealButton = configuredValue("panels.lock.reveal_button", true)
// lock { onScreenKeyboard = false }: a small keyboard on the lock screen (touch screens, a broken keyboard).
internal val confOnScreenKeyboard = configuredValue("panels.lock.on_screen_keyboard", false)
// lock { faillock = true }: pam_faillock's state is read, so a locked account shows a countdown instead of taking passwords.
internal val confFaillock = configuredValue("panels.lock.faillock", true)
// lock { faillockConf = "/etc/security/faillock.conf" }: where pam_faillock's settings are.
internal val confFaillockConf = configuredValue("panels.lock.faillock_conf", "/etc/security/faillock.conf")

/**
 * pam_faillock's state of a user: the wrong passwords it counts now, how many lock the account
 * ([deny]; 0: never), and until when it is locked (seconds since 1970; 0: not locked, -1: until
 * an administrator unlocks it).
 */
internal data class FaillockState(val failures: Int, val deny: Int, val lockedUntil: Long, val unlockTime: Long) {
    val locked: Boolean get() = lockedUntil != 0L

    /** Wrong passwords left before the account locks (null: it never does). */
    val triesLeft: Int? get() = if (deny > 0) (deny - failures).coerceAtLeast(0) else null
}

/** pam_faillock's records (its tally files, which the user may read) and settings (faillock.conf). */
internal object Faillock {
    /** faillock.conf's settings that matter here, with pam_faillock's defaults. */
    data class Conf(val dir: String = "/var/run/faillock", val deny: Int = 3, val failInterval: Long = 900, val unlockTime: Long = 600)

    // A record: char source[52], u16 reserved, u16 status, u64 time.
    private const val RECORD = 64
    private const val VALID = 0x1

    fun parseConf(text: String): Conf {
        var conf = Conf()
        for (raw in text.lines()) {
            val line = raw.substringBefore('#').trim()
            if ('=' !in line) continue
            val key = line.substringBefore('=').trim()
            val value = line.substringAfter('=').trim()
            conf = when (key) {
                "dir" -> conf.copy(dir = value)
                "deny" -> value.toIntOrNull()?.let { conf.copy(deny = it) } ?: conf
                "fail_interval" -> value.toLongOrNull()?.let { conf.copy(failInterval = it) } ?: conf
                "unlock_time" -> if (value == "never") conf.copy(unlockTime = 0) else value.toLongOrNull()?.let { conf.copy(unlockTime = it) } ?: conf
                else -> conf
            }
        }
        return conf
    }

    /** The state from a tally file's [bytes] at [now] (seconds since 1970), counted as pam_faillock counts. */
    fun state(bytes: ByteArray, conf: Conf, now: Long): FaillockState {
        val times = ArrayList<Long>()
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder())
        for (n in 0 until bytes.size / RECORD) {
            val status = buffer.getShort(n * RECORD + 54).toInt() and 0xffff
            if (status and VALID != 0) times += buffer.getLong(n * RECORD + 56)
        }
        val latest = times.maxOrNull() ?: return FaillockState(0, conf.deny, 0, conf.unlockTime)
        // (pam_faillock counts those close enough to the latest; for "tries left", to now.)
        val nearLatest = times.count { latest - it < conf.failInterval }
        val lockedUntil = when {
            conf.deny <= 0 || nearLatest < conf.deny -> 0L
            conf.unlockTime <= 0 -> -1L
            latest + conf.unlockTime >= now -> latest + conf.unlockTime
            else -> 0L
        }
        val recent = if (lockedUntil == 0L && conf.deny > 0 && nearLatest >= conf.deny) 0 else times.count { now - it < conf.failInterval }
        return FaillockState(recent, conf.deny, lockedUntil, conf.unlockTime)
    }

    /** [user]'s state now, or null (no pam_faillock here, or its files cannot be read). */
    fun read(user: String, confPath: String = confFaillockConf(), now: Long = System.currentTimeMillis() / 1000): FaillockState? = try {
        val conf = Path.of(confPath).takeIf { Files.isReadable(it) }?.let { parseConf(Files.readString(it)) } ?: Conf()
        val tally = Path.of(conf.dir, user)
        if (!Files.isReadable(tally)) null else state(Files.readAllBytes(tally), conf, now)
    } catch (e: Exception) {
        log.trace { "pam_faillock's state cannot be read: $e" }
        null
    }

    /** "1:54" for [seconds]. */
    fun countdown(seconds: Long): String = "%d:%02d".format(seconds.coerceAtLeast(0) / 60, seconds.coerceAtLeast(0) % 60)
}

/** The keyboard layout's short name now ("EN", "RU"; "" with one layout). */
internal fun lockLayoutLabel(caulis: Caulis): String {
    val names = caulis.keyboardLayoutNames
    if (names.size <= 1) return ""
    // (With the bar's labels: layoutNames = mapOf("ru" to "ЙЦ") reads the same on both.)
    return names.getOrNull(caulis.keyboardLayoutNow)?.let { layoutLabel(it, barLayoutNames()) }.orEmpty()
}

/** An eye: held, the password shows. */
@Composable
internal fun RevealEye(color: Color, onReveal: (Boolean) -> Unit) {
    androidx.compose.foundation.layout.Box(
        Modifier.size(28.dp).pointerInput(Unit) {
            detectTapGestures(onPress = {
                onReveal(true)
                try {
                    tryAwaitRelease()
                } finally {
                    onReveal(false)
                }
            })
        },
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) { newm.bar.GlyphIcon(newm.bar.Glyph.EYE, color, 22.dp) }
}

// The keys of the on-screen keyboard (evdev codes): digits, three rows of letters (with what
// the layout puts beside them: х ъ, ж э, б ю on the Russian one).
private val OSK_ROWS = listOf((2..11).toList(), (16..27).toList(), (30..40).toList(), (44..53).toList())

/**
 * A small keyboard for the lock screen (lock { onScreenKeyboard }): its keys type what the
 * keyboard layout in use types ([Caulis.keyText]); Shift for one character, Backspace, the layout
 * switch and Enter.
 */
@Composable
internal fun OnScreenKeyboard(caulis: Caulis, layoutLabel: String, text: Color, key: Color, onText: (String) -> Unit, onBackspace: () -> Unit, onEnter: () -> Unit, onLayout: () -> Unit) {
    var shift by remember { mutableStateOf(false) }
    val style = TextStyle(color = text, fontSize = 16.sp)

    @Composable
    fun Key(label: String, wide: Float = 1f, action: () -> Unit) {
        Box(
            Modifier.padding(2.dp).width((34 * wide).dp).height(38.dp).background(key, RoundedCornerShape(8.dp)).clickable { action() },
            contentAlignment = Alignment.Center,
        ) { BasicText(label, style = style) }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        for (row in OSK_ROWS) {
            Row(horizontalArrangement = Arrangement.Center) {
                for (code in row) {
                    val label = caulis.keyText(code, shift) ?: continue
                    Key(label) {
                        onText(label)
                        shift = false
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.Center) {
            Key("⇧", 1.6f) { shift = !shift }
            if (layoutLabel.isNotEmpty()) Key(layoutLabel, 1.6f) { onLayout() }
            Key(" ", 4f) { onText(" ") }
            Key("⌫", 1.6f) { onBackspace() }
            Key("⏎", 1.6f) { onEnter() }
        }
    }
}

/** A short line on the lock screen: dimmed, or in [color] when it matters (Caps Lock, a locked account). */
@Composable
internal fun LockNote(text: String, color: Color, bold: Boolean = false) {
    if (text.isEmpty()) return
    BasicText(text, Modifier.padding(top = 4.dp), style = TextStyle(color = color, fontSize = 14.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal))
}

// --- how the lock screen looks: all settings of lock { } (docs: "The lock screen")

// Only its parts over the wallpaper, no card; nothing of the windows, from the first moment.
internal val confLockTransparent = configuredValue("panels.lock.transparent", false)
// "card" (the usual), "plain", "left", "bottom", "minimal", "spread" (over the whole screen: see LockScreen).
internal val confLockPreset = configuredValue("panels.lock.preset", "")
// What is behind it: "auto" (transparent: the wallpaper; else as ever), "wallpaper", "color".
internal val confLockBackdrop = configuredValue("panels.lock.backdrop", "auto")
internal val confLockBackdropColor = configuredValue("panels.lock.backdrop_color", "")
internal val confLockBlur = configuredValue("panels.lock.blur", 0)
internal val confLockDim = configuredValue("panels.lock.dim", 0.0)
// "" : as the preset says.
internal val confLockAlign = configuredValue("panels.lock.align", "")
internal val confLockPosition = configuredValue("panels.lock.position", "")
// lock { preset = "spread" }: how far its parts keep from the screen's edges.
internal val confLockSpreadMargin = configuredValue("panels.lock.spread_margin", 72.0)
internal val confLockFont = configuredValue("panels.lock.font", "")
internal val confLockClockFont = configuredValue("panels.lock.clock_font", "")
internal val confLockClockSize = configuredValue("panels.lock.clock_size", 0.0)
internal val confLockClockWeight = configuredValue("panels.lock.clock_weight", "light")
internal val confLockDateFont = configuredValue("panels.lock.date_font", "")
internal val confLockDateSize = configuredValue("panels.lock.date_size", 18.0)
internal val confLockDateWeight = configuredValue("panels.lock.date_weight", "normal")
internal val confLockMessageFont = configuredValue("panels.lock.message_font", "")
internal val confLockMessageSize = configuredValue("panels.lock.message_size", 14.0)
internal val confLockMessageWeight = configuredValue("panels.lock.message_weight", "normal")
// "rounded", "pill", "square", "underline".
internal val confLockFieldShape = configuredValue("panels.lock.field_shape", "rounded")
internal val confLockFieldWidth = configuredValue("panels.lock.field_width", 320.0)
internal val confLockFieldFill = configuredValue("panels.lock.field_fill", "")
internal val confLockFieldBorder = configuredValue("panels.lock.field_border", "")
internal val confLockFieldBorderWidth = configuredValue("panels.lock.field_border_width", 0.0)
internal val confLockPlaceholder = configuredValue("panels.lock.placeholder", "")
// "dots", "stars", "none" (nothing shows as one types).
internal val confLockMask = configuredValue("panels.lock.mask", "dots")
internal val confLockShowUser = configuredValue("panels.lock.show_user", true)
internal val confLockDisplayName = configuredValue("panels.lock.display_name", "")
internal val confLockShowAvatar = configuredValue("panels.lock.show_avatar", false)
internal val confLockAvatar = configuredValue("panels.lock.avatar", "")

/** Where the lock screen's parts are: on a card or not, along which side, how high. */
internal data class LockArrangement(val card: Boolean, val align: String, val position: String, val small: Boolean, val spread: Boolean = false) {
    companion object {
        /** What [preset] (with lock { transparent }, and align and position if set) comes to. */
        fun of(preset: String, transparent: Boolean, align: String = "", position: String = ""): LockArrangement {
            val base = when (preset.trim().lowercase()) {
                "plain" -> LockArrangement(false, "center", "center", false)
                "left" -> LockArrangement(false, "left", "center", false)
                "bottom" -> LockArrangement(false, "center", "bottom", false)
                "minimal" -> LockArrangement(false, "center", "center", true)
                "spread" -> LockArrangement(false, "left", "top", false, spread = true)
                else -> LockArrangement(!transparent, "center", "center", false)
            }
            val card = base.card && !transparent
            return base.copy(card = card, align = align.trim().lowercase().ifEmpty { base.align }, position = position.trim().lowercase().ifEmpty { base.position })
        }
    }
}

/** True when nothing of the desktop but the wallpaper or a colour shows behind newm's lock screen. */
internal fun lockHidesDesktop(transparent: Boolean = confLockTransparent(), backdrop: String = confLockBackdrop()): Boolean =
    transparent || backdrop.trim().lowercase() in setOf("wallpaper", "color", "colour")

/** The password as it shows: "dots", "stars", or "none" (nothing at all). */
internal fun lockMaskOf(mask: String): androidx.compose.ui.text.input.VisualTransformation = when (mask.trim().lowercase()) {
    "stars" -> androidx.compose.ui.text.input.PasswordVisualTransformation('*')
    "none" -> androidx.compose.ui.text.input.VisualTransformation { _ ->
        androidx.compose.ui.text.input.TransformedText(androidx.compose.ui.text.AnnotatedString(""), object : androidx.compose.ui.text.input.OffsetMapping {
            override fun originalToTransformed(offset: Int) = 0
            override fun transformedToOriginal(offset: Int) = 0
        })
    }
    else -> androidx.compose.ui.text.input.PasswordVisualTransformation()
}

internal fun lockWeightOf(name: String): androidx.compose.ui.text.font.FontWeight = when (name.trim().lowercase()) {
    "thin" -> androidx.compose.ui.text.font.FontWeight.Thin
    "light" -> androidx.compose.ui.text.font.FontWeight.Light
    "medium" -> androidx.compose.ui.text.font.FontWeight.Medium
    "semibold" -> androidx.compose.ui.text.font.FontWeight.SemiBold
    "bold" -> androidx.compose.ui.text.font.FontWeight.Bold
    else -> androidx.compose.ui.text.font.FontWeight.Normal
}

/** The password just sent, while the lock screen's field has not been drawn empty yet ([text]; null: it has). */
internal class SentPassword {
    var text: String? = null

    /** What the field says after a key, without the password it still went on from. */
    fun without(edited: String): String = text?.let { edited.removePrefix(it) } ?: edited
}
