@file:OptIn(dev.caulis.log.InternalCaulisApi::class)

package newm

import dev.caulis.ffi.SharedMemory
import dev.caulis.protocol.client.Connection
import dev.caulis.protocol.client.wayland.WlCompositor
import dev.caulis.protocol.client.wayland.WlRegistry
import dev.caulis.protocol.client.wayland.WlShm
import dev.caulis.protocol.client.wayland.WlSurface
import dev.caulis.protocol.client.xdgshell.XdgSurface
import dev.caulis.protocol.client.xdgshell.XdgToplevel
import dev.caulis.protocol.client.xdgshell.XdgWmBase
import java.awt.image.BufferedImage
import java.lang.foreign.Arena
import java.lang.foreign.ValueLayout
import java.nio.file.Files
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.abs
import kotlin.math.max

/**
 * Programs with real pictures for looking at animations frame by frame: stripes in their own
 * colour, a grid, a frame and a diagonal (a stretch, a cut or a shift shows at once, on black it
 * hides). Each answers a configure with a new buffer of the size asked, as a real program does,
 * [lag] milliseconds later if wanted, on a thread of its own.
 */
internal class Painter(socket: java.nio.file.Path, private val lag: Long = 0) : AutoCloseable {
    private val connection = Connection.connect(socket)
    private val names = HashMap<String, Int>()
    private val registry = connection.display.getRegistry().also { registry ->
        registry.events = object : WlRegistry.Events {
            override fun global(proxy: WlRegistry, name: Int, `interface`: String, versionArg: Int) {
                names[`interface`] = name
            }
        }
        connection.roundtrip()
    }
    private val compositor = registry.bind(names.getValue("wl_compositor"), WlCompositor, 4)
    private val shm = registry.bind(names.getValue("wl_shm"), WlShm, 1)
    private val wmBase = registry.bind(names.getValue("xdg_wm_base"), XdgWmBase, 2).also { b ->
        b.events = object : XdgWmBase.Events {
            override fun ping(proxy: XdgWmBase, serial: Int) = proxy.pong(serial)
        }
    }
    private val maxW = 2600
    private val maxH = 1500
    private val jobs = ConcurrentLinkedQueue<() -> Unit>()
    @Volatile private var running = true
    private val windows = java.util.concurrent.CopyOnWriteArrayList<Win>()
    private val opened = java.util.concurrent.CopyOnWriteArrayList<Win>()
    private val pump = Thread.ofPlatform().daemon().start {
        while (running) {
            while (true) (jobs.poll() ?: break)()
            val now = System.nanoTime()
            for (w in windows) if (w.dueAt in 1..now && !w.closed) w.drawNow()
            runCatching { connection.roundtrip() }
            Thread.sleep(3)
        }
    }

    private fun <X> onPump(job: () -> X): X {
        val done = java.util.concurrent.CompletableFuture<X>()
        jobs += { runCatching(job).fold(done::complete, done::completeExceptionally) }
        return done.get()
    }

