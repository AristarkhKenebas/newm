package newm

import dev.caulis.core.Curve
import dev.caulis.core.Monitor
import dev.caulis.core.Window
import dev.caulis.log.Logger

private val log = Logger("walls")

// walls { }: what Super+digit is and how walls come and go. A wall is a workspace of newm's with a
// number; each monitor shows one, the others lie hidden and cost nothing but their numbers.
private val confDigits = configuredValue("walls.digits", "walls")
private val confOnOtherMonitor = configuredValue("walls.on_other_monitor", "focus-monitor")
private val confBackAndForth = configuredValue("walls.back_and_forth", false)
private val confFollowWindow = configuredValue("walls.follow_window", true)
private val confForgetEmpty = configuredValue("walls.forget_empty", true)
private val confKeep = configuredValue<List<Int>>("walls.keep", emptyList())
private val confStyle = configuredValue("walls.style", "slide")
private val confGap = configuredValue("walls.gap", 0)
private val confFadeTo = configuredValue("walls.slide_fade", 0.0)
private val confWallSuspendAfter = configuredValue("walls.suspend_after", 1.0)
private val confOnMonitorGone = configuredValue("walls.on_monitor_gone", "keep-wall")
private val confHideSpecial = configuredValue("walls.hide_special", false)
internal val confWallOrder = configuredValue("walls.order", "numbers")
private val confBarShows = configuredValue("walls.bar_shows", "both")
private val confWarpPointer = configuredValue("walls.warp_pointer", false)
private val confOpenBelow = configuredValue("walls.empty_below", true)

/** What the bar shows of one wall. */
data class WallChip(val number: Int, val shown: Boolean, val focused: Boolean, val windows: Int, val urgent: Boolean)

/**
 * How one wall is drawn just now, moved and faded as a whole on top of where its windows are: the
 * windows, their borders and their clips all take it at each frame, so nothing can be left behind
 * (Hyprland's way, a workspace's render offset; numbers as its own `slide`).
 */
internal data class WallLook(val dx: Double, val dy: Double, val alpha: Double) {
    companion object {
        val STILL = WallLook(0.0, 0.0, 1.0)
    }
}

/** How a window is placed while its wall is on its way: the wall's [look], cut to its monitor's [area]. */
internal class WallPlacing(val look: WallLook, val area: dev.caulis.geometry.Rect, val takesInput: Boolean)

/** A wall on its way: from where it was shown when asked, to where it goes. */
private class WallSlide(val wall: Workspace, val from: WallLook, val to: WallLook, val start: Long, val seconds: Double, val curve: Curve, val leaving: Boolean) {
    fun t(now: Long): Double = if (seconds <= 0.0) 1.0 else ((now - start) / 1e9 / seconds).coerceIn(0.0, 1.0)

    fun over(now: Long): Boolean = t(now) >= 1.0

    fun at(now: Long): WallLook {
        val k = try {
            curve.at(t(now))
        } catch (_: Exception) {
            t(now)
        }
        return WallLook(from.dx + (to.dx - from.dx) * k, from.dy + (to.dy - from.dy) * k, (from.alpha + (to.alpha - from.alpha) * k).coerceIn(0.0, 1.0))
    }
}

/**
 * The walls of Super+digit: Hyprland's workspaces on newm's workspaces. [Layout.workspaces] are the
 * walls shown, one a monitor; [hidden] the others, with their states kept in the layout's state as
 * values and nothing else: no pictures of their own, not placed at all in a scene. Asked for a
 * number that has no wall, one is made on the monitor worked on; a wall left empty is forgotten.
 *
 * A change of wall does not go through the layout's queue (each animation there waits for the one
 * before: pressed quickly, keys would lag behind): the walls change at once and only how they are
 * drawn moves ([look]), each wall on its own way from where it is shown now, so a change of mind
 * half way carries on from there.
 */
internal class Walls(private val wm: Layout) {
    val hidden = LinkedHashMap<Int, Workspace>()
    private val slides = LinkedHashMap<Int, WallSlide>()
    private var nextHandle = 100
    private var lastNumber: Int? = null

