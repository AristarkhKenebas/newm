package newm

import dev.caulis.core.Monitor
import dev.caulis.core.Window
import dev.caulis.log.Logger
import kotlin.math.max
import kotlin.math.min

private val log = Logger("view")

/**
 * Wait this long before accepting that view won't accept our requested size (newm's
 * RESIZE_PATIENCE: some clients never answer the first configure before mapping).
 */
private const val RESIZE_PATIENCE = .3

// animations { keepSpeed = false }: a new animation starts from where things are, not going as they went.
internal val confKeepSpeed = configuredValue("animations.keep_speed", true)

/**
 * What newm reads of a window (pywm's view "upstream state"), from the Caulis window: its size
 * and the offset of its visible part (client-side shadows), its size limits, whether it wants
 * to float, has the focus, draws its own decorations.
 */
class Up(window: Window, focused: Boolean) {
    val isMapped = window.mapped
    val size: Pair<Int, Int> = window.visibleRect.let { it.width to it.height }
    val offset: Pair<Int, Int> = window.visibleRect.let { it.x to it.y }
    /** min_w, max_w, min_h, max_h (0: none). */
    val sizeConstraints = intArrayOf(window.minWidth, window.maxWidth, window.minHeight, window.maxHeight)
    val isFloating = window.parent != null || window.fixedSize || window.prefersFloating
    /** Its size cannot change (smallest = largest). */
    val fixedSize = window.fixedSize
    /** An X11 dialog, palette or splash screen. */
    val prefersFloating = window.prefersFloating
    val isFocused = focused
    val showsCsd = !window.serverDecorated
    val fixedOutput: Monitor? = null
}

/** newm's view.py: one window, its place in the layout and how it is shown. */
class View(val wm: Layout, val window: Window, val handle: Int) : Animate<ViewDown>(), Animatable {

    internal var rules: Map<String, Any?> = emptyMap()

    /** False if its rule says "focus": false (no focus border around it). */
    val wantsFocusBorder: Boolean get() = rules["focus"] != false

    /** Blur behind it, from its rule: (how far it spreads, passes), or null. */
    val blur: Pair<Int, Int>?
        get() = (rules["blur"] as? Map<*, *>)?.let { b -> ((b["radius"] as? Number)?.toInt() ?: 6) to ((b["passes"] as? Number)?.toInt() ?: 4) }
    internal var opacity = 1.0

    // State machine
    internal var mapped = false
    var destroyed = false
        private set
    internal var waitingForShow = false

    // Initial state while waiting for map
    internal val initialTime = now()
    internal var initialKind = 0 // 0: panel, 1: layer, 2: float, 3: tiled

    /** It opened floating (else tiled, a panel or a layer). */
    internal val opensFloating: Boolean get() = initialKind == 2
    internal var initialState: ViewDown? = null

    var panel: String? = null

    var upState: Up? = null

    val appId: String get() = window.appId
    val title: String get() = window.title
    val pid: Int get() = window.pid
    val role: String get() = "toplevel"
    val parent: View? get() = window.parent?.let(wm::viewOf)

    // The window that had the focus when this one came (it goes back there when this one closes, if it is its child).
    internal val focusedAtOpen: View? = wm.lastShownFocused

    /**
     * The window this one is a child of, for where it opens and where the focus goes when it
     * closes: its parent (xdg parent, X11 transient), else — windows { childBySameApp } — the
     * window of the same program (connection and app id) that had the focus when it came
     * (Telegram's photo viewer has no parent). Null: a window of its own.
     */
    val childOf: View? get() {
        parent?.let { return it }
        if (!confChildBySameApp()) return null
        val f = focusedAtOpen?.takeIf { !it.destroyed && it !== this } ?: return null
        if (appId.isEmpty() || f.appId != appId || appId in confChildBySameAppExcept()) return null
        return f.takeIf { runCatching { window.sameProgramAs(f.window) }.getOrDefault(false) }
    }

    // Decided once when it opens (the focus moves on afterwards).
    internal var childOfAtOpen: View? = null
    internal var childDecided = false

    /** [childOf] as it was when the window opened (null: a window of its own). */
    internal fun openedAsChildOf(): View? {
        if (!childDecided) {
            childDecided = true
            childOfAtOpen = childOf
            childOfAtOpen?.let { p -> if (parent == null) log.info { "$appId: a window without a parent from the focused window of the same program: its child (${p.handle})" } }
        }
        return childOfAtOpen?.takeIf { !it.destroyed }
    }