    inner class Win(val title: String, private val rgb: Int, private val own: Pair<Int, Int>?, private val surface: WlSurface, val toplevel: XdgToplevel, val xdgSurface: XdgSurface) {
        // (Its own memory: a picture a program committed stays as drawn.)
        val memory = SharedMemory.create("motion", maxW.toLong() * maxH * 4)
        private val pool = shm.createPool(memory.fd, maxW * maxH * 4)
        @Volatile var width = 0
        @Volatile var height = 0
        @Volatile var closed = false
        @Volatile var dueAt = 0L
        var drawnSize = 0 to 0
        var buffers = 0

        fun drawNow() {
            dueAt = 0
            val w = (width.takeIf { it > 0 } ?: own?.first ?: 320).coerceIn(1, maxW)
            val h = (height.takeIf { it > 0 } ?: own?.second ?: 240).coerceIn(1, maxH)
            if (drawnSize == (w to h) && buffers > 0 && own == null) {
                // (Nothing new to draw, but a configure wants its commit.)
                surface.commit()
                return
            }
            memory.write { pixels ->
                val stripe = 48
                val r = (rgb shr 16) and 255
                val g = (rgb shr 8) and 255
                val b = rgb and 255
                val light = ((r + 255) / 2 shl 16) or ((g + 255) / 2 shl 8) or ((b + 255) / 2)
                val dark = (r / 2 shl 16) or (g / 2 shl 8) or (b / 2)
                for (y in 0 until h) {
                    val row = y.toLong() * maxW
                    for (x in 0 until w) {
                        val edge = x < 6 || y < 6 || x >= w - 6 || y >= h - 6
                        val bar = y < 36
                        val line = x % 64 == 0 || y % 64 == 0
                        val diagonal = abs(x * h - y * w) < 3 * max(w, h)
                        val c = when {
                            edge -> 0xFFFFFF
                            bar -> dark
                            diagonal -> 0x101010
                            line -> light
                            (x + y) / stripe % 2 == 0 -> rgb
                            else -> ((r * 4 / 5) shl 16) or ((g * 4 / 5) shl 8) or (b * 4 / 5)
                        }
                        pixels.setAtIndex(ValueLayout.JAVA_INT_UNALIGNED, row + x, c or (0xFF shl 24))
                    }
                }
            }
            surface.attach(pool.createBuffer(0, w, h, maxW * 4, WlShm.Format.XRGB8888), 0, 0)
            surface.damageBuffer(0, 0, w, h)
            surface.commit()
            drawnSize = w to h
            buffers++
        }

        /** The program draws another size by itself. */
        fun resizeItself(w: Int, h: Int) = onPump {
            width = w
            height = h
            drawNow()
        }

        fun close() = onPump {
            closed = true
            windows -= this
            toplevel.destroy()
            xdgSurface.destroy()
            surface.destroy()
        }
    }

    /** A window of its own colour; [fixed]: its size cannot change (floats), the size it draws. */
    fun open(title: String, rgb: Int, fixed: Pair<Int, Int>? = null, own: Pair<Int, Int>? = null, parent: Win? = null): Win = onPump {
        val surface = compositor.createSurface()
        val xdgSurface = wmBase.getXdgSurface(surface)
        val toplevel = xdgSurface.getToplevel()
        toplevel.setTitle(title)
        toplevel.setAppId(title)
        parent?.let { toplevel.setParent(it.toplevel) }
        fixed?.let {
            toplevel.setMinSize(it.first, it.second)
            toplevel.setMaxSize(it.first, it.second)
        }
        val win = Win(title, rgb, fixed ?: own, surface, toplevel, xdgSurface)
        toplevel.events = object : XdgToplevel.Events {
            override fun configure(proxy: XdgToplevel, width: Int, height: Int, states: ByteArray) {
                if (width > 0 && height > 0 && fixed == null) {
                    win.width = width
                    win.height = height
                }
            }
        }
        xdgSurface.events = object : XdgSurface.Events {
            override fun configure(proxy: XdgSurface, serial: Int) {
                if (win.closed) return
                proxy.ackConfigure(serial)
                win.dueAt = System.nanoTime() + lag * 1_000_000 + 1
            }
        }
        windows += win
        opened += win
        surface.commit()
        win
    }

    override fun close() {
        running = false
        pump.join(2000)
        runCatching { connection.close() }
        for (w in opened) w.memory.close()
    }
}

/** One frame of a film: when, and where each window was shown. */
internal class FilmFrame(val millis: Long, val rects: Map<String, dev.caulis.geometry.Rect>, val pixels: IntArray?)

/**
 * A film: frames of the monitor taken while something happens, kept with where each window
 * was. As pictures (with MOTION_FRAMES set, a directory: pictures and a text of the numbers, to
 * look at with ImageMagick's montage) and as numbers for the tests.
 */
internal class Film(val name: String, val frames: List<FilmFrame>) {
    fun track(title: String): List<Pair<Long, dev.caulis.geometry.Rect?>> = frames.map { it.millis to it.rects[title] }

