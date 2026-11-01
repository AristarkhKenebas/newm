package newm

import dev.caulis.core.Monitor

/** A rectangle with fractions: x, y, width, height (newm's 4-tuples). */
data class Box(val x: Double, val y: Double, val w: Double, val h: Double) {
    fun mix(to: Box, at: Double) = Box(x + (to.x - x) * at, y + (to.y - y) * at, w + (to.w - w) * at, h + (to.h - h) * at)

    companion object {
        val ZERO = Box(0.0, 0.0, 0.0, 0.0)
        val NO_MASK = Box(-1.0, -1.0, -1.0, -1.0)
    }
}

/**
 * How a view is shown at one moment (pywm's view "downstream state" plus newm's
 * CustomDownstreamState): where it is drawn ([box], desktop units — stretched when it is not
 * the window's own size), the part of it shown ([mask], relative to [box]; [Box.NO_MASK]:
 * all), its order, look and the size it is asked to have.
 */
data class ViewDown(
    var zIndex: Double = 0.0,
    var box: Box = Box.ZERO,
    var mask: Box = Box.NO_MASK,
    var opacity: Double = 1.0,
    var cornerRadius: Double = 0.0,
    var acceptsInput: Boolean = false,
    var lockEnabled: Boolean = false,
    var floating: Boolean? = null,
    var workspace: Box? = null,
    var fixedOutput: Monitor? = null,
    /** The size asked of the program ((-1, -1): its own). */
    var size: Pair<Int, Int> = -1 to -1,
    var logicalBox: Box = box,
    var isFullscreen: Boolean = false,
    /**
     * Being resized (the size asked changes, the zoom does not): desktop units per pixel of the
     * program's picture, which is then drawn at its own size from the place's top left and cut
     * to it (not stretched: stretched, it jumped when the new picture came — a flicker). 0: not.
     */
    var resizeScale: Double = 0.0,
)

/** The layout's own downstream state: how far the lock screen and the launcher are in (0..1). */
data class LayoutDown(val lockPerc: Double, val launcherPerc: Double = 0.0)

/** newm's interpolation.py: a state at a point of the way between two. */
fun interface Interpolation<T> {
    fun get(at: Double): T

    /**
     * The same at [at], [carried] being what a speed it began with still adds (seconds; see
     * [dev.caulis.core.Curve.carried]): only what has a speed to carry looks at it.
     */
    fun get(at: Double, carried: Double): T = get(at)
}

private val confSizeAdjustment = configuredValue("interpolation.size_adjustment", .5)

// view { crispResize = true }: a window being resized drawn at its own size, not stretched (false, the default: as newm).
private val confCrispResize = configuredValue("view.crisp_resize", false)

class LayoutDownInterpolation(state0: LayoutDown, state1: LayoutDown) : Interpolation<LayoutDown> {
    private val lock = state0.lockPerc to state1.lockPerc
    private val launcher = state0.launcherPerc to state1.launcherPerc

    override fun get(at: Double): LayoutDown {
        val t = at.coerceIn(0.0, 1.0)
        var lockPerc = lock.first + t * (lock.second - lock.first)
        if (lockPerc < 0.0001) lockPerc = 0.0
        var launcherPerc = launcher.first + t * (launcher.second - launcher.first)
        if (launcherPerc < 0.0001) launcherPerc = 0.0
        return LayoutDown(lockPerc, launcherPerc)
    }
}

/** [speed]: how fast the place was going when this began (units a second), carried on softly. */
class ViewDownInterpolation(layout: Layout, state0: ViewDown, state1: ViewDown, private val speed: Box = Box.ZERO) : Interpolation<ViewDown> {
    private val zIndex = state0.zIndex to state1.zIndex
    private val box = state0.box to state1.box
    private val mask = state0.mask to state1.mask
    private val cornerRadius = state0.cornerRadius to state1.cornerRadius
    private val acceptsInput = state1.acceptsInput
    private val size = state0.size to state1.size
    private val opacity = state0.opacity to state1.opacity
    private val lockEnabled = state0.lockEnabled
    private val floating = state0.floating to state1.floating
    private val fixedOutput = state0.fixedOutput to state1.fixedOutput
    private val workspace: Box?
    private var anim = true
    private var sizeAdjustment: Double
    private var resizeScale = 0.0

