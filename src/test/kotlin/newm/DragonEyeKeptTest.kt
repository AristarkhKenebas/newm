package newm

import dev.caulis.core.MovingArea
import dev.caulis.core.WallpaperShader
import java.awt.image.BufferedImage
import java.lang.foreign.Arena
import java.lang.foreign.ValueLayout
import java.nio.file.Path
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue

/**
 * The dragon's eye kept: what stands still is drawn once. With the shader's own code, on a small
 * screen, what the screen shows is compared with the shader drawn whole for the same moment.
 */
class DragonEyeKeptTest {
    private val settings = mapOf("background" to mapOf("shader" to "dragon-eye", "mode" to "static"))

    // The screen as ARGB.
    private fun T.shot(): IntArray = onLoop {
        val d = caulis.desktop
        val m = d.monitors[0]
        val target = d.renderer.createTarget(m.pixelWidth, m.pixelHeight)
        try {
            d.capture(target, false, m)
            read(target)
        } finally {
            target.close()
        }
    }

    private fun read(target: dev.caulis.render.GpuTarget): IntArray = Arena.ofConfined().use { arena ->
        val bytes = arena.allocate(target.width.toLong() * target.height * 4, 4)
        target.readPixels(bytes, target.width * 4)
        IntArray(target.width * target.height) { bytes.getAtIndex(ValueLayout.JAVA_INT_UNALIGNED, it.toLong()) }
    }

    // What the shader gives drawn whole at [seconds], the pointer at the middle of the screen.
    private fun T.whole(shader: WallpaperShader, seconds: Double): IntArray = onLoop {
        val d = caulis.desktop
        val m = d.monitors[0]
        val a = shader.movingArea!!
        val target = d.renderer.createTarget(m.pixelWidth, m.pixelHeight)
        try {
            val floats = HashMap<String, FloatArray>()
            floats["time"] = floatArrayOf(seconds.toFloat())
            floats["size"] = floatArrayOf(m.pixelWidth.toFloat(), m.pixelHeight.toFloat())
            floats["alpha"] = floatArrayOf(1f)
            floats["pointer"] = floatArrayOf(0.5f, 0.5f)
            floats["pointerVelocity"] = floatArrayOf(0f, 0f)
            floats["movingArea"] = floatArrayOf(a.x.toFloat(), a.y.toFloat(), a.width.toFloat(), a.height.toFloat())
            floats["movingSince"] = floatArrayOf(0f)
            for ((name, value) in shader.values) floats[name] = floatArrayOf(value)
            assertTrue(d.renderer.drawShadedInto(target, shader.source(), floats, mapOf("movingDeclared" to 1, "movingWhole" to 1)), "it compiles")
            d.renderer.finish()
            read(target)
        } finally {
            target.close()
        }
    }

    private fun T.at(seconds: Double): IntArray {
        onLoop { caulis.desktop.wallpaperShadersClock = seconds }
        Thread.sleep(300)
        return shot()
    }

    private fun different(a: IntArray, b: IntArray, i: Int, by: Int = 1) = (0..2).any { s -> abs((a[i] shr (s * 8) and 0xff) - (b[i] shr (s * 8) and 0xff)) > by }

    private fun T.alive(what: String) {
        Thread.sleep(800)
        val a = shot()
        Thread.sleep(1500)
        val b = shot()
        val changed = a.indices.count { different(a, b, it, 2) }
        assertTrue(changed > 50, "$what: the eye moves ($changed pixels changed)")
    }

    @Test
    fun `the eye lives again wherever it comes out from under windows`() = withNewm(settings) { t ->
        Thread.sleep(1500)
        t.alive("alone")
        t.open("a")
        t.settle()
        t.onLoop { t.layout.walls.digit(2) }
        t.settle()
        t.alive("on an empty wall")
        t.onLoop { t.layout.walls.digit(1) }
        t.settle()
        t.onLoop { t.layout.toggleOverview() }
        Thread.sleep(800)
        t.settle()
        t.alive("in the overview")
        t.onLoop { t.layout.toggleOverview() }
        Thread.sleep(800)
        t.settle()
    }

