package newm

import dev.caulis.log.Logger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val log = Logger("widgets")

private val confColor = configuredValue("background.color", "")
private val confGradient = configuredValue("background.gradient", emptyList<String>())
private val confAngle = configuredValue("background.gradient_angle", 160.0)

/**
 * background { color } and { gradient }: no picture to read, keep or pay for. Made as a very small
 * picture the GPU stretches (a straight gradient stretches without losing anything), in the same
 * way as any wallpaper, under a name of its own in place of a path.
 */
internal object PlainBackground {
    class Plain(val colors: List<Int>, val angle: Double)

    private const val PREFIX = "plain:"

    /** The name standing for what the configuration says, or null: it wants a picture. */
    fun configured(): String? {
        val colors = confGradient().ifEmpty { listOfNotNull(confColor().takeIf { it.isNotBlank() }) }
        return if (colors.isEmpty()) null else "$PREFIX${colors.joinToString(",")}@${confAngle()}"
    }

    /** What the name stands for; null: it is a path. A colour that is none is told and left out. */
    fun parse(path: String): Plain? {
        if (!path.startsWith(PREFIX)) return null
        val colors = path.removePrefix(PREFIX).substringBefore('@').split(',').mapNotNull { argbOf(it.trim()) }
        return Plain(colors.ifEmpty { listOf(0xFF000000.toInt()) }, path.substringAfter('@', "160").toDoubleOrNull() ?: 160.0)
    }

    // "#RRGGBB" as an opaque colour; null (told) when it is not one.
    private fun argbOf(text: String): Int? {
        val hex = text.removePrefix("#").take(6)
        val v = hex.toIntOrNull(16)
        if (v == null || hex.length != 6) return null.also { log.warn("background: \"$text\" is not a colour (\"#RRGGBB\")") }
        return (0xFF000000.toInt() or v)
    }

    /** Where a gradient at [angle] degrees starts and ends in a picture of [w] x [h]: through its middle, reaching its corners. */
    fun ends(angle: Double, w: Int, h: Int): FloatArray {
        val a = angle * PI / 180
        val dx = sin(a)
        val dy = -cos(a)
        val half = (abs(dx) * w + abs(dy) * h) / 2
        val cx = w / 2.0
        val cy = h / 2.0
        return floatArrayOf((cx - dx * half).toFloat(), (cy - dy * half).toFloat(), (cx + dx * half).toFloat(), (cy + dy * half).toFloat())
    }

    /** Its picture. (One colour: four pixels. A gradient: small, and a little noise against bands.) */
    fun picture(plain: Plain): java.awt.image.BufferedImage {
        val solid = plain.colors.size == 1
        val w = if (solid) 2 else 640
        val h = if (solid) 2 else 360
        val image = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB)
        val row = IntArray(w)
        if (solid) row.fill(plain.colors[0])
        val noise = java.util.Random(1)
        val e = ends(plain.angle, w, h)
        val dx = e[2] - e[0]
        val dy = e[3] - e[1]
        val long = (dx * dx + dy * dy).coerceAtLeast(1f)
        for (y in 0 until h) {
            if (!solid) for (x in 0 until w) row[x] = colourAt(plain.colors, ((x - e[0]) * dx + (y - e[1]) * dy) / long, noise.nextFloat())
            image.setRGB(0, y, w, 1, row, 0, w)
        }
        return image
    }

    /** The gradient's colour at [t] (0..1), rounded by [dither] (0..1) rather than to the nearest. */
    fun colourAt(colors: List<Int>, t: Float, dither: Float): Int {
        val at = t.coerceIn(0f, 1f) * (colors.size - 1)
        val i = at.toInt().coerceAtMost(colors.size - 2)
        val f = at - i
        val a = colors[i]
        val b = colors[i + 1]
        fun part(shift: Int): Int {
            val from = (a ushr shift) and 0xFF
            val to = (b ushr shift) and 0xFF
            return (from + (to - from) * f + dither).toInt().coerceIn(0, 255) shl shift
        }
        return 0xFF000000.toInt() or part(16) or part(8) or part(0)
    }
}
