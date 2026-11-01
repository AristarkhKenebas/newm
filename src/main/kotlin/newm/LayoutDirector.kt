package newm

// Layout's part: where each window is drawn, as Caulis asks a WindowDirector.

import dev.caulis.core.Monitor
import dev.caulis.core.OverlayCanvas
import dev.caulis.core.Window
import dev.caulis.core.WindowDirector
import dev.caulis.core.WindowPlace
import dev.caulis.core.WindowRequest
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import dev.caulis.wm.Caulis

private val log = Logger("layout")

// Where each view is drawn: newm's downstream state of it, as Caulis places windows.
private const val FRAME_WORK_NANOS = 2_000_000L

internal fun Layout.director() = object : WindowDirector {
    // Windows of Caulis's scratchpads (caulis.scratchpad(...) in the configuration) are the
    // desktop's: they slide in above newm's wall and away again (newm issue 70).
    // A window a rule sends into a special workspace is not newm's either: it opens straight
    // in there (newm placing it first would move the wall's windows and the view for nothing).
    override fun manages(window: Window): Boolean = caulis.desktop.scratchpadOf(window) == null && !specials.opensInSpecial(window)

    // A window of a hidden wall is not asked for: a scene costs what is on screen, however many walls there are.
    // (No view yet, or not shown yet: it is opening, and placing it is how that goes on.)
    override fun onScreen(window: Window): Boolean {
        val view = viewsByWindow[window] ?: return true
        return !view.mapped || walls.shows(view)
    }

    override fun place(window: Window, now: Long): WindowPlace? {
        val view = viewsByWindow.getOrPut(window) {
            View(this@director, window, nextHandle++).also { views[it.handle] = it }
        }
        val up = Up(window, window === caulis.desktop.focusedWindow)
        val previous = view.upState
        // (A view that cannot be placed — a broken rule, a bug — is hidden, never left where
        // Caulis would put it: outside the layout and the lock screen. Told once.)
        val down = try {
            view.process(up)
        } catch (e: Exception) {
            if (brokenViews.add(view.handle)) log.error("$view cannot be placed: hidden", e)
            return null
        }
        // The program asked to draw at the size newm wants.
        val (w, h) = down.size
        if (w > 0 && h > 0 && requestedSize[window] != w to h) {
            requestedSize[window] = w to h
            down.floating?.let { window.tiled = !it }
            window.configure(w, h)
        } else if (previous != null && previous.size != up.size && up.size != requestedSize[window]) {
            view.onResized(up.size.first, up.size.second, clientLeading = true)
        }
        return placeOf(down, up.size, steady = !animating && !view.animating, wall = walls.placing(view, now))
    }

    // The closing window's last picture fades away over what takes its place (the animation "windowClosing").
    override fun closing(window: Window, place: WindowPlace): dev.caulis.core.WindowClosing? {
        val view = viewsByWindow[window] ?: return null
        if (view.isPanel() || !view.mapped || !walls.shows(view)) return null
        val anim = NewmAnimations["windowClosing"]
        if (!anim.on) return null
        val style = anim.style?.let(FadeStyle::parse) ?: FadeStyle(0f, 0.96f)
        val look = dev.caulis.core.WindowAnimation.fade() + dev.caulis.core.WindowAnimation.scale(style.smallest.toDouble().coerceIn(0.01, 1.0)) + dev.caulis.core.WindowAnimation.slide(0, -Math.round(style.rise))
        log.trace { "${view.appId} closes: its last picture goes in ${anim.millis} ms" }
        return dev.caulis.core.WindowClosing(anim.millis, anim.curve, look)
    }

    override fun decorate(window: Window, place: WindowPlace, canvas: OverlayCanvas, above: Boolean) {
        if (above) return
        // Only on its own monitor, as the window it goes with (clipped there): not on the one next to it.
        val view = viewsByWindow[window]
        if (place.clip != null && view != null) walls.wallOf(view)?.outputs?.singleOrNull()?.let(canvas::onlyOn)
        // What is behind it blurred (a see-through terminal), if its rule says so.
        viewsByWindow[window]?.blur?.let { (size, passes) ->
            val area = place.clip?.let { place.rect.intersect(it) } ?: place.rect
            canvas.blur(area, radius = place.cornerRadius ?: 0f, size = size, passes = passes)
        }
        val focused = focusBorders.currentView
        if (focused?.window === window && focused.wantsFocusBorder) focusBorders.draw(place, canvas)
        // (One wanting attention, not focused: its own border, if focus { urgentColor } says one.)
        else if (window.urgent && viewsByWindow[window]?.wantsFocusBorder == true) focusBorders.drawUrgent(place, canvas)
    }

    // Asked once a frame: the layout's own state of this frame (pywm processed it every frame).
    override fun animating(now: Long): Boolean {
        // Once a frame, not once per screen's refresh: two screens' refreshes of one moment
        // make one frame of everything below.
        val severalScreens = (desktopOrNull()?.monitors?.size ?: 1) > 1
        if (severalScreens && frameWorkAt != 0L && now - frameWorkAt < FRAME_WORK_NANOS) return frameWorkMoving
        frameWorkAt = now
        return frameWork(now).also { frameWorkMoving = it }
    }

    private var frameWorkAt = 0L
    private var frameWorkMoving = false

    private fun frameWork(now: Long): Boolean {
        for (action in frameActions.toList()) {
            try {
                action()
            } catch (e: Exception) {
                log.error("Unexpected in a frame's action", e)
            }
        }
        layoutDown = processFrame(reducer(state))
        walls.everyFrame(now)
        specials.everyFrame(overviewShown())
        // A monitor got another mode, scale or place (Caulis says nothing of it): workspaces anew.
        val geometry = geometryNow()
        if (geometry != lastGeometry) {
            if (lastGeometry != null) {
                log.info { "Monitors changed (mode, scale or place): workspaces made anew" }
                caulis.post { onLayoutChange() }
            }
            lastGeometry = geometry
        }
        // A bar program came, went or changed its height: windows make way anew.
        val usable = desktopOrNull()?.monitors?.map { it.usableArea }
        if (usable != lastUsable) {
            if (lastUsable != null) animateTo({ s -> null to s.copy() }, "camera")
            lastUsable = usable
        }
        val moving = constantDamage > 0 || walls.sliding || animating || focusBorders.animating || views.values.any { it.animating } ||
            topBars.any { it.animating } || bottomBars.any { it.animating }
        if (moving) log.trace {
            "Moving: " + listOfNotNull("damage $constantDamage".takeIf { constantDamage > 0 }, "layout".takeIf { animating }, "borders".takeIf { focusBorders.animating },
                views.values.filter { it.animating }.takeIf { it.isNotEmpty() }?.joinToString(prefix = "views ") { it.handle.toString() },
                "bars".takeIf { topBars.any { it.animating } || bottomBars.any { it.animating } }).joinToString()
        }
        return moving
    }

    override fun requested(window: Window, request: WindowRequest, on: Boolean): Boolean {
        val view = viewsByWindow[window] ?: return true
        if (request == WindowRequest.FULLSCREEN) view.onFullscreenRequest(on)
        return true // (maximize and minimize: newm has neither)
    }

    override fun moveRequested(window: Window): Boolean = true

    override fun resizeRequested(window: Window, edges: Int): Boolean = true

    // The special workspace shows on the monitor worked on: the focused window's, or the pointer's.
    override fun workMonitor(): Monitor? = activeWorkspace().outputs.firstOrNull { it != null }
}