    @Test
    fun `by default its moving part is declared, inside the picture, and it can be turned off`() = withNewm(settings, { monitor("HEADLESS-1") { mode(640, 400) } }) { t ->
        val shader = t.onLoop { ShaderWallpapers.forMonitor(ShaderWallpapers.shader(t.layout, "dragon-eye")!!, t.caulis.desktop.monitors[0]) }
        val a = assertNotNull(shader.movingArea)
        assertEquals(0.5, a.x + a.width / 2, 1e-6)
        assertEquals(10, a.restFps)
        assertEquals(13.0, a.burstEvery, 1e-6)
        assertTrue(a.width * a.height < 0.5, "less than half the pixels: ${a.width * a.height}")
        Config.loadConfig(settings + ("background" to (settings["background"] as Map<String, Any?> + ("keep_still" to false))))
        assertNull(t.onLoop { ShaderWallpapers.forMonitor(ShaderWallpapers.shader(t.layout, "dragon-eye")!!, t.caulis.desktop.monitors[0]) }.movingArea)
        Config.loadConfig(settings + ("background" to (settings["background"] as Map<String, Any?> + ("moving_area" to listOf(0.1, 0.1, 0.2, 0.2)) + ("rest_fps" to 4))))
        val mine = t.onLoop { ShaderWallpapers.forMonitor(ShaderWallpapers.shader(t.layout, "dragon-eye")!!, t.caulis.desktop.monitors[0]) }.movingArea
        assertEquals(MovingArea(0.1, 0.1, 0.2, 0.2, 4, 13.0, 0.7), mine)
        assertNotNull(a.quietArea, "between blinks only the opening")
        assertEquals(listOf(600.0, 0.3, 2.0), listOf(a.keptSeconds, a.settleSeconds, a.maxKeptSize))
        Config.loadConfig(settings + ("background" to (settings["background"] as Map<String, Any?> + mapOf("kept_seconds" to 30.0, "settle_seconds" to 1.0, "max_kept_size" to 3.0))))
        val kept = assertNotNull(t.onLoop { ShaderWallpapers.forMonitor(ShaderWallpapers.shader(t.layout, "dragon-eye")!!, t.caulis.desktop.monitors[0]) }.movingArea)
        assertEquals(listOf(30.0, 1.0, 3.0), listOf(kept.keptSeconds, kept.settleSeconds, kept.maxKeptSize))
    }

    @Test
    fun `what the screen shows is the shader drawn whole, at rest, in a blink and after it, and no edge shows`() = withNewm(settings, { monitor("HEADLESS-1") { mode(640, 400) } }) { t ->
        val shader = t.onLoop {
            t.caulis.simulatePointer(320.0, 200.0)
            t.caulis.desktop.wallpaperShadersPaused = true
            ShaderWallpapers.forMonitor(ShaderWallpapers.shader(t.layout, "dragon-eye")!!, t.caulis.desktop.monitors[0])
        }
        Thread.sleep(1500) // (its fading in)
        val a = shader.movingArea!!
        val inArea = { i: Int ->
            val x = i % 640
            val y = i / 640
            x >= a.x * 640 - 1 && x <= (a.x + a.width) * 640 + 1 && y >= a.y * 400 - 1 && y <= (a.y + a.height) * 400 + 1
        }
        val first = t.at(5.0)
        // A moment at rest; in a blink, half shut and shut; straight after it (nothing of the lid left behind), much later.
        for (seconds in listOf(5.0, 9.7, 13.15, 13.34, 13.5, 13.8, 21.3, 26.34, 30.0)) {
            val shown = t.at(seconds)
            val drawn = t.whole(shader, seconds)
            // (Not the screen's round corners, drawn over all of it.)
            val judged = shown.indices.filter { i -> val x = i % 640; val y = i / 640; !((x < 32 || x >= 608) && (y < 32 || y >= 368)) }
            val wrong = judged.count { different(shown, drawn, it) }
            val where = judged.firstOrNull { different(shown, drawn, it) }?.let { "first at (${it % 640}, ${it / 640}): ${Integer.toHexString(shown[it])}, whole ${Integer.toHexString(drawn[it])}" }
            val bad = judged.filter { different(shown, drawn, it) }
            val box = if (bad.isEmpty()) "" else "x ${bad.minOf { it % 640 }}..${bad.maxOf { it % 640 }}, y ${bad.minOf { it / 640 }}..${bad.maxOf { it / 640 }}, worst ${bad.maxOf { i -> (0..2).maxOf { s -> abs((shown[i] shr (s * 8) and 0xff) - (drawn[i] shr (s * 8) and 0xff)) } }}"
            assertEquals(0, wrong, "at $seconds s, pixels unlike the whole drawing, $where $box")
            val moved = shown.indices.count { !inArea(it) && shown[it] != first[it] }
            assertEquals(0, moved, "at $seconds s, outside the area nothing moves")
        }
    }

