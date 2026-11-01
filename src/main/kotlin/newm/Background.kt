package newm

import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import dev.caulis.core.Monitor
import dev.caulis.core.OverlayCanvas
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import dev.caulis.render.GpuTexture
import dev.caulis.render.Renderer
import java.awt.image.BufferedImage
import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

// The wallpaper drawn on a monitor: its state and its part in the frame.

private val log = Logger("widgets")

/** A picture on the GPU, from [image] (BGRA, alpha premultiplied, as Caulis draws them). */
fun textureOf(renderer: Renderer, image: BufferedImage): GpuTexture {
    val w = image.width
    val h = image.height
    // Java2D turns any picture into premultiplied ARGB ints in one go (its own fast loops, not a
    // colour model asked pixel by pixel: a wallpaper took half a second of the compositor's
    // thread). An ARGB int in this little-endian memory is B, G, R, A: as the GPU takes it.
    val pre = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE)
    val g = pre.createGraphics()
    try {
        g.composite = java.awt.AlphaComposite.Src
        g.drawImage(image, 0, 0, null)
    } finally {
        g.dispose()
    }
    val ints = (pre.raster.dataBuffer as java.awt.image.DataBufferInt).data
    val texture = renderer.createTexture(w, h)
    Arena.ofConfined().use { arena ->
        val pixels = arena.allocate(w.toLong() * h * 4, 4)
        MemorySegment.copy(ints, 0, pixels, ValueLayout.JAVA_INT_UNALIGNED.withOrder(java.nio.ByteOrder.LITTLE_ENDIAN), 0, w * h)
        texture.upload(pixels, 0, h)
    }
    return texture
}

// --- the background --------------------------------------------------------------------------------

private val confOutputs = configuredValue<List<Map<String, Any?>>>("outputs", emptyList())

private val confTimeScale = configuredValue("background.time_scale", 0.15)

private val confAnimDefault = configuredValue("background.anim", true)

// background { mode = "follow" (moves and zooms with the view, newm's) | "static" or "fit" (stands still, the whole screen) }
internal val confBackgroundMode = configuredValue<String?>("background.mode", null)

/**
 * newm's BackgroundState: which part of the wallpaper an output shows — the workspace's
 * extent is the whole picture, the view in it a part, so moving and zooming the view moves
 * the wallpaper a little (parallax).
 */
class BackgroundState(layoutState: LayoutState, wsState: WorkspaceState, wallpaperSize: Pair<Int, Int>, outputSize: Pair<Double, Double>, outputScale: Double) {
    var box: DoubleArray
    var opacity: Double

    init {
        val extent = wsState.extent()
        val x1 = extent[0] - 1
        val y1 = extent[1] - 1
        val x2 = extent[2] + 1 + 1
        val y2 = extent[3] + 1 + 1
        var vx = wsState.i
        var vy = wsState.j
        var vw = wsState.size
        var vh = wsState.size
        if (vx < x1) {
            vw -= (x1 - vx)
            vx = x1
        }
        if (vy < y1) {
            vy -= (y1 - vy) // (as newm has it)
            vy = y1
        }
        if (vx + vw > x2) vw = x2 - vx
        if (vy + vh > y2) vh = y2 - vy

        val ex = x1
        val ey = y1
        val ew = x2 - x1
        val eh = y2 - y1
        opacity = layoutState.backgroundOpacity

        // 1., 2.: the viewport within [0, 1] x [0, 1].
        vx = (vx - ex) / ew
        vy = (vy - ey) / eh
        vw /= ew
        vh /= eh
        // 3.
        vw = min(1.0, vw)
        vh = min(1.0, vh)
        vx = max(0.0, min(1 - vw, vx))
        vy = max(0.0, min(1 - vh, vy))
        // 4.: within the picture's pixels.
        val (width, height) = wallpaperSize.first.toDouble() to wallpaperSize.second.toDouble()
        val (outputWidth, outputHeight) = outputSize
        vx *= width
        vy *= height
        vw *= width
        vh *= height

        val w0 = width / ew
        val h0 = height / eh
        val w1 = outputWidth * outputScale
        val h1 = outputHeight * outputScale
        var vxp: Double
        var vyp: Double
        var vwp: Double
        var vhp: Double
        if (abs(w0 - width) > 0.1 && abs(h0 - height) > 0.1 && width > w1 && height > h1) {
            // 5a., 5b.
            vwp = width + (w1 - width) / (w0 - width) * (vw - width)
            vhp = height + (h1 - height) / (h0 - height) * (vh - height)
            if (abs(vw - vwp) < 0.1 || abs(vh - vhp) < 0.1) {
                vxp = vx
                vyp = vy
            } else {
                vxp = (width - vwp) / (width - vw) * vx
                vyp = (height - vhp) / (height - vh) * vy
            }
        } else {
            vxp = vx
            vyp = vy
            vwp = vw
            vhp = vh
        }

        // 6.: the output's aspect ratio.
        var x = vxp
        var y = vyp
        var w = vwp
        var h = vhp
        if (w / h < outputWidth / outputHeight) {
            val newH = outputHeight * w / outputWidth
            y -= (newH - h) / 2.0
            h = newH
        } else {
            val newW = outputWidth * h / outputHeight
            x -= (newW - w) / 2.0
            w = newW
        }
        // (A safety net: should not be needed.)
        var scaleFac = 1.0
        if (w > width) scaleFac = width / w
        if (h > height) scaleFac = min(scaleFac, height / h)
        w *= scaleFac
        h *= scaleFac
        if (x < 0) x = 0.0
        if (y < 0) y = 0.0
        if (x + w > width) x = width - w
        if (y + h > height) y = height - h

        // 7.: in output coordinates.
        val fx = -x * outputWidth / w
        val fy = -y * outputHeight / h
        val fw = width * outputWidth / w
        val fh = height * outputHeight / h
        box = doubleArrayOf(fx, fy, ceil(fw), ceil(fh))
    }