    init {
        val w0 = state0.workspace
        val w1 = state1.workspace
        workspace = if (w0 != null && w1 != null) {
            var x = w0.x
            var y = w0.y
            var w = w0.w
            var h = w0.h
            if (w1.x < x) {
                w += (x - w1.x)
                x = w1.x
            }
            if (w1.y < y) {
                h += (y - w1.y)
                y = w1.y
            }
            if (w1.x + w1.w > x + w) w = w1.x + w1.w - x
            if (w1.y + w1.h > y + h) h = w1.y + w1.h - y
            Box(x, y, w, h)
        } else {
            null
        }

        if (workspace != null) {
            for (ws in layout.workspaces) {
                if (!ws.preventAnim) continue
                if (ws.posX <= workspace.x && workspace.x <= workspace.x + workspace.w && workspace.x + workspace.w <= ws.posX + ws.width &&
                    ws.posY <= workspace.y && workspace.y <= workspace.y + workspace.h && workspace.y + workspace.h <= ws.posY + ws.height
                ) {
                    anim = false
                    break
                }
            }
        }

        // If the initial window is not visible - trigger (computationally intensive) size change immediately
        // If the final window is not visible - trigger (computationally intensive) size change only afterwards
        sizeAdjustment = confSizeAdjustment()
        fun outside(b: Box, ws: Box) = (b.x + b.w - 1.0 < ws.x) || (b.y + b.h - 1.0 < ws.y) || (ws.x + ws.w - 1.0 < b.x) || (ws.y + ws.h - 1.0 < b.y)
        if (w0 != null && outside(state0.box, w0)) sizeAdjustment = 0.0
        if (w1 != null && outside(state1.box, w1)) sizeAdjustment = 0.99
        // Resized, not zoomed (the same units per pixel before and after): the program is asked
        // for its new size at once and drawn unstretched while its place glides (see resizeScale).
        val (a0, a1) = size
        if (confCrispResize() && a0.first > 0 && a0.second > 0 && a1.first > 0 && a1.second > 0 && a0 != a1 && state1.box.w > 0 && state0.box.w > 0) {
            val k0 = state0.box.w / a0.first
            val k1 = state1.box.w / a1.first
            if (Math.abs(k0 - k1) < 0.02 * k1) {
                sizeAdjustment = -1.0
                resizeScale = k1
            }
        }
    }

    override fun get(at: Double): ViewDown = get(at, 0.0)

    override fun get(at: Double, carried: Double): ViewDown {
        // (Only the place goes past the end, for a curve that bounces; the rest stays between its two states.)
        val k = if (!anim) 1.0 else at
        val c = if (!anim) 0.0 else carried
        val t = k.coerceIn(0.0, 1.0)
        val moved = box.first.mix(box.second, k).carrying(speed, c)
        return ViewDown(
            zIndex = if (t > 0.5) zIndex.second else zIndex.first,
            box = moved,
            mask = mask.first.mix(mask.second, k).let { m -> if (m.w <= 0.0 && m.h <= 0.0) m else Box(m.x, m.y, m.w + speed.w * c, m.h + speed.h * c) },
            cornerRadius = cornerRadius.first + t * (cornerRadius.second - cornerRadius.first),
            acceptsInput = acceptsInput,
        ).also { res ->
            res.opacity = opacity.first + t * (opacity.second - opacity.first)
            res.size = if (t > sizeAdjustment) size.second else size.first
            res.floating = if (t > sizeAdjustment) floating.second else floating.first
            res.lockEnabled = lockEnabled
            res.workspace = workspace
            res.fixedOutput = if (t > sizeAdjustment) fixedOutput.second else fixedOutput.first
            res.logicalBox = res.box
            if (t < 1.0) res.resizeScale = resizeScale
        }
    }
}

// What [speed] (units a second) adds, [carried] seconds' worth; a box stays of some size.
internal fun Box.carrying(speed: Box, carried: Double): Box =
    if (carried == 0.0 || speed === Box.ZERO) this
    else Box(x + speed.x * carried, y + speed.y * carried, (w + speed.w * carried).coerceAtLeast(minOf(w, 1.0)), (h + speed.h * carried).coerceAtLeast(minOf(h, 1.0)))

/** newm's animate.py: something that animates between two layout states ([dt] seconds, along [curve]). */
interface Animatable {
    fun flushAnimation()
    fun animate(oldState: LayoutState, newState: LayoutState, dt: Double, curve: dev.caulis.core.Curve = dev.caulis.core.Curve.LINEAR)
}

/** newm's Animate: runs an [Interpolation] for its duration, frame by frame, along its curve. */
abstract class Animate<T> {
    private class Running<T>(val interpolation: Interpolation<T>, var start: Double, val duration: Double, var frame: Int, val curve: dev.caulis.core.Curve)

    // Going from where it was shown onto what the layout says at each frame (fingers took over).
    private class Settling<T>(val from: T, val start: Double, val duration: Double, val curve: dev.caulis.core.Curve)

    @Volatile
    private var animation: Running<T>? = null
    private var settling: Settling<T>? = null

    // What was drawn in the last two frames, and when: how fast it was going.
    private var last: T? = null
    private var before: T? = null
    private var lastAt = 0.0
    private var beforeAt = 0.0

    private fun remember(state: T, at: Double) {
        // (Two monitors' refreshes of one moment are one frame.)
        if (at - lastAt > 0.002) {
            before = last
            beforeAt = lastAt
            lastAt = at
        }
        last = state
    }

