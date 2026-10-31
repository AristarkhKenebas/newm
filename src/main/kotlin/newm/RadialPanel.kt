package newm

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import newm.bar.GlyphIcon
import newm.bar.tr
import newm.ui.kit.kitSurface
import newm.ui.kit.ui
import kotlin.math.cos
import kotlin.math.sin

/**
 * The radial menu's look, from the kit's tokens and the bar's colours: a disc, the chosen sector lit
 * (it glides there from wherever it is: the animation radialSelect), the items around, the chosen
 * one's words in the middle.
 */
@Composable
internal fun RadialPanel(menu: RadialMenu, wm: Shell) {
    val colors = wm.barModel.colorsNow()
    val items = menu.items
    val count = items.size.coerceAtLeast(1)
    val radius = menu.radius.toFloat()
    val selected = menu.selected
    val sweep = 360f / count

    // The lit sector's way, in degrees: always the short way round, never back through the whole circle.
    val last = remember(menu.openings) { floatArrayOf(Float.NaN) }
    val wanted = if (selected < 0) last[0] else {
        val target = selected * sweep
        val at = last[0]
        (if (at.isNaN()) target else at + (((target - at) % 360f + 540f) % 360f - 180f)).also { last[0] = it }
    }
    val angle by animateFloatAsState(if (wanted.isNaN()) 0f else wanted, NewmAnimations.spec("radialSelect", 120, NewmAnimations.FAST_OUT_SLOW_IN), label = "radialSelect")
    val lit by animateFloatAsState(if (selected >= 0) 1f else 0f, NewmAnimations.spec("radialSelect", 120, NewmAnimations.FAST_OUT_SLOW_IN), label = "radialLit")

    Box(Modifier.fillMaxSize().padding(24.dp).kitSurface(colors, CircleShape, radius.dp, ui().elevationHigh, colors.surface), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            val ring = r * 0.42f
            val inner = r - ring / 2
            val box = Size(inner * 2, inner * 2)
            val at = Offset(center.x - inner, center.y - inner)
            // (Each item's place, faintly; the chosen one lit.)
            drawCircle(colors.fill, radius = inner, style = Stroke(ring))
            if (count > 1) for (i in 0 until count) {
                val a = Math.toRadians(i * sweep - 90.0 - sweep / 2.0)
                val c = cos(a).toFloat()
                val s = sin(a).toFloat()
                drawLine(colors.surface, Offset(center.x + c * (r - ring), center.y + s * (r - ring)), Offset(center.x + c * r, center.y + s * r), strokeWidth = 2f * density)
            }
            if (lit > 0f) drawArc(colors.accent.copy(alpha = 0.55f * lit), angle - 90f - sweep / 2f + 1f, sweep - 2f, false, at, box, style = Stroke(ring))
            // Where the way points, a small dot in the middle part.
            val length = kotlin.math.hypot(menu.wayX, menu.wayY)
            if (length > 1f) {
                val k = (r - ring - 6f * density) / radius.coerceAtLeast(1f)
                drawCircle(colors.accent, radius = 3f * density, center = Offset(center.x + menu.wayX * k, center.y + menu.wayY * k))
            }
        }
        val reach = radius * 0.79f
        items.forEachIndexed { i, item ->
            val a = Math.toRadians(i * sweep - 90.0)
            val chosen = i == selected
            Box(Modifier.offset((cos(a) * reach).toFloat().dp, (sin(a) * reach).toFloat().dp)) {
                if (item.icon != null) GlyphIcon(item.icon, if (chosen) colors.text else colors.dim, if (chosen) 24.dp else 22.dp)
                else BasicText(tr(item.label).take(2), style = TextStyle(color = if (chosen) colors.text else colors.dim, fontSize = ui().title, fontWeight = FontWeight.SemiBold))
            }
        }
        Column(Modifier.width((radius * 1.1f).dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            val words = items.getOrNull(selected)?.label
            BasicText(
                if (words != null) tr(words) else "",
                style = TextStyle(color = colors.text, fontSize = ui().title, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
