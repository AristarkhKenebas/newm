package newm

// The layout's queue: its animations and overlays, one after the other.

import dev.caulis.log.Logger
import kotlin.math.max

private val log = Logger("layout")

// animations { retarget = false }: a new animation waits for the one running to end (true: it takes over at once, from where things are).
private val confRetarget = configuredValue("animations.retarget", true)

/** A layout reducer: the state now → (the animation's first state or null, its last state or null). */
typealias Reducer = (LayoutState) -> Pair<LayoutState?, LayoutState?>

/** newm's Animation: a reducer run when its turn comes, then animated to its final state. */
class Animation(
    private val layout: Layout,
    private val reducer: Reducer,
    duration: Double,
    private val then: (() -> Unit)?,
    val overlaySafe: Boolean = false,
    private val curve: dev.caulis.core.Curve = dev.caulis.core.Curve.LINEAR,
) {
    private var initialState: LayoutState? = null
    private var finalState: LayoutState? = null
    private var started = false
    private var finish: Double? = null
    // The workspaces it was made for (the monitors may change while it runs).
    private var generation = -1
    private var wallsVersion = -1

    // (0: at once — the animation is off.)
    private val duration = max(0.0, duration)

    fun checkFinished(): Boolean {
        if (started && finalState == null) return finished(null)
        if (started && finish == null) finish = layout.finalTimeAll()
        val f = finish
        if (f != null && now() > f) return finished(finalState)
        return false
    }

    // Its final state written, `then` run and the parts' animations flushed — whatever fails
    // on the way, so the queue goes on.
    // (`then` runs even when the final state fails: it may let go of what holds frames on.)
    private fun finished(state: LayoutState?): Boolean {
        try {
            if (state != null) {
                // Made before the monitors changed: on the workspaces there are now (else a
                // workspace gone came back with it).
                if (generation != layout.layoutGeneration || wallsVersion != layout.walls.version) {
                    log.info { "Animation made for older workspaces: its final state moved onto the ones now" }
                    state.withWorkspaces(layout)
                }
                layout.update(state)
            }
        } catch (e: Exception) {
            log.error("Finishing an animation", e)
        }
        try {
            then?.invoke()
        } catch (e: Exception) {
            log.error("After an animation", e)
        } finally {
            layout.doFlushAnimation()
        }
        return true
    }

    /**
     * Replaced by the next one while it runs: its final state counts from now on, what was to
     * follow it follows now, and what is on the screen stays where it is, for the next one to start
     * from there. Not an overlay's coming in (only its going), not one made for monitors gone.
     */
    fun replacedByNext(): Boolean {
        if (!started) return false
        if (overlaySafe && (then == null || layout.destroyingOverlay == null)) return false
        val state = finalState
        if (state != null) {
            if (generation != layout.layoutGeneration) return false
            layout.update(state)
        }
        try {
            then?.invoke()
        } catch (e: Exception) {
            log.error("After an animation", e)
        }
        return true
    }

    /** The state it ends in (null: none, or it has not started): what changed meanwhile has to be there too. */
    val endState: LayoutState? get() = finalState

    /** Given up (it failed): what was to follow it runs all the same. */
    fun abandon() {
        finished(null)
    }

    fun start() {
        generation = layout.layoutGeneration
        wallsVersion = layout.walls.version
        // (What the reducer starts along with it — the focus border — goes as long, along the same curve.)
        layout.runningAnimation = duration to curve
        try {
            reducer(layout.state).let { (i, f) ->
                initialState = i
                finalState = f
            }
            initialState?.let(layout::update)
            // (Replacing one under way and going nowhere new: what is on the way still has to get there.)
            val under = layout.animatingNow()
            if (finalState == null && under) finalState = layout.state
            val f = finalState
            if (f != null) {
                // Enforce constraints on the final state.
                f.constrainAndValidate()
                if (f == layout.state && !under) {
                    log.trace { "Skipping moot animation" }
                    finalState = null
                } else {
                    layout.animateAll(f, duration, curve)
                }
            } else {
                log.trace { "Animation decided not to take place anymore" }
            }
        } catch (e: Exception) {
            // (No final state: it ends at once and the queue goes on.)
            log.error("During animation start", e)
            initialState = null
            finalState = null
        } finally {
            started = true
        }
    }

    override fun toString() = "$initialState -> $finalState ($duration${if (then != null) ", then" else ""})"
}

/**
 * newm's LayoutThread: overlays and animations one after the other (an overlay-safe animation
 * also while an overlay is open), looked at 30 times a second. newm ran it on a thread of its
 * own; here it runs on the compositor's thread, so the state is never touched by two at once.
 */
class LayoutQueue(private val layout: Layout) {
    private val pending = ArrayList<Any>() // Overlay or Animation
    private var currentOverlay: Overlay? = null
    private var currentAnimation: Animation? = null
    private var ticker: AutoCloseable? = null
    private var started = false
    private var tickPosted = false

    // About 30 times a second while something is queued, runs or the configuration wants
    // every_frame (synchronous_update); asleep otherwise (an idle compositor wakes for nothing).
    private val tickMillis = 1000L / 30

    fun start() {
        started = true
        wake()
    }

    fun stop() {
        started = false
        ticker?.close()
        ticker = null
    }

    /** Ticks again if there is work (something queued or running, or every_frame configured). */
    fun wake() {
        if (!started || ticker != null || !busy()) return
        log.trace { "Layout queue ticking" }
        ticker = layout.every(tickMillis) { tick() }
    }