// A view's downstream state as Caulis places windows: its box, the part shown (the mask,
// within its workspace), how strongly, in which order, and whether it takes input.
// [wall]: its wall is on its way now: moved and faded with it, and shown only on its monitor.
internal fun Layout.placeOf(down: ViewDown, drawn: Pair<Int, Int>? = null, steady: Boolean = true, wall: WallPlacing? = null): WindowPlace? {
    var b = down.box
    if (b.w <= 0.0 || b.h <= 0.0) return null
    if (wall != null) b = Box(b.x + wall.look.dx, b.y + wall.look.dy, b.w, b.h)
    // The program drew another size than asked: stretched to its place, as newm (pywm) did;
    // with view { fitDrawnSize }: its picture at its own shape (zoomed as the view is) in the
    // middle of its place, made smaller to fit when bigger. (Not while moving: there the
    // picture follows the place until the program catches up.)
    val tileBox = b
    val asked = down.size
    var cut = false
    // Being resized: its picture at its own size from the top left, cut to the gliding place.
    if (down.resizeScale > 0.0 && drawn != null && drawn.first > 0 && drawn.second > 0) {
        b = Box(b.x, b.y, drawn.first * down.resizeScale, drawn.second * down.resizeScale)
        cut = true
    } else if (confFitDrawnSize() && drawn != null && asked.first > 0 && asked.second > 0 && drawn.first > 0 && drawn.second > 0 && drawn != asked &&
        // (Bigger than asked, it will stay so: fitted while the view moves too, never stretched to
        // its place and back — a harmonica. Smaller: it is catching up, it follows its place.)
        (steady || drawn.first >= asked.first && drawn.second >= asked.second)
    ) {
        val sx = b.w / asked.first
        val sy = b.h / asked.second
        var w = drawn.first * sx
        var h = drawn.second * sy
        // Bigger than its place: made smaller as a whole to fit it (never cut, never wider or
        // taller than it is: only shrunk, which stays sharp).
        val fit = minOf(1.0, b.w / w, b.h / h)
        w *= fit
        h *= fit
        b = Box(b.x + (b.w - w) / 2, b.y + (b.h - h) / 2, w, h)
        cut = true
    }
    // While locked, only the lock screen's views are shown and take input.
    val lockHidden = if (down.lockEnabled) 0.0 else layoutDown.lockPerc
    val alpha = (down.opacity * (1.0 - lockHidden) * (wall?.look?.alpha ?: 1.0)).coerceIn(0.0, 1.0)
    if (alpha <= 0.0) return null
    var clip: Rect? = null
    if (down.mask != Box.NO_MASK) {
        val m = down.mask
        clip = Rect(Math.floor(tileBox.x + m.x).toInt(), Math.floor(tileBox.y + m.y).toInt(), Math.ceil(m.w).toInt(), Math.ceil(m.h).toInt())
    }
    down.workspace?.let { ws ->
        val wsRect = Rect(ws.x.toInt(), ws.y.toInt(), ws.w.toInt(), ws.h.toInt())
        clip = (clip ?: wsRect).intersect(wsRect) ?: return null // (outside its workspace: not shown)
    }
    wall?.area?.let { a -> clip = (clip ?: a).intersect(a) ?: return null }
    if (cut) {
        val t = Rect(Math.floor(tileBox.x).toInt(), Math.floor(tileBox.y).toInt(), Math.ceil(tileBox.w).toInt(), Math.ceil(tileBox.h).toInt())
        clip = (clip ?: t).intersect(t) ?: return null
    }
    if (clip?.let { it.width <= 0 || it.height <= 0 } == true) return null
    return WindowPlace(
        b.x, b.y, b.w, b.h, alpha = alpha.toFloat(), cornerRadius = down.cornerRadius.toFloat(), clip = clip,
        z = down.zIndex, takesInput = down.acceptsInput && lockHidden == 0.0 && (confOverviewInput() || !overviewShown()) && wall?.takesInput != false,
    )
}

/** The size [window] was asked to draw at last (null: none asked yet). */
internal fun Layout.askedSize(window: Window): Pair<Int, Int>? = requestedSize[window]

/** Where [view]'s window shows in the layout's state now: its place cut by its clip (null: not shown). */
internal fun Layout.shownArea(view: View): Rect? {
    val up = view.upState ?: return null
    val p = placeOf(view.reducer(up, state)) ?: return null
    val rect = Rect(Math.floor(p.x).toInt(), Math.floor(p.y).toInt(), Math.ceil(p.width).toInt(), Math.ceil(p.height).toInt())
    return p.clip?.let { rect.intersect(it) } ?: rect
}
