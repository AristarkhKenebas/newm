package newm

// Layout's part: workspaces, bars and wallpaper made for the monitors; the start and the end.

import dev.caulis.compose.compose
import dev.caulis.core.Monitor
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import dev.caulis.wm.Caulis
import kotlin.math.max
import newm.bar.showNotificationCards
import newm.bar.showOsd
import newm.bar.showPopups
import newm.ui.kit.Ui
import newm.ui.kit.UiTokens

private val log = Logger("layout")

internal fun Layout.setupWorkspaces() {
    val monitors = caulis.desktop.monitors
    val ws = monitors.map { m -> Workspace(m, m.area.x, m.area.y, m.area.width, m.area.height, preventAnim = false) }.toMutableList()
    var i = 0
    var j = ws.size - 1
    while (i < ws.size && j < ws.size && i < j) {
        if (ws[i].swallow(ws[j])) {
            ws.removeAt(j)
        } else if (j == i + 1) {
            j = ws.size - 1
            i += 1
        } else {
            j -= 1
        }
    }
    val before = workspaces
    for (w in workspaces) {
        var bestScore = 0.1
        var best: Workspace? = null
        for (wp in ws) {
            if (wp.handle >= 0) continue
            val s = w.score(wp)
            if (s > bestScore) {
                bestScore = s
                best = wp
            }
        }
        best?.handle = w.handle
        best?.focusViewHint = w.focusViewHint
        best?.wallNumber = w.wallNumber
        best?.home = w.home
    }
    workspaces = ws.ifEmpty { workspaces }
    for (w in workspaces.filter { it.handle < 0 }) {
        var h = 0
        while (h in workspaces.map { it.handle } || h in walls.hidden) h++
        w.handle = h
    }
    walls.monitorsChanged(before)
    log.trace { "Setup of newm workspaces" }
    for (w in workspaces) log.trace { "  $w" }
    layoutGeneration++
    state = state.withWorkspaces(this)
    updateActiveWorkspace()
}

internal fun Layout.updateActiveWorkspace() {
    // (The workspaces made now, never the old ones of the same handle: their size was then.)
    val check1 = workspaces.firstOrNull { it.handle == activeWorkspacePair.first.handle } ?: workspaces[0]
    val check2 = activeWorkspacePair.second?.let { w -> workspaces.firstOrNull { it.handle == w.handle } }
    activeWorkspacePair = check1 to check2

    val d = desktopOrNull() ?: return
    val ws = workspaces.firstOrNull { w ->
        w.posX <= d.pointerX && d.pointerX < w.posX + w.width && w.posY <= d.pointerY && d.pointerY < w.posY + w.height
    }
    if (ws == null) {
        log.warn("The pointer at ${d.pointerX},${d.pointerY} is on no monitor's workspace (monitors: ${d.monitors.joinToString { "${it.name} ${it.area}" }})")
    } else if (activeWorkspacePair.first !== ws) {
        activeWorkspacePair = ws to null
    }
}

