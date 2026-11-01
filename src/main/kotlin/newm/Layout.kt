package newm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import dev.caulis.core.Monitor
import dev.caulis.core.Window
import dev.caulis.core.WindowDirector
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import dev.caulis.wm.Caulis
import kotlin.math.max

private val log = Logger("layout")

/**
 * newm's layout.py: the window manager. Every window is a [View] on an endless grid of tiles
 * per workspace (one workspace per group of overlapping monitors); the [state] says where
 * each is and what is in view, and every change is an animation from one state to the next.
 * pywm drew it; here Caulis does, with newm as its WindowDirector.
 */
class Layout(override val caulis: Caulis) : Animate<LayoutDown>(), Animatable, Shell {

    val keyProcessor = KeyProcessor()
    override val dbusEndpoint = DBusEndpoint(this)

    /** What keeps the computer awake besides Wayland (D-Bus, MPRIS, logind), and in words for the bar. */
    override val idleInhibit = IdleInhibitState(this)

    /** newm's own lock screen and launcher. */
    override val panelsUi = Panels(this)
    val authBackend = AuthBackend(this)
    override val panelLauncher = PanelsLauncher(::every) { command, directory -> caulis.spawn(command, directory) }
    internal var gestureProviders: List<GestureProvider> = emptyList()
    internal var cGestures: CGestureProvider? = null

    /** minimap { }: the wall's map in a corner of each monitor. */
    internal val minimap = Minimap(this)
    // A click on the minimap: its button's release is taken too.
    internal var minimapButton: Int? = null

    // overview { drag }: where the left button went down on a window in the overview (x, y), until it is a click or a drag.
    internal var overviewPress: Pair<Double, Double>? = null
    // A drag of the overview started: the gesture it makes moves the window without Super.
    internal var overviewDragging = false

    override var workspaces: List<Workspace> = listOf(Workspace(null, 0, 0, 1280, 720).also { it.handle = 0 })
        internal set

    // (See barsLookSoon.)
    internal var barsFollow = false
    internal var barsLookPending = false

    override var state = LayoutState(this)
        internal set(value) {
            field = value
            barsLookSoon()
        }

    override var overlay: Overlay? = null
        internal set

    override val focusBorders = FocusBorders(this)

    // The numbered walls (Super+digit): those shown are [workspaces].
    internal val walls = Walls(this)

    // Hyprland's special workspaces (Caulis's), above the wall.
    internal val specials = NewmSpecialWorkspaces(this)
    internal var backgrounds: List<Background> = emptyList()
    // (Compose state: the bars' parts follow when a reload makes them anew.)
    internal var topBars: List<Bar> by androidx.compose.runtime.mutableStateOf<List<Bar>>(emptyList())

    /** How far down from a monitor's top the top bar reaches (0: none), for what must stay below it. */
    override fun topBarReach(): Int = topBars.mapNotNull { bar -> bar.place()?.let { it.bottom - bar.monitor.area.y } }.maxOrNull() ?: 0
    internal var bottomBars: List<Bar> by androidx.compose.runtime.mutableStateOf<List<Bar>>(emptyList())

    /** The wallpaper's most telling colour (the colours are made from it), once it was read. */
    override var wallpaperSeed: dev.caulis.render.Color? = null

    /** newm's own bars now (top and bottom, every monitor). */
    override fun barsNow(): List<Bar> = topBars + bottomBars

    /** What newm's bars share: the tray, the computer's state, the popups (started with the first islands bar). */
    override val barModel: newm.bar.BarModel = newm.bar.BarModel(this)
    internal val corners = Corners(this)
    internal var wallpaper: Pair<String?, Wallpaper?>? = null
    internal val queue = LayoutQueue(this)

    internal var idleInhibitUser = false

    /** Caffeine: the screen stays on (no dimming, locking or sleeping) until then (Long.MAX_VALUE: until turned off); null: off. */
    override var caffeineUntil by androidx.compose.runtime.mutableStateOf<Long?>(null)
        internal set
    override val caffeineOn: Boolean get() = caffeineUntil?.let { it > System.currentTimeMillis() } == true