    // Since when the windows of hidden walls wait to be told they are not seen.
    private var suspendTimer: AutoCloseable? = null

    /** Counted up when a wall is made or forgotten (an animation's final state made before is brought up to date). */
    var version = 0
        private set

    /** Super+digit is a wall of its own (walls { digits = "walls" }), else a screen of this wall. */
    fun digitsAreWalls(): Boolean = when (val d = confDigits()) {
        "walls" -> true
        "screens" -> false
        else -> true.also { warnOnce("digits $d", "walls { digits = \"$d\" } is neither \"walls\" nor \"screens\": walls") }
    }

    /** niri's order (walls { order = "stack" }): a list per monitor, its number its place there, an empty one below. */
    fun stacked(): Boolean = confWallOrder() == "stack"

    private val warned = HashSet<String>()

    private fun warnOnce(key: String, text: String) {
        if (warned.add(key)) log.warn(text)
    }

    // --- what is where ---------------------------------------------------------------------------

    /** Every wall: those shown and the hidden ones. */
    fun all(): List<Workspace> = wm.workspaces + hidden.values

    /** The wall with [handle], shown or hidden. */
    fun byHandle(handle: Int): Workspace? = wm.workspaces.firstOrNull { it.handle == handle } ?: hidden[handle]

    /** Whether a monitor shows the wall [handle] now (or it is still on its way out). */
    fun shows(handle: Int): Boolean = handle !in hidden || handle in slides

    /** Whether the wall [handle] counts as looked at: a monitor's, not one going. */
    fun isCurrent(handle: Int): Boolean = wm.workspaces.any { it.handle == handle }

    /** Whether [view] can be on screen now. A panel is always; one with no state yet too (it is opening). */
    fun shows(view: View): Boolean {
        if (hidden.isEmpty() || view.isPanel()) return true
        val handle = wm.state.findViewOrNull(view)?.third ?: return true
        return shows(handle)
    }

    /** The wall [view] is on. */
    fun wallOf(view: View): Workspace? = wm.state.findViewOrNull(view)?.third?.let(::byHandle)

    /** The wall number [n]; in a stack, the [n]th on this monitor (past the end: the last). */
    fun wallNumbered(n: Int): Workspace? = if (stacked()) stackOf(activeMonitorWall()).let { it.getOrNull(n - 1) ?: it.lastOrNull() } else all().firstOrNull { it.wallNumber == n }

    private fun activeMonitorWall() = wm.activeWorkspace()

    /** How [view] is drawn at [now] when its wall is on its way, else null (at once: most frames, most windows). */
    fun placing(view: View, now: Long): WallPlacing? {
        if (slides.isEmpty() || view.isPanel()) return null
        val handle = wm.state.findViewOrNull(view)?.third ?: return null
        val slide = slides[handle] ?: return null
        val w = slide.wall
        return WallPlacing(slide.at(now), dev.caulis.geometry.Rect(w.posX, w.posY, w.width, w.height), !slide.leaving)
    }

    /** [view] is to be worked on but its wall is hidden: the wall comes into view with it focused. True: that is under way. */
    fun reveal(view: View): Boolean {
        val handle = wm.state.findViewOrNull(view)?.third ?: return false
        val wall = hidden[handle] ?: return false
        wall.focusViewHint = view.handle
        show(wall, wm.activeWorkspace())
        return true
    }

    /** How the wall [handle] is drawn at [now]. */
    fun look(handle: Int, now: Long = System.nanoTime()): WallLook = slides[handle]?.at(now) ?: WallLook.STILL

    /** True while a wall moves: frames keep coming. */
    val sliding: Boolean get() = slides.isNotEmpty()

    /** Once a frame: walls that arrived are done, those that left are out of the scene. */
    fun everyFrame(now: Long = System.nanoTime()) {
        if (slides.isEmpty()) return
        val done = slides.values.filter { it.over(now) }
        if (done.isEmpty()) return
        for (s in done) slides.remove(s.wall.handle)
        if (slides.isEmpty() && !wm.animating) wm.barsNow().forEach { it.flushAnimation() }
        if (done.any { it.leaving }) {
            forgetEmpty()
            scheduleSuspend()
            wm.caulis.desktop.requestRedraw()
            log.trace { "Walls arrived: ${done.joinToString { "${it.wall.wallNumber}" }}" }
        }
    }

