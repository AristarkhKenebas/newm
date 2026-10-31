package newm

import newm.bar.GLACIER
import newm.bar.NewmThemes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The Glacier look: what `theme = "glacier"` sets, its files, and its ready configuration. */
class GlacierTest {
    private fun resource(path: String) = assertNotNull(GlacierTest::class.java.getResourceAsStream(path)?.use { String(it.readAllBytes()) }, path)

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.at(path: String): Any? = path.split('.').fold(this as Any?) { m, k -> (m as? Map<String, Any?>)?.get(k) }

    @Test
    fun `the look sets its colours, border and wallpaper, and the configuration's own win`() {
        val s = NewmThemes.underlay(mapOf("theme" to "glacier", "focus" to mapOf("width" to 5.0)))
        assertEquals("glacier", s.at("colors.source"))
        assertEquals("glacier", s.at("focus.shader"))
        assertEquals(5.0, s.at("focus.width"))
        assertEquals("ice-lattice", s.at("background.shader"))
        assertEquals(GLACIER, NewmThemes.named("Glacier"))
    }

    @Test
    fun `its blue is the palette promised, and the shaders are there`() {
        assertEquals("#5277c3", GLACIER.tokens["blue"])
        assertEquals("#7ebae4", GLACIER.tokens["pale"])
        assertTrue("ice-lattice" in ShaderWallpapers.BUILT_IN)
        assertTrue("vec4 paint(vec2 at)" in resource("/newm/borders/glacier.glsl"))
    }

    @Test
    fun `the terminal themes are shipped in its colours`() {
        val foot = resource("/newm/templates/themes/glacier/foot.ini")
        assertTrue("background=${GLACIER.tokens["night"]!!.drop(1)}" in foot && "regular4=${GLACIER.tokens["blue"]!!.drop(1)}" in foot && "regular6=${GLACIER.tokens["pale"]!!.drop(1)}" in foot)
        assertTrue(GLACIER.tokens["pale"]!! in resource("/newm/templates/themes/glacier/alacritty.toml"))
        assertTrue("GLACIER_BLUE=\"${GLACIER.tokens["blue"]}\"" in resource("/newm/templates/themes/glacier/terminal.env"))
    }

    @Test
    fun `it is among the ready configurations, with Russian notes`() {
        val dir = java.nio.file.Files.createTempDirectory("newm-glacier")
        try {
            Templates.copyTo(dir, "ru")
            val ru = java.nio.file.Files.readString(dir.resolve("glacier/config.kts"))
            assertTrue("theme = \"glacier\"" in ru && "ледник" in ru, ru.take(300))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