    /** Caffeine for [minutes] (0: until turned off; null: off now). */
    override fun caffeine(minutes: Int?) {
        caffeineUntil = minutes?.let { if (it <= 0) Long.MAX_VALUE else System.currentTimeMillis() + it * 60_000L }
        log.info { if (minutes == null) "Caffeine off" else if (minutes <= 0) "Caffeine on" else "Caffeine for $minutes min" }
    }

    // The workspace the cursor is on, and the one a focused view overrides it with.
    internal var activeWorkspacePair: Pair<Workspace, Workspace?> = workspaces[0] to null

    // pywm's part: the views by handle, and by window.
    internal val views = LinkedHashMap<Int, View>()
    internal val viewsByWindow = java.util.IdentityHashMap<Window, View>()
    internal var nextHandle = 1
    internal var constantDamage = 0
    internal var modifiers = 0
    // The mouse's buttons and wheels (mouse { }), and the radial menu.
    internal val mouse = MouseBindings(this)
    internal val requestedSize = java.util.IdentityHashMap<Window, Pair<Int, Int>>()
    // Views whose placing failed (told once each).
    internal val brokenViews = HashSet<Int>()
    // The view with the focus now, and the one that had it when its window closed.
    internal var focusedView: View? = null
    internal var closingFocused: View? = null
    internal var lostFocus: Pair<Window, Double>? = null
    internal var focusedWindowNow: Window? = null

    /** The last view with the focus that was shown then (the one a new window opens beside, or is a child of). */
    internal var lastShownFocused: View? = null
        get() = field?.takeIf { !it.destroyed }
    /** The layout's state of this frame (the lock screen's and the launcher's way in). */
    override var layoutDown = LayoutDown(0.0)
        internal set

    // The monitors' room left by bar programs, as last seen.
    internal var lastUsable: List<dev.caulis.geometry.Rect>? = null
    // The monitors' places, sizes and scales, as the workspaces were made for them.
    internal var lastGeometry: List<Triple<String, dev.caulis.geometry.Rect, Double>>? = null

    /** Counted up each time the workspaces are made anew (an animation made before is told by it). */
    internal var layoutGeneration = 0
        internal set

    internal fun geometryNow() = desktopOrNull()?.monitors?.map { Triple(it.name, it.area, it.scale) }

    init {
        caulis.director = director()
        caulis.onKey { key -> onKeyInput(key) }
        caulis.onPointerMotion { dx, dy -> onMotion(now().toMillis(), dx, dy) }
        caulis.onPointerButton { button, pressed -> onButton(now().toMillis(), button, pressed) }
        caulis.onScroll { vertical, value, steps -> mouse.scroll(vertical, steps) || onAxis(now().toMillis(), vertical, value) }
        caulis.onGesture { gesture -> onTouchpadGesture(gesture) }
        // (Not while Caulis is taking everything down at the end: the desktop is gone then, and
        // nothing is left to rearrange.)
        caulis.onWindowClosed { window -> if (caulis.isRunning) viewsByWindow[window]?.destroy() }
        caulis.onFocusChanged { window ->
            // The focused view, and the one that had it while it closes (Caulis moves the focus
            // on before newm hears of the window closing).
            val before = focusedView
            if (before != null && !before.window.mapped) closingFocused = before
            // (Caulis may move the focus on while the closing window still counts as mapped: the
            // one that lost it just now, for destroyView.)
            val beforeWindow = focusedWindowNow
            if (beforeWindow != null && window !== beforeWindow) lostFocus = beforeWindow to now()
            focusedWindowNow = window
            focusedView = window?.let(::viewOf)
            // (A window not shown yet — Caulis focuses a new one at once — is not where the next one opens beside.)
            focusedView?.takeIf { state.findViewOrNull(it) != null }?.let { lastShownFocused = it }
            for (v in views.values.toList()) v.onFocusChange()
            focusHistory.focused(focusedView)
            focusedView?.let(::endMaximizeFor)
            walls.focusCame(window, before, beforeWindow)
        }
        caulis.onMonitorAdded { onLayoutChange() }
        caulis.onMonitorRemoved { onLayoutChange() }
        caulis.onSleep { onSleep() }
        // One lock screen: newm's (or the configuration's locker), never Caulis's swaylock as well.
        // Shown: newm's once it covers the screen, a locker program's once it locked the session
        // (ext-session-lock) — sleep waits for that (lock { sleepWait }), and it is not locked twice.
        caulis.locker(shows = { lockScreenShows() }) { ensureLocked() }
        caulis.onWake { onWakeup() }
        // Idle: Caulis says when nobody is there (programs that keep the screen on hold it off),
        // newm counts the seconds and goes through energy.idle_times.
        caulis.onIdle(1, resume = { idleSince = null; onIdle(0.0, false) }) { idleSince = now() - 1.0 }
        caulis.onStart { caulis.every(1000) { idleTick() } }
        caulis.onStart { main() }
        // view { rules } may send windows into special workspaces too (as Caulis' rules do).
        caulis.onStart { specials.takeOverRules() }
        // Windows in special workspaces look as the wall's (Caulis draws them: newm's corners, border, rules).
        caulis.effectsFor { window, fx -> specials.effectsOf(window, fx) }
    }