    // --- Super+digit -----------------------------------------------------------------------------

    /** Super+digit: wall number [n], or the screen number [n] of this wall (walls { digits }). */
    fun digit(n: Int) {
        if (digitsAreWalls()) goTo(n) else goToScreen(n)
    }

    /** Super+Shift+digit: the focused window there. */
    fun windowToDigit(n: Int) {
        if (digitsAreWalls()) windowTo(n, confFollowWindow()) else windowToScreen(n)
    }

    /** The wall number [n] in sight and worked on; none yet: made on the monitor worked on. */
    fun goTo(n: Int) {
        if (n < 1) return
        var number = n
        val here = wm.activeWorkspace()
        if (here.wallNumber == number && !stacked() || stacked() && stackOf(here).getOrNull(n - 1) === here) {
            // (Its own number again: back to the wall before, when walls { backAndForth } says so.)
            val before = lastNumber
            if (!confBackAndForth() || before == null || before == n) return log.trace { "Already on wall $n" }
            number = before
        }
        val target = wallNumbered(number) ?: makeWall(number, here)
        show(target, here)
    }

    /** The next wall ([by] 1) or the one before (-1) on this monitor, by number; none: on from the last. */
    fun step(by: Int) {
        val here = wm.activeWorkspace()
        val list = stackOf(here)
        val k = list.indexOf(here)
        val next = list.getOrNull(k + by)
        if (next != null) return show(next, here)
        // (Past the end by number: a new wall there, as the digits would make; a stack has its empty one already.)
        if (!stacked() && by > 0 && wm.views(here).isNotEmpty()) goTo(here.wallNumber + 1)
    }

    /** The wall number [n] onto the monitor worked on, whichever showed it (Super+Alt+digit). */
    fun pullHere(n: Int) {
        val here = wm.activeWorkspace()
        if (here.wallNumber == n) return
        val target = wallNumbered(n) ?: makeWall(n, here)
        bringHere(target, here, swap = confOnOtherMonitor() == "swap")
    }

    // Wall [target] on the monitor of [here] now, as the settings say for one on another monitor.
    private fun show(target: Workspace, here: Workspace) {
        val other = monitorOf(target) !== monitorOf(here)
        if (!other) return change(here, target)
        when (val how = confOnOtherMonitor()) {
            "bring-here" -> bringHere(target, here, swap = false)
            "swap" -> bringHere(target, here, swap = true)
            else -> {
                if (how != "focus-monitor") warnOnce("other $how", "walls { onOtherMonitor = \"$how\" } is none of focus-monitor, bring-here, swap: focus-monitor")
                // The monitor it belongs to gets the focus (and shows it, when it lay hidden there).
                val shownThere = wm.workspaces.firstOrNull { it.outputs.any { o -> o != null && o === monitorOf(target) } }
                if (shownThere == null || shownThere === target) focusOn(target) else change(shownThere, target)
            }
        }
    }

    // [target] from wherever it is onto [here]'s monitor; the monitor it was on, when another shows
    // it, gets [here]'s wall (swap) or an empty one.
    private fun bringHere(target: Workspace, here: Workspace, swap: Boolean) {
        val shownElsewhere = wm.workspaces.firstOrNull { it === target }
        if (shownElsewhere != null) {
            if (swap) {
                log.info { "Walls ${target.wallNumber} and ${here.wallNumber} change monitors" }
                val a = target.geometry()
                val b = here.geometry()
                slides.remove(target.handle)
                slides.remove(here.handle)
                target.takeGeometry(b)
                here.takeGeometry(a)
                wm.workspaces = wm.workspaces.map { if (it === target) here else if (it === here) target else it }
                afterChange(target, here, true)
                return
            }
            // Nothing that way is taken away: the other monitor shows the first free number.
            val free = makeWall(freeNumber(), target)
            log.info { "Wall ${target.wallNumber} comes here: wall ${free.wallNumber} on its monitor instead" }
            replaceShown(target, free)
            hidden.remove(target.handle)
        }
        target.takeGeometry(here.geometry())
        change(here, target)
    }

