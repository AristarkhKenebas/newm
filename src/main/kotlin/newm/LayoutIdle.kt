package newm

// Layout's part: nobody at the computer (dim, lock, suspend), and sleep.

import dev.caulis.log.Logger
import dev.caulis.wm.Caulis

private val log = Logger("layout")

// A stage's seconds: its own setting (energy.dim_after, ...), else idle_times' [index]; 0: never.
internal fun Layout.idleSeconds(own: Any?, index: Int): Double =
    (own as? Number)?.toDouble() ?: confIdleTimes().getOrNull(index)?.toDouble() ?: 0.0

// Each second: what keeps the computer awake is looked at (the bar shows it); while newm's own
// keep-awake (caffeine, newm cmd inhibit-idle) holds, nobody-there counts from now — when it
// ends, the screen does not dim or lock at once for the time that passed meanwhile.
internal fun Layout.idleTick() {
    idleInhibit.tick()
    // A moving wallpaper stands still while nobody is there, and goes slower on battery.
    ShaderWallpapers.tick(this, idleSince?.let { now() - it } ?: 0.0, "idle" in idleDone)
    val since = idleSince ?: return
    if (caffeineOn || idleInhibitUser) {
        idleSince = now()
        // (Dimmed or dark already when it began: lit again, as when someone is back.)
        if (idleDone.any { !it.startsWith("after:") } || screensOff) onIdle(0.0, false)
        return
    }
    onIdle(now() - since, false)
}

/**
 * [elapsed] seconds without input (0: someone is back). Each stage (dim_after: "idle",
 * lock_after: "idle-lock" and locked, 5 s before suspend_after: "idle-presuspend",
 * suspend_after: "idle-suspend" and suspended, and energy { after(n) { } }) happens once until
 * someone is back: newm called them again and again, locking a locked screen over and over
 * (newm issue 98).
 */
fun Layout.onIdle(elapsed: Double, idleInhibited: Boolean) {
    if (caffeineUntil != null && !caffeineOn) caffeine(null)
    val inhibited = idleInhibited || idleInhibitUser || caffeineOn
    if (elapsed == 0.0 && screensOff) {
        screensOff = false
        caulis.run("dpms on")
    }
    val offAfter = confScreensOffAfter()
    if (elapsed > 0 && offAfter > 0 && elapsed > offAfter && !screensOff && !inhibited) {
        log.info { "Idle for ${elapsed.toInt()} s: screens off" }
        screensOff = true
        caulis.run("dpms off")
    }
    if (elapsed == 0.0) {
        if (idleDone.any { !it.startsWith("after:") }) confIdleCallback()("active")
        idleDone.clear()
        return
    }
    if (inhibited) return
    val dim = idleSeconds(confDimAfter(), 0)
    val lock = idleSeconds(confLockAfter(), 1)
    val suspend = idleSeconds(confSuspendAfter(), 2)
    // Each stage that is due, in the order of their times.
    val stages = ArrayList<Triple<Double, String, () -> Unit>>()
    if (dim > 0) stages += Triple(dim, "idle") { confIdleCallback()("idle") }
    if (lock > 0) stages += Triple(lock, "idle-lock") {
        confIdleCallback()("idle-lock")
        ensureLocked()
    }
    if (suspend > 0) {
        stages += Triple((suspend - 5.0).coerceAtLeast(0.0), "idle-presuspend") { confIdleCallback()("idle-presuspend") }
        stages += Triple(suspend, "idle-suspend") {
            confIdleCallback()("idle-suspend")
            caulis.launch(confSuspendCommand())
        }
    }
    for ((i, a) in confIdleActions().withIndex()) {
        val seconds = (a["seconds"] as? Number)?.toDouble()?.takeIf { it > 0 } ?: continue
        @Suppress("UNCHECKED_CAST")
        val action = a["action"] as? (Layout) -> Unit ?: continue
        stages += Triple(seconds, "after:$i") { action(this) }
    }
    for ((at, name, run) in stages.sortedBy { it.first }) {
        if (elapsed <= at || name in idleDone) continue
        idleDone += name
        log.info { "Idle for ${elapsed.toInt()} s: $name" }
        try {
            run()
        } catch (e: Exception) {
            log.warn("The idle stage $name failed: $e", e)
        }
    }
}

fun Layout.onSleep() {
    confIdleCallback()("sleep")
    // (At once, no sliding in; Caulis then waits until it shows before the computer sleeps.)
    if (confLockOnWakeup()) ensureLocked(anim = false)
}

// True while the lock screen shows: a locker program's lock is in force, or newm's own covers the screen.
internal fun Layout.lockScreenShows(): Boolean {
    val d = desktopOrNull() ?: return false
    return if (!confLockProgram().isNullOrBlank()) d.locked else d.lockedInternally && layoutDown.lockPerc >= 0.99
}

fun Layout.onWakeup() {
    confIdleCallback()("wakeup")
    if (confLockOnWakeup()) ensureLocked()
}
