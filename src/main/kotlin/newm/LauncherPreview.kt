package newm

import dev.caulis.log.Logger
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.awt.image.BufferedImage
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import javax.imageio.ImageReader
import kotlin.math.ceil
import kotlin.math.max

private val log = Logger("launcher")

/**
 * The quick look of a photo: decoded small, never whole. JPEG and PNG go through ImageIO, which
 * skips rows and columns as it reads them, so a 100-megapixel photo costs no more than a small
 * one; other kinds (WebP, ...) need their whole pixels for a moment and are refused above
 * launcher { previewMaxPixels }. One at a time: run on a thread of its own, never the compositor's.
 */
internal object LauncherPreview {

    /** A decoded preview and the size of the original. */
    class Result(val pixels: Bitmap, val fullWidth: Int, val fullHeight: Int)

    /** [path] at most [longest] pixels on its long side, or null (too big, not a picture). */
    fun decode(path: Path, longest: Int, maxBytes: Long, maxPixels: Long): Result? {
        val started = System.nanoTime()
        val made = try {
            if (!Files.isRegularFile(path) || Files.size(path) > maxBytes) null
            else byImageIO(path, longest) ?: bySkia(path, longest, maxPixels)
        } catch (e: Exception) {
            log.trace { "A preview cannot be made: ${e.javaClass.simpleName}" }
            null
        } catch (e: OutOfMemoryError) {
            log.warn("A preview needs more memory than there is: left out")
            null
        }
        // (No file name in the log: only what it took.)
        log.trace { "Preview: ${made?.pixels?.width}x${made?.pixels?.height} in ${(System.nanoTime() - started) / 1_000_000} ms" }
        return made
    }

    /** By how much to skip so that [width] x [height] fits [longest] on its long side. */
    fun subsampling(width: Int, height: Int, longest: Int): Int = max(1, ceil(max(width, height).toDouble() / longest.coerceAtLeast(1)).toInt())

    private fun byImageIO(path: Path, longest: Int): Result? {
        ImageIO.createImageInputStream(path.toFile()).use { input ->
            val reader: ImageReader = ImageIO.getImageReaders(input ?: return null).asSequence().firstOrNull { it.formatName.lowercase() in setOf("jpeg", "png") } ?: return null
            try {
                // (Its metadata unread: a colour profile in it would load all of Java's colour management, tens of MB for good.)
                reader.setInput(input, true, true)
                val w = reader.getWidth(0)
                val h = reader.getHeight(0)
                val skip = subsampling(w, h, longest)
                val param = reader.defaultReadParam
                param.setSourceSubsampling(skip, skip, 0, 0)
                val image = reader.read(0, param)
                val orientation = if (reader.formatName.lowercase() == "jpeg") exifOrientation(path) else 1
                return Result(toBitmap(image, orientation), w, h)
            } finally {
                reader.dispose()
            }
        }
    }

    private fun bySkia(path: Path, longest: Int, maxPixels: Long): Result? {
        val bytes = Files.readAllBytes(path)
        val data = org.jetbrains.skia.Data.makeFromBytes(bytes)
        data.use {
            val (w, h) = org.jetbrains.skia.Codec.makeFromData(data).use { it.width to it.height }
            if (w.toLong() * h > maxPixels) return null
            Image.makeFromEncoded(bytes).use { whole ->
                val skip = max(whole.width, whole.height).toDouble() / longest.coerceAtLeast(1)
                val out = Bitmap()
                val scale = if (skip > 1) 1 / skip else 1.0
                val tw = (whole.width * scale).toInt().coerceAtLeast(1)
                val th = (whole.height * scale).toInt().coerceAtLeast(1)
                out.allocPixels(ImageInfo.makeN32(tw, th, ColorAlphaType.PREMUL))
                org.jetbrains.skia.Canvas(out).use { c ->
                    c.drawImageRect(whole, org.jetbrains.skia.Rect.makeWH(whole.width.toFloat(), whole.height.toFloat()), org.jetbrains.skia.Rect.makeWH(tw.toFloat(), th.toFloat()))
                }
                out.setImmutable()
                return Result(out, w, h)
            }
        }
    }