    private fun replaceShown(old: Workspace, new: Workspace) {
        hidden.remove(new.handle)
        wm.workspaces = wm.workspaces.map { if (it === old) new else it }
        hidden[old.handle] = old
        wm.activeWorkspacePair = wm.activeWorkspacePair.let { (a, b) -> (if (a === old) new else a) to (if (b === old) new else b) }
    }

    // The monitor showing [from] shows [to] now; it slides out, [to] slides in.
    private fun change(from: Workspace, to: Workspace) {
        if (from === to) return focusOn(to)
        if (wm.overlay != null || wm.overviewShownOn(from)) return changeQueued(from, to)
        log.info { "Wall ${from.wallNumber} -> ${to.wallNumber} on ${from.outputs.firstOrNull()?.name}" }
        val barsBefore = wm.barsNow().associateWith { it.reducer(wm.state) }
        startSlides(from, to)
        lastNumber = from.wallNumber
        replaceShown(from, to)
        // (Bars and tiles as this wall's now: a monitor's bars may have come or gone while it lay hidden.)
        wm.state.workspaceState(to).let {
            it.validateBars(wm, wm.state)
            it.validateFullscreen()
        }
        wakeWindows(to)
        val anim = NewmAnimations["walls"]
        for ((bar, before) in barsBefore) bar.slideFrom(before, anim.seconds, anim.curve)
        afterChange(to, from, false)
    }

    // In the overview, or with an overlay open: through the queue, after what runs; the overview goes along.
    private fun changeQueued(from: Workspace, to: Workspace) {
        wm.exitOverlay()
        wm.animateTo({ s ->
            if (!isCurrent(from.handle) || to.handle !in hidden) return@animateTo null to null
            val inOverview = s.workspaceState(from).isInOverview()
            val next = if (inOverview) s.copy().also { n ->
                n.workspaceStates[from.handle] = s.workspaceState(from).withOverviewSet(false)
                n.workspaceStates[to.handle] = s.workspaceState(to).withOverviewSet(true)
            } else s
            startSlides(from, to)
            lastNumber = from.wallNumber
            wm.state = next
            replaceShown(from, to)
            wakeWindows(to)
            afterChange(to, from, false)
            null to null
        }, 0.0)
    }

    private fun startSlides(from: Workspace, to: Workspace) {
        val now = System.nanoTime()
        val anim = NewmAnimations["walls"]
        val style = style(from)
        val onward = order(to) > order(from)
        val (awayX, awayY) = away(style, from, onward)
        val fade = style == "fade" || style == "slide-fade"
        val awayAlpha = if (fade) confFadeTo().coerceIn(0.0, 1.0) else 1.0
        val fromNow = look(from.handle, now)
        val toNow = slides[to.handle]?.at(now) ?: WallLook(-awayX, -awayY, awayAlpha)
        val seconds = if (anim.on && style != "none") anim.seconds else 0.0
        slides.remove(from.handle)
        slides.remove(to.handle)
        if (seconds <= 0.0) return
        slides[from.handle] = WallSlide(from, fromNow, WallLook(awayX, awayY, awayAlpha), now, seconds, anim.curve, leaving = true)
        slides[to.handle] = WallSlide(to, toNow, WallLook.STILL, now, seconds, anim.curve, leaving = false)
    }

    // How far a wall going away goes: as far as the monitor is wide or high.
    private fun away(style: String, wall: Workspace, onward: Boolean): Pair<Double, Double> {
        val sign = if (onward) -1.0 else 1.0
        val gap = confGap().coerceAtLeast(0)
        return when (style) {
            "slide-vertical" -> 0.0 to sign * (wall.height + gap)
            "fade", "none" -> 0.0 to 0.0
            else -> sign * (wall.width + gap) to 0.0
        }
    }

    private fun style(wall: Workspace): String = when (val s = confStyle()) {
        "slide", "slide-vertical", "fade", "slide-fade", "none" -> s
        else -> "slide".also { warnOnce("style $s", "walls { style = \"$s\" } is none of slide, slide-vertical, fade, slide-fade, none: slide") }
    }.also { if (wall.preventAnim) return "none" }

