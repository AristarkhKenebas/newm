package newm.bar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import dev.caulis.log.Logger
import newm.Bar
import newm.ui.kit.*

private val log = Logger("bar")

/** What a module of the bar is drawn with. */
class BarModuleScope internal constructor(val bar: Bar, val model: BarModel, val colors: BarColors, val text: TextStyle)

/**
 * The bar's modules from outside newm's list: placed by name like any other
 * (`right = listOf("mine", "clock")`), composed only while a bar shows them, so one that keeps
 * nothing and runs nothing costs nothing elsewhere. A plain list; [register] gives back what
 * takes the module away again.
 */
object BarModules {
    private val all = HashMap<String, @Composable BarModuleScope.() -> Unit>()

    /** A module drawn with Compose (a name used again replaces it). */
    @Synchronized
    fun register(name: String, content: @Composable BarModuleScope.() -> Unit): AutoCloseable {
        all[name] = content
        log.info { "Bar: module $name added" }
        return AutoCloseable { synchronized(this) { if (all[name] === content) all.remove(name) } }
    }

    /**
     * A module of a few words, without Compose: [read] is asked on a thread of its own every
     * [everySeconds] while a bar shows it (null or "": nothing shows); [onClick] on a click.
     */
    fun text(name: String, everySeconds: Int = 5, onClick: (() -> Unit)? = null, read: () -> String?): AutoCloseable = register(name) {
        var words by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(Unit) {
            while (true) {
                words = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching(read).onFailure { log.warn("Bar: module $name failed: $it") }.getOrNull()
                }
                kotlinx.coroutines.delay(everySeconds.coerceAtLeast(1) * 1000L)
            }
        }
        words?.takeIf { it.isNotEmpty() }?.let { w -> Chip(colors, Clicks(click = onClick)) { BasicText(w, style = text, maxLines = 1) } }
    }

    @Synchronized
    internal operator fun get(name: String): (@Composable BarModuleScope.() -> Unit)? = all[name]
}

/** The last readings of something, oldest first, for a small graph: a fixed ring, nothing grows. Made only when a graph is asked for. */
internal class Readings(val size: Int) {
    private val values = FloatArray(size.coerceAtLeast(2))
    private var next = 0
    var count = 0
        private set

    fun add(value: Float) {
        values[next] = value
        next = (next + 1) % values.size
        if (count < values.size) count++
    }

    /** The [i]th oldest kept. */
    operator fun get(i: Int): Float = values[Math.floorMod(next - count + i, values.size)]
}

/** The small graph of [readings] (0..100). Drawn when a new reading comes, not otherwise. */
@Composable
internal fun Sparkline(readings: Readings, stamp: Any?, color: Color, width: Int, height: Int) {
    Canvas(Modifier.width(width.dp).height(height.dp)) {
        // (Read here, so the reading [stamp] says is new draws it anew.)
        stamp.hashCode()
        val n = readings.count
        if (n < 2) return@Canvas
        val step = size.width / (readings.size - 1)
        val x0 = size.width - step * (n - 1)
        fun y(i: Int) = size.height * (1f - readings[i].coerceIn(0f, 100f) / 100f)
        val line = Path().apply {
            moveTo(x0, y(0))
            for (i in 1 until n) lineTo(x0 + step * i, y(i))
        }
        val area = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(x0, size.height)
            close()
        }
        drawPath(area, color.copy(alpha = 0.22f))
        drawPath(line, color, style = Stroke(1.2.dp.toPx()))
        drawCircle(color, 1.6.dp.toPx(), Offset(size.width, y(n - 1)))
    }
}

/** A row of a glyph and words; [Row] as the bar's modules have it. */
@Composable
internal fun GlyphAndWords(glyph: Glyph, words: String, color: Color, iconSize: Int, text: TextStyle) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlyphIcon(glyph, color, iconSize.dp)
        Spacer(Modifier.width(5.dp))
        BasicText(words, style = text.copy(color = color, fontFeatureSettings = "tnum"), maxLines = 1)
    }
}