// [keepBars]: bars made already for these monitors and workspaces stay (the start: the
// first monitor was announced just before newm's main, which made them then).
internal fun Layout.setupWidgets(keepBars: Boolean = false) {
    val monitors = desktopOrNull()?.monitors ?: return
    val sameMonitors = widgetsMonitors.size == monitors.size && widgetsMonitors.indices.all { widgetsMonitors[it] === monitors[it] }
    val keep = keepBars && sameMonitors && barsGeneration == layoutGeneration &&
        topBars.isNotEmpty() == confNativeTopBarEnabled() && bottomBars.isNotEmpty() == confNativeBottomBarEnabled()
    widgetsMonitors = monitors.toList()
    fun workspaceFor(m: Monitor): Workspace =
        workspaces.firstOrNull { w -> w.posX <= m.area.x && m.area.x < w.posX + w.width && w.posY <= m.area.y && m.area.y < w.posY + w.height }
            ?: workspaces[0].also { log.warn("The monitor ${m.name} at ${m.area} has no workspace of its own: it shares the first") }

    if (keep) {
        log.trace { "The bars made a moment ago stay" }
    } else {
        barModel.close()
        // (Diagnostics: the bars made anew show for a frame as new — if they flash, this says when.)
        if (topBars.isNotEmpty() || bottomBars.isNotEmpty()) log.warn("The bars are made anew (the layout or the configuration changed)")
        topBars = if (confNativeTopBarEnabled()) monitors.map { Bar(this, it, top = true).also(Bar::refresh).also(Bar::look) } else emptyList()
        bottomBars = if (confNativeBottomBarEnabled()) monitors.map { Bar(this, it, top = false).also(Bar::refresh).also(Bar::look) } else emptyList()
        barsGeneration = layoutGeneration
    }
    barModel.refreshPalette()
    barModel.applyNoticeStyle() // (below the bars made now)
    shots?.apply()
    // The tray and the rest only with newm's islands bar (else another bar's tray stays its own).
    if ((topBars + bottomBars).any { it.islands }) barModel.start()

    // A moving wallpaper (background.shader) instead of the picture: drawn by the GPU, no picture read.
    val shaderName = ShaderWallpapers.configured()
    val shader = shaderName?.let { ShaderWallpapers.shader(this, it) }
    if (shader != null) {
        wallpaper?.second?.texture?.close()
        wallpaper = null
        // (Its first colour, if given, is the colours' seed: as a picture's telling colour.)
        wallpaperSeed = shader.colors.firstOrNull() ?: ShaderWallpapers.SEED
        backgrounds = monitors.map { Background(this, it, workspaceFor(it), null, ShaderWallpapers.forMonitor(shader, it)) }
        focusBorders.update()
        damage()
        return
    }
    // The wallpaper (newm's background.path; an output may name its own: one picture for all
    // here), read on a thread of its own: shown when it is ready.
    val path = PlainBackground.configured() ?: confBackgroundPath()?.takeIf { it.isNotBlank() }
    // (Standing still it never shows more than a monitor's worth: no room kept to move and zoom.)
    val biggest = monitors.maxOfOrNull { maxOf(it.pixelWidth, it.pixelHeight) } ?: 0
    val standsStill = confBackgroundMode()?.lowercase() in setOf("static", "still", "fixed", "fit")
    val longSide = wallpaperLongSide(confBackgroundMaxSide(), if (standsStill) biggest * 2 / 3 else biggest)
    // (Kept smaller than a monitor now wants: read again, the one there stays until then.)
    val sharper = wallpaper?.first == path && wallpaper?.second?.reducedTo?.let { longSide > it } == true
    if (wallpaper?.first != path || sharper) {
        if (!sharper) {
            wallpaper?.second?.texture?.close()
            wallpaper = path to null
        }
        if (path != null) {
            Thread({
                val image = Wallpaper.read(path, longSide)
                // Its colour, for the colours made from it.
                val seed = image?.let { runCatching { dev.caulis.core.appearance.Palette.seedOf(it) }.onFailure { log.info { "No colour could be taken from the wallpaper $path: $it" } }.getOrNull() }
                caulis.post {
                    if (image != null && wallpaper?.first == path) {
                        val before = wallpaper?.second
                        wallpaper = path to Wallpaper.of(caulis.desktop.renderer, image).also { if (before != null) it.shownAlready() }
                        wallpaperSeed = seed
                        wallpaperArrived()
                        before?.texture?.close()
                    }
                }
            }, "newm-wallpaper").apply { isDaemon = true }.start()
        }
    }
    backgrounds = wallpaper?.second?.let { picture -> monitors.map { Background(this, it, workspaceFor(it), picture) } } ?: emptyList()

    focusBorders.update()
    damage()
}

// The wallpaper read (on its own thread) is ready: shown, and its colour for the colours
// made from it — the bars stay as they are (they were made anew for it before: a second
// whole composition of every bar at each start).
internal fun Layout.wallpaperArrived() {
    val monitors = desktopOrNull()?.monitors ?: return
    val picture = wallpaper?.second ?: return
    log.info { "The wallpaper is ready: shown on ${monitors.size} monitor(s)" }
    backgrounds = monitors.map { m ->
        val ws = workspaces.firstOrNull { w -> w.posX <= m.area.x && m.area.x < w.posX + w.width && w.posY <= m.area.y && m.area.y < w.posY + w.height } ?: workspaces[0]
        Background(this, m, ws, picture)
    }
    barModel.refreshPalette()
    focusBorders.update()
    damage()
}