    fun setMax(wallpaperSize: Pair<Int, Int>, outputSize: Pair<Double, Double>) {
        opacity = 1.0
        var x = 0.0
        var y = 0.0
        var w = outputSize.first
        var h = outputSize.second
        if (w / h > wallpaperSize.first.toDouble() / wallpaperSize.second) {
            val newH = wallpaperSize.second * w / wallpaperSize.first
            y -= (newH - h) / 2.0
            h = newH
        } else {
            val newW = wallpaperSize.first * h / wallpaperSize.second
            x -= (newW - w) / 2.0
            w = newW
        }
        box = doubleArrayOf(x, y, ceil(w), ceil(h))
    }

    fun delta(other: BackgroundState): Double =
        (0 until 4).sumOf { abs(box[it] - other.box[it]) } + 1000 * abs(opacity - other.opacity)

    fun approach(other: BackgroundState, timeScale: Double, dt: Double) {
        val factor = min(1.0, dt / timeScale)
        opacity += (other.opacity - opacity) * factor
        for (k in 0 until 4) box[k] += (other.box[k] - box[k]) * factor
    }

    override fun toString() = "<BackgroundState box=${box.toList()} opacity=$opacity>"
}

/**
 * newm's Background widget: the wallpaper of one output, gliding behind the view's moves — a
 * picture, or ([shader]) a moving one drawn by the GPU, as big as a picture half again the
 * screen's size would be (it moves and zooms with the view just the same).
 */
class Background(
    private val wm: Shell,
    val monitor: Monitor,
    workspace: Workspace,
    private val picture: Wallpaper?,
    private val shader: dev.caulis.core.WallpaperShader? = null,
) : Animatable {
    private var preventAnim = when (confBackgroundMode()?.lowercase()) {
        "static", "still", "fixed", "fit" -> true
        "follow", "move", "parallax" -> workspace.preventAnim
        else -> !confAnimDefault() || workspace.preventAnim
    }
    private val size = picture?.let { it.width to it.height } ?: (Math.round(monitor.pixelWidth * SHADER_SIZE).toInt() to Math.round(monitor.pixelHeight * SHADER_SIZE).toInt())

    // A shader's own fading in (a picture's is the picture's).
    private val appear = picture ?: Fade()
    private val output get() = monitor.area.width.toDouble() to monitor.area.height.toDouble()
    private var current = state(wm.state)
    private var target = state(wm.state)
    private var lastFrame = 0.0
    private var animCaught: Double? = null

    init {
        for (o in confOutputs()) {
            if (o["name"] == monitor.name) {
                val bg = o["background"] as? Map<*, *>
                if (bg?.get("anim") == false) preventAnim = true
            }
        }
        if (preventAnim) current.setMax(size, output)
    }

    // (The wall its monitor shows now; while walls change, the wallpaper goes on behind them.)
    private fun state(s: LayoutState) = BackgroundState(s, s.workspaceState(wm.workspaces.firstOrNull { monitor in it.outputs } ?: wm.workspaces[0]), size, output, monitor.scale)

    override fun animate(oldState: LayoutState, newState: LayoutState, dt: Double, curve: dev.caulis.core.Curve) {
        if (preventAnim) return
        animCaught = -dt
        target = state(newState)
        wm.damage()
    }

    override fun flushAnimation() {
        animCaught = null
    }

    /** True while it glides towards where the view says, or fades in. */
    val moving: Boolean get() = (!preventAnim && current.delta(target) > 1) || appear.fading

    fun draw(canvas: OverlayCanvas) {
        if (!preventAnim) {
            val t = now()
            val caught = animCaught
            if (caught == null) {
                val next = state(wm.state)
                if (next.delta(target) > 1) target = next
            } else if (caught < 0) {
                animCaught = t - 1.0 / 120.0 - caught
                lastFrame = t - 1.0 / 120.0
            }
            // (Gliding: backgroundMove, background.time_scale its usual time; off, right where the view says.)
            val glide = NewmAnimations.resolveSeconds("backgroundMove", confTimeScale())
            if (current.delta(target) > 1 && glide.on) {
                current.approach(target, glide.seconds, t - lastFrame)
            } else if (current !== target) {
                current = target
            }
            lastFrame = t
        }
        val b = current.box
        val rect = Rect(monitor.area.x + Math.round(b[0]).toInt(), monitor.area.y + Math.round(b[1]).toInt(), Math.round(b[2]).toInt(), Math.round(b[3]).toInt())
        val alpha = current.opacity.toFloat() * appear.appearing()
        if (shader != null) canvas.wallpaper(shader, rect, alpha) else if (picture != null) canvas.image(picture.texture, rect, alpha)
    }

    private companion object {
        // A shader wallpaper is as big as a picture this many times the screen's size (room to move with the view).
        const val SHADER_SIZE = 1.5
    }
}