    // [image] as Skia's pixels, turned as the photo's EXIF says.
    private fun toBitmap(image: BufferedImage, orientation: Int): Bitmap {
        val (w, h) = orientedSize(image.width, image.height, orientation)
        // (One array, written straight: a second one as big was a humongous block for Java's heap, which grew and stayed.)
        val bytes = ByteBuffer.allocate(w * h * 4).order(ByteOrder.nativeOrder())
        val out = bytes.asIntBuffer()
        val row = IntArray(image.width)
        for (y in 0 until image.height) {
            image.getRGB(0, y, image.width, 1, row, 0, image.width)
            for (x in 0 until image.width) {
                val (tx, ty) = orientedPoint(x, y, image.width, image.height, orientation)
                out.put(ty * w + tx, premultiplied(row[x]))
            }
        }
        val bitmap = Bitmap()
        val info = ImageInfo.makeN32(w, h, ColorAlphaType.PREMUL)
        bitmap.allocPixels(info)
        bitmap.installPixels(info, bytes.array(), w * 4)
        bitmap.setImmutable()
        return bitmap
    }

    private fun premultiplied(argb: Int): Int {
        val a = argb ushr 24
        if (a == 255) return argb
        if (a == 0) return 0
        val r = (argb shr 16 and 255) * a / 255
        val g = (argb shr 8 and 255) * a / 255
        val b = (argb and 255) * a / 255
        return a shl 24 or (r shl 16) or (g shl 8) or b
    }

    /** The size of a [w] x [h] picture shown as EXIF [orientation] says (5..8 are turned sideways). */
    fun orientedSize(w: Int, h: Int, orientation: Int): Pair<Int, Int> = if (orientation in 5..8) h to w else w to h

    /** Where the pixel ([x], [y]) of a [w] x [h] picture goes with EXIF [orientation]. */
    fun orientedPoint(x: Int, y: Int, w: Int, h: Int, orientation: Int): Pair<Int, Int> = when (orientation) {
        2 -> (w - 1 - x) to y
        3 -> (w - 1 - x) to (h - 1 - y)
        4 -> x to (h - 1 - y)
        5 -> y to x
        6 -> (h - 1 - y) to x
        7 -> (h - 1 - y) to (w - 1 - x)
        8 -> y to (w - 1 - x)
        else -> x to y
    }

    private fun exifOrientation(path: Path): Int = runCatching {
        Files.newInputStream(path).use { exifOrientation(it.readNBytes(128 * 1024)) }
    }.getOrDefault(1)

    /** The EXIF orientation (1..8) in the start of a JPEG file; 1 when it says none or looks wrong. */
    fun exifOrientation(b: ByteArray): Int {
        fun u8(i: Int) = b[i].toInt() and 255
        if (b.size < 4 || u8(0) != 0xFF || u8(1) != 0xD8) return 1
        var at = 2
        while (at + 4 <= b.size && u8(at) == 0xFF) {
            val marker = u8(at + 1)
            val length = u8(at + 2) shl 8 or u8(at + 3)
            if (length < 2) return 1
            if (marker == 0xE1 && at + 10 <= b.size && String(b, at + 4, 4, Charsets.ISO_8859_1) == "Exif") {
                val tiff = at + 10
                if (tiff + 8 > b.size) return 1
                val little = u8(tiff) == 0x49
                fun u16(i: Int) = if (little) u8(i) or (u8(i + 1) shl 8) else u8(i) shl 8 or u8(i + 1)
                fun u32(i: Int) = if (little) u16(i) or (u16(i + 2) shl 16) else u16(i) shl 16 or u16(i + 2)
                val ifd = u32(tiff + 4)
                if (ifd < 0 || tiff + ifd + 2 > b.size) return 1
                val entries = u16(tiff + ifd)
                for (e in 0 until entries) {
                    val entry = tiff + ifd + 2 + e * 12
                    if (entry + 12 > b.size) return 1
                    if (u16(entry) == 0x0112) return u16(entry + 8).takeIf { it in 1..8 } ?: 1
                }
                return 1
            }
            if (marker == 0xDA) return 1
            at += 2 + length
        }
        return 1
    }
}
