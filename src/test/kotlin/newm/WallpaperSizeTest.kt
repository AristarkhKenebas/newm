package newm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WallpaperSizeTest {
    @Test
    fun `the long side kept follows the setting and the biggest monitor`() {
        assertEquals(2880, wallpaperLongSide(0, 1920))
        assertEquals(5760, wallpaperLongSide(0, 3840))
        assertEquals(1000, wallpaperLongSide(1000, 3840))
        assertEquals(Int.MAX_VALUE, wallpaperLongSide(-1, 1920))
        // (No monitor yet: nothing is thrown away.)
        assertEquals(Int.MAX_VALUE, wallpaperLongSide(0, 0))
    }

    @Test
    fun `a picture is made smaller in its own proportions, one that fits stays`() {
        assertEquals(2880 to 1923, WallpaperImage.reducedSize(3674, 2454, 2880))
        assertEquals(1000 to 2000, WallpaperImage.reducedSize(2000, 4000, 2000))
        assertNull(WallpaperImage.reducedSize(1920, 1080, 2880))
        assertNull(WallpaperImage.reducedSize(1920, 1080, 1920))
    }
}
