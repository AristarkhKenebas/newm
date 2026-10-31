package newm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap

/**
 * What the launcher shows besides its list while it does (a detail panel, graphs), kept
 * outside its scene: everything here is let go the moment the launcher has closed.
 */
internal class LauncherExtras {

    /** The detail panel is open. */
    var detailOpen by mutableStateOf(false)
    var detail by mutableStateOf<LauncherDetail?>(null)
    /** The result [detail] is about; it follows the choice in the list. */
    var detailOf by mutableStateOf<DesktopApp?>(null)
    /** The quick look of [detail]'s picture, and the original's size. */
    var preview by mutableStateOf<ImageBitmap?>(null)
    var previewSize by mutableStateOf<Pair<Int, Int>?>(null)
    /** The panel's action chosen with Tab (-1: none, Enter starts the result). */
    var actionAt by mutableIntStateOf(-1)

    /** The graphs shown instead of the list (null: none), and how far the launcher has grown for them (0..1). */
    var graph by mutableStateOf<GraphSession?>(null)
    var grow by mutableFloatStateOf(0f)
    /** What was typed when Escape closed the graphs: not opened again until it changes. */
    var graphDismissed: String? = null
    /** What is typed now (for [back]). */
    var typed: String = ""

    fun openGraph(query: GraphQuery) {
        if (detailOpen) closeDetail()
        graph = GraphSession(query)
        heavy = true
        graphDismissed = null
    }

    fun closeGraph() {
        graph = null
    }

    /** Fingers pinching over the graph: see [GraphSession.pinch]. */
    private var pinching = false

    /** A touchpad's [gesture] while the launcher is open: a pinch zooms the graph. True if it took it. */
    fun touchpad(gesture: dev.caulis.core.input.Gesture): Boolean {
        val g = graph
        return when (gesture) {
            is dev.caulis.core.input.Gesture.PinchBegin -> {
                pinching = g != null && gesture.fingers == 2
                g?.pinchLast = 1.0
                pinching
            }
            is dev.caulis.core.input.Gesture.PinchUpdate -> {
                if (pinching) g?.pinch(gesture.scale)
                pinching
            }
            is dev.caulis.core.input.Gesture.PinchEnd -> pinching.also { pinching = false }
            else -> false
        }
    }

    fun openDetail() {
        detailOpen = true
        actionAt = -1
    }

    fun closeDetail() {
        detailOpen = false
        detail = null
        detailOf = null
        preview = null
        previewSize = null
        actionAt = -1
    }

    /**
     * Escape: what is open inside the launcher closes first.
     * True if something did (the launcher stays).
     */
    fun back(): Boolean {
        if (detailOpen) {
            closeDetail()
            return true
        }
        if (graph != null) {
            graphDismissed = typed
            closeGraph()
            return true
        }
        return false
    }

    /** Something big was shown since the launcher opened (a picture, graphs). */
    var heavy = false

    /** The launcher has gone: nothing of this is kept. True if something big was shown (once). */
    fun clear(): Boolean {
        val wasHeavy = heavy
        LauncherProviders.release()
        heavy = false
        if (detailOpen || detail != null || preview != null) closeDetail()
        graph = null
        grow = 0f
        graphDismissed = null
        return wasHeavy
    }
}