    @Test
    fun `following the view it goes on showing the eye, nothing wrong outside its part`() = withNewm(mapOf("background" to mapOf("shader" to "dragon-eye")), { monitor("HEADLESS-1") { mode(640, 400) } }) { t ->
        t.onLoop { t.caulis.desktop.wallpaperShadersPaused = true }
        Thread.sleep(1500)
        val first = t.at(5.0)
        val later = t.at(9.7)
        val rest = first.indices.filter { i -> val x = i % 640; val y = i / 640; x < 40 || x > 600 || y < 15 || y > 385 }
        assertEquals(0, rest.count { first[it] != later[it] }, "the far parts stand still")
        assertTrue(first.indices.count { first[it] != later[it] } > 100, "the eye does not")
    }

    @Test
    fun `the pupil follows the pointer, inside the eye's opening only`() = withNewm(settings, { monitor("HEADLESS-1") { mode(640, 400) } }) { t ->
        val shader = t.onLoop { ShaderWallpapers.forMonitor(ShaderWallpapers.shader(t.layout, "dragon-eye")!!, t.caulis.desktop.monitors[0]) }
        Thread.sleep(1500)
        val q = shader.movingArea!!.quietArea!!
        fun pointerAt(x: Double): IntArray {
            t.onLoop { t.caulis.desktop.wallpaperShadersPaused = false; t.caulis.simulatePointer(x, 200.0) }
            Thread.sleep(700) // (its speed falls to nothing)
            t.onLoop { t.caulis.desktop.wallpaperShadersPaused = true; t.caulis.desktop.wallpaperShadersClock = 5.0 }
            Thread.sleep(300)
            return t.shot()
        }
        val left = pointerAt(40.0)
        val right = pointerAt(600.0)
        val changed = left.indices.filter { left[it] != right[it] }
        assertTrue(changed.size > 2000, "the iris moved: ${changed.size} pixels")
        assertEquals(0, changed.count { i -> val x = i % 640; val y = i / 640; x < q.x * 640 - 1 || x > (q.x + q.width) * 640 + 1 || y < q.y * 400 - 1 || y > (q.y + q.height) * 400 + 1 }, "nothing outside its opening")
        // The slit's dark middle: further right with the pointer on the right.
        fun darkest(p: IntArray) = (200 until 440).minBy { x -> p[200 * 640 + x] and 0xffffff }
        assertTrue(darkest(right) > darkest(left), "left ${darkest(left)}, right ${darkest(right)}")
    }