    // Which way a wall lies from another: by number (a stack: by its place there).
    private fun order(wall: Workspace): Int = if (stacked()) stackOf(wall).indexOf(wall) else wall.wallNumber

    // The focus and what goes with it, once the walls changed.
    private fun afterChange(to: Workspace, from: Workspace, swapped: Boolean) {
        version++
        if (confHideSpecial()) wm.specials.hideShownHere()
        focusOn(to)
        if (swapped) wm.onLayoutChangeOfWalls()
        scheduleSuspend()
        wm.damage()
        if (stacked()) keepStackTidy(to)
        // (No slide: nothing will say it arrived.)
        if (!sliding) forgetEmpty()
    }

    // [wall] is the one worked on: its window focused last, else its first; none: nothing has the keys.
    private fun focusOn(wall: Workspace) {
        val list = wm.views(wall)
        val view = wall.focusViewHint?.let { h -> list.firstOrNull { it.handle == h } } ?: list.firstOrNull()
        wm.activeWorkspacePair = wm.activeWorkspacePair.first to wall
        if (confWarpPointer()) wm.warpTo(wall)
        // A special workspace's window has the keys: it keeps them, the wall changes behind it.
        val now = wm.caulis.desktop.focusedWindow
        if (now != null && wm.viewOf(now) == null && wm.caulis.desktop.scratchpadOf(now) != null) {
            wm.focusBorders.unfocus()
            return
        }
        if (view != null) {
            // (It comes with its wall: nothing glides over from the window before.)
            wm.focusBorders.updateFocus(view, wm.state to wm.state)
            if (!view.isFocused()) view.focus()
        } else {
            wm.focusBorders.unfocus()
            // (Only when a window would keep the keys: a special workspace's stays as it is.)
            if (wm.focusedWindowOnWall()) wm.caulis.desktop.focus(null)
        }
    }

    /**
     * The focus came to [window] without asking the walls. A window asked for it (a click in a
     * list, an activation): its wall comes into view. Handed on because another closed ([closing]):
     * not to another wall; nothing then has the keys.
     */
    fun focusCame(window: Window?, before: View?, beforeWindow: Window?) {
        val view = window?.let(wm::viewOf) ?: return
        val handle = wm.state.findViewOrNull(view)?.third ?: return
        if (handle !in hidden || view.isPanel()) return
        // A special workspace going gives it back to the window from before it opened: this wall's instead.
        val fromSpecial = beforeWindow != null && wm.viewOf(beforeWindow) == null && wm.caulis.desktop.scratchpadOf(beforeWindow) != null
        // (A closing window may still count as mapped now: asked at the loop's next turn, it has gone.)
        wm.caulis.post {
            val wall = hidden[handle] ?: return@post
            if (!view.isFocused()) return@post
            if (fromSpecial) {
                log.info { "A special workspace went: the focus stays on the wall in view" }
                focusOn(wm.activeWorkspace())
            } else if (before?.destroyed == true || beforeWindow?.mapped == false || (beforeWindow != null && wm.viewOf(beforeWindow) == null)) {
                log.info { "A window closed and the focus went to one on a hidden wall: nothing has it" }
                wm.caulis.desktop.focus(null)
            } else {
                wall.focusViewHint = view.handle
                log.info { "${view.appId} got the focus on wall ${wall.wallNumber}: there" }
                show(wall, wm.activeWorkspace())
            }
        }
    }

    // --- windows between walls -------------------------------------------------------------------

