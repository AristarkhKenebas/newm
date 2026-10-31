package newm.bar

import androidx.compose.ui.graphics.toPixelMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Tray icons' pixels (ARGB32, network byte order: Electron programs, Discord) come out in their colours. */
class IconThemeTest {

    @Test
    fun `IconPixmap pixels`() {
        // 2x1: opaque red, half-transparent blue.
        val argb = byteArrayOf(0xff.toByte(), 0xff.toByte(), 0, 0, 0x80.toByte(), 0, 0, 0xff.toByte())
        val picture = assertNotNull(IconTheme.fromArgb(2, 1, argb, 2))
        val pixels = picture.toPixelMap()
        val red = pixels[0, 0]
        assertEquals(1f, red.red, 0.02f)
        assertEquals(0f, red.blue, 0.02f)
        assertEquals(1f, red.alpha, 0.02f)
        val blue = pixels[1, 0]
        assertEquals(0.5f, blue.alpha, 0.05f)
        assertEquals(1f, blue.blue, 0.05f)
    }

    private fun folderOfIcons(vararg files: String): java.nio.file.Path {
        val root = java.nio.file.Files.createTempDirectory("newm-icons")
        for (file in files) {
            val path = root.resolve(file)
            java.nio.file.Files.createDirectories(path.parent)
            java.nio.file.Files.write(path, ByteArray(4))
        }
        return root
    }

    @Test
    fun `found by name in a program's own folder, scalable first`() {
        val root = folderOfIcons("16x16/apps/a.png", "48x48/apps/a.png", "scalable/apps/a.svg", "32x32/b.png", "48x48/apps/c.tar.png")
        val dir = root.toString()
        assertEquals(root.resolve("scalable/apps/a.svg"), IconTheme.find("a", 48, dir))
        assertEquals(root.resolve("32x32/b.png"), IconTheme.find("b", 48, dir))
        assertEquals(root.resolve("48x48/apps/c.tar.png"), IconTheme.find("c.tar", 48, dir))
    }

    @Test
    fun `the nearest size, not smaller if there is one`() {
        val root = folderOfIcons("16x16/apps/a.png", "48x48/apps/a.png", "128x128/apps/a.png")
        assertEquals(root.resolve("48x48/apps/a.png"), IconTheme.find("a", 32, root.toString()))
        assertEquals(root.resolve("128x128/apps/a.png"), IconTheme.find("a", 256, root.toString()))
    }

    @Test
    fun `a name is no path`() {
        val root = folderOfIcons("48x48/apps/a.png", "secret.png")
        val dir = root.toString()
        kotlin.test.assertNull(IconTheme.find("../../secret", 48, "$dir/48x48/apps"))
        kotlin.test.assertNull(IconTheme.find("../secret", 48, dir))
    }
}