    // --- pywm's part ---------------------------------------------------------------------------

    /** Runs [action] every [millis] on the compositor's thread; close the result to stop. */
    override fun every(millis: Long, action: () -> Unit): AutoCloseable = caulis.every(millis) { action() }

    /** The view of [window] (made when it is first placed). */
    override fun viewOf(window: Window): View? = viewsByWindow[window]

    override fun focusWindow(window: Window) {
        // (A window waiting for a modal dialog: Caulis gives the dialog the focus.)
        caulis.desktop.focus(window)
    }

    /** Draws anew. */
    override fun damage() {
        desktopOrNull()?.requestRedraw()
    }

    // What runs once a drawn frame (an overlay following the fingers): paced by the screen.
    internal val frameActions = ArrayList<() -> Unit>()

    /**
     * Runs [action] once every drawn frame (the screen's own pace), until the result is closed;
     * frames are drawn meanwhile. Close it on every way the caller ends.
     */
    fun everyFrame(action: () -> Unit): AutoCloseable {
        frameActions += action
        enterConstantDamage()
        var closed = false
        return AutoCloseable {
            if (!closed) {
                closed = true
                frameActions -= action
                exitConstantDamage()
            }
        }
    }

    // Since when frames are held on without pause (seconds), and whether that was told.
    internal var framesHeldSince: Double? = null
    internal var framesHeldTold = false

    // Frames held on for long (an enter without its exit somewhere): every monitor is drawn
    // every refresh then. Said once, with who holds them.
    internal fun watchHeldFrames() {
        if (constantDamage <= 0) {
            if (framesHeldTold) log.info { "Frames are no longer held on" }
            framesHeldSince = null
            framesHeldTold = false
            return
        }
        val since = framesHeldSince ?: now().also { framesHeldSince = it }
        if (!framesHeldTold && now() - since > FRAMES_HELD_WARN_SECONDS) {
            framesHeldTold = true
            val who = listOfNotNull(
                overlay?.let { "overlay ${it::class.simpleName}" },
                "queue".takeIf { queue.ticking },
                "${frameActions.size} frame actions".takeIf { frameActions.isNotEmpty() },
                views.values.filter { it.holdsFrames }.takeIf { it.isNotEmpty() }?.joinToString(prefix = "views ") { it.handle.toString() },
            )
            log.warn("Frames held on for over $FRAMES_HELD_WARN_SECONDS s (count $constantDamage): ${who.joinToString().ifEmpty { "nobody known" }}")
        }
    }

    /** Whether the layout's queue ticks now (asleep at idle). */
    internal val queueTicking: Boolean get() = queue.ticking

    /** How many hold frames on without pause now (0 at idle). */
    internal val framesHeld: Int get() = constantDamage

    fun enterConstantDamage() {
        constantDamage++
        damage()
    }

    fun exitConstantDamage() {
        constantDamage = max(0, constantDamage - 1)
    }

    // newm's own lock: shown (or coming, going), or in force for Caulis.
    internal fun isLocked(): Boolean = state.lockPerc > 0.0 || caulis.desktop.lockedInternally

