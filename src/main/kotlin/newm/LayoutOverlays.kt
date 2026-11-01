package newm

// Layout's part: entering and leaving overlays.

import dev.caulis.log.Logger
import newm.bar.hintPill

private val log = Logger("layout")

fun Layout.enterOverlay(overlay: Overlay) = queue.push(overlay)

fun Layout.startOverlay(overlay: Overlay) {
    log.trace { "Going to enter $overlay..." }
    keyProcessor.onOtherAction()
    mouse.cancel()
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

/** [o] failed to start: it is gone, whatever it began (its timers) ended. */
fun Layout.overlayFailed(o: Overlay) {
    try {
        o.preDestroy()
    } catch (e: Exception) {
        log.error("Cleaning up the failed overlay ${o::class.simpleName} failed too", e)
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
    // (Going because new fingers came: those are not to be ended with it.)
    if (queue.takingOver) return
    log.trace { "Resetting gesture" }
    resetGesture()
}

/**
 * Fingers took over: what is on its way goes on from where it is onto what they say; the bars and
 * the wallpaper, which they do not move, just end their way.
 */
internal fun Layout.settleUnderFingers() {
    val camera = NewmAnimations["camera"]
    for (part in allAnimates()) {
        if (part is Animate<*>) part.settleLive(camera.seconds, camera.curve)
        else if (part !== focusBorders) part.flushAnimation()
    }
}
