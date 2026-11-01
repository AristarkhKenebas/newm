package newm

// Layout's part: what a gesture starts (the configuration's own, or newm's).

import dev.caulis.log.Logger

private val log = Logger("layout")

internal fun Layout.onTouchpadGesture(gesture: dev.caulis.core.input.Gesture): Boolean {
    // (A pinch over the launcher's graphs zooms them.)
    if (overlay is LauncherOverlay && panelsUi.launcherExtras.touchpad(gesture)) return true
    for (g in gestureProviders) {
        val res = g.onTouchpad(gesture)
        if (res == 2) return true
        if (res == 1) break
    }
    return false
}

fun Layout.resetGesture() = gestureProviders.forEach(GestureProvider::resetGesture)

/** A gesture as a provider gives it (for tests: fingers without a touchpad). */
internal fun Layout.gesture(gesture: NewmGesture): Boolean = gestureProviderCallback(gesture)

internal fun Layout.gestureProviderCallback(gesture: NewmGesture): Boolean {
    if (isLocked()) return false
    log.trace { "Gesture $gesture..." }
    val o = overlay
    if (o != null && o.ready) {
        log.trace { "...passing to overlay $o" }
        return o.onGesture(gesture)
    }
    // (One going away, its exit under way: new fingers do not wait for it.)
    if (o != null && destroyingOverlay !== o) return false

    // gestures { on("swipe-4", "down") { ... } }: the configuration's own first, for the way the fingers go.
    val own = ownGestureBindings(gesture.kind).let { it + wallSwipeBindings(gesture.kind, it) }
    if (own.isNotEmpty()) {
        log.trace { "...own binding (${own.size} for ${gesture.kind})" }
        GestureChooser(this, gesture, own)
        return true
    }
    return builtinGesture(gesture)
}

// gestures.on: the configuration's own gestures of [kind] whose modifier is held. (Unheld
// "move-1" and "swipe-2" are the mouse and two-finger scrolling: never taken.)
internal fun Layout.ownGestureBindings(kind: String): List<Map<String, Any?>> = confGestureOn().filter { b ->
    val modifier = b["modifier"] as? String
    b["kind"] == kind && hasModifier(modifier) && !(modifier == null && (kind == "move-1" || kind == "swipe-2"))
}

// gestures { wallSwipe = "swipe-4" }: those fingers sideways go along the walls, as macOS's spaces
// (a gesture of the configuration's own for that way, or for any way, goes first; up and down stay newm's own).
internal fun Layout.wallSwipeBindings(kind: String, own: List<Map<String, Any?>>): List<Map<String, Any?>> {
    if (kind != confWallSwipe() || !walls.digitsAreWalls() || own.any { it["direction"] == null }) return emptyList()
    return listOf(
        mapOf("kind" to kind, "direction" to "left", "action" to { l: Layout -> l.walls.step(1) }),
        mapOf("kind" to kind, "direction" to "right", "action" to { l: Layout -> l.walls.step(-1) }),
    )
}

