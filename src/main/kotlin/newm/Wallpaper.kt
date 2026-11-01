package newm

import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import dev.caulis.log.Logger
import dev.caulis.render.GpuTexture
import dev.caulis.render.Renderer
import java.awt.image.BufferedImage
import java.lang.foreign.MemorySegment

// The wallpaper's picture, read from a file, and how big it is kept.

private val log = Logger("widgets")

/** A wallpaper picture on the GPU ("resource:wallpaper.jpg": newm's own), fading in the first time it shows. */
class Wallpaper(
    val texture: GpuTexture,
    /** The picture's own size: where it lies on the screen does not depend on how many of its pixels are kept. */
    val width: Int,
    val height: Int,
    /** The long side it was made smaller to ([WallpaperImage]), or null: every pixel of it is kept. */
    val reducedTo: Int? = null,
) : Fade() {

    companion object {
        // The picture read from [path] (slow for a big one: not on the compositor's thread). Decoded
        // by Skia into native memory ([WallpaperImage]); Java's own reader only for what Skia cannot read.
        // [longSide]: at most this many pixels along its long side are kept (see wallpaperLongSide).
        fun read(path: String, longSide: Int = Int.MAX_VALUE): BufferedImage? = try {
            val t0 = System.nanoTime()
            val image = PlainBackground.parse(path)?.let(PlainBackground::picture) ?: run {
                val bytes = bytesOf(path) ?: error("not found")
                val svg = path.lowercase().endsWith(".svg")
                (if (svg) svg(bytes, longSide) else decoded(bytes, longSide)) ?: javax.imageio.ImageIO.read(java.io.ByteArrayInputStream(bytes)) ?: error("not a picture")
            }
            val (w, h) = (image as? WallpaperImage)?.let { it.fullWidth to it.fullHeight } ?: (image.width to image.height)
            log.info { "Wallpaper $path: ${w}x$h${(image as? WallpaperImage)?.reducedTo?.let { ", kept at $it px along its long side" }.orEmpty()}, read in ${(System.nanoTime() - t0) / 1_000_000} ms" }
            image
        } catch (e: Exception) {
            log.warn("The wallpaper $path cannot be shown: $e")
            null
        }

        // The file of [path]: newm's own ("resource:"), or a file. A relative path is from the
        // configuration's folder (a ready configuration's picture lies in its own folder there),
        // else newm's own copy of a ready one.
        internal fun bytesOf(path: String): ByteArray? {
            fun own(name: String) = Wallpaper::class.java.getResourceAsStream("/newm/templates/$name")?.use { it.readAllBytes() }
            if (path.startsWith("resource:")) return own(path.removePrefix("resource:"))
            val file = java.nio.file.Path.of(expandHome(path))
            if (file.isAbsolute) return java.nio.file.Files.readAllBytes(file)
            val home = java.nio.file.Path.of(System.getenv("HOME") ?: System.getProperty("user.home"))
            val inConfig = home.resolve(".config/newm").resolve(file)
            return if (java.nio.file.Files.isRegularFile(inConfig)) java.nio.file.Files.readAllBytes(inConfig)
            else own(path) ?: java.nio.file.Files.readAllBytes(file)
        }

        // The long side an SVG wallpaper is drawn at: sharp on a 4K screen and when zoomed in a little (newm issue 86).
        private const val SVG_LONG_SIDE = 5120

        // [bytes] (JPEG, PNG, WebP, GIF, BMP) decoded by Skia, or null if it cannot.
        private fun decoded(bytes: ByteArray, longSide: Int): WallpaperImage? = direct(bytes)?.let { WallpaperImage.of(it, longSide) } ?: run {
            val image = runCatching { org.jetbrains.skia.Image.makeFromEncoded(bytes) }.getOrNull() ?: return null
            try {
                val bitmap = org.jetbrains.skia.Bitmap()
                if (!bitmap.allocPixels(org.jetbrains.skia.ImageInfo.makeN32Premul(image.width, image.height)) || !image.readPixels(bitmap)) {
                    bitmap.close()
                    return null
                }
                WallpaperImage.of(bitmap, longSide)
            } finally {
                image.close()
            }
        }

        // The picture decoded straight into one block of pixels. (Through an Image there are two
        // for a moment, this one and the Image's own, 70 MB for newm's own picture: the highest
        // memory of a start without menus drawn ahead.) Null for one that is turned (its EXIF
        // says so: an Image turns it) or that the codec cannot read.
        private fun direct(bytes: ByteArray): org.jetbrains.skia.Bitmap? = runCatching {
            org.jetbrains.skia.Data.makeFromBytes(bytes).use { data ->
                org.jetbrains.skia.Codec.makeFromData(data).use { codec ->
                    if (codec.encodedOrigin != org.jetbrains.skia.EncodedOrigin.TOP_LEFT) return null
                    val bitmap = org.jetbrains.skia.Bitmap()
                    try {
                        check(bitmap.allocPixels(org.jetbrains.skia.ImageInfo.makeN32Premul(codec.width, codec.height)))
                        codec.readPixels(bitmap)
                        bitmap
                    } catch (e: Exception) {
                        bitmap.close()
                        throw e
                    }
                }
            }
        }.getOrNull()

        // An SVG drawn by Skia at [SVG_LONG_SIDE] pixels along its long side, in its own proportions.
        private fun svg(bytes: ByteArray, longSide: Int): BufferedImage? {
            val dom = org.jetbrains.skia.svg.SVGDOM(org.jetbrains.skia.Data.makeFromBytes(bytes))
            val root = dom.root ?: return null
            val viewBox = root.viewBox
            var w = viewBox?.width ?: root.width.value
            var h = viewBox?.height ?: root.height.value
            if (w <= 0f || h <= 0f) { w = 16f; h = 9f }
            val scale = minOf(SVG_LONG_SIDE, longSide) / maxOf(w, h)
            val width = (w * scale).toInt().coerceAtLeast(1)
            val height = (h * scale).toInt().coerceAtLeast(1)
            dom.setContainerSize(width.toFloat(), height.toFloat())
            val bitmap = org.jetbrains.skia.Bitmap()
            if (!bitmap.allocPixels(org.jetbrains.skia.ImageInfo.makeN32Premul(width, height))) {
                bitmap.close()
                return null
            }
            org.jetbrains.skia.Canvas(bitmap).use { canvas ->
                canvas.clear(0xFF000000.toInt())
                dom.render(canvas)
            }
            dom.close()
            return WallpaperImage.of(bitmap)
        }

        /** The picture of [image] on the GPU (on the compositor's thread). */
        fun of(renderer: Renderer, image: BufferedImage): Wallpaper {
            if (image is WallpaperImage) image.texture(renderer)?.let { return Wallpaper(it, image.fullWidth, image.fullHeight, image.reducedTo) }
            return Wallpaper(textureOf(renderer, image), image.width, image.height)
        }
    }
}