    /** Where the focus goes back when this window closes: its parent, or the window focused when it came. Null: none of these. */
    internal fun returnFocusTo(): View? {
        val p = openedAsChildOf() ?: return null
        return p.takeIf { !it.destroyed } ?: focusedAtOpen?.takeIf { !it.destroyed && it !== this }
    }
    val isXwayland: Boolean get() = window.javaClass.name.contains("xwayland", ignoreCase = true)

    override fun toString(): String {
        val up = upState ?: return "<View $handle>"
        return "<View $handle (${parent?.let { "child(${it.handle})" } ?: "root"}): \"${title.replace('"', '\'')}\", $appId, $role, $pid, xwayland=$isXwayland, floating=${up.isFloating}, focused=${up.isFocused}, panel=$panel, size_constraints=${up.sizeConstraints.toList()}>"
    }

    fun isFloat(state: LayoutState): Boolean {
        if (isPanel()) return false
        val s = state.findViewOrNull(this)?.first ?: return false
        return !s.isTiled && !s.isLayer
    }

    fun isTiled(state: LayoutState): Boolean {
        if (isPanel()) return false
        return state.findViewOrNull(this)?.first?.isTiled ?: false
    }

    fun isPanel(): Boolean = panel != null

    // A rule's [value] as two numbers ([1, 2]), or null (told once per window when it is something else).
    internal var badRuleTold = false

    companion object {
        /**
         * The special workspace view { rules } send [window] into (rule(specialWorkspace = "music")),
         * asked before it appears (a view of its own for the rules to look at, not put anywhere).
         */
        /**
         * What view { rules } say for [window] (opacity, blur, focus, ...), asked for a window
         * without a view of newm's (one in a special workspace); empty if none or failing.
         */
        internal fun rulesOf(wm: Layout, window: Window): Map<String, Any?> = try {
            confRulesCallback()(View(wm, window, -1)) ?: emptyMap()
        } catch (e: Exception) {
            log.error("Your windowRule / rules callback failed on $window, in a special workspace: no rules for it", e)
            emptyMap()
        }

        internal fun specialWorkspaceRuleOf(wm: Layout, window: Window): String? = try {
            (confRulesCallback()(View(wm, window, -1))?.get("special_workspace") as? String)?.trim()?.takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            log.error("Your windowRule / rules callback failed on $window, asking for its special workspace", e)
            null
        }
    }

    @Suppress("UNCHECKED_CAST")
    internal fun readRules() {
        try {
            val r = confRulesCallback()(this)
            if (r != null) {
                rules = r
                log.trace { "View $this rules: $rules" }
            } else {
                log.trace { "No rules for view $this" }
            }
            (rules["opacity"] as? Number)?.let { opacity = it.toDouble() }
        } catch (e: Exception) {
            log.error("Your windowRule / rules callback failed on $this: no rules for it", e)
        }
    }

    internal fun workspaceFor(): Workspace {
        var ws = wm.activeWorkspace()
        val output = upState?.fixedOutput
        if (output != null) {
            val wss = wm.workspaces.filter { output in it.outputs }
            if (wss.size != 1) log.warn("Unexpected: Could not find output $output in workspaces") else ws = wss[0]
        }
        return ws
    }

    fun init(): ViewDown {
        if (initialState == null) {
            log.info { "Init: $this" }
            readRules()
        }
        val up = upState ?: return ViewDown()
        val ws = workspaceFor()

        if (pid > 0) panel = wm.panelLauncher.panelForPid(pid)

        val state = if (panel != null && role != "layer") {
            initialKind = 0
            initPanel()
        } else {
            val (floats, sizeHint, _) = decideFloating()
            if (floats) {
                initialKind = 2
                initFloating(up, sizeHint)
            } else {
                initialKind = 3
                initTiled(up, ws)
            }
        }
        initialState = state
        damage()
        // Until show animation starts
        holdDamage()
        return state
    }

    fun show(state: LayoutState): Pair<LayoutState?, LayoutState?> {
        if (mapped) {
            log.warn("$this: shown twice (the second is ignored)")
            return null to null
        }
        if (destroyed) {
            log.trace { "Preventing show of destroyed view" }
            return null to null
        }
        log.info { "Show: $this" }
        releaseDamage()
        readRules()

        val ws = workspaceFor()
        val wsState = state.workspaceState(ws)
        val result = when (initialKind) {
            0 -> showPanel(ws, state, wsState)
            1 -> null to null // (layers: placed by Caulis for now)
            else -> {
                val (_, _, posHint) = decideFloating()
                if (initialKind == 2) showFloating(ws, state, wsState, posHint) else showTiled(ws, state, wsState)
            }
        }
        if (result != (null to null)) {
            mapped = true
            if (isFocused() || initialKind >= 2) wm.lastShownFocused = this
            // (Caulis focused it before it had a place: the order of the focus starts now.)
            if (isFocused()) wm.focusHistory.focused(this)
            // (A window kept over a restart goes back to its place.)
            val shownView = this
            wm.caulis.post { wm.session.shown(shownView) }
            // (misc { swallow }: a window started from a terminal takes its place.)
            wm.caulis.post { Swallowing.shown(wm, shownView) }
        }
        return result
    }

    /** Each frame: how the view is shown now (the animation's state, or the layout's). */
    fun process(up: Up): ViewDown {
        upState = up
        if (mapped) return process(reducer(up, wm.state))

        damage()
        val kind = initialKind
        init()
        val initial = initialState ?: return ViewDown()

        if (kind != initialKind) {
            log.trace { "View $this changed kind: $kind -> $initialKind" }
            return initial
        }

        if (up.size != initial.size && initial.size.first > 0 && initial.size.second > 0 && up.size.first > 0 && up.size.second > 0) {
            if (now() - initialTime < RESIZE_PATIENCE) {
                forceSize()
                return initial
            } else if (!waitingForShow) {
                log.info { "Size negotiation failed - Allowing view custom size ${up.size} (instead of ${initial.size})" }
            }
        }

        if (up.isMapped && !waitingForShow) {
            wm.animateTo({ s -> show(s) }, "windowsIn", null, initialKind <= 1) // overlay_safe for panel and layer
            waitingForShow = true
        }
        return initial
    }

    // --- Animation logic

    fun reducer(up: Up, state: LayoutState): ViewDown {
        val found = state.findViewOrNull(this)
        if (found == null) {
            // Valid: an animation is queued, after which the show animation of this view is queued.
            initialState?.let { return it }
            log.warn("Missing state: $this")
            return ViewDown(size = up.size)
        }
        val (selfState, wsState, wsHandle) = found
        val ws = wm.walls.byHandle(wsHandle) ?: wm.workspaces.first()
        return when {
            panel != null && role != "layer" -> reducerPanel(state, ws)
            selfState.isTiled -> reducerTiled(up, state, selfState, ws, wsState)
            selfState.isLayer -> ViewDown() // (layers: Caulis's own for now)
            else -> reducerFloating(up, state, selfState, ws, wsState)
        }
    }

    override fun animate(oldState: LayoutState, newState: LayoutState, dt: Double, curve: dev.caulis.core.Curve) {
        val up = upState ?: return
        val cur = fromHere(reducer(up, oldState))
        val nxt = reducer(up, newState)
        startAnimation(ViewDownInterpolation(wm, cur, nxt, keptSpeed()), dt, curve)
    }

    // How fast its place was going just now, kept when a new animation takes over (animations { keepSpeed }).
    private fun keptSpeed(): Box = if (confKeepSpeed()) speedOf { it.box } else Box.ZERO

    private var settleSpeed = Box.ZERO

    private fun runningCurve() = wm.runningAnimation.second

    override fun settleLive(seconds: Double, curve: dev.caulis.core.Curve) {
        settleSpeed = keptSpeed()
        super.settleLive(seconds, curve)
    }

    override fun blended(from: ViewDown, to: ViewDown, at: Double, carried: Double): ViewDown {
        val box = from.box.mix(to.box, at).carrying(settleSpeed, carried)
        return to.copy(
            box = box, logicalBox = box,
            mask = if (from.mask == Box.NO_MASK || to.mask == Box.NO_MASK) to.mask else from.mask.mix(to.mask, at),
            opacity = from.opacity + (to.opacity - from.opacity) * at,
            cornerRadius = from.cornerRadius + (to.cornerRadius - from.cornerRadius) * at,
        )
    }

    override fun flushAnimation() = flushAnimationOwn()

    override fun animDamage() = damage()

    // --- Public API

    // (Asked of Caulis now: the upstream state is a frame old when the focus has just changed,
    // and the border stayed on the window before.)
    fun isFocused(): Boolean = window === runCatching { wm.caulis.desktop.focusedWindow }.getOrNull()

    fun focus() = wm.focusWindow(window)

    fun close() = window.close()

    fun damage() = wm.damage()

    // Asks the program again for the size it was asked first.
    // (Asked again now and then, not every frame: each configure is one more for the program to answer.)
    internal var lastForced = 0.0

    internal fun forceSize() {
        val size = initialState?.size ?: return
        if (now() - lastForced < .1) return
        lastForced = now()
        if (size.first > 0 && size.second > 0) window.configure(size.first, size.second)
    }

    fun setFullscreen(fullscreen: Boolean) {
        if (window.fullscreen == fullscreen) return
        window.fullscreen = fullscreen
        window.configure()
    }

    // Frames drawn without pause while this view waits (for its show animation, for its
    // closing one): held once, let go once (newm held them for good, so after a few windows
    // every frame was drawn anew, even with nothing moving).
    internal var holdsDamage = false

    /** Whether this view holds frames on now (for the log when they stay held). */
    val holdsFrames: Boolean get() = holdsDamage

    internal fun holdDamage() {
        if (holdsDamage) return
        holdsDamage = true
        wm.enterConstantDamage()
    }

    /** The view does not wait any more: frames only when something moves. */
    fun releaseDamage() {
        if (!holdsDamage) return
        holdsDamage = false
        wm.exitConstantDamage()
    }

    fun destroy() {
        // Until exit animation
        holdDamage()
        destroyed = true
        wm.destroyView(this)
    }

    fun toggleFloating(state: ViewState, ws: Workspace, wsState: WorkspaceState): Pair<ViewState, ViewState> {
        val padding = if (!wsState.isFullscreen()) confViewPadding() else 0.0
        if (state.isTiled) {
            // It stays in sight, around where it was: a window that fills the screen comes out a
            // little smaller (view { floatShrink }), else it hung half off the screen, under the bar.
            val up = upState
            val shrink = confFloatShrink().coerceIn(0.2, 1.0)
            fun fit(given: Int, room: Double, least: Int) = max(least, min(given.toDouble(), room * shrink).toInt())
            val floatSize = if (up == null) 100 to 100 else fit(up.size.first, wsState.usableWidth(), up.sizeConstraints[0]) to fit(up.size.second, wsState.usableHeight(), up.sizeConstraints[2])
            val tilesW = floatSize.first * wsState.size / ws.width
            val tilesH = floatSize.second * wsState.size / ws.height
            val ci = state.i + state.w / 2 - tilesW / 2
            val cj = state.j + state.h / 2 - tilesH / 2
            val floatPos = ci.coerceIn(wsState.i, max(wsState.i, wsState.i + wsState.size - tilesW)) to cj.coerceIn(wsState.j, max(wsState.j, wsState.j + wsState.size - tilesH))
            return state to state.copy(isTiled = false, floatSize = floatSize, floatPos = floatPos)
        }
        val w = max(1, pyRound((state.floatSize.first + 2 * padding) / wsState.usableWidth() * wsState.size))
        val h = max(1, pyRound((state.floatSize.second + 2 * padding) / wsState.usableHeight() * wsState.size))
        val i = pyRound(state.floatPos.first)
        val j = pyRound(state.floatPos.second)
        return state to state.copy(isTiled = true, i = i.toDouble(), j = j.toDouble(), w = w.toDouble(), h = h.toDouble())
    }

    fun update() = readRules()

    /** The program asked for fullscreen (true) or to leave it. */
    fun onFullscreenRequest(fullscreen: Boolean) {
        log.trace { "Client requested ${if (fullscreen) "" else "no "}fullscreen - following" }
        if (isFocused() && confAcceptFullscreenFromViews()) wm.toggleFullscreen(fullscreen)
        setFullscreen(fullscreen)
    }

    fun onResized(width: Int, height: Int, clientLeading: Boolean) {
        if (clientLeading) {
            // (On its way to floating the state is still the one before: what it is going to be counts.)
            val end = wm.queue.runningEndState?.takeIf { it.findViewOrNull(this) != null }
            val selfState = (end ?: wm.state).findViewOrNull(this)?.first
            // (Any floating one: also one made floating by a key, which its program does not know of.)
            if (selfState != null && !selfState.isTiled && !selfState.isLayer && selfState.scaleOrigin == null && selfState.floatSize != (0 to 0)) {
                wm.state.findViewOrNull(this)?.first?.takeIf { !it.isTiled }?.let { wm.state.updateViewState(this) { floatSize = width to height } }
                // (The animation running ends in a state made before this: there too, or it would be undone.)
                end?.takeIf { it !== wm.state }?.updateViewState(this) { floatSize = width to height }
                // On its way: on towards the new size, in the time left, from where it is.
                val up = upState
                val left = finalTime()?.minus(now())
                if (up != null && left != null && left > 0.0) {
                    log.trace { "$appId drew ${width}x$height on its way: going there" }
                    startAnimation(ViewDownInterpolation(wm, fromHere(reducer(up, wm.state)), reducer(up, end ?: wm.state), keptSpeed()), left, runningCurve())
                }
                damage()
            }
        }
        wm.focusBorders.damage()
    }

    fun onFocusChange() {
        if (isFocused()) {
            wm.focusHint(this)
            wm.focusBorders.updateFocus(this)
        }
    }
}