/** For a drag with a mouse button: the pixels a gesture's 1 is (the window follows the pointer one to one). */
internal fun Layout.dragScale(): Double = moveResizeFactor() * ((activeMonitor() ?: caulis.desktop.monitors.firstOrNull())?.area?.width?.toDouble() ?: 1920.0)

internal fun Layout.setup(reconfigure: Boolean = true) {
    setupWidgets(keepBars = !reconfigure)
    // Sleep locks first (lock_on_wakeup) and waits up to lock { sleepWait } seconds for the lock screen to show.
    caulis.lockBeforeSleep = confLockOnWakeup()
    caulis.sleepLockWaitMillis = (confSleepWait().toDouble() * 1000).toLong().coerceIn(0L, 30_000L)
    caulis.specialWorkspaces = specials.settings()
    Ui.refresh(newm.bar.NewmColors.theme()?.ui ?: UiTokens.DEFAULT)
    // A moving focus border (a turning gradient, a shader using time): at most focus.fps frames a second.
    caulis.movingPaintsFps = confFocusFps().coerceIn(0, 240)
    // Animations on or off: Caulis's own (scale changes, notices, ...) follow — but never its
    // windows' (newm moves and draws its windows itself: Caulis's would come on top, a second
    // pop where the window was). With preset = "newm" alone (newm's look as it always was)
    // and set nowhere they stay as Caulis's settings say (off by default).
    NewmAnimations.settings()
    NewmAnimations.caulisEnabled()?.let { on ->
        val now = caulis.animations
        val windowsOff = now.entries["windows"]?.enabled == false
        if (now.enabled != on || (on && !windowsOff)) {
            log.info { "Caulis's animations ${if (on) "on too (its windows' not: newm's are)" else "off too"}" }
            caulis.animations = NewmAnimations.caulisAnimations(now, on)
        }
    }
    // The screenshot chooser is drawn by Caulis but named in newm's tree: on with newm's, else it snapped in.
    NewmAnimations.resolve("screenshot").let { a ->
        val entry = dev.caulis.core.AnimationEntry(enabled = a.on, millis = a.millis, curve = a.curve)
        if (caulis.animations.entries["screenshot"] != entry) caulis.animations = caulis.animations.copy(entries = caulis.animations.entries + ("screenshot" to entry))
    }
    // Its own animation in newm's tree: on with newm's, also when Caulis's others stay off.
    caulis.animations = specials.animations(caulis.animations)
    // (Made, closed or as it was: the settings may have changed. Before main() Caulis's widgets are not there yet.)
    if (barsFollow) { if (confDockEnabled()) dock.apply() else dockClosed() }
    keyProcessor.clear()
    // (Each action knows the key that runs it, for what it says: "Logo+S puts it beside".)
    keyProcessor.registerBindings(*keyBindingsOf(confKeyBindings()(this)).map { (combo, action) ->
        combo to {
            runningKey = combo
            try {
                action()
            } finally {
                runningKey = null
            }
        }
    }.toTypedArray())

    // Stop and set up the gestures anew.
    gestureProviders.forEach(GestureProvider::stop)
    val dbusProvider = if (confEnableDBusGestures()) DBusGestureProvider(::gestureProviderCallback) else null
    dbusEndpoint.gestureProvider = dbusProvider
    cGestures = if (confEnableCGestures()) CGestureProvider(::gestureProviderCallback, ::every, ::dragScale) else null
    gestureProviders = listOfNotNull(cGestures, dbusProvider)
    gestureProviders.forEach(GestureProvider::start)

    if (reconfigure) views.values.forEach(View::update)
}

