package newm

// Layout's part: locking and unlocking.

import dev.caulis.log.Logger
import dev.caulis.wm.Caulis

private val log = Logger("layout")

internal fun Layout.trustedUnlock() {
    if (isLocked()) {
        log.info { "Unlocked" }
        caulis.desktop.unlockInternally()
        lockAnimating = false
        panelsUi.unlocked()
        safelyEnterMode(null)
        animateTo({ s -> null to s.copy(lockPerc = 0.0, backgroundOpacity = 1.0) }, "lock")
    }
}

fun Layout.ensureLocked(anim: Boolean = true, dim: Boolean = false) {
    // What is newm's own on top goes first: the clipboard's history, the launcher (any
    // overlay), the keys' help, the bar's popup.
    clipboardHistory.close()
    taskManager.close()
    if (overlay != null) exitOverlay()
    keyHelpShown = false
    barModel.close()
    fun focusLock() {
        lockAnimating = false
        // Meanwhile no keys of newm's or Caulis's but the laptop's (XF86) ones.
        safelyEnterMode(LOCKED_MODE)
        val lockScreen = panels().filter { it.panel == "lock" }
        if (lockScreen.isNotEmpty()) lockScreen[0].focus() else panelsUi.locked()
    }
    // A locker of one's own (swaylock, gtklock: ext-session-lock), which Caulis shows (newm issue 154).
    confLockProgram()?.takeIf { it.isNotBlank() }?.let { program ->
        // (Started once: asked again before it locked — the lock before sleep right after Super+L — it is not started twice.)
        val now = System.currentTimeMillis()
        if (!caulis.desktop.locked && now - lockProgramStarted > LOCK_PROGRAM_PATIENCE_MS) {
            lockProgramStarted = now
            log.info { "Locking with $program" }
            caulis.launch(program)
        }
        if (dim) confIdleCallback()("lock")
        return
    }
    // Locked already: nothing more (a second lock asked for the password again, newm issue 98).
    if (caulis.desktop.lockedInternally && (state.lockPerc >= 1.0 || lockAnimating)) {
        if (dim) confIdleCallback()("lock")
        return
    }
    // Locked at once for Caulis (keys only to the lock screen, no window takes the focus,
    // nothing else clickable); the lock screen slides in after.
    if (!caulis.desktop.lockedInternally) {
        lockSession()
        authBackend.lock()
    }
    lockAnimating = true
    // (A desktop-less lock shows the wallpaper as lock { dim } says; the usual one dims it by half.)
    val lockedOpacity = if (lockHidesDesktop()) 1.0 else 0.5
    animateTo({ s -> (if (anim) null else s.copy(lockPerc = 1.0, backgroundOpacity = lockedOpacity)) to s.copy(lockPerc = 1.0, backgroundOpacity = lockedOpacity) }, "lock", ::focusLock)
    if (dim) confIdleCallback()("lock")
}

// Tells Caulis the session is locked by newm's lock screen (or the lock panel program's window).
internal fun Layout.lockSession() {
    val screen = panelsUi.lockScreenWidget() ?: return log.error("No lock screen to lock with")
    var panelPid = panelLauncher.pidOf("lock")
    log.info { "Locked${if (panelPid != null) " (the lock panel program's window takes the password)" else ""}" }
    // (Programs' panels, menus and X11's unmanaged windows: hidden too unless lock { showPanels }.)
    caulis.desktop.panelsShowWhileLocked = confShowPanels()
    // lock { transparent }, { backdrop }: nothing of the desktop but the wallpaper or a colour, from this moment on.
    // (Not with a lock panel program: its window has to show.)
    val hide = lockHidesDesktop() && panelPid == null
    if (hide) {
        val blur = confLockBlur().coerceIn(0, 64)
        caulis.desktop.lockBackdrop = dev.caulis.core.LockBackdrop(
            wallpaper = confLockBackdrop().trim().lowercase() !in setOf("color", "colour"),
            blur = if (blur > 0) dev.caulis.core.Blur(blur, 3) else null,
            dim = confLockDim().toFloat().coerceIn(0f, 1f),
        )
        caulis.desktop.lockColor = runCatching { color(confLockBackdropColor()) }.getOrElse { barModel.colorsNow().island.let { c -> dev.caulis.render.Color(c.red, c.green, c.blue) } }
        log.info { "Lock: only its own parts over ${if (caulis.desktop.lockBackdrop?.wallpaper == true) "the wallpaper" else "a colour"}, nothing of the windows" }
    }
    caulis.desktop.lockInternally(screen, hideDesktop = hide, allowSurface = { surface ->
        // (Only the lock panel program's own windows: any other program stays behind the lock.
        // Its process is asked for each time: started again while locked, the new one's window
        // takes the password; its old number, used again by another program, does not.)
        val now = panelLauncher.pidOf("lock")
        if (now != panelPid) {
            log.info { if (now != null) "The lock panel program is running again (another process): its window takes the password" else "The lock panel program is gone: newm's own lock screen takes the password" }
            panelPid = now
        }
        now != null && runCatching { surface.resource.client.pid.toLong() }.getOrNull()
            ?.let { isInProcessTree(it, now, panelLauncher.startTimeOf("lock"), ::parentPid, ::processStartTime) } == true
    })
}

internal fun Layout.safelyEnterMode(mode: String?) {
    try {
        caulis.enterKeyMode(mode)
    } catch (e: Exception) {
        log.warn("Key mode $mode: $e")
    }
}