    // The desktop, once the compositor runs.
    internal fun desktopOrNull(): dev.caulis.core.Desktop? = try {
        caulis.desktop
    } catch (_: IllegalStateException) {
        null
    }

    // --- setup -----------------------------------------------------------------------------------

    // The monitors the bars and backgrounds were made for last (the same objects).
    internal var widgetsMonitors: List<Monitor> = emptyList()

    // The workspaces (layoutGeneration) the bars were made for.
    internal var barsGeneration = -1

    fun reducer(state: LayoutState): LayoutDown = LayoutDown(state.lockPerc, state.launcherPerc)

    override fun animate(oldState: LayoutState, newState: LayoutState, dt: Double, curve: dev.caulis.core.Curve) {
        startAnimation(LayoutDownInterpolation(fromHere(reducer(oldState)), reducer(newState)), dt, curve)
    }

    /** The layout's own state of this frame (its director asks once a frame). */
    internal fun processFrame(defaultState: LayoutDown): LayoutDown = process(defaultState)

    override fun flushAnimation() = flushAnimationOwn()

    override fun blended(from: LayoutDown, to: LayoutDown, at: Double, carried: Double) =
        LayoutDown(from.lockPerc + (to.lockPerc - from.lockPerc) * at, from.launcherPerc + (to.launcherPerc - from.launcherPerc) * at)

    override fun animDamage() = damage()

    /** Animates to what [reducer] gives, [duration] seconds (newm's own way, a straight line). */
    fun animateTo(reducer: Reducer, duration: Double, then: (() -> Unit)? = null, overlaySafe: Boolean = false) {
        queue.push(Animation(this, reducer, duration, then, overlaySafe))
    }

    /** Animates to what [reducer] gives as [animation] says (off: there at once). */
    fun animateTo(reducer: Reducer, animation: dev.caulis.core.ResolvedAnimation, then: (() -> Unit)? = null, overlaySafe: Boolean = false) {
        queue.push(Animation(this, reducer, animation.seconds, then, overlaySafe, animation.curve))
    }

    /** Animates to what [reducer] gives as the animation [name] says (see [NewmAnimations]). */
    fun animateTo(reducer: Reducer, name: String, then: (() -> Unit)? = null, overlaySafe: Boolean = false) =
        animateTo(reducer, NewmAnimations[name], then, overlaySafe)

    /** The time (seconds) and curve of the animation that started last (what its reducer starts goes along). */
    internal var runningAnimation: Pair<Double, dev.caulis.core.Curve> = 0.0 to dev.caulis.core.Curve.LINEAR

    fun update(newState: LayoutState) {
        state = newState
        keepWalls(newState)
        damage()
        // Fullscreen left another way (the view moved, a gesture zoomed): the programs told so too,
        // or a browser stays without its tabs and address bar in an ordinary tile.
        if (toldFullscreen.isNotEmpty() || fullscreenComing.isNotEmpty()) {
            fullscreenComing.removeIf { it.destroyed }
            for (v in fullscreenComing.toList()) {
                if (newState.findViewOrNull(v)?.second?.isFullscreen() == true) {
                    fullscreenComing -= v
                    toldFullscreen += v
                }
            }
            for (v in toldFullscreen.toList()) {
                val wsState = newState.findViewOrNull(v)?.second
                if (wsState == null || !wsState.isFullscreen()) {
                    toldFullscreen -= v
                    if (!v.destroyed) v.setFullscreen(false)
                }
            }
        }
    }

    // The views told they are fullscreen (newm's fullscreen of their workspace).
    internal val toldFullscreen = LinkedHashSet<View>()
    internal val fullscreenComing = LinkedHashSet<View>()

    // (Only what can be seen: the windows of hidden walls have nothing to animate.)
    internal fun allAnimates(): List<Animatable> = listOf(this) + views.values.filter(walls::shows) + backgrounds + topBars + bottomBars + focusBorders

    fun doFlushAnimation() = (allAnimates() + views.values).forEach(Animatable::flushAnimation)

    /** Every animated part starts towards [newState]. */
    internal fun animateAll(newState: LayoutState, duration: Double, curve: dev.caulis.core.Curve = dev.caulis.core.Curve.LINEAR) {
        for (a in allAnimates()) a.animate(state, newState, duration, curve)
    }