// newm's own gestures (gesture_bindings): moving and resizing, swiping, zooming, the launcher.
internal fun Layout.builtinGesture(gesture: NewmGesture): Boolean {
    // (Made after the animation under way gave up its place: it reads the state from there.)
    fun enter(make: () -> Overlay?): Boolean {
        val before = animatingNow() || overlay != null
        if (before && !queue.fingersTakeOver()) {
            log.trace { "...fingers cannot take over now" }
            return false
        }
        val overlay = make() ?: return false
        overlay.onGesture(gesture)
        enterOverlay(overlay)
        if (before) queue.startNow()
        return true
    }
    val moveResize = confGestureBindingMoveResize()
    if ((hasModifier(moveResize[0]) || overviewDragging && gesture.kind == moveResize[1]) && (gesture.kind == moveResize[1] || gesture.kind == moveResize[2])) {
        log.trace { "...MoveResize" }
        // A window of a special workspace under the pointer: dragged there, out onto the wall maybe.
        if (gesture.kind == moveResize[1] && !overviewShown()) specials.dragOverlay()?.let { return enter { it } }
        // The window under the pointer (as Hyprland's Super+drag), focused; else the focused one.
        // (In the overview windows take no clicks: the one drawn under the pointer there.)
        val under = if (overviewShown()) viewUnderPointer() else caulis.desktop.let { d -> d.windowAt(d.pointerX, d.pointerY) }?.let(::viewOf)
        // (In the overview windows are not resized: they are seen from afar.)
        if (gesture.kind == moveResize[2] && overviewShown()) {
            log.info { "Resizing is off in the overview" }
            return true
        }
        val view = under?.also { if (!it.isFocused()) it.focus() } ?: findFocusedView()
        if (view != null && view.isFloat(state)) return enter { MoveResizeFloatingOverlay(this, view) }
        // On screens: the window's edges by the quarter grabbed, within its screen.
        if (view != null && view.isTiled(state) && Screens.on() && gesture.kind == moveResize[2]) {
            val d = caulis.desktop
            val (ex, ey) = shownArea(view)?.let { grabbedEdges(it, d.pointerX, d.pointerY) } ?: (1 to 1)
            return enter { ScreenResizeOverlay(this, view, ex, ey) }
        }
        if (view != null && view.isTiled(state)) return enter { MoveResizeOverlay(this, view) }
    }
    val swipe = confGestureBindingSwipe()
    if (hasModifier(swipe[0]) && gesture.kind == swipe[1]) {
        log.trace { "...Swipe" }
        return enter { SwipeOverlay(this) }
    }
    if (!state.workspaceState(activeWorkspace()).isInOverview()) {
        val zoom = confGestureBindingSwipeToZoom()
        if (hasModifier(zoom[0]) && gesture.kind == zoom[1]) {
            log.trace { "...SwipeToZoom" }
            return enter { SwipeToZoomOverlay(this) }
        }
    }
    val launcher = confGestureBindingLauncher()
    if (hasModifier(launcher[0]) && gesture.kind == launcher[1]) {
        log.trace { "...Launcher" }
        return enter { LauncherOverlay(this) }
    }
    return false
}

/**
 * A gesture of gestures.on: once the fingers have gone far enough one way, the binding for
 * that way runs (once); a way no binding has goes on as newm's own gesture of that kind
 * (zooming, ...). Ended before: the binding for any way, if there is one.
 */
internal class GestureChooser(private val layout: Layout, private val gesture: NewmGesture, private val bindings: List<Map<String, Any?>>) {
    private var decided = false

    init {
        gesture.listener(GestureListener(::update, ::end))
    }

    private fun update(values: Map<String, Double>) {
        if (decided) return
        val dx = values["delta_x"] ?: 0.0
        val dy = values["delta_y"] ?: 0.0
        // (A twentieth of a screen: not a twitch of the fingers.)
        if (maxOf(Math.abs(dx), Math.abs(dy)) < 0.05) return
        decided = true
        val way = if (Math.abs(dx) > Math.abs(dy)) (if (dx > 0) "right" else "left") else (if (dy > 0) "down" else "up")
        val binding = bindings.firstOrNull { it["direction"] == way } ?: bindings.firstOrNull { it["direction"] == null }
        if (binding != null) run(binding, way)
        else {
            log.trace { "Gesture ${gesture.kind} $way: no own binding, newm's own" }
            layout.builtinGesture(gesture)
        }
    }

    private fun end() {
        if (decided) return
        decided = true
        bindings.firstOrNull { it["direction"] == null }?.let { run(it, "any way") }
    }

    private fun run(binding: Map<String, Any?>, way: String) {
        log.info { "Gesture ${gesture.kind} $way: the configuration's own" }
        @Suppress("UNCHECKED_CAST")
        val action = binding["action"] as? (Layout) -> Unit ?: return
        try {
            action(layout)
        } catch (e: Exception) {
            log.warn("The gesture ${gesture.kind} $way failed: $e", e)
        }
    }
}
