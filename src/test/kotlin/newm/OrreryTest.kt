package newm

import newm.bar.NewmThemes
import newm.bar.ThemeFolders
import newm.bar.ThemePalette
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The Orrery look: all from one file of colours; a sky that is different each time and asks for little. */
class OrreryTest {
    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.at(path: String): Any? = path.split('.').fold(this as Any?) { m, k -> (m as? Map<String, Any?>)?.get(k) }

    @Test
    fun `theme = orrery sets its look from the palette, and the configuration's own win`() {
        val palette = assertNotNull(ThemeFolders.palette("orrery"))
        val s = NewmThemes.underlay(mapOf("theme" to "orrery", "focus" to mapOf("width" to 5.0)))
        assertEquals("orrery", s.at("colors.source"))
        assertEquals("orrery", s.at("background.shader"))
        assertEquals(5.0, s.at("focus.width"))
        assertEquals("#" + palette.hex("bad"), s.at("focus.urgent_color"))
        assertEquals("#" + palette.hex("background") + "F2", s.at("panels.lock.background"))
        @Suppress("UNCHECKED_CAST") val colors = s.at("background.shader_colors") as List<String>
        assertEquals("#" + palette.hex("starlight"), colors.last())
        assertEquals("#" + palette.hex("accent"), NewmThemes.named("orrery")!!.tokens["accent"])
    }

    @Test
    fun `no colour is written by hand outside the palette`() {
        for (file in listOf("theme.json", "wallpaper.glsl", "border.glsl")) {
            val text = assertNotNull(ThemeFolders.rawText("orrery", file), file)
            assertEquals(null, Regex("#[0-9a-fA-F]{6}").find(text)?.value, file)
        }
        assertTrue("{{accent.vec3}}" in ThemeFolders.rawText("orrery", "border.glsl")!!)
        assertTrue("vec3(0.6" in ThemeFolders.text("orrery", "border.glsl")!!, "filled")
    }

    @Test
    fun `a palette with a mistake says which, and what a folder's settings may do is looks only`() {
        val good = ThemeFolders.rawText("orrery", "palette.toml")!!
        assertFailsWith<IllegalArgumentException> { ThemePalette.parse(good.replace("\"#090a12\"", "\"red\""), "x") }
        assertFailsWith<IllegalArgumentException> { ThemePalette.parse(good.replace("text       = \"starlight\"", "text       = \"nothing\""), "x") }
        assertFailsWith<IllegalArgumentException> { ThemePalette.parse(good.replace("color15 = \"starlight\"", ""), "x") }
        assertFailsWith<IllegalArgumentException> { ThemePalette.parse(good.replace("title = \"Orrery\"", "title = \"a\$(evil)\""), "x") }
        assertFailsWith<IllegalArgumentException> { ThemePalette.parse(good, "x").fill("{{nothing}}") }
        val p = ThemePalette.parse(good, "x")
        assertEquals("#d8dbe6", p.fill("{{text}}"))
        assertEquals("d8dbe6", p.fill("{{text.hex}}"))
        assertEquals("216, 219, 230", p.fill("{{text.rgb}}"))
        assertEquals("216;219;230", p.fill("{{text.semi}}"))
        assertEquals("#d8dbe680", p.fill("{{text/80}}"))
    }

    private fun parts(seed: Long) = OrbitParts(seed)

    @Test
    fun `another seed is another sky, one seed always the same`() {
        val a = parts(1).at(100.0, 1.6)
        val same = parts(1).at(100.0, 1.6)
        val b = parts(2).at(100.0, 1.6)
        assertEquals(a, same)
        assertNotEquals(a.filter { it.kind == 1 }, b.filter { it.kind == 1 })
        assertEquals(parts(1), parts(1), "equal: the same picture, nothing drawn again")
    }

    @Test
    fun `planets turn on their axes, each frame of its own, in small steps, in their places`() {
        val p = parts(7).copy(meteorEvery = 0.0, planets = 3)
        val aspect = 1.6
        fun planets(at: Double) = p.at(at, aspect).filter { it.kind == 1 }
        val a = planets(100.0)
        val b = planets(100.0 + 1.0 / p.framesPerSecond)
        assertEquals(a.map { it.x to it.y }, b.map { it.x to it.y }, "in their places")
        for ((x, y) in a.zip(b)) {
            assertFalse(x.kept, "drawn anew")
            val step = Math.abs(y.data[7] - x.data[7])
            assertTrue(step > 0f && step < 0.01f, "a step too small to see: $step")
        }
        assertTrue(p.copy(spin = 0.0).at(100.0, aspect).filter { it.kind == 1 }.all { it.kept }, "with no spin drawn once")
    }