    /** Some part is on its way (an animation was replaced and not flushed). */
    internal fun animatingNow(): Boolean = animating || allAnimates().any { it is Animate<*> && it.animating }

    fun finalTimeAll(): Double? = (allAnimates().filterIsInstance<Animate<*>>() + listOf(this)).mapNotNull { it.finalTime() }.maxOrNull()

    // --- utilities ---------------------------------------------------------------------------------

    override fun toString() = "<Layout>"

    fun debugStr(): String = buildString {
        append("$this\n  $state\n\n")
        for (w in workspaces) append("$w\n      ${state.workspaceState(w)}\n")
        for ((i, v) in views) {
            val found = state.findViewOrNull(v)
            append("%2d: %s on workspace %d\n      %s\n".format(i, v, found?.third ?: -1, found?.first))
            // The size it was asked for and the one it drew (they differ: it is fitted or shrunk).
            append("      asked ${requestedSize[v.window]?.let { "${it.first}x${it.second}" } ?: "-"}, drawn ${Up(v.window, false).size.let { "${it.first}x${it.second}" }}\n")
        }
    }

    internal val warnedPlacement = HashSet<String>()

    // --- idle, sleep -----------------------------------------------------------------------------

    // Since when nobody has been there (null: someone is).
    internal var idleSince: Double? = null
    // What of the idle stages happened since someone was last there ("idle", "idle-lock", ..., "after:<n>").
    internal val idleDone = HashSet<String>()
    internal var screensOff = false

    // --- overlays ----------------------------------------------------------------------------------

    // The overlay going away now (its exit animation runs): it is destroyed once, not again.
    internal var destroyingOverlay: Overlay? = null

    // --- views going -------------------------------------------------------------------------------

    // The monitor with the pointer.
    internal fun activeMonitor(): Monitor? = desktopOrNull()?.let { d -> d.monitors.firstOrNull { m -> d.pointerX >= m.area.x && d.pointerX < m.area.right && d.pointerY >= m.area.y && d.pointerY < m.area.bottom } }

    /** The windows left out when the session came back (more than session { maxWindows }): opened now. */
    fun restoreRest() = session.restoreRest()

    override fun launchApp(cmd: String) {
        exitOverlay()
        caulis.launch(cmd)
    }

    fun isViewOnWorkspace(view: View, workspace: Workspace?): Boolean {
        if (workspace == null) return true
        val wsHandle = state.findViewOrNull(view)?.third ?: return false.also { log.warn("Missing state: $this") }
        return workspace.handle == wsHandle
    }

    // --- what the bars, panels and services ask for (Shell) ---------------------------------------

    override fun exitOverlay() {
        log.trace { "Going to exit overlay..." }
        val o = overlay ?: return log.trace { "...aborted" }
        if (o === destroyingOverlay) return log.trace { "...already going" }
        log.trace { "...destroy" }
        destroyingOverlay = o
        o.destroy()
    }

    /** The launcher, or (open already) away with it. */
    override fun enterLauncherOverlay() {
        if (overlay is LauncherOverlay) exitOverlay() else enterOverlay(LauncherOverlay(this))
    }

    /** A screenshot: the chooser (a part of the screen first, as Super+Shift+S on Windows). */
    override fun screenshot() = shotsNow().choose()

    override fun focusView(view: View) {
        if (walls.reveal(view)) return
        animateTo({ s ->
            view.focus()
            null to s.focusingView(view)
        }, "camera")
    }

    /** The next (or, with -1, the previous) window in turn (CRAG666's cycle_views, newm PR #180). */
    override fun cycleViews(steps: Int, activeWorkspace: Boolean) = moveNextView(steps, activeWorkspace)

    override fun toggleOverview(onlyActiveWorkspace: Boolean) {
        animateTo({ s ->
            val overview = if (onlyActiveWorkspace) !s.workspaceState(activeWorkspace()).isInOverview() else !s.allInOverview()
            // Leaving it: the window under the pointer is the one chosen (Super, a look, the
            // pointer on another, Super again), else the focused one.
            val focused = if (!overview) (viewUnderPointer()?.also { if (!it.isFocused()) it.focus() } ?: findFocusedView()) else null
            null to s.withOverviewSet(overview, if (onlyActiveWorkspace) activeWorkspace() else null, focused)
        }, "overview")
    }