    protected fun process(defaultState: T): T {
        val now = now()
        val s = settling
        val a = animation
        if (s != null && a == null) {
            val time = (now - s.start) / s.duration
            if (time >= 1.0) {
                settling = null
                shown = null
            } else {
                animDamage()
                return blended(s.from, defaultState, safely(s.curve, time), s.curve.carried(time) * s.duration).also {
                    shown = it
                    remember(it, now)
                }
            }
        }
        if (a == null) {
            remember(defaultState, now)
            return defaultState
        }
        a.frame += 1
        if (a.frame == 1) a.start = now - 1.0 / 120.0
        // (No time: the end at once, not a frame in between.)
        val time = if (a.duration <= 0.0) 1.0 else minOf((now - a.start) / a.duration, 1.0)
        val perc = if (time >= 1.0) 1.0 else safely(a.curve, time)
        val carried = if (time >= 1.0) 0.0 else a.curve.carried(time) * a.duration
        animDamage()
        return a.interpolation.get(perc, carried).also {
            shown = it
            remember(it, now)
        }
    }

    private fun safely(curve: dev.caulis.core.Curve, time: Double): Double = try {
        curve.at(time)
    } catch (e: Exception) {
        dev.caulis.log.Logger("layout").warn("Your animation's curve failed (a straight line instead): $e")
        time
    }

    open fun flushAnimationOwn() {
        animation = null
        settling = null
        shown = null
    }

    // What was last drawn of the animation running now.
    private var shown: T? = null

    /**
     * Where it is on the screen if an animation is running ([usual] otherwise): a new animation
     * starts from here, not from where the old one was going (no jump when one replaces another).
     */
    protected fun fromHere(usual: T): T = if (animation != null || settling != null) shown ?: usual else usual

    protected fun startAnimation(interpolation: Interpolation<T>, dt: Double, curve: dev.caulis.core.Curve = dev.caulis.core.Curve.LINEAR) {
        animation = Running(interpolation, -1.0, dt.coerceAtLeast(0.0), 0, curve)
        settling = null
        shown = null
        animDamage()
    }

    /**
     * How fast what [of] gives was going in the last frames, units a second (nothing after a pause:
     * only a speed of just now counts; at most [MAX_SPEED], so one jump is not taken for a speed).
     */
    protected fun speedOf(of: (T) -> Box): Box {
        val a = before ?: return Box.ZERO
        val b = last ?: return Box.ZERO
        val dt = lastAt - beforeAt
        if (dt <= 0.0 || dt > 0.1 || now() - lastAt > 0.1) return Box.ZERO
        val from = of(a)
        val to = of(b)
        fun v(d: Double) = (d / dt).coerceIn(-MAX_SPEED, MAX_SPEED)
        val speed = Box(v(to.x - from.x), v(to.y - from.y), v(to.w - from.w), v(to.h - from.h))
        return if (speed == Box.ZERO) Box.ZERO else speed
    }

    /**
     * Fingers take over: no animation any more, but what is on its way goes on from where it is onto
     * what the layout says at each frame, [seconds] long, so nothing jumps under the fingers.
     */
    open fun settleLive(seconds: Double, curve: dev.caulis.core.Curve) {
        val from = shown
        val moving = animation != null || settling != null
        animation = null
        settling = if (moving && from != null && seconds > 0.0) Settling(from, now(), seconds, curve) else null
        if (settling == null) shown = null
        animDamage()
    }

    /** What is shown between [from] and [to] when settling (see [settleLive]); usually simply [to]. */
    protected open fun blended(from: T, to: T, at: Double, carried: Double): T = to

    /** When the animation running now ends (seconds, as [now]), or null. */
    fun finalTime(): Double? = animation?.takeIf { it.start > 0.0 }?.let { it.start + it.duration }

    /** True while an animation runs. */
    val animating: Boolean get() = animation != null || settling?.let { now() < it.start + it.duration } == true

    protected abstract fun animDamage()

    private companion object {
        const val MAX_SPEED = 12_000.0
    }
}

/** pywm's widget downstream state: where a widget of newm's own is drawn, how strongly, in which order. */
data class WidgetDown(
    val zIndex: Double,
    val box: Box,
    val opacity: Double = 1.0,
    val lockEnabled: Boolean = false,
    val workspace: Box? = null,
    val cornerRadius: Double = 0.0,
)

/** newm's WidgetDownstreamInterpolation ([preventAnim]: the widget's workspace shows changes at once). */
class WidgetDownInterpolation(state0: WidgetDown, state1: WidgetDown, private val preventAnim: Boolean = false) : Interpolation<WidgetDown> {
    private val from = state0
    private val to = state1

    override fun get(at: Double): WidgetDown {
        val t = (if (preventAnim) 1.0 else at).coerceIn(0.0, 1.0)
        return WidgetDown(
            zIndex = if (t > 0.5) to.zIndex else from.zIndex,
            box = from.box.mix(to.box, t),
            opacity = from.opacity + (to.opacity - from.opacity) * t,
            lockEnabled = from.lockEnabled,
            workspace = if (t > 0.5) to.workspace else from.workspace,
            cornerRadius = from.cornerRadius + (to.cornerRadius - from.cornerRadius) * t,
        )
    }
}

/** A colour as newm's configuration writes it: "#RRGGBB" or "#RRGGBBAA". */
fun color(text: String): dev.caulis.render.Color = dev.caulis.render.Color.hex(text)