internal fun Layout.main() {
    log.info { "Layout main" }
    // (Made already when the first monitor was announced just before: not again.)
    val geometry = geometryNow()
    if (geometry == null || geometry != lastGeometry || barsGeneration != layoutGeneration) setupWorkspaces()
    lastGeometry = geometry
    setup(reconfigure = false)
    addWidgetDrawings({ backgrounds }, corners) { topBars + bottomBars }
    // minimap { }: the wall's map in a corner (drawn only when on).
    caulis.addDrawing(dev.caulis.core.DrawingLevel.ON_TOP, minimap)
    panelsUi.start()
    clipboardHistory.start()
    Warmup(this).start()
    // The windows kept by `restart keep` (or, with session.restore_at_login, of the last session), opened
    // again — through Caulis's start queue: once newm is shown, one after another.
    session.restoreAtStart()
    session.startKeeping()
    // The native bars (Compose), their texts asked for every second.
    val topBarWidget = caulis.compose(place = { m -> topBars.firstOrNull { it.monitor === m }?.place() }) { m ->
        topBars.firstOrNull { it.monitor === m }?.let { if (it.islands) newm.bar.IslandBar(it, barModel) else BarContent(it) }
    }
    val bottomBarWidget = caulis.compose(place = { m -> bottomBars.firstOrNull { it.monitor === m }?.place() }) { m ->
        bottomBars.firstOrNull { it.monitor === m }?.let { if (it.islands) newm.bar.IslandBar(it, barModel) else BarContent(it) }
    }
    // The bars drawn once ahead while the screen is still dark (reveal): newm fades in whole,
    // no bar popping in. (Right after the widgets are made, which is the next moment.)
    caulis.whenWarm("the bars") { done ->
        fun onThisThread() = caulis.after(0) {
            try {
                for ((widget, bars) in listOf(topBarWidget to topBars, bottomBarWidget to bottomBars)) {
                    for (bar in bars) bar.place()?.let { r -> widget.prewarm(bar.monitor, r.width, r.height) }
                }
            } finally {
                done()
            }
        }
        // Each bar's scene made on a thread of its own first (warmup.own_thread): composed
        // and drawn there, handed to the widget — the compositor's thread then only shows
        // its pixels (its first composition held it ~0.2-0.3 s: the pointer stood still).
        // (The widgets are there the next moment; the bars not placed yet while newm comes
        // in: as big as they will be.)
        caulis.after(0) {
            val ahead = if (!warmsOnThread()) emptyList() else listOf(topBarWidget to topBars, bottomBarWidget to bottomBars).flatMap { (handle, bars) ->
                val widget = handle.widget ?: return@flatMap emptyList()
                bars.map { b -> Triple(widget, b, b.place() ?: dev.caulis.geometry.Rect(b.monitor.area.x, b.monitor.area.y, b.monitor.area.width, b.room)) }
            }
            if (ahead.isEmpty()) {
                onThisThread()
                return@after
            }
            Thread.ofPlatform().daemon().name("newm-bar-warmup").start {
                val started = System.nanoTime()
                for ((widget, bar, r) in ahead) {
                    try {
                        widget.prepareAhead(bar.monitor, r.width, r.height)
                    } catch (e: Throwable) {
                        if (e is VirtualMachineError && e !is StackOverflowError) throw e
                        log.warn("Making the bar ahead failed: $e")
                    }
                }
                log.info { "The bars made ahead on a thread of their own in ${(System.nanoTime() - started) / 1_000_000} ms" }
                caulis.post { onThisThread() }
            }
        }
    }
    barModel.showPopups()
    barModel.showOsd()
    barModel.showNotificationCards()
    keyHelpHandle?.close()
    keyHelpHandle = showKeyHelp()
    mouse.apply()
    every(1000) {
        (topBars + bottomBars).forEach(Bar::refresh)
        watchHeldFrames()
        // (What no event tells of comes this way, a moment later.)
        barsLookNow()
    }
    if (confDockEnabled()) dock.apply()
    // The bars follow what they show when it changes (nothing to do on a desktop at rest).
    barsFollow = true
    caulis.onReload { newm.bar.forgetFonts() }
    caulis.onFocusChanged { barsLookSoon() }
    caulis.onWindowChanged { barsLookSoon() }
    caulis.onWorkspaceChanged { barsLookSoon() }
    caulis.desktop.onLockChanged { barsLookSoon() }
    var layoutSeen = caulis.keyboardLayoutNow
    caulis.onKey {
        if (keyboardLayoutNow != layoutSeen) {
            layoutSeen = keyboardLayoutNow
            barsLookSoon()
        }
        false
    }
    queue.start()
    panelLauncher.start()
    dbusEndpoint.start()
    idleInhibit.start()
    barModel.notifications.start()
    // (spawn-at-startup of a niri configuration taken.)
    (Config.lookup("niri_startup") as? List<*>)?.forEach { launch(it.toString()) }
    try {
        confOnStartup()()
    } catch (e: Exception) {
        log.error("Your configuration's on_startup failed (newm goes on)", e)
    }
    // Fade in: the wallpaper once newm is shown (with reveal { }: as the dark screen begins to
    // fade, so the two go together; without it, half a second after the start as before).
    val fadeIn: () -> Unit = { animateTo({ s -> null to s.copy(backgroundOpacity = 1.0) }, NewmAnimations.resolveSeconds("startup", confBlendT())) }
    if (caulis.reveal.enabled && !caulis.revealed) caulis.onReveal { fadeIn() } else caulis.after(500) { fadeIn() }

    // The greeter: locked at once, asking for the user, when the lock panel is there (or
    // newm's own lock screen, without a lock panel program).
    if (authBackend.isGreeter()) {
        lateinit var waiting: AutoCloseable
        waiting = every(500) {
            if (panels().any { it.panel == "lock" } || Config.lookup("panels.lock.cmd") == null) {
                waiting.close()
                ensureLocked()
                authBackend.initSession()
            }
        }
    }
}