    /** The focused window (with its dialogs) onto wall number [n]; [follow]: the wall comes along. */
    fun windowTo(n: Int, follow: Boolean) {
        val view = wm.findFocusedView()?.let { v -> generateSequence(v) { it.parent }.last() } ?: return
        val here = wallOf(view) ?: return
        if (wallNumberOf(here) == n) return
        if (wm.state.findViewOrNull(view)?.second?.isFullscreen() == true) wm.toggleFullscreen(false)
        wm.animateTo({ s ->
            val target = wallNumbered(n) ?: makeWall(n, here)
            val with = if (target.handle in s.workspaceStates) s else s.copy().withWorkspaces(wm)
            val next = Monitors.moved(with, view, target) ?: return@animateTo null to null
            next.workspaceState(target).let { it.validateBars(wm, next); it.constrain() }
            target.focusViewHint = view.handle
            log.info { "${view.appId} onto wall ${target.wallNumber}${if (follow) ", the wall along" else ""}" }
            if (target.handle in hidden) {
                // On a wall not shown: gone from here at once, what stays closes the gap.
                view.flushAnimationOwn()
                val first = with.copy().also { f -> f.workspaceStates[target.handle] = next.workspaceState(target).copy() }
                first.workspaceStates[here.handle]?.withoutViewState(view)
                wm.caulis.post { if (follow) hidden[target.handle]?.let { show(it, here) } else nextFocusOn(here) }
                first to next
            } else {
                // On a wall a monitor shows: as a move between monitors.
                if (follow) {
                    if (!view.isFocused()) view.focus()
                    wm.workOn(target, view)
                    wm.focusBorders.updateFocus(view, null to next)
                } else {
                    wm.caulis.post { nextFocusOn(here) }
                }
                null to next
            }
        }, "windowsMove", { forgetEmpty() })
    }

    private fun wallNumberOf(wall: Workspace) = if (stacked()) stackOf(wall).indexOf(wall) + 1 else wall.wallNumber

    // The focus left [wall] with a window sent away: the nearest there (as a closing one's), or none.
    private fun nextFocusOn(wall: Workspace) {
        if (!isCurrent(wall.handle)) return
        focusOn(wall)
    }

    /** Super+digit in the other mode: the screen number [n] of this wall, in reading order (no such one: nothing). */
    fun goToScreen(n: Int) {
        val ws = wm.activeWorkspace()
        if (!Screens.on()) return wm.gotoView(n - 1)
        val screens = wm.state.workspaceState(ws).copy().readScreens()
        val target = screens.getOrNull(n - 1) ?: return log.info { "No screen $n on this wall (${screens.size} there)" }
        val view = target.windows.firstOrNull()?.let { wm.viewByHandle(it) } ?: return
        wm.focusView(view)
    }

    /** Super+Shift+digit in the other mode: the focused window onto the screen number [n]; past the last, one of its own. */
    fun windowToScreen(n: Int) = wm.onScreens("to screen number $n") { view, _, _, screens, k ->
        val to = screens.getOrNull(n - 1)
        when {
            to === screens[k] -> false
            to != null -> {
                wm.enterScreen(screens[k], to, view.handle, n - 1 > k)
                true
            }
            screens[k].windows.size <= 1 -> false
            else -> {
                screens[k].windows.remove(view.handle)
                Placement.addScreen(screens, screens.last(), Screen(null, mutableListOf(view.handle)), before = false)
                true
            }
        }
    }

    // --- making and forgetting -------------------------------------------------------------------

    private fun makeWall(n: Int, like: Workspace): Workspace {
        val wall = Workspace(null, like.posX, like.posY, like.width, like.height, like.preventAnim)
        wall.outputs.clear()
        wall.outputs += like.outputs
        wall.handle = freshHandle()
        wall.wallNumber = n
        wall.home = like.outputs.firstOrNull { it != null }?.name
        hidden[wall.handle] = wall
        version++
        wm.state.workspaceStates[wall.handle] = WorkspaceState(wall).also {
            it.validateBars(wm, wm.state)
            it.constrain()
        }
        log.info { "Wall $n made on ${wall.home}" }
        return wall
    }

    /** The wall number [n] for a window kept over a restart, made if there is none yet, like [like]. */
    fun keptWall(n: Int, like: Workspace): Workspace = all().firstOrNull { it.wallNumber == n } ?: makeWall(n, like)

    /** A handle no wall has. */
    fun freshHandle(): Int {
        val used = all().map { it.handle }.toSet()
        while (nextHandle in used) nextHandle++
        return nextHandle++
    }

    private fun freeNumber(): Int {
        val used = all().map { it.wallNumber }.toSet()
        var n = 1
        while (n in used) n++
        return n
    }

