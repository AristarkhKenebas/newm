package newm

import newm.ui.kit.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.caulis.compose.ComposeWidget
import dev.caulis.core.DrawingLevel
import dev.caulis.core.Monitor
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import newm.bar.tr
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val log = Logger("panels")

private val confLockH = configuredValue("panels.lock.h", 0.6)
private val confLockW = configuredValue("panels.lock.w", 0.7)
internal val confLockCornerRadius = configuredValue("panels.lock.corner_radius", 50.0)
// (panels.launcher.w, h, corner_radius: a launcher program's, see View.kt.) newm's own launcher:
// launcher { width = 720; height = 560; top = 0.16 } — pixels at most, and its top as a part of the screen.
private val confLauncherWidth = configuredValue("panels.launcher.width", 720)
private val confLauncherHeight = configuredValue("panels.launcher.height", 560)
private val confLauncherReleaseSeconds = configuredValue("panels.launcher.release_seconds", 3)
private val confLauncherTop = configuredValue("panels.launcher.top", 0.16)

// lock { background; text; accent } ("#RRGGBB[AA]"; unset: the bar's colours) and its clock { clock; date }.
internal val confLockBackground = configuredValue("panels.lock.background", "")
internal val confLockText = configuredValue("panels.lock.text", "")
internal val confLockAccent = configuredValue("panels.lock.accent", "")
internal val confLockClock = configuredValue<String?>("panels.lock.clock", null)
internal val confLockDate = configuredValue("panels.lock.date", "EEEE, d MMMM")
// The top-level timeFormat (time_format), the lock screen's clock unless lock { clock } says otherwise.
internal val confTimeFormat = configuredValue("time_format", "HH:mm")
// lock { showOnLock = listOf("clock", "battery") }: what the lock screen shows besides the password.
internal val confShowOnLock = configuredValue("panels.lock.show_on_lock", listOf("clock", "battery"))

// A colour of the configuration ("#RRGGBB" or "#RRGGBBAA"), or null (unset, or not a colour: told once).
private val badColours = HashSet<String>()

internal fun colourOf(text: String): Color? {
    if (text.isBlank()) return null
    val hex = text.trim().removePrefix("#")
    val v = hex.toLongOrNull(16)
    if (v == null || hex.length != 6 && hex.length != 8) {
        if (badColours.add(text)) log.warn("\"$text\" is not a colour (\"#RRGGBB\" or \"#RRGGBBAA\"): the bar's is used")
        return null
    }
    return if (hex.length == 6) Color(0xFF000000 or v) else Color(((v and 0xFF) shl 24) or (v ushr 8))
}

// A date pattern of the configuration, or (a mistake in it) null: told once.
private val badPatterns = HashSet<String>()

internal fun formatted(now: LocalDateTime, pattern: String): String = try {
    if (pattern.isEmpty()) "" else now.format(DateTimeFormatter.ofPattern(pattern))
} catch (e: IllegalArgumentException) {
    if (badPatterns.add(pattern)) log.warn("\"$pattern\" is not a date pattern of java.time: ${e.message}")
    ""
}

/** The lock screen's colours: its own (lock { }), else the bar's, light or dark as everything. */
internal data class LockColors(val background: Color, val text: Color, val dim: Color, val accent: Color, val field: Color)

/**
 * newm's own lock screen and launcher (newm-panel-basic was a program of its own, in a
 * terminal): Compose, inside newm, sliding in as newm's panels do. A panel program of the
 * configuration (panels.lock.cmd, panels.launcher.cmd) that is there wins over them.
 */
class Panels(internal val wm: Layout) {

    // --- where they are

    // The monitor of the active workspace (the panel shows there, as newm's did).
    internal fun monitorShown(): Monitor? = wm.activeWorkspace().outputs.firstOrNull() ?: wm.caulis.desktop.monitors.firstOrNull()

    internal fun area(m: Monitor, perc: Double, w: Double, h: Double): Rect? {
        if (perc <= 0.0 || m !== monitorShown()) return null
        val ws = wm.workspaces.firstOrNull { m in it.outputs } ?: return null
        val pw = Math.round(ws.width * w).toInt()
        val ph = Math.round(ws.height * h).toInt()
        val x = ws.posX + (ws.width - pw) / 2
        val y = ws.posY + (ws.height - ph) / 2 + Math.round((1.0 - perc) * ws.height).toInt()
        return Rect(x, y, pw, ph)
    }