// The wall and the focused window, as the bars show them; a popup goes with its bar.
internal fun Layout.barsLookNow() {
    val bars = topBars + bottomBars
    bars.forEach(Bar::look)
    if (confDockEnabled()) dock.refresh()
    barModel.popup?.let { p -> if (p.bar !in bars || p.bar.place() == null || lockShown()) barModel.close() }
}

// Soon, once for all that changes meanwhile (a moving layout changes its state at each frame).
internal fun Layout.barsLookSoon() {
    if (!barsFollow || barsLookPending) return
    barsLookPending = true
    caulis.after(BARS_LOOK_MILLIS) {
        barsLookPending = false
        barsLookNow()
    }
}

private const val BARS_LOOK_MILLIS = 200L

// (Without making one only to say it is closed.)
private fun Layout.dockClosed() { if (dockMade) dock.close() }

internal fun Layout.terminateNow() {
    idleInhibit.stop()
    dbusEndpoint.stop()
    barModel.notifications.stop()
    panelLauncher.stop()
    gestureProviders.forEach(GestureProvider::stop)
    queue.stop()
    caulis.run("quit")
}

/** The monitors changed: workspaces and widgets anew. */
fun Layout.onLayoutChange() {
    val geometry = geometryNow()
    // (A monitor newm already made its workspaces and bars for — the first one, told right
    // after the start — changes nothing: the bars are not made a second time.)
    val monitorsNow = desktopOrNull()?.monitors
    if (geometry == lastGeometry && geometry != null && monitorsNow != null && widgetsMonitors.size == monitorsNow.size && widgetsMonitors.indices.all { widgetsMonitors[it] === monitorsNow[it] }) {
        log.trace { "Monitors as before: workspaces and bars kept" }
        return
    }
    lastGeometry = geometry
    setupWorkspaces()
    setupWidgets()
}

/** The widths of the bars at the left and right edges of [ws] (their exclusive zones). */
fun Layout.barWidths(ws: Workspace): Pair<Double, Double> {
    var left = 0.0
    var right = 0.0
    for (m in ws.outputs.filterNotNull()) {
        left = max(left, (m.usableArea.x - m.area.x).toDouble())
        right = max(right, (m.area.right - m.usableArea.right).toDouble())
    }
    return left to right
}

/**
 * The heights of the bars on [ws]: room bar programs keep at a monitor's edge (waybar,
 * ironbar, ...: their exclusive zone), and newm's own panel programs ("bar", "top_bar", "bottom_bar").
 */
fun Layout.barHeights(ws: Workspace, state: LayoutState): Pair<Double, Double> {
    var top = 0.0
    var bottom = 0.0
    for (m in ws.outputs.filterNotNull()) {
        top = max(top, (m.usableArea.y - m.area.y).toDouble())
        bottom = max(bottom, (m.area.bottom - m.usableArea.bottom).toDouble())
    }
    for (p in panels(ws)) {
        val up = p.upState ?: continue
        if (p.panel !in listOf("bar", "top_bar", "bottom_bar")) continue
        val box = p.reducer(up, state).box
        when {
            p.panel == "top_bar" -> top = box.h
            p.panel == "bottom_bar" -> bottom = box.h
            box.y <= 1.0 -> top = box.h
            else -> bottom = box.h
        }
    }
    return top to bottom
}
