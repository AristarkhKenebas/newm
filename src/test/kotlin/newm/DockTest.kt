package newm

import dev.caulis.wm.Caulis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Dock's sums and settings, and the plain background's. */
class DockTest {
    @Test
    fun `at rest every icon has its size, under the pointer it grows and fades away with distance`() {
        val rest = DockGeometry.sizes(5, 48f, 6f, 1.5f, 2.5f, 0f, 0f)
        assertTrue(rest.all { it == 48f })
        val s = DockGeometry.sizes(5, 48f, 6f, 1.5f, 2.5f, 0f, 1f)
        assertEquals(72f, s[2], 0.01f)
        assertTrue(s[1] in 48f..72f && s[0] < s[1] && s[0] >= 48f)
        assertEquals(s[0], s[4], 0.01f)
        val off = DockGeometry.sizes(5, 48f, 6f, 1f, 2.5f, 0f, 1f)
        assertTrue(off.all { it == 48f }, "magnification 1.0: never")
    }

    @Test
    fun `the icon under the pointer is found, beside the row none`() {
        val s = floatArrayOf(40f, 60f, 40f)
        assertEquals(1, DockGeometry.indexAt(s, 4f, 0f))
        assertEquals(0, DockGeometry.indexAt(s, 4f, -40f))
        assertEquals(-1, DockGeometry.indexAt(s, 4f, 200f))
    }

    @Test
    fun `icons get smaller only when they do not fit, and the picture grows in steps`() {
        assertEquals(48f, DockGeometry.fitted(48f, 5, 6f, 7f, 1000f))
        assertTrue(DockGeometry.fitted(48f, 50, 6f, 7f, 1000f) < 48f)
        val one = DockGeometry.sceneLength(1, 48f, 6f, 7f, 1.5f, 2.5f, 4000)
        assertEquals(one, DockGeometry.sceneLength(8, 48f, 6f, 7f, 1.5f, 2.5f, 4000))
        assertTrue(DockGeometry.sceneLength(9, 48f, 6f, 7f, 1.5f, 2.5f, 4000) > one)
        assertEquals(800, DockGeometry.sceneLength(40, 48f, 6f, 7f, 1.5f, 2.5f, 800))
    }

    @Test
    fun `a pin is the same program by its whole id or its last part`() {
        assertTrue(DockGeometry.sameProgram("firefox", "org.mozilla.firefox"))
        assertTrue(DockGeometry.sameProgram("org.gnome.Nautilus", "org.gnome.Nautilus"))
        assertTrue(DockGeometry.sameProgram("foot.desktop", "foot"))
        assertTrue(!DockGeometry.sameProgram("foot", "footclient"))
    }

    @Test
    fun `its settings come the same from config_json as from config_kts`() {
        val (s, problems) = DataConfig.settings(linkedMapOf(
            "dock" to linkedMapOf("enabled" to true, "auto_hide" to true, "icon_size" to 40, "pinned" to listOf("foot", linkedMapOf("name" to "Walls", "action" to "toggle_overview"))),
        ), Caulis(), "config.json")
        assertEquals(emptyList(), problems)
        @Suppress("UNCHECKED_CAST") val dock = s["dock"] as Map<String, Any?>
        assertEquals(true, dock["auto_hide"])
        assertEquals(40, dock["icon_size"])
        val c = NewmConfig(Caulis())
        c.dock { enabled = true; autoHide = true; iconSize = 40; pin("x", name = "X"); item("Y") { } }
        @Suppress("UNCHECKED_CAST") val kts = c.values["dock"] as Map<String, Any?>
        assertEquals(true, kts["auto_hide"])
        assertEquals(2, (kts["pinned"] as List<*>).size)
    }

    @Test
    fun `a gradient's name stands for colours and a way, a colour for itself`() {
        val p = PlainBackground.parse("plain:#000000,#ffffff@90.0")!!
        assertEquals(2, p.colors.size)
        assertEquals(90.0, p.angle)
        assertEquals(null, PlainBackground.parse("~/a.jpg"))
        val e = PlainBackground.ends(90.0, 100, 50)
        assertEquals(0f, e[0], 0.01f)
        assertEquals(100f, e[2], 0.01f)
        assertEquals(0xFF000000.toInt(), PlainBackground.colourAt(p.colors, 0f, 0f))
        assertEquals(0xFFFFFFFF.toInt(), PlainBackground.colourAt(p.colors, 1f, 0f))
        val image = PlainBackground.picture(PlainBackground.parse("plain:#102030@0")!!)
        assertEquals(2, image.width)
        assertEquals(0x102030, image.getRGB(0, 0) and 0xFFFFFF)
    }
}