    // The launcher: in the upper middle of the screen, while it is open (or opening).
    internal fun launcherArea(m: Monitor): Rect? {
        // (Gone: what it showed besides its list is let go.)
        if (wm.layoutDown.launcherPerc <= 0.0 && launcherClosing && launcherExtras.clear()) letLauncherGoSoon()
        // (Never over the lock screen: neither drawn nor clickable there.)
        if (wm.layoutDown.launcherPerc <= 0.0 || m !== monitorShown() || wm.lockShown()) return null
        val a = m.area
        val (w, h) = launcherShownSize(m)
        val top = confLauncherTop().coerceIn(0.0, 1.0)
        // (Never past the screen's bottom.)
        val y = minOf(a.y + (a.height * top).toInt(), a.y + a.height - h).coerceAtLeast(a.y)
        return Rect(a.x + (a.width - w) / 2, y, w, h)
    }

    // The launcher's size on [m]: 720 x 560, smaller on a small screen (60 % and 62 % of it at
    // most); launcher { width, height } as given (within the screen).
    internal fun launcherSize(m: Monitor): Pair<Int, Int> {
        val a = m.area
        // (The grid and the categories want more room: 1040 x 720 and 900 x 600 at most.)
        val view = launcherView()
        val w = if (Config.lookup("panels.launcher.width") != null) confLauncherWidth().coerceIn(200, a.width)
        else when (view) {
            "grid" -> minOf(1040, (a.width * 0.72).toInt()).coerceAtLeast(420)
            "categories" -> minOf(900, (a.width * 0.66).toInt()).coerceAtLeast(420)
            else -> minOf(720, (a.width * 0.6).toInt()).coerceAtLeast(420)
        }
        val h = if (Config.lookup("panels.launcher.height") != null) confLauncherHeight().coerceIn(120, a.height)
        else when (view) {
            "grid" -> minOf(720, (a.height * 0.74).toInt())
            "categories" -> minOf(600, (a.height * 0.66).toInt())
            else -> minOf(560, (a.height * 0.62).toInt())
        }
        return w to h
    }

    // The launcher's size now: on its way to the graphs' as far as it has grown.
    internal fun launcherShownSize(m: Monitor): Pair<Int, Int> {
        val (w, h) = launcherSize(m)
        val g = launcherExtras.grow
        if (g <= 0f) return w to h
        val (gw, gh) = LauncherGraphs.grownSize(m.area.width, m.area.height, w, h)
        return Math.round(w + (gw - w) * g) to Math.round(h + (gh - h) * g)
    }

    // The launcher's scene: as big as the graphs want from the start (a scene is made anew when its
    // size changes, and all it holds with it; it is only shown as far as it has grown).
    internal fun launcherSceneSize(m: Monitor): dev.caulis.compose.SceneSize? {
        if (!LauncherGraphs.enabled()) return null
        val (w, h) = launcherSize(m)
        val (gw, gh) = LauncherGraphs.grownSize(m.area.width, m.area.height, w, h)
        return dev.caulis.compose.SceneSize(maxOf(w, gw), maxOf(h, gh))
    }

    // --- the lock screen

    /** What the lock screen is asked now (the password, or — for the greeter — the user). */
    internal var request by mutableStateOf<AuthRequest?>(null)
    internal var message by mutableStateOf("")
    internal var lockWidget: ComposeWidget? = null

    /** An authentication request: the lock screen asks for it. */
    fun authRequest(req: AuthRequest) {
        val previous = request
        request = req
        val kind = req.data["kind"]
        message = when {
            kind == "auth_request_user" -> "Who are you?"
            // (What PAM said: the account locked, the check taking too long, PAM missing.)
            req.data["error"] is String -> req.data["error"] as String
            previous != null && previous.data["kind"] == "auth_request_cred" -> "That was not it. Again:"
            else -> (req.data["message"] as? String)?.takeIf { it != "Password?" } ?: ""
        }
    }

    /** Something keeps the password from being checked at all: said on the lock screen. */
    fun authProblem(text: String) {
        request = null
        message = text
    }

    /** The widget Caulis locks the session with (newm's lock screen; with a lock panel program, it stays hidden). */
    fun lockScreenWidget(): ComposeWidget? = lockWidget

    // The keyboard layout before the lock screen switched to the first one (lock { layoutOnLock = "first" }).
    internal var layoutBeforeLock: Int? = null

    /** The lock screen gets the keyboard (and newm's own and Caulis's keys stop meanwhile). */
    fun locked() {
        lockWidget?.let { wm.caulis.desktop.focusWidget(it) }
        layoutForLock()
    }

    fun unlocked() {
        request = null
        message = ""
        if (wm.caulis.desktop.keyboardWidget === lockWidget) wm.caulis.desktop.focusWidget(null)
        layoutAfterLock()
    }