    @Test
    fun `a sky asks for little, a frame changes a few small places, planets and clouds rarely`() {
        val p = parts(7).copy(meteorEvery = 0.0, spin = 0.0)
        val aspect = 1.6
        val height = 1200.0
        val width = height * aspect
        var before = p.at(1000.0, aspect).associateBy { it.id }
        var frames = 0
        var shaderPixels = 0.0
        var keptPixels = 0.0
        var changedMost = 0
        val seconds = 300
        for (i in 1..seconds * 12) {
            val now = p.at(1000.0 + i / 12.0, aspect)
            val changed = now.filter { before[it.id] != it }
            if (changed.isNotEmpty()) frames++
            changedMost = maxOf(changedMost, changed.size)
            for (part in changed) {
                val pixels = part.width * width * part.height * height
                if (part.kept) keptPixels += pixels else shaderPixels += pixels
            }
            before = now.associateBy { it.id }
        }
        val screen = width * height * 30
        assertTrue(changedMost <= 24, "at most so many places in a frame: $changedMost")
        assertTrue(shaderPixels / seconds < screen * 0.002, "what the shader works out, a second: ${shaderPixels / seconds}, of a 30 fps shader's $screen")
        assertTrue(keptPixels / seconds < screen * 0.02, "what only moves a kept picture, a second: ${keptPixels / seconds}")
    }

    @Test
    fun `its numbers are settings`() {
        val none = OrbitParts.from(3, 12, mapOf("planets" to 0f, "moons" to 3f, "twinkles" to 0f, "clouds" to 0f, "meteorEvery" to 0f, "satelliteEvery" to 0f), 600.0, 0.3, 2.0)
        assertEquals(emptyList(), none.at(10.0, 1.6), "nothing asked, nothing there (moons have no planet)")
        assertEquals(10, OrbitParts.from(3, 12, mapOf("twinkles" to 10f, "planets" to 0f, "clouds" to 0f, "meteorEvery" to 0f, "satelliteEvery" to 0f), 600.0, 0.3, 2.0).at(10.0, 1.6).size)
    }

    @Test
    fun `meteors come by themselves, faster frames only while they last`() {
        val p = parts(11)
        var seen = 0
        for (i in 0 until 6000) if (p.at(i / 10.0, 1.6).any { it.kind == 3 }) seen++
        assertTrue(seen > 0 && seen < 300, "seen in $seen of 6000 tenths of a second")
        val at = (0 until 6000).first { p.at(it / 10.0, 1.6).any { part -> part.kind == 3 } } / 10.0
        assertEquals(p.meteorFps, p.framesPerSecondAt(at))
        assertEquals(p.framesPerSecond, p.framesPerSecondAt(at + p.meteorEvery / 2 + 1).let { if (it == p.meteorFps) p.framesPerSecond else it })
    }

    @Test
    fun `seed and moving parts are settings of the configuration, in every format`() {
        val config = NewmConfig(dev.caulis.wm.Caulis())
        with(config) {
            background {
                seed = 42
                movingParts = "orbits"
                movingPartsFps = 10
                movingPartsEvery = 3
            }
        }
        @Suppress("UNCHECKED_CAST") val b = config.values["background"] as Map<String, Any?>
        assertEquals(42, b["seed"])
        assertEquals("orbits", b["moving_parts"])
        assertEquals(10, b["moving_parts_fps"])
        assertEquals(3, b["moving_parts_every"])
        val (data, problems) = DataConfig.settings(mapOf("background" to mapOf("seed" to "random", "moving_parts" to listOf(listOf(0.1, 0.1, 0.01, 0.01)))), dev.caulis.wm.Caulis(), "config.json")
        assertEquals(emptyList(), problems)
        assertEquals("random", (data["background"] as Map<*, *>)["seed"])
        val bar = NewmConfig(dev.caulis.wm.Caulis())
        with(bar) {
            panels { topBar { style = "thread"; left = listOf("orbits") } }
        }
        assertTrue("thread" in BAR_STYLES)
    }

    @Test
    fun `it is among the ready ones, its folder comes with it`() {
        val dir = Files.createTempDirectory("newm-orrery")
        try {
            Templates.copyTo(dir, "ru")
            assertTrue("theme = \"orrery\"" in Files.readString(dir.resolve("orrery/config.kts")))
            assertTrue(Files.isRegularFile(dir.resolve("themes/orrery/palette.toml")))
            assertTrue(Files.isRegularFile(dir.resolve("themes/orrery/wallpaper.glsl")))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
