package newm.plugins

import dev.caulis.core.input.Gesture
import dev.caulis.tiling.Direction
import kotlin.math.abs

/** Swipes for plugins: told apart from the gesture's movement, the plugin's once it ended. */
internal object PluginGestures {
    fun swipe(api: NewmPluginApi, fingers: Int, direction: Direction, action: () -> Unit): AutoCloseable {
        var dx = 0.0
        var dy = 0.0
        var mine = false
        return api.onGesture { gesture ->
            when (gesture) {
                is Gesture.SwipeBegin -> {
                    dx = 0.0
                    dy = 0.0
                    mine = gesture.fingers == fingers
                    mine
                }
                is Gesture.SwipeUpdate -> {
                    dx += gesture.dx
                    dy += gesture.dy
                    mine
                }
                is Gesture.SwipeEnd -> {
                    val done = mine && !gesture.cancelled && directionOf(dx, dy) == direction
                    val was = mine
                    mine = false
                    if (done) action()
                    was
                }
                else -> false
            }
        }
    }

    internal fun directionOf(dx: Double, dy: Double): Direction? = when {
        abs(dx) < LEAST && abs(dy) < LEAST -> null
        abs(dx) > abs(dy) -> if (dx > 0) Direction.RIGHT else Direction.LEFT
        else -> if (dy > 0) Direction.DOWN else Direction.UP
    }

    private const val LEAST = 40.0
}