    private fun isEmpty(wall: Workspace): Boolean =
        wm.state.workspaceStates[wall.handle]?.let { s -> s.viewStates.keys.all { h -> wm.viewByHandle(h)?.isPanel() == true } } ?: true

    /** The hidden walls with nothing on them go (walls { forgetEmpty, keep }): their numbers are free again. */
    fun forgetEmpty() {
        if (!confForgetEmpty()) return
        val gone = hidden.values.filter { it.handle !in slides && it.wallNumber !in confKeep() && isEmpty(it) && !(stacked() && stackOf(it).lastOrNull() === it) }
        if (gone.isEmpty()) return
        for (wall in gone) {
            hidden.remove(wall.handle)
            log.info { "Wall ${wall.wallNumber} is empty: forgotten" }
        }
        version++
        wm.state = wm.state.withWorkspaces(wm)
    }

    // --- niri's stack ----------------------------------------------------------------------------

    /** The walls of [wall]'s monitor in their order (numbers, or a stack's places). */
    fun stackOf(wall: Workspace): List<Workspace> {
        val monitor = monitorOf(wall)
        return all().filter { monitorOf(it) === monitor }.sortedBy { it.wallNumber }
    }

    // A stack keeps one empty wall below its last, and none in the middle once left.
    private fun keepStackTidy(shown: Workspace) {
        if (!confOpenBelow()) return
        val list = stackOf(shown)
        if (list.lastOrNull()?.let(::isEmpty) != true) {
            makeWall((list.maxOfOrNull { it.wallNumber } ?: 0) + 1, shown)
        }
    }

    /** The wall worked on and the one [by] from it in its stack change places (niri's move-workspace-up, -down). */
    fun moveInStack(by: Int) {
        val here = wm.activeWorkspace()
        val other = stackOf(here).let { it.getOrNull(it.indexOf(here) + by) } ?: return
        here.wallNumber = other.wallNumber.also { other.wallNumber = here.wallNumber }
        log.info { "This wall ${if (by > 0) "down" else "up"} its stack" }
        wm.damage()
    }

    /** The focused window onto the wall [by] from this one (niri's move-column-to-workspace-up, -down). */
    fun windowStep(by: Int) {
        val here = wm.activeWorkspace()
        val list = stackOf(here)
        val k = list.indexOf(here) + by
        if (k in list.indices) windowTo(if (stacked()) k + 1 else list[k].wallNumber, confFollowWindow())
    }

    /** A window arrived on a wall: in a stack, the wall below it is there. */
    fun windowArrived() {
        if (stacked()) keepStackTidy(wm.activeWorkspace())
    }

    // --- monitors --------------------------------------------------------------------------------

    private fun monitorOf(wall: Workspace): Monitor? = wall.outputs.firstOrNull { it != null }

    /**
     * The monitors changed: [before] were the walls shown, [wm.workspaces] the new ones (their
     * handles matched where a monitor stayed). A wall that lost its monitor lies hidden on another,
     * remembering it (walls { onMonitorGone = "merge" }: its windows join the first monitor's); a
     * wall whose monitor came back shows there again. Nothing is on its way any more.
     */
    fun monitorsChanged(before: List<Workspace>) {
        slides.clear()
        val keep = confOnMonitorGone() != "merge"
        val now = wm.workspaces
        val first = now.firstOrNull { it.outputs.any { o -> o != null } } ?: return
        if (keep) for (wall in before) {
            if (now.any { it.handle == wall.handle }) continue
            if (isEmpty(wall) && wall.wallNumber !in confKeep()) continue
            hidden[wall.handle] = wall
            log.info { "Wall ${wall.wallNumber}: its monitor ${wall.home} is gone, hidden on ${first.home ?: first.outputs.firstOrNull()?.name}" }
        }
        // Each monitor: a number of its own; one coming back shows its wall.
        for (w in now) {
            w.home = w.home ?: monitorOf(w)?.name
            if (w.wallNumber == 0) w.wallNumber = -1
        }
        for (w in now) {
            if (w.wallNumber > 0) continue
            val back = hidden.values.firstOrNull { it.home != null && it.home == monitorOf(w)?.name && now.none { n -> n.handle == it.handle } }
            if (back != null) {
                log.info { "Monitor ${back.home} is back: wall ${back.wallNumber} shows there again" }
                hidden.remove(back.handle)
                w.handle = back.handle
                w.wallNumber = back.wallNumber
                w.focusViewHint = back.focusViewHint
            } else {
                w.wallNumber = 0
                w.wallNumber = freeNumberBesides(now)
            }
        }
        // The hidden ones on the monitors there are now, at their sizes.
        for (wall in hidden.values) {
            val on = now.firstOrNull { monitorOf(it)?.name == wall.home } ?: first
            wall.takeGeometry(on.geometry())
        }
        version++
    }

