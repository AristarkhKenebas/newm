package newm

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import newm.ui.kit.*

// What the clipboard's history holds.

/**
 * One thing copied: text, or a picture (its PNG and a picture of it to show), the program it
 * came from ([source], its app id [sourceApp] for its icon), when; [pinned] ones stay.
 */
class ClipEntry(val text: String?, val png: ByteArray?, val picture: ImageBitmap?, val width: Int, val height: Int,
                val source: String? = null, val sourceApp: String? = null, val at: Long = System.currentTimeMillis(),
                /** Copied files (their file:// addresses), or null. */
                val files: List<String>? = null) {
    val kind: ClipKind get() = when {
        files != null -> ClipKind.FILES
        picture != null -> ClipKind.PICTURES
        else -> ClipKind.TEXT
    }

    /** The files' names ("report.pdf"). */
    val fileNames: List<String> get() = files.orEmpty().map { java.net.URLDecoder.decode(it.substringAfterLast('/'), Charsets.UTF_8) }

    val time: String = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
    var pinned by mutableStateOf(false)

    fun same(other: ClipEntry) = files != null && files == other.files || files == null && other.files == null && text != null && text == other.text ||
        png != null && other.png != null && png.contentEquals(other.png)

    /** How long ago, in words ("just now", "5 min ago", "14:03"). */
    fun ago(now: Long = System.currentTimeMillis()): String {
        val minutes = (now - at) / 60_000
        return when {
            minutes < 1 -> newm.bar.tr("just now")
            minutes < 60 -> newm.bar.tr("%s min ago").replace("%s", minutes.toString())
            else -> time
        }
    }
}

/** What a copied thing is. */
enum class ClipKind { TEXT, PICTURES, FILES }

/** Which ones the list shows. */
internal enum class ClipFilter(val title: String) {
    ALL("All"), TEXT("Text"), PICTURES("Pictures"), FILES("Files"), PINNED("Pinned");

    fun has(e: ClipEntry) = when (this) {
        ALL -> true
        TEXT -> e.kind == ClipKind.TEXT
        PICTURES -> e.kind == ClipKind.PICTURES
        FILES -> e.kind == ClipKind.FILES
        PINNED -> e.pinned
    }
}
