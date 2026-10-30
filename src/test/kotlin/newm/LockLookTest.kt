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
