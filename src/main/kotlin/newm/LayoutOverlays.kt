package newm

// Layout's part: entering and leaving overlays.

import dev.caulis.log.Logger
import newm.bar.hintPill

private val log = Logger("layout")

fun Layout.enterOverlay(overlay: Overlay) = queue.push(overlay)

fun Layout.startOverlay(overlay: Overlay) {
    log.trace { "Going to enter $overlay..." }
    keyProcessor.onOtherAction()
    this.overlay = overlay
    focusBorders.damage() // (no border while a window is moved or resized)
    overlay.init()
    // What a gesture does, said while it runs (they are not known by heart at first).
    // (Said with the gestures the configuration binds: gesture_bindings.)
    if (confGestureHints()) when (overlay) {
        is SwipeOverlay -> confGestureBindingSwipe().let { b ->
            barModel.hintPill("%s: moving over the wall — let go to stay".replace("%s", gestureWords(b.getOrNull(0), b.getOrNull(1))))
        }
        is SwipeToZoomOverlay -> confGestureBindingSwipeToZoom().let { b ->
            barModel.hintPill("%s: up shows more windows, down fewer".replace("%s", gestureWords(b.getOrNull(0), b.getOrNull(1))))
        }
        is MoveResizeOverlay, is MoveResizeFloatingOverlay -> confGestureBindingMoveResize().getOrNull(2).let { resize ->
            barModel.hintPill(if (resize == null) "Moving the window" else "Moving the window — %s resize it".replace("%s", gestureWords(null, resize)))
        }
        else -> {}
    }
}

fun Layout.forceCloseOverlay() {
    val o = overlay ?: return
    log.trace { "Force-closing $o" }
    try {
        if (o !== destroyingOverlay) {
            destroyingOverlay = o
            o.destroy()
        }
    } finally {
        overlay = null
    }
}

fun Layout.exitOverlay() {
    log.trace { "Going to exit overlay..." }
    val o = overlay ?: return log.trace { "...aborted" }
    if (o === destroyingOverlay) return log.trace { "...already going" }
    log.trace { "...destroy" }
    destroyingOverlay = o
    o.destroy()
}

/** [o] failed to start: it is gone, whatever it began (its timers) ended. */
fun Layout.overlayFailed(o: Overlay) {
    try {
        o.preDestroy()
    } catch (e: Exception) {
        log.error("Cleaning up a failed overlay", e)
    }
    if (overlay === o) overlay = null
    if (destroyingOverlay === o) destroyingOverlay = null
    focusBorders.damage()
    resetGesture()
}

fun Layout.onOverlayDestroyed() {
    log.trace { "Overlay destroyed" }
    destroyingOverlay = null
    queue.onOverlayDestroyed()
    overlay = null
    focusBorders.damage()
    log.trace { "Resetting gesture" }
    resetGesture()
}

/** The launcher, or (open already) away with it. */
fun Layout.enterLauncherOverlay() {
    if (overlay is LauncherOverlay) exitOverlay() else enterOverlay(LauncherOverlay(this))
}