    private fun freeNumberBesides(walls: List<Workspace>): Int {
        val used = (walls + hidden.values).map { it.wallNumber }.toSet()
        var n = 1
        while (n in used) n++
        return n
    }

    // --- being seen ------------------------------------------------------------------------------

    // Windows of a wall coming into view: seen again, at once.
    private fun wakeWindows(wall: Workspace) {
        for (v in wm.views(wall)) v.window.setSuspended(false)
    }

    /** A while after a wall was left, its windows hear nobody sees them (walls { suspendAfter }). */
    fun scheduleSuspend() {
        val after = confWallSuspendAfter()
        if (after < 0) return
        suspendTimer?.close()
        suspendTimer = wm.caulis.after((after * 1000).toLong().coerceAtLeast(0)) {
            suspendTimer = null
            var told = 0
            for (v in wm.viewsNow()) {
                val off = !shows(v)
                if (off && !v.window.suspended) told++
                // (Mapped only: one opening has its first configure to come.)
                if (v.window.mapped) v.window.setSuspended(off)
            }
            if (told > 0) log.info { "$told window(s) on hidden walls told nobody sees them" }
        }
    }

    // --- for the bar -----------------------------------------------------------------------------

    /** What the bar's wall module shows of [monitor]'s walls ("none": nothing of them). */
    fun chips(monitor: Monitor): List<WallChip> {
        if (!digitsAreWalls() || confBarShows() == "map") return emptyList()
        val focused = wm.activeWorkspace()
        val stack = stacked()
        val list = if (stack) all().filter { monitorOf(it) === monitor }.sortedBy { it.wallNumber } else all().sortedBy { it.wallNumber }
        return list.mapIndexed { k, wall ->
            val onIt = wm.views(wall)
            WallChip(
                number = if (stack) k + 1 else wall.wallNumber, shown = isCurrent(wall.handle), focused = wall === focused,
                windows = onIt.size, urgent = onIt.any { it.window.urgent },
            )
        }.filter { it.windows > 0 || it.shown }
    }

    /** The bar shows the small map of the wall too (walls { barShows }: "numbers", "map", "both"). */
    fun barShowsMap(): Boolean = confBarShows() != "numbers" || !digitsAreWalls()
}

/** The size and place of a wall, and its monitors. */
internal class WallGeometry(val x: Int, val y: Int, val width: Int, val height: Int, val outputs: List<Monitor?>)

internal fun Workspace.geometry() = WallGeometry(posX, posY, width, height, outputs.toList())

internal fun Workspace.takeGeometry(g: WallGeometry) {
    posX = g.x
    posY = g.y
    width = g.width
    height = g.height
    outputs.clear()
    outputs += g.outputs
}

/** Whether the overview is open on [wall]. */
internal fun Layout.overviewShownOn(wall: Workspace): Boolean = state.workspaceStates[wall.handle]?.isInOverview() == true

// The focused window is one of the walls' (not a special workspace's, which keeps it).
internal fun Layout.focusedWindowOnWall(): Boolean = findFocusedView() != null

// The monitors' walls changed places: the bars and backgrounds look at the state anew.
internal fun Layout.onLayoutChangeOfWalls() {
    state = state.withWorkspaces(this)
    damage()
}

// The pointer into the middle of [wall] (walls { warpPointer }).
internal fun Layout.warpTo(wall: Workspace) {
    caulis.simulatePointer(wall.posX + wall.width / 2.0, wall.posY + wall.height / 2.0)
}
