package newm.bar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.caulis.log.Logger
import newm.Bar
import newm.configuredValue

private val log = Logger("bar")

// focusTimer { minutes = 25; breakMinutes = 5; quiet = true; onStart; onEnd }
private val confMinutes = configuredValue("focus_timer.minutes", 25)
private val confBreakMinutes = configuredValue("focus_timer.break_minutes", 5)
private val confQuiet = configuredValue("focus_timer.quiet", true)
private val confStep = configuredValue("focus_timer.wheel_step", 5)
private val confOnStart = configuredValue<Any?>("focus_timer.on_start", null)
private val confOnEnd = configuredValue<Any?>("focus_timer.on_end", null)

/** The timer's state, without a screen: focusing, then a break, then nothing. [now]: milliseconds. */
class FocusClock {
    enum class Phase { IDLE, FOCUS, BREAK }

    var phase = Phase.IDLE
        private set
    var endsAt = 0L
        private set

    fun start(now: Long, minutes: Int) {
        phase = Phase.FOCUS
        endsAt = now + minutes.coerceAtLeast(1) * 60_000L
    }

    /** The time is up: the break, or (none, or after it) the end. */
    fun next(now: Long, breakMinutes: Int) {
        if (phase == Phase.FOCUS && breakMinutes > 0) {
            phase = Phase.BREAK
            endsAt = now + breakMinutes * 60_000L
        } else stop()
    }

    fun stop() {
        phase = Phase.IDLE
        endsAt = 0
    }

    /** Whole seconds left, never below 0. */
    fun left(now: Long): Long = ((endsAt - now + 999) / 1000).coerceAtLeast(0)

    /** How long to wait until the words change: a second in the last minute, else until the next whole minute. */
    fun nextChange(now: Long): Long {
        val left = endsAt - now
        return if (left <= 60_000L) 1000L else (left % 60_000L).let { if (it == 0L) 60_000L else it }
    }

    companion object {
        /** Time left in words: "25m" down to a minute, then the seconds. */
        fun words(seconds: Long): String = if (seconds > 60) "${(seconds + 59) / 60}m" else "${seconds}s"
    }
}

/**
 * The focus timer (the module "focus", the action "focus-timer", `newm cmd focus-timer`): time to
 * work with do not disturb on, then a break. While it does not run nothing runs at all: one
 * timer for its end, and the module asks to be drawn only when its words change.
 */
class FocusTimer(private val model: BarModel) {
    private val clock = FocusClock()
    var phase by mutableStateOf(FocusClock.Phase.IDLE)
        private set
    var endsAt by mutableLongStateOf(0L)
        private set

    /** The minutes the next start takes (the wheel changes them; 0: the configuration's). */
    var chosenMinutes by mutableIntStateOf(0)
        private set
    private var wasQuiet = false
    private var ending: AutoCloseable? = null
    private var turn = 0

    val minutes: Int get() = if (chosenMinutes > 0) chosenMinutes else confMinutes().coerceAtLeast(1)

    fun now(): Long = System.currentTimeMillis()
    fun left(): Long = clock.left(now())
    fun nextChange(): Long = clock.nextChange(now())

    /** Starts, or stops when it runs. */
    fun toggle() = if (phase == FocusClock.Phase.IDLE) start() else stop()

    fun start(givenMinutes: Int? = null) {
        val m = givenMinutes?.coerceIn(1, 24 * 60) ?: minutes
        clock.start(now(), m)
        log.info { "Focus timer: $m minutes" }
        if (confQuiet()) {
            wasQuiet = model.notifications.doNotDisturb
            model.notifications.setDoNotDisturb(true)
        }
        runAction(confOnStart(), model.wm, "focus_timer.on_start")
        changed()
    }

    fun stop() {
        log.info { "Focus timer stopped" }
        clock.stop()
        endQuiet()
        changed()
    }

    /** The wheel: the next start's minutes. */
    fun scroll(notches: Int) {
        if (phase != FocusClock.Phase.IDLE || notches == 0) return
        chosenMinutes = (minutes - notches * confStep().coerceAtLeast(1)).coerceIn(1, 24 * 60)
    }

    private fun endQuiet() {
        if (confQuiet() && phase == FocusClock.Phase.FOCUS) model.notifications.setDoNotDisturb(wasQuiet)
    }

    private fun timeUp(mine: Int) {
        if (mine != turn) return
        val was = clock.phase
        if (was == FocusClock.Phase.FOCUS) endQuiet()
        clock.next(now(), confBreakMinutes())
        val desktop = model.wm.caulis.desktop
        when {
            was == FocusClock.Phase.FOCUS -> {
                log.info { "Focus timer: time is up" }
                desktop.notify(tr(if (clock.phase == FocusClock.Phase.BREAK) "Focus time is over: take a break" else "Focus time is over"))
                runAction(confOnEnd(), model.wm, "focus_timer.on_end")
            }
            else -> desktop.notify(tr("The break is over"))
        }
        changed()
    }

    private fun changed() {
        phase = clock.phase
        endsAt = clock.endsAt
        val mine = ++turn
        ending?.close()
        ending = null
        if (clock.phase != FocusClock.Phase.IDLE) {
            ending = model.wm.caulis.after((clock.endsAt - now()).coerceAtLeast(1)) { timeUp(mine) }
        }
    }
}

/** The module "focus": a click starts or stops, the wheel sets the minutes. */
@Composable
internal fun FocusModule(bar: Bar, model: BarModel, colors: BarColors, text: androidx.compose.ui.text.TextStyle) {
    val timer = model.focusTimer
    var seconds by remember { mutableLongStateOf(0L) }
    // Awake only while it runs, and only when the words change.
    LaunchedEffect(timer.phase, timer.endsAt) {
        while (timer.phase != FocusClock.Phase.IDLE) {
            seconds = timer.left()
            kotlinx.coroutines.delay(timer.nextChange())
        }
    }
    val running = timer.phase != FocusClock.Phase.IDLE
    val clicks = model.clicksOf(bar, "focus", Clicks(click = { timer.toggle() }, scroll = { dy -> timer.scroll(model.notches("${bar.top}/focus", dy)) }))
    Chip(colors, clicks, onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "focus") {
        when (timer.phase) {
            FocusClock.Phase.IDLE -> tr("Focus timer: a click starts %s minutes, the wheel changes them").replace("%s", "${timer.minutes}")
            FocusClock.Phase.FOCUS -> "Focusing: a click stops it"
            FocusClock.Phase.BREAK -> "A break: a click ends it"
        }
    } }) {
        val color = when (timer.phase) { FocusClock.Phase.FOCUS -> colors.accent; FocusClock.Phase.BREAK -> colors.warning; else -> colors.text }
        GlyphAndWords(Glyph.EYE, if (running) FocusClock.words(seconds) else "${timer.minutes}m", color, bar.iconSize - 1, text)
    }
}