    /** Starts [command] inside newm (as in a shell). */
    override fun launch(command: String) = caulis.launch(command)

    override fun closeFocusedView() {
        views.values.firstOrNull { it.isFocused() }?.close()
    }

    /** The view onto the next screen ([by] 1) or the one before (-1), its first window focused. */
    override fun focusScreen(by: Int) {
        if (!Screens.on()) return basicMove(if (Screens.down()) 0 else by, if (Screens.down()) by else 0)
        val ws = activeWorkspace()
        val wsState = state.workspaceState(ws)
        val screens = wsState.readScreens()
        val cell = findFocusedView()?.let { wsState.viewStateOrNull(it)?.screen } ?: Screens.cellAt(wsState.i + .5, wsState.j + .5)
        val k = screens.indexOfFirst { it.cell == cell }
        // (In reading order; from the view on no screen: the first one after it, or before.)
        val target = (if (k >= 0) screens.getOrNull(k + by) else {
            val after = screens.indexOfFirst { Screens.READING.compare(it.cell, cell) > 0 }.let { if (it < 0) screens.size else it }
            screens.getOrNull(if (by > 0) after + by - 1 else after + by)
        })?.windows?.firstOrNull() ?: return
        views[target]?.let(::focusView)
    }

    override fun trustedUnlock() {
        if (isLocked()) {
            log.info { "Unlocked" }
            caulis.desktop.unlockInternally()
            lockAnimating = false
            panelsUi.unlocked()
            safelyEnterMode(null)
            animateTo({ s -> null to s.copy(lockPerc = 0.0, backgroundOpacity = 1.0) }, "lock")
        }
    }

    override fun terminate() {
        // session { restoreAtLogin }: the windows kept for the next login (`restart keep` kept them already).
        if (!restartRequested && session.keepsForLogin) session.save(reason = "login")
        animateTo({ s -> s.copy(final = true) to s.copy(final = true, backgroundOpacity = 0.0) }, NewmAnimations.resolveSeconds("quit", confBlendT()), ::terminateNow)
    }

    override fun command(cmd: String, arg: String?): String? = runCommand(cmd, arg)

    override fun ensureLocked(anim: Boolean, dim: Boolean) = lockTheScreen(anim, dim)

    // --- the API for the configuration: 1. getters ---------------------------------------------------

    override fun activeWorkspace(): Workspace = activeWorkspacePair.second ?: activeWorkspacePair.first

    override fun wallChips(monitor: Monitor): List<WallChip> = walls.chips(monitor)

    override fun wallMapShown(): Boolean = walls.barShowsMap()

    override fun goToWall(number: Int) = walls.goTo(number)

    override fun stepWall(by: Int) = walls.step(by)

    fun tiles(workspace: Workspace? = null): List<View> = views.values.filter { it.isTiled(state) && isViewOnWorkspace(it, workspace) }

    fun floats(workspace: Workspace? = null): List<View> = views.values.filter { it.isFloat(state) && isViewOnWorkspace(it, workspace) }

    override fun panels(workspace: Workspace?): List<View> = views.values.filter { it.isPanel() && isViewOnWorkspace(it, workspace) }

    /** Every window's view now (panels too). */
    internal fun viewsNow(): List<View> = views.values.toList()

    /** The windows kept over a restart. */
    override val session by lazy { SessionKeeper(this) }

    fun views(workspace: Workspace? = null): List<View> = views.values.filter { !it.isPanel() && isViewOnWorkspace(it, workspace) }

    override fun findFocusedView(): View? = views.values.firstOrNull { it.isFocused() }

    // --- 2. general purpose ----------------------------------------------------------------------------

    /**
     * Loads the configuration again (as newm's update_config), calling what it is given once
     * the new one is in (later: config.kts is compiled meanwhile); set by main.
     */
    var reloadConfig: (then: () -> Unit) -> Unit = { then -> then() }

