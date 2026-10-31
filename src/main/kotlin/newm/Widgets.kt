package newm

import androidx.compose.foundation.background
import dev.caulis.core.Drawing
import dev.caulis.core.DrawingLevel
import dev.caulis.core.Monitor
import dev.caulis.core.OverlayCanvas
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import dev.caulis.render.GpuTexture
import java.awt.image.BufferedImage

private val log = Logger("widgets")

/** Fading in once, from the first time it is asked (the animation "backgroundIn"). */
open class Fade {
    // When it was first shown (System.nanoTime): it fades in from then, once (not again on a reload).
    private var shownAt = 0L

    /** How far it has faded in (0..1, along backgroundIn's curve; 600 ms, fast at first, usually). */
    fun appearing(): Float {
        if (shownAt == 0L) shownAt = System.nanoTime()
        val fade = NewmAnimations["backgroundIn"]
        if (!fade.on) return 1f
        return fade.at((System.nanoTime() - shownAt) / (fade.millis * 1_000_000.0)).toFloat().coerceIn(0f, 1f)
    }

    /** Takes the place of a picture already on the screen: no fading in again. */
    fun shownAlready() {
        shownAt = 1L
    }

    /** Still fading in. */
    val fading: Boolean get() = shownAt == 0L || System.nanoTime() - shownAt < NewmAnimations["backgroundIn"].effectiveMillis * 1_000_000L
}

internal val confScreenCornerRadius = configuredValue("corner_radius", 18)

/** newm's Corner widgets: each output's corners rounded off in black, above everything. */
class Corners(private val wm: Shell) {
    // The four corners at a size in pixels: top-left, top-right, bottom-left, bottom-right.
    // One set per size, kept as long as a monitor has that size: monitors of different scales each use
    // theirs in the same frame (closing one set for the next left the first monitor's pictures dead).
    private val textures = HashMap<Int, List<GpuTexture>>()

    private fun texturesFor(pixels: Int): List<GpuTexture> {
        textures[pixels]?.let { return it }
        // (Sizes no monitor has any more: gone. Never one the frame being made may still draw.)
        val wanted = wm.caulis.desktop.monitors.map { Math.round(it.scale * confScreenCornerRadius()).toInt() }.toSet()
        for (old in textures.keys - wanted) textures.remove(old)?.forEach(GpuTexture::close)
        val list = listOf(true to true, false to true, true to false, false to false).map { (left, top) ->
            val image = BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_ARGB)
            // The circle's middle is the corner's inner point: outside it, black.
            val cx = if (left) pixels.toDouble() else 0.0
            val cy = if (top) pixels.toDouble() else 0.0
            for (y in 0 until pixels) for (x in 0 until pixels) {
                val dx = x + 0.5 - cx
                val dy = y + 0.5 - cy
                val d = Math.sqrt(dx * dx + dy * dy)
                val a = (d - pixels + 0.5).coerceIn(0.0, 1.0)
                image.setRGB(x, y, (Math.round(a * 255).toInt() shl 24))
            }
            textureOf(wm.caulis.desktop.renderer, image)
        }
        textures[pixels] = list
        log.info { "The screen's corners made at $pixels pixels (${textures.size} size(s) kept)" }
        return list
    }

    fun draw(monitor: Monitor, canvas: OverlayCanvas) {
        val r = confScreenCornerRadius()
        if (r <= 0) return
        val list = texturesFor(Math.round(monitor.scale * r).toInt())
        val a = monitor.area
        canvas.image(list[0], Rect(a.x, a.y, r, r))
        canvas.image(list[1], Rect(a.right - r, a.y, r, r))
        canvas.image(list[2], Rect(a.x, a.bottom - r, r, r))
        canvas.image(list[3], Rect(a.right - r, a.bottom - r, r, r))
    }
}

/** The background and the screen's corners as Caulis drawings (one each, every output). */
internal fun Layout.addWidgetDrawings(backgrounds: () -> List<Background>, corners: Corners, bars: () -> List<Bar>) {
    caulis.addDrawing(DrawingLevel.WALLPAPER, object : Drawing {
        override fun draw(monitor: Monitor, canvas: OverlayCanvas) {
            backgrounds().filter { it.monitor === monitor }.forEach { it.draw(canvas) }
        }

        override fun animating(now: Long): Boolean = backgrounds().any { it.moving }
    })
    caulis.addDrawing(DrawingLevel.ON_TOP, object : Drawing {
        override fun draw(monitor: Monitor, canvas: OverlayCanvas) {
            corners.draw(monitor, canvas)
            // Behind a see-through bar: blurred (the bar itself comes above, rounded at the screen's corners).
            for (bar in bars()) if (bar.monitor === monitor && bar.blur) for ((area, radius) in bar.blurAreas()) canvas.blur(area, radius = radius, size = 8, passes = 3)
        }
    })
}