/**
 * A wallpaper as [Wallpaper.read] read it: its pixels decoded by Skia into native memory (BGRA,
 * premultiplied: as the GPU takes them) — not through Java's heap: Java's JPEG reader went
 * through ~300 MB of heap for newm's own 3674x2454 picture, Java's heap grew that big and
 * stayed so for a minute; and turning it into the GPU's order took the compositor's thread for
 * a moment. As a picture it is only a small copy of itself ([THUMB] pixels along its long side):
 * enough for the colours made from it (Palette.seedOf looks at ~96 x 96 points of it).
 */
class WallpaperImage private constructor(
    private var pixels: org.jetbrains.skia.Bitmap?,
    val fullWidth: Int,
    val fullHeight: Int,
    width: Int,
    height: Int,
    /** The long side its pixels were made smaller to, or null: all kept. */
    val reducedTo: Int?,
) : BufferedImage(width, height, TYPE_INT_RGB) {

    /** Its pixels on the GPU (then let go: once only), or null if they are gone. */
    internal fun texture(renderer: Renderer): GpuTexture? {
        val bitmap = pixels ?: return null
        pixels = null
        try {
            val pixmap = bitmap.peekPixels() ?: return null
            val w = bitmap.width
            val h = bitmap.height
            val texture = renderer.createTexture(w, h)
            val rowBytes = pixmap.rowBytes.toLong()
            val all = MemorySegment.ofAddress(pixmap.addr).reinterpret(rowBytes * h)
            if (rowBytes == w * 4L) {
                texture.upload(all, 0, h)
            } else {
                // (Rows with room after them: one at a time.)
                for (y in 0 until h) texture.upload(all.asSlice(y * rowBytes, w * 4L), y, 1)
            }
            return texture
        } finally {
            bitmap.close()
        }
    }

    companion object {
        /** The long side of the small copy. */
        const val THUMB = 192

        internal fun of(whole: org.jetbrains.skia.Bitmap, longSide: Int = Int.MAX_VALUE): WallpaperImage {
            val w = whole.width
            val h = whole.height
            val reduced = reducedSize(w, h, longSide)
            val bitmap = if (reduced == null) whole else smaller(whole, reduced.first, reduced.second)
            val s = minOf(1.0, THUMB.toDouble() / maxOf(w, h))
            val tw = (w * s).toInt().coerceAtLeast(1)
            val th = (h * s).toInt().coerceAtLeast(1)
            val image = WallpaperImage(bitmap, w, h, tw, th, if (bitmap === whole) null else longSide)
            // (Not changed any more: Skia then looks at its pixels instead of copying them.)
            bitmap.setImmutable()
            // The small copy: Skia scales it down (smoothly), Java keeps it as RGB.
            val small = org.jetbrains.skia.Bitmap()
            try {
                if (small.allocPixels(org.jetbrains.skia.ImageInfo.makeN32Premul(tw, th))) {
                    org.jetbrains.skia.Image.makeFromBitmap(bitmap).use { full ->
                        small.peekPixels()?.let { full.scalePixels(it, org.jetbrains.skia.FilterMipmap(org.jetbrains.skia.FilterMode.LINEAR, org.jetbrains.skia.MipmapMode.NONE), false) }
                    }
                    small.readPixels()?.let { bytes ->
                        val ints = IntArray(tw * th)
                        java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(ints)
                        image.setRGB(0, 0, tw, th, ints, 0, tw)
                    }
                }
            } finally {
                small.close()
            }
            return image
        }

        /** [w] x [h] at most [longSide] along its long side, in its own proportions; null: it fits. */
        internal fun reducedSize(w: Int, h: Int, longSide: Int): Pair<Int, Int>? {
            if (maxOf(w, h) <= longSide) return null
            val s = longSide.toDouble() / maxOf(w, h)
            return (w * s).toInt().coerceAtLeast(1) to (h * s).toInt().coerceAtLeast(1)
        }

        // [whole] scaled down, [whole] let go. (No memory for it: the picture stays whole.)
        private fun smaller(whole: org.jetbrains.skia.Bitmap, w: Int, h: Int): org.jetbrains.skia.Bitmap {
            val out = org.jetbrains.skia.Bitmap()
            whole.setImmutable()
            val done = out.allocPixels(org.jetbrains.skia.ImageInfo.makeN32Premul(w, h)) && org.jetbrains.skia.Image.makeFromBitmap(whole).use { full ->
                out.peekPixels()?.let { full.scalePixels(it, org.jetbrains.skia.CubicResampler(1f / 3, 1f / 3), false) } == true
            }
            if (!done) {
                out.close()
                return whole
            }
            whole.close()
            return out
        }
    }
}

// --- the screen's corners ----------------------------------------------------------------------------

/**
 * How many pixels along its long side of a wallpaper are worth keeping (background.max_side):
 * -1 (or less): all; a number above 0: at most that; 0: half again the biggest monitor's long
 * side [monitorSide], at which it stays sharp as it moves and zooms with the view. No monitor yet: all.
 */
internal fun wallpaperLongSide(setting: Int, monitorSide: Int): Int = when {
    setting < 0 -> Int.MAX_VALUE
    setting > 0 -> setting
    monitorSide <= 0 -> Int.MAX_VALUE
    else -> monitorSide * 3 / 2
}