    fun updateConfig() {
        reloadConfig {
            setup()
            damage()
            queue.wake() // (every_frame may be configured now)
            confOnReconfigure()()
        }
    }

    // The lock animation is under way (asked again meanwhile: not asked twice).
    internal var lockAnimating = false
    // When the configuration's locker program was last started (milliseconds).
    internal var lockProgramStarted = 0L

    // --- 3. global or workspace state, the viewpoint ------------------------------------------------------

    /**
     * Two windows on one screen: the focused one and its neighbour in its row (right, else
     * left) become halves of the screen — both two tiles tall, seen two by two. Again: back to
     * one tile each, the focused one filling the screen.
     */
    /** The windows by when they had the focus (Super+Tab). */
    internal val focusHistory = FocusHistory(this)

    /** The key whose action runs now (newm's notation, "L-s"), or null (a command, the bar, a gesture). */
    internal var runningKey: String? = null
        internal set

    // Screenshots (made when the compositor runs).
    internal var shots: Shots? = null

    internal fun shotsNow(): Shots = shots ?: Shots(this).also { shots = it }.also { it.apply() }

    /** The clipboard's history (Logo+V): what was copied lately, to copy again. */
    override val clipboardHistory by lazy { ClipboardHistory(this) }

    override fun toggleClipboard() = clipboardHistory.toggle()

    /** The task manager (nothing of it exists while it is closed). */
    internal val taskManager by lazy { TaskManager(this) }

    // The Dock (made the first time it is on).
    private val dockOnce = lazy { Dock(this, { views.values.toList() }, { v -> walls.wallOf(v)?.outputs?.isNotEmpty() == true }) }
    internal val dockMade: Boolean get() = dockOnce.isInitialized()
    internal val dock: Dock get() = dockOnce.value

    /** The keys' help: every key of the configuration and what it does (Logo+/). */
    internal var keyHelpOpen by androidx.compose.runtime.mutableStateOf(false)
    override var keyHelpShown: Boolean
        get() = keyHelpOpen
        set(value) {
            if (value && !keyHelpOpen) keyHelpOpened++
            keyHelpOpen = value
            if (value) keyHelpFade.show() else keyHelpFade.hide()
            // The keyboard to its search while it is open; back to the window after.
            keyHelpHandle?.focus(value)
            keyHelpOpenedOrClosed(value)
            log.info { "The keys' help ${if (value) "opens" else "closes"}" }
        }

    /** How many times the keys' help opened (it reads the keys anew each time). */
    override var keyHelpOpened by androidx.compose.runtime.mutableIntStateOf(0)
        internal set

    override var keyHelpPressed by androidx.compose.runtime.mutableStateOf<String?>(null)

    // The keys' help's widget.
    internal var keyHelpHandle: dev.caulis.compose.ComposeHandle? = null

    /** The keys' help coming and going (done by the compositor). */
    internal val keyHelpFade = newm.bar.Fade("keyHelp", inMillis = 260, outMillis = 180)

    override fun toggleKeyHelp() {
        // (Not over the lock screen: the keyboard stays its own.)
        if (!keyHelpShown && lockShown()) return
        keyHelpShown = !keyHelpShown
    }

    override fun keyHelpEntries(): List<KeyHelpEntry> = keyHelpEntriesNow()

    /** Every key bound now and its words, as the configuration says ("" where it gave none). */
    fun keyHelp(): List<Pair<String, String>> = keyHelpSources().bindings

    /** The screenshot chooser's keys (newm keeps Caulis's). */
    internal fun screenshotChooserKeys(): dev.caulis.screenshot.ChooserKeys = shots?.chooserKeys() ?: dev.caulis.screenshot.ChooserKeys()

    // --- screens (screens { }) ---------------------------------------------------------------------------

    /** The view with [handle] (as config.py's functions know it), if it is still there. */
    fun viewByHandle(handle: Int): View? = views[handle]

    // --- 6. legacy ----------------------------------------------------------------------------------------

    fun closeView() = closeFocusedView()
}

/** Caulis's key mode while newm is locked: no keys of its own (the emergency ones neither). */
const val LOCKED_MODE = "newm-locked"
