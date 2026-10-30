package newm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap

/**
 * What the launcher shows besides its list while it does (a result's detail panel), kept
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
        return false
    }

    /** The launcher has gone: nothing of this is kept. */
    fun clear() {
        if (detailOpen || detail != null || preview != null) closeDetail()
    }
}