    // lock { layoutOnLock = "first" }: the first layout while locked — whoever locks (newm's own
    // lock screen, a lock panel program, a locker program such as swaylock).
    internal fun layoutForLock() {
        val now = wm.caulis.keyboardLayoutNow
        if (confLayoutOnLock().lowercase() == "first" && now != 0 && layoutBeforeLock == null) {
            layoutBeforeLock = now
            wm.caulis.switchKeyboardLayout(0)
            log.info { "The lock screen switched to the first keyboard layout (lock { layoutOnLock = \"first\" })" }
        }
    }

    // (Back to the layout of before, unless it was switched on the lock screen meanwhile.)
    internal fun layoutAfterLock() {
        layoutBeforeLock?.let { before -> if (wm.caulis.keyboardLayoutNow == 0) wm.caulis.switchKeyboardLayout(before) }
        layoutBeforeLock = null
    }

    /** What the lock screen says besides the password: its notes, as they read now. */
    internal data class LockNotes(
        /** The keyboard layout's short name ("EN", "RU"; "" with one layout). */
        val layout: String,
        val capsLock: Boolean,
        /** Why the last try failed, or what the lock screen asks ("" for nothing). */
        val message: String,
        /** Wrong passwords since locking, and how many more pam_faillock allows ("" before the first). */
        val failures: String,
        /** pam_faillock locked the account: until when, as a countdown ("" when not). */
        val lockout: String,
        /** Enter checks a password now (false: one is being checked, or the account is locked). */
        val canSubmit: Boolean,
    )

    /** The lock screen's notes now ([faillock]: pam_faillock's state, or null for none). */
    internal fun lockNotes(faillock: FaillockState? = currentFaillock(), nowSeconds: Long = System.currentTimeMillis() / 1000): LockNotes {
        val req = request
        val layout = lockLayoutLabel(wm.caulis)
        val failures = (req?.data?.get("failures") as? Number)?.toInt() ?: 0
        val locked = faillock?.locked == true
        val lockout = when {
            !locked -> ""
            faillock.lockedUntil < 0 -> tr("Too many wrong passwords: the account stays locked until an administrator unlocks it (faillock --reset).")
            else -> tr("Too many wrong passwords: try again in %s").replace("%s", Faillock.countdown(faillock.lockedUntil - nowSeconds))
        }
        val failed = if (failures == 0) "" else buildString {
            append(tr("Wrong passwords since locking: %s").replace("%s", "$failures"))
            faillock?.triesLeft?.takeIf { !locked }?.let { append(" · " + tr("%s more lock the account").replace("%s", "$it")) }
        }
        // A wrong password typed with a layout other than the first (Russian, say): said, as it is the likely cause.
        val layoutHint = if (failures > 0 && layout.isNotEmpty() && wm.caulis.keyboardLayoutNow != 0) "\n" + tr("The keyboard layout is %s.").replace("%s", layout) else ""
        return LockNotes(
            layout = layout,
            capsLock = wm.caulis.capsLockOn,
            message = (if (req == null && message.isEmpty()) "" else tr(message)) + layoutHint,
            failures = failed,
            lockout = lockout,
            canSubmit = req != null && req.data["kind"] == "auth_request_cred" && !req.replied && !locked,
        )
    }

    // pam_faillock's state of the user asked for (lock { faillock }), or null.
    internal fun currentFaillock(): FaillockState? {
        if (!confFaillock()) return null
        val user = (request?.data?.get("user") as? String) ?: return null
        return Faillock.read(user)
    }

    /** Checks [password] if the lock screen takes one now ([LockNotes.canSubmit]); true if it was taken. */
    internal fun submitPassword(password: String, faillock: FaillockState? = currentFaillock()): Boolean {
        val r = request ?: return false
        if (!lockNotes(faillock).canSubmit) {
            log.info { "Enter while a password is checked or the account is locked: what was typed stays" }
            return false
        }
        reply(r, mapOf("cred" to password))
        return true
    }

    // --- the launcher

    internal var launcherWidget: ComposeWidget? = null
    /** What the launcher shows besides its list (a detail panel); let go when it has closed. */
    internal val launcherExtras = LauncherExtras()
    internal var apps by mutableStateOf<List<DesktopApp>>(emptyList())
    internal var opened by mutableIntStateOf(0)

    /** The launcher opens: the keyboard to it, the programs looked up anew. */
    // The launcher is going (it fades while newm's animation runs).
    internal var launcherClosing by mutableStateOf(false)