    /**
     * Jumps of a window: a step far bigger than the steps beside it (speed compared, as frames
     * are taken unevenly), or showing up or going away at a size. Text for each, none: smooth.
     */
    fun jumps(title: String, least: Int = 12, factor: Double = 3.5): List<String> {
        val out = ArrayList<String>()
        val shown = track(title).filter { it.second != null }.map { it.first to it.second!! }
        fun check(what: String, values: List<Pair<Long, Int>>) {
            for (k in 1 until values.size) {
                val step = abs(values[k].second - values[k - 1].second)
                if (step < least) continue
                val dt = max(1L, values[k].first - values[k - 1].first).toDouble()
                val speed = step / dt
                val before = if (k >= 2) abs(values[k - 1].second - values[k - 2].second) / max(1L, values[k - 1].first - values[k - 2].first).toDouble() else 0.0
                val after = if (k + 1 < values.size) abs(values[k + 1].second - values[k].second) / max(1L, values[k + 1].first - values[k].first).toDouble() else 0.0
                if (speed > factor * max(before, after) && (k >= 2 || k + 1 < values.size)) out += "$what: ${values[k - 1].second} -> ${values[k].second} at ${values[k].first} ms (speeds ${"%.2f".format(before)}, ${"%.2f".format(speed)}, ${"%.2f".format(after)} px/ms)"
            }
        }
        check("x", shown.map { it.first to it.second.x })
        check("y", shown.map { it.first to it.second.y })
        check("w", shown.map { it.first to it.second.width })
        check("h", shown.map { it.first to it.second.height })
        return out
    }

    /** The titles seen, and all of their jumps. */
    fun allJumps(least: Int = 12): List<String> = frames.flatMap { it.rects.keys }.distinct().flatMap { t -> jumps(t, least).map { "$t $it" } }

    /** Pictures and numbers written, with MOTION_FRAMES set. */
    fun save() {
        val dir = System.getenv("MOTION_FRAMES") ?: return
        val to = java.io.File(dir, name).apply { mkdirs() }
        val text = StringBuilder()
        for ((k, f) in frames.withIndex()) {
            text.append("%3d %5d ms  ".format(k, f.millis)).append(f.rects.entries.joinToString("  ") { (t, r) -> "$t ${r.x},${r.y} ${r.width}x${r.height}" }).append('\n')
        }
        text.append("\njumps:\n").append(allJumps().joinToString("\n")).append('\n')
        java.io.File(to, "numbers.txt").writeText(text.toString())
    }

}

internal fun T.painter(lag: Long = 0): Painter {
    val socket = Files.list(caulis.socketDirectory!!).use { files -> files.filter { it.fileName.toString().startsWith("wayland-") && !it.toString().endsWith(".lock") }.findFirst().get() }
    return Painter(socket, lag)
}

/**
 * Films [monitor] for [seconds] with [action] run at the start, on the compositor's thread: pictures
 * only with MOTION_FRAMES (each costs a read back, far from the frame's pace on software), the
 * numbers always, up to a frame's pace.
 */
internal fun T.film(name: String, seconds: Double, monitor: Int = 0, action: () -> Unit): Film {
    val pictures = System.getenv("MOTION_FRAMES") != null
    val start = System.nanoTime()
    val frames = ArrayList<FilmFrame>()
    var width = 0
    onLoop(action)
    val end = start + (seconds * 1e9).toLong()
    while (System.nanoTime() < end) {
        val frame = onLoop {
            val d = caulis.desktop
            val m = d.monitors[monitor]
            width = m.pixelWidth
            val px = if (!pictures) null else {
                val target = d.renderer.createTarget(m.pixelWidth, m.pixelHeight)
                try {
                    d.capture(target, false, m)
                    Arena.ofConfined().use { arena ->
                        val bytes = arena.allocate(m.pixelWidth.toLong() * m.pixelHeight * 4, 4)
                        target.readPixels(bytes, m.pixelWidth * 4)
                        IntArray(m.pixelWidth * m.pixelHeight) { bytes.getAtIndex(ValueLayout.JAVA_INT_UNALIGNED, it.toLong()) }
                    }
                } finally {
                    target.close()
                }
            }
            val rects = LinkedHashMap<String, dev.caulis.geometry.Rect>()
            for (w in d.windows) d.shownRect(w)?.let { rects[w.title] = it }
            FilmFrame((System.nanoTime() - start) / 1_000_000, rects, px)
        }
        // (Written at once, not kept: a film is long.)
        frame.pixels?.let { px ->
            val dir = java.io.File(System.getenv("MOTION_FRAMES"), name).apply { mkdirs() }
            val image = BufferedImage(width, px.size / width, BufferedImage.TYPE_INT_RGB)
            image.setRGB(0, 0, width, px.size / width, px, 0, width)
            javax.imageio.ImageIO.write(image, "png", java.io.File(dir, "%03d-%05d.png".format(frames.size, frame.millis)))
        }
        frames += FilmFrame(frame.millis, frame.rects, null)
        if (!pictures) Thread.sleep(8)
    }
    return Film(name, frames).also { it.save() }
}