    /** Whether the queue ticks now (for tests and the log). */
    val ticking: Boolean get() = ticker != null

    private fun busy(): Boolean =
        pending.isNotEmpty() || currentOverlay != null || currentAnimation != null || confSynchronousUpdate() !== noSynchronousUpdate

    fun push(next: Any) {
        if (next is Overlay) {
            if (currentOverlay != null || pending.any { it is Overlay }) {
                log.trace { "Rejecting queued overlay" }
                return
            }
            log.trace { "Queuing overlay" }
            pending += next
        } else if (next is Animation) {
            if (next.overlaySafe) {
                log.trace { "Overlay-safe animation not queued" }
                pending.add(0, next)
            } else {
                log.trace { "Queuing animation" }
                pending += next
            }
        }
        wake()
        // (Now, not at the next look: a key's animation starts within the frame it was pressed in.)
        if (started && !tickPosted) {
            tickPosted = true
            layout.caulis.post {
                tickPosted = false
                if (started) tick()
            }
        }
    }

    /**
     * Fingers take over now (they do not wait for what runs: its final state counts at once, what
     * was to follow it follows, and what is on the screen glides on from where it is onto what the
     * fingers say). False: not possible now (animations { retarget = false }, an overlay coming in or there).
     */
    fun fingersTakeOver(): Boolean {
        if (!confRetarget()) return currentAnimation == null && currentOverlay == null && pending.isEmpty()
        val o = currentOverlay
        if (o != null && layout.destroyingOverlay !== o) return false
        takingOver = true
        try {
            // (Asked for just before: they count too.)
            while (true) {
                val next = pending.firstOrNull() as? Animation ?: break
                if (next.overlaySafe) break
                val running = currentAnimation
                if (running != null) {
                    if (!running.replacedByNext()) return false
                    currentAnimation = null
                    layout.exitConstantDamage()
                }
                pending.removeAt(0)
                currentAnimation = next
                layout.enterConstantDamage()
                next.start()
            }
            val running = currentAnimation
            if (running != null) {
                if (!running.replacedByNext()) return false
                currentAnimation = null
                layout.exitConstantDamage()
            }
            log.trace { "Fingers take over from what runs" }
            layout.settleUnderFingers()
            return currentOverlay == null && currentAnimation == null
        } finally {
            takingOver = false
        }
    }

    /** True while fingers take over: the old gesture is over already, the new one is not to be reset. */
    var takingOver = false
        private set

    /** The state the animation running now ends in, or null. */
    val runningEndState: LayoutState? get() = currentAnimation?.endState

    /** An overlay asked for just now starts at once, not at the next look. */
    fun startNow() {
        if (started) tick()
    }

    fun onOverlayDestroyed() {
        log.trace { "Finishing overlay..." }
        currentOverlay = null
        layout.exitConstantDamage()
    }

    private fun tick() {
        try {
            val first = pending.firstOrNull()
            // A new animation asked for while one runs: it takes over now, from where things are
            // on the screen (animations { retarget }), instead of the keys waiting in a line.
            val running = currentAnimation
            val overlayGoing = currentOverlay != null && layout.destroyingOverlay === currentOverlay
            if (first is Animation && running != null && !first.overlaySafe && (currentOverlay == null || overlayGoing) && confRetarget() && running.replacedByNext() ||
                first is LauncherOverlay && running != null && currentOverlay == null && confRetarget() && running.replacedByNext()
            ) {
                log.trace { "Animation replaced by the next one, from where it is" }
                currentAnimation = null
                layout.exitConstantDamage()
            }
            // (Frames held from the start of each, let go when it ends — or fails to start.)
            if (first is Overlay) {
                if (currentAnimation == null && currentOverlay == null) {
                    log.trace { "Starting overlay..." }
                    pending.removeAt(0)
                    currentOverlay = first
                    layout.enterConstantDamage()
                    try {
                        layout.startOverlay(first)
                    } catch (e: Exception) {
                        log.error("The overlay ${first::class.simpleName} failed to start: left", e)
                        currentOverlay = null
                        layout.overlayFailed(first)
                        layout.exitConstantDamage()
                    }
                }
            } else if (first is Animation) {
                if (currentAnimation == null && (currentOverlay == null || first.overlaySafe)) {
                    log.trace { "Starting animation..." }
                    pending.removeAt(0)
                    currentAnimation = first
                    layout.enterConstantDamage()
                    try {
                        first.start()
                    } catch (e: Exception) {
                        log.error("The animation ${first::class.simpleName} failed to start: left", e)
                        currentAnimation = null
                        first.abandon()
                        layout.exitConstantDamage()
                    }
                }
            }
            currentAnimation?.let { a ->
                // (One that fails to finish is done all the same: never the queue stopped for good.)
                val done = try {
                    a.checkFinished()
                } catch (e: Exception) {
                    log.error("Finishing the animation ${a::class.simpleName} failed", e)
                    a.abandon()
                    true
                }
                if (done) {
                    log.trace { "Finishing animation..." }
                    currentAnimation = null
                    layout.exitConstantDamage()
                }
            }
            confSynchronousUpdate()()
        } catch (e: Exception) {
            log.error("Unexpected during the layout's queue", e)
        }
        // Nothing left to do: asleep until the next push.
        if (!busy()) {
            ticker?.close()
            ticker = null
            log.trace { "Layout queue idle" }
        }
    }
}