    // A picture or graphs were shown: its scene, and all that came with them, not kept for
    // keepHiddenMenusSeconds (the next opening makes it anew, a little slower).
    internal fun letLauncherGoSoon() {
        val seconds = confLauncherReleaseSeconds().coerceIn(0, 3600)
        if (seconds <= 0) return
        launcherWidget?.keepHiddenSeconds = seconds
        wm.caulis.after(seconds * 1000L + 1500L) {
            if (wm.layoutDown.launcherPerc <= 0.0) wm.giveMemoryBack("after the launcher's pictures or graphs")
        }
    }

    fun launcherOpened() {
        launcherWidget?.keepHiddenSeconds = null
        launcherClosing = false
        // (Locked meanwhile: the keyboard stays the lock screen's.)
        if (!wm.lockShown()) launcherWidget?.let { wm.caulis.desktop.focusWidget(it) }
        Thread({
            val found = DesktopApp.installed()
            wm.caulis.post { apps = found }
        }, "newm-apps").apply { isDaemon = true }.start()
        opened++
    }

    fun launcherClosed() {
        launcherClosing = true
        if (wm.caulis.desktop.keyboardWidget === launcherWidget) wm.caulis.desktop.focusWidget(null)
    }

    /** Draws the launcher once ahead (its own scene, kept): its first opening is as quick as the next. */
    fun prewarmLauncher() {
        val widget = launcherWidget ?: return
        val m = wm.caulis.desktop.monitors.firstOrNull() ?: return
        val (w, h) = launcherSize(m)
        widget.prewarm(m, w, h)
    }

    /** True while newm's own launcher (not a panel program) is in use. */
    val ownLauncher: Boolean get() = wm.panels().none { it.panel == "launcher" }

    /** True while newm's own lock screen (not a panel program) is in use. */
    // (Also when a lock panel window is still about but its program is not running: no one else to take the password.)
    val ownLock: Boolean get() = wm.panels().none { it.panel == "lock" } || wm.panelLauncher.pidOf("lock") == null

    fun start() {
        val desktop = wm.caulis.desktop
        // (Any lock: newm's own, a lock panel program's, a locker program's.)
        desktop.onLockChanged { locked -> if (locked) layoutForLock() else layoutAfterLock() }
        val post: (Runnable) -> Unit = { task -> wm.caulis.post { task.run() } }
        val lock = ComposeWidget(
            desktop, post,
            place = { m ->
                val card = lockArrangement().card
                val perc = wm.layoutDown.lockPerc
                if (!ownLock) null
                else if (card) area(m, perc, confLockW(), confLockH())
                else area(m, if (perc > 0.0) 1.0 else 0.0, 1.0, 1.0)
            },
            level = DrawingLevel.ON_TOP, takesKeyboard = true,
            // (Without a card it fades in, rising a little.)
            appearance = { _ ->
                val e = wm.layoutDown.lockPerc.toFloat().coerceIn(0f, 1f)
                if (lockArrangement().card || e >= 1f) dev.caulis.compose.WidgetLook.SHOWN else dev.caulis.compose.WidgetLook(alpha = e, dy = (1f - e) * 16f)
            },
        ) { LockScreen() }
        val launcher = ComposeWidget(
            desktop, post,
            place = { m -> if (ownLauncher) launcherArea(m) else null },
            level = DrawingLevel.ON_TOP, takesKeyboard = true,
            sceneSize = ::launcherSceneSize,
            // Coming and going with newm's launcher animation: see-through, smaller, a little higher
            // (along the curve of the animation "launcher", fast at first and gently at the end).
            appearance = { _ ->
                val e = wm.layoutDown.launcherPerc.toFloat().coerceIn(0f, 1f)
                if (e >= 1f) dev.caulis.compose.WidgetLook.SHOWN else dev.caulis.compose.WidgetLook(alpha = e, scale = 0.94f + 0.06f * e, dy = (1f - e) * -16f)
            },
            // A click beside the launcher closes it (and goes no further).
            onPressOutside = { _, _, _ ->
                if (ownLauncher && wm.overlay is LauncherOverlay && wm.layoutDown.launcherPerc > 0.5) {
                    wm.exitOverlay()
                    true
                } else false
            },
        ) { m ->
            // (As big as it is now, inside a scene that may be bigger.)
            val (w, h) = launcherShownSize(m)
            Box(Modifier.size(w.dp, h.dp)) { LauncherPanel(wm, apps, opened, launcherClosing) }
        }
        lockWidget = lock
        launcherWidget = launcher
        wm.caulis.addWidget(lock)
        wm.caulis.addWidget(launcher)
    }

    internal fun reply(req: AuthRequest, data: Map<String, Any?>) {
        if (req.replied) return
        req.replied = true
        message = ""
        // (A state change Compose sees: the lock screen says "Checking…" meanwhile.)
        request = AuthRequest(req.data, req.callback).also { it.replied = true }
        req.callback(data)
    }
}
