package newm

import java.awt.image.BufferedImage
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The launcher's detail panels: what is read of .desktop files, photos decoded small. */
class LauncherDetailsTest {

    @Test
    fun `a program's actions are read from its desktop file`() {
        val groups = DesktopFiles.groups(
            """
            [Desktop Entry]
            Name=Browser
            Exec=browser %u
            Actions=new-window;private;missing;

            [Desktop Action new-window]
            Name=New Window
            Name[ru]=Новое окно
            Exec=browser --new-window %u

            [Desktop Action private]
            Name=Private
            Exec=browser --private
            """.trimIndent().lines(),
        )
        assertEquals(listOf("Новое окно" to "browser --new-window", "Private" to "browser --private"), DesktopFiles.actionsOf(groups, "ru"))
        assertEquals("New Window", DesktopFiles.actionsOf(groups, "en").first().first)
    }

    @Test
    fun `a file goes into an Exec line as one word, whatever its name`() {
        assertEquals("viewer '/tmp/a b.png'", DesktopFiles.execWithFile("viewer %f", "/tmp/a b.png"))
        assertEquals("viewer --x 'file:///tmp/a.png' --y", DesktopFiles.execWithFile("viewer --x %U --y", "/tmp/a.png"))
        assertEquals("viewer '/tmp/a.png'", DesktopFiles.execWithFile("viewer", "/tmp/a.png"))
        assertEquals("viewer 100% '/tmp/x'", DesktopFiles.execWithFile("viewer 100%% %i %f", "/tmp/x"))
        assertEquals("viewer '/tmp/x'\\''; rm -rf ~'", DesktopFiles.execWithFile("viewer %f", "/tmp/x'; rm -rf ~"))
    }

    @Test
    fun `who opens a type of file`() {
        val lines = listOf("[MIME Cache]", "image/png=gimp.desktop;eog.desktop;", "image/pngx=other.desktop;", "text/plain=vim.desktop;")
        assertEquals(listOf("gimp", "eog"), DesktopFiles.idsFor("image/png", lines))
        assertEquals(emptyList(), DesktopFiles.idsFor("image/jpeg", lines))
    }

    @Test
    fun `a big photo is decoded small`() {
        val dir = Files.createTempDirectory("preview")
        val file = dir.resolve("big.png")
        val image = BufferedImage(3000, 1500, BufferedImage.TYPE_INT_RGB)
        ImageIO.write(image, "png", file.toFile())
        val made = assertNotNull(LauncherPreview.decode(file, 512, 1L shl 30, 1L shl 30))
        assertTrue(made.pixels.width <= 512 && made.pixels.height <= 512)
        assertEquals(3000 to 1500, made.fullWidth to made.fullHeight)
        // Too big a file: none at all. Not a picture: none, and no failure.
        assertNull(LauncherPreview.decode(file, 512, 10, 1L shl 30))
        val text = dir.resolve("not.png")
        Files.writeString(text, "not a picture")
        assertNull(LauncherPreview.decode(text, 512, 1L shl 30, 1L shl 30))
    }

    @Test
    fun `subsampling fits the long side`() {
        assertEquals(1, LauncherPreview.subsampling(800, 600, 1024))
        assertEquals(2, LauncherPreview.subsampling(2000, 1000, 1024))
        assertEquals(10, LauncherPreview.subsampling(10000, 8000, 1024))
    }

    @Test
    fun `EXIF orientation is read and applied`() {
        // A JPEG's start with an APP1 Exif block: little-endian TIFF, one entry, orientation 6.
        val tiff = byteArrayOf(0x49, 0x49, 0x2A, 0, 8, 0, 0, 0, 1, 0, 0x12, 1, 3, 0, 1, 0, 0, 0, 6, 0, 0, 0, 0, 0, 0, 0)
        val app1 = "Exif\u0000\u0000".toByteArray(Charsets.ISO_8859_1) + tiff
        val len = app1.size + 2
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE1.toByte(), (len shr 8).toByte(), len.toByte()) + app1 + byteArrayOf(0xFF.toByte(), 0xDA.toByte())
        assertEquals(6, LauncherPreview.exifOrientation(jpeg))
        assertEquals(1, LauncherPreview.exifOrientation(byteArrayOf(1, 2, 3)))
        assertEquals(1, LauncherPreview.exifOrientation(jpeg.copyOf(14)))
        assertEquals(30 to 20, LauncherPreview.orientedSize(20, 30, 6))
        // Turned a quarter clockwise: the top left goes to the top right.
        assertEquals(29 to 0, LauncherPreview.orientedPoint(0, 0, 20, 30, 6))
    }

    @Test
    fun `sizes in words`() {
        assertEquals("812 B", LauncherDetails.sizeWords(812))
        assertEquals("1.5 KB", LauncherDetails.sizeWords(1536))
        assertEquals("20 MB", LauncherDetails.sizeWords(20L * 1024 * 1024))
    }

    @Test
    fun `the launcher knows once that something big was shown, so that its memory goes back`() {
        val extras = LauncherExtras()
        assertEquals(false, extras.clear())
        extras.openGraph(GraphQuery(emptyList(), explicit = true))
        assertEquals(true, extras.clear())
        assertEquals(false, extras.clear())
    }
}
