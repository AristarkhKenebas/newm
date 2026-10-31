package newm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** lock { }: its arrangements, and what hides the desktop. */
class LockLookTest {
    @Test
    fun `the usual is a card, transparent never has one`() {
        assertTrue(LockArrangement.of("", transparent = false).card)
        assertTrue(LockArrangement.of("spread", transparent = true).spread)
        assertFalse(LockArrangement.of("spread", transparent = false).card)
        assertFalse(LockArrangement.of("left", transparent = true).spread)
        assertFalse(LockArrangement.of("", transparent = true).card)
        assertFalse(LockArrangement.of("card", transparent = true).card)
    }

    @Test
    fun `presets place the parts, align and position win`() {
        assertEquals("left", LockArrangement.of("left", false).align)
        assertEquals("bottom", LockArrangement.of("bottom", false).position)
        assertTrue(LockArrangement.of("minimal", false).small)
        val own = LockArrangement.of("left", false, align = "right", position = "top")
        assertEquals("right" to "top", own.align to own.position)
    }

    @Test
    fun `transparent and an own backdrop hide the desktop, the usual does not`() {
        assertTrue(lockHidesDesktop(transparent = true, backdrop = "auto"))
        assertTrue(lockHidesDesktop(transparent = false, backdrop = "wallpaper"))
        assertTrue(lockHidesDesktop(transparent = false, backdrop = "color"))
        assertFalse(lockHidesDesktop(transparent = false, backdrop = "auto"))
    }

    @Test
    fun `config json and lua reach them under the same names`() {
        val data = linkedMapOf<String, Any?>(
            "panels" to linkedMapOf("lock" to linkedMapOf("transparent" to true, "field_shape" to "pill")),
            "ui" to linkedMapOf("corner_scale" to 2.0),
        )
        val (s, problems) = DataConfig.settings(data, dev.caulis.wm.Caulis(), "config.json")
        assertEquals(emptyList(), problems)
        @Suppress("UNCHECKED_CAST")
        assertEquals(true, ((s["panels"] as Map<String, Any?>)["lock"] as Map<String, Any?>)["transparent"])
        @Suppress("UNCHECKED_CAST")
        assertEquals(2.0, (s["ui"] as Map<String, Any?>)["corner_scale"])
    }

    @Test
    fun `the DSL's names reach the settings newm reads`() {
        val config = NewmConfig(dev.caulis.wm.Caulis())
        with(config) {
            panels { lock { transparent = true; clockSize = 96.0; fieldShape = "pill"; mask = "stars" } }
        }
        @Suppress("UNCHECKED_CAST")
        val lock = (config.values["panels"] as Map<String, Any?>)["lock"] as Map<String, Any?>
        assertEquals(true, lock["transparent"])
        assertEquals(96.0, lock["clock_size"])
        assertEquals("pill", lock["field_shape"])
        assertEquals("stars", lock["mask"])
    }
}