    // Not a test: CPU time per frame on software rendering, what fragments cost. EYE_BENCH=seconds; EYE_SHOTS=folder.
    @Test
    fun bench() {
        val seconds = System.getenv("EYE_BENCH")?.toLongOrNull()
        assumeTrue(seconds != null)
        val old = System.getenv("EYE_OLD") ?: ""
        // (The same pace on battery or not; a file gets no defaults of its own.)
        val follow = mapOf<String, Any?>("fps_on_battery" to 0, "shader_values" to mapOf("eyeSize" to 0.38, "blink" to 1.0))
        val static = follow + ("mode" to "static")
        data class Run(val name: String, val background: Map<String, Any?>, val moves: Boolean = false)
        val runs = listOf(
            Run("nothing moving (a colour)", mapOf("path" to "")),
            Run("before: trunk's shader, follow", follow + ("shader" to old)),
            Run("before: trunk's shader, static", static + ("shader" to old)),
            Run("keep_still=false, follow", follow + ("shader" to "dragon-eye") + ("keep_still" to false)),
            Run("kept, follow, pointer rests", follow + ("shader" to "dragon-eye")),
            Run("kept, static, pointer rests", static + ("shader" to "dragon-eye")),
            Run("kept, follow, pointer moves", follow + ("shader" to "dragon-eye"), moves = true),
            Run("kept, static, pointer moves", static + ("shader" to "dragon-eye"), moves = true),
            Run("before: trunk's shader, static, pointer moves", static + ("shader" to old), moves = true),
        )
        val out = StringBuilder()
        for (run in runs) withNewm(mapOf("background" to run.background), { monitor("HEADLESS-1") { mode(1920, 1200) } }) { t ->
            val frames = java.util.concurrent.atomic.AtomicLong()
            val parts = java.util.concurrent.atomic.AtomicLong()
            dev.caulis.log.Log.setLevel("render", 3)
            dev.caulis.log.Log.listener = { line ->
                if ("moving part drawn anew" in line) parts.incrementAndGet()
                if (": redraw " in line) frames.incrementAndGet()
            }
            Thread.sleep(3000) // (the first drawing, the fading in)
            val stop = java.util.concurrent.atomic.AtomicBoolean(false)
            val mover = if (run.moves) Thread.ofPlatform().start {
                var x = 300.0
                while (!stop.get()) {
                    x = if (x > 1600) 300.0 else x + 12
                    runCatching { t.caulis.post { simulatePointer(x, 300 + x / 4) } }
                    Thread.sleep(16)
                }
            } else null
            val cpu0 = cpuSeconds()
            val frames0 = frames.get()
            val parts0 = parts.get()
            Thread.sleep(seconds!! * 1000)
            val cpu = cpuSeconds() - cpu0
            val f = frames.get() - frames0
            val p = parts.get() - parts0
            stop.set(true)
            mover?.join()
            dev.caulis.log.Log.listener = null
            dev.caulis.log.Log.clearLevel("render")
            val line = "%-50s %6.1f%% of a core  %5.1f frames/s  %5.1f parts/s  %6.1f ms CPU/frame".format(run.name, 100 * cpu / seconds, f.toDouble() / seconds, p.toDouble() / seconds, if (f > 0) cpu * 1000 / f else 0.0)
            println("EYEBENCH $line")
            out.appendLine(line)
        }
        System.getenv("EYE_OUT")?.let { java.io.File(it).writeText(out.toString()) }
    }

    // Not a test: the screen at chosen moments, as pictures. EYE_SHOTS=folder.
    @Test
    fun shots() {
        val dir = System.getenv("EYE_SHOTS")
        assumeTrue(dir != null)
        withNewm(mapOf("background" to mapOf("shader" to "dragon-eye")), { monitor("HEADLESS-1") { mode(1920, 1200) } }) { t ->
            t.onLoop { t.caulis.simulatePointer(1500.0, 300.0); t.caulis.desktop.wallpaperShadersPaused = true }
            Thread.sleep(3000)
            for ((name, s) in listOf("rest-t5" to 5.0, "rest-t9" to 9.7, "blink-half" to 13.2, "blink-shut" to 13.34, "after-blink" to 13.8)) {
                val pixels = t.at(s)
                Thread.sleep(500)
                val image = BufferedImage(1920, 1200, BufferedImage.TYPE_INT_RGB)
                image.setRGB(0, 0, 1920, 1200, pixels, 0, 1920)
                javax.imageio.ImageIO.write(image, "png", Path.of(dir, "eye-$name.png").toFile())
            }
        }
    }

    private fun cpuSeconds(): Double {
        val stat = java.io.File("/proc/self/stat").readText()
        val fields = stat.substring(stat.lastIndexOf(')') + 2).split(' ')
        return (fields[11].toLong() + fields[12].toLong()) / 100.0
    }
}
