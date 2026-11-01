package newm

import dev.caulis.core.Monitor
import dev.caulis.core.MovingArea
import dev.caulis.core.WallpaperShader
import dev.caulis.log.Logger

// background { shader = "dragon-eye" | "~/shaders/mine.glsl" }: a moving wallpaper drawn by the GPU instead of the picture.
private val confShader = configuredValue("background.shader", "")
// How often it is drawn anew, a second (30); on battery (15; 0: as fps).
private val confFps = configuredValue("background.fps", 30)
private val confFpsOnBattery = configuredValue("background.fps_on_battery", 15)
// It stands still after so many seconds without input (120; 0: never) and while the screen is dimmed.
private val confPauseAfter = configuredValue("background.pause_after", 120)
// How sharp: 1.0 every pixel, 0.5 half each way (a quarter of the work); 0 (the default): 1.0 up to 2560x1600, 0.5 above.
private val confResolution = configuredValue("background.resolution", 0.0)
// Its pace and strength (1.0 each), and its own settings by name (eyeSize, blink, embers, scaleSize, spores, blobs).
private val confSpeed = configuredValue("background.speed", 1.0)
private val confIntensity = configuredValue("background.intensity", 1.0)
private val confValues = configuredValue<Map<String, Any?>>("background.shader_values", emptyMap())
// Its colours ("#RRGGBB": jade, amber, ember, the dark); empty: the shader's own.
private val confColors = configuredValue("background.shader_colors", emptyList<String>())
// Draw what stands still once and keep it: true (the default); false: every pixel for every frame.
private val confKeepStill = configuredValue("background.keep_still", true)
// The part that moves: x, y, width, height (0..1 of the picture); empty: the shader's own (none for a file of yours).
private val confMovingArea = configuredValue("background.moving_area", emptyList<Number>())
// A shader with a moving part while the pointer rests: frames a second (10; 0: as fps).
private val confRestFps = configuredValue("background.rest_fps", 10)
// Every so many seconds of its time, for so many, at full pace: [every, for] (empty: the shader's own, none for a file).
private val confBurst = configuredValue("background.moving_burst", emptyList<Number>())
// All that moves outside bursts: x, y, width, height (empty: the shader's own, none for a file).
private val confQuietArea = configuredValue("background.moving_quiet_area", emptyList<Number>())

// What is kept: how long while nothing draws it (seconds), how long a new size stands still first (seconds), its most (times the monitor each way).
private val confKeptSeconds = configuredValue("background.kept_seconds", 600.0)
private val confSettleSeconds = configuredValue("background.settle_seconds", 0.3)
private val confMaxKeptSize = configuredValue("background.max_kept_size", 2.0)

// Another picture of the same shader: "random" (the default: another each start) or a number; `float seed` in its code.
private val confSeed = configuredValue<Any?>("background.seed", "random")
// Small things moving over a picture kept whole: "orbits" (planets, moons, stars: orrery's own), or places [x, y, w, h], ...; frames a second; one in so many changes per frame.
private val confMovingParts = configuredValue<Any?>("background.moving_parts", null)
private val confPartsFps = configuredValue("background.moving_parts_fps", 12)
private val confPartsEvery = configuredValue("background.moving_parts_every", 1)

private val confHoldWallpaper = configuredValue("walls.hold_wallpaper", true)

private val log = Logger("wallpaper")

/**
 * newm's moving wallpapers: a GLSL shader (Caulis's [WallpaperShader]) instead of a picture —
 * one of newm's own by name ([BUILT_IN]) or a file of yours (read again when saved). It moves
 * and zooms with the view as the picture does, answers the pointer and clicks, is drawn only
 * as often as it asks ([confFps]; fewer on battery), only while seen, and stands still while
 * nobody is there.
 */
object ShaderWallpapers {
    /** newm's own, by name: in resources/newm/wallpapers. */
    val BUILT_IN = listOf("dragon-eye", "ember-sky", "scales", "deep-forest", "molten", "ice-lattice", "orrery")

    // seed = "random": chosen once for this run, so a configuration saved keeps the picture.
    private val runSeed = java.util.concurrent.ThreadLocalRandom.current().nextLong(1L, Int.MAX_VALUE.toLong())

    // Each built-in's own settings and their defaults (what its code reads besides speed and intensity).
    private val DEFAULTS = mapOf(
        "dragon-eye" to mapOf("eyeSize" to 0.38, "blink" to 1.0),
        "ember-sky" to mapOf("embers" to 1.0),
        "scales" to mapOf("scaleSize" to 1.0),
        "deep-forest" to mapOf("spores" to 1.0),
        "molten" to mapOf("blobs" to 7.0),
        "ice-lattice" to mapOf("cellSize" to 1.0, "sparkle" to 1.0),
        "orrery" to OrbitParts.DEFAULTS,
    )

    /** The colours' seed with a shader wallpaper that names no colours: Jadefire's jade. */
    val SEED: dev.caulis.render.Color = dev.caulis.render.Color.hex("#3ddc97")

    /** The shader configured (background.shader), or null: the picture. */
    fun configured(): String? = confShader().trim().takeIf { it.isNotEmpty() }

    // The shader of [name] made last (a file's is followed: made once per name).
    private var made: Pair<String, WallpaperShader>? = null
    private val pluginsMade = HashSet<String>()

    /** The shader for [name] (a built-in's name, or a file), its settings as configured; null if there is none such. */
    fun shader(layout: Layout, name: String): WallpaperShader? {
        // (A plugin's went: its code with it.)
        if (made?.first == name && name !in BUILT_IN && name in pluginsMade && name !in newm.plugins.PluginRegistry.wallpapers) made = null
        if (name in newm.plugins.PluginRegistry.wallpapers) pluginsMade += name
        val base = made?.takeIf { it.first == name }?.second ?: make(layout, name)?.also { made = name to it } ?: return null
        val values = LinkedHashMap<String, Float>()
        DEFAULTS[name]?.forEach { (k, v) -> values[k] = v.toFloat() }
        values["speed"] = confSpeed().toFloat()
        values["intensity"] = confIntensity().toFloat()
        for ((k, v) in confValues()) (v as? Number)?.let { values[k] = it.toFloat() } ?: log.warn("background.shader_values: $k is not a number")
        val colors = confColors().mapNotNull { text -> runCatching { color(text) }.getOrElse { log.warn("background.shader_colors: \"$text\" is not a colour"); null } }.take(WallpaperShader.MAX_COLORS)
        return try {
            base.with(colors = colors, values = values, framesPerSecond = confFps().coerceIn(1, 240))
        } catch (e: IllegalArgumentException) {
            log.warn("The wallpaper shader's settings cannot be used: ${e.message}")
            base.with(framesPerSecond = confFps().coerceIn(1, 240))
        }
    }

    /** newm's own shader [name] with its settings' defaults (null: no such one). */
    fun builtIn(name: String): WallpaperShader? {
        if (name !in BUILT_IN) return null
        val code = newm.bar.ThemeFolders.text(name, "wallpaper.glsl") ?: ShaderWallpapers::class.java.getResourceAsStream("/newm/wallpapers/$name.glsl")?.use { String(it.readAllBytes()) }
        if (code == null) {
            log.warn("The wallpaper shader $name is missing from newm")
            return null
        }
        val values = LinkedHashMap<String, Float>()
        values["speed"] = 1f
        values["intensity"] = 1f
        DEFAULTS[name]?.forEach { (k, v) -> values[k] = v.toFloat() }
        return WallpaperShader(code).with(values = values)
    }

    private fun make(layout: Layout, name: String): WallpaperShader? {
        if (name in BUILT_IN) return builtIn(name)?.also { log.info { "Wallpaper shader: $name (newm's own)" } }
        newm.plugins.PluginRegistry.wallpapers[name]?.let { code ->
            log.info { "Wallpaper shader: $name (of a plugin)" }
            return WallpaperShader(code)
        }
        val path = layout.caulis.file(name)
        if (!java.nio.file.Files.isRegularFile(path)) {
            log.warn("The wallpaper shader \"$name\" is neither one of newm's (${BUILT_IN.joinToString()}) nor a file")
            return null
        }
        log.info { "Wallpaper shader: $path (read again when saved)" }
        return WallpaperShader.file(path)
    }

    /** [shader] as sharp as [monitor] needs (background.resolution; by default half on screens above 2560x1600), with its moving part. */
    fun forMonitor(shader: WallpaperShader, monitor: Monitor): WallpaperShader {
        val wanted = confResolution().takeIf { it > 0.0 } ?: if (monitor.pixelWidth.toLong() * monitor.pixelHeight > 2560L * 1600) 0.5 else 1.0
        val area = movingArea(shader, monitor.pixelWidth.toDouble() / monitor.pixelHeight.coerceAtLeast(1))
        area?.let { a -> log.trace { "The wallpaper's moving part on ${monitor.name}: ${"%.1f".format(a.width * a.height * 100)}% of it" } }
        val seed = seedFor(monitor)
        return shader.with(resolution = wanted.toFloat().coerceIn(0.1f, 1f), movingArea = area, seed = seed, movingParts = partsFor(shader, seed))
    }

    // This monitor's seed: each its own sky, a fixed one as well.
    private fun seedFor(monitor: Monitor): Long {
        val chosen = when (val s = confSeed()) {
            is Number -> s.toLong().coerceAtLeast(0)
            "random", null -> runSeed
            else -> s.toString().toLongOrNull()?.coerceAtLeast(0) ?: runSeed.also { log.warn("background.seed is \"random\" or a number, not \"$s\"") }
        }
        return (chosen * 31 + monitor.name.hashCode()) and Int.MAX_VALUE.toLong()
    }

    // The last parts made, by what they were made from: the scene inside is worked out once.
    private var lastParts: dev.caulis.core.MovingParts? = null

    private fun partsFor(shader: WallpaperShader, seed: Long): dev.caulis.core.MovingParts? {
        val conf = confMovingParts()
        val made: dev.caulis.core.MovingParts? = when {
            conf == "orbits" || conf == null && isOrrery(shader) ->
                OrbitParts.from(seed, confPartsFps(), shader.values, keptSeconds(), settleSeconds(), maxKeptSize())
            conf is List<*> -> try {
                dev.caulis.core.FixedMovingParts(conf.map { a -> (a as List<*>).map { (it as Number).toDouble() } }, confPartsFps().coerceIn(1, 240), confPartsEvery().coerceAtLeast(1), keptSeconds(), settleSeconds(), maxKeptSize())
            } catch (e: RuntimeException) {
                log.warn("background.moving_parts cannot be used: ${e.message}")
                null
            }
            conf == null || conf == "none" -> null
            else -> null.also { log.warn("background.moving_parts is \"orbits\", \"none\" or a list of places, not \"$conf\"") }
        }
        // (The same: the one that has its scene worked out.)
        if (made != null && made == lastParts) return lastParts
        val second = secondParts
        if (made != null && made == second) return second
        secondParts = lastParts
        lastParts = made
        return made
    }

    // (Two monitors ask in turn.)
    private var secondParts: dev.caulis.core.MovingParts? = null

    // newm's own orrery (a file of yours says its own, background.moving_parts).
    private fun isOrrery(shader: WallpaperShader) = shader.path == null && shader.code.startsWith("// Orrery")

    // What of [shader] moves, on a picture this wide for its height (null: all of it).
    private fun movingArea(shader: WallpaperShader, aspect: Double): MovingArea? {
        if (!confKeepStill() || isOrrery(shader)) return null
        val eye = isDragonEye(shader)
        val speed = (shader.values["speed"] ?: 1f).toDouble()
        val burst = confBurst().map { it.toDouble() }
        val every = burst.getOrNull(0) ?: if (eye && speed > 0 && (shader.values["blink"] ?: 1f) > 0f) 13.0 / speed else 0.0
        val length = burst.getOrNull(1) ?: if (every > 0 && burst.isEmpty()) DRAGON_BLINK_SECONDS / speed else 0.0
        val box = confMovingArea().map { it.toDouble() }
        val quietBox = confQuietArea().map { it.toDouble() }
        return try {
            if (box.size == 4) {
                MovingArea(box[0], box[1], box[2], box[3], confRestFps().coerceIn(0, 240), every, length, quiet(quietBox), keptSeconds(), settleSeconds(), maxKeptSize())
            } else if (box.isNotEmpty()) {
                log.warn("background.moving_area is x, y, width, height, not ${box.size} numbers")
                null
            } else if (eye) {
                // Round the eye's middle: its lids and what a blink pulls with it, in the eye's own units.
                val size = (shader.values["eyeSize"] ?: 0.38f).toDouble().coerceIn(0.1, 1.5)
                val width = (DRAGON_HALF_WIDTH * size / aspect).coerceAtMost(0.5)
                val height = (DRAGON_HALF_HEIGHT * size).coerceAtMost(0.5)
                // Between blinks only what shows in its opening (reaching further below than above, as the lids do).
                val quiet = quiet(quietBox) ?: MovingArea(
                    (0.5 - DRAGON_OPENING_WIDTH * size / aspect).coerceAtLeast(0.0), (0.5 - DRAGON_OPENING_ABOVE * size).coerceAtLeast(0.0),
                    (2 * DRAGON_OPENING_WIDTH * size / aspect).coerceAtMost(1.0), ((DRAGON_OPENING_ABOVE + DRAGON_OPENING_BELOW) * size).coerceAtMost(1.0),
                )
                MovingArea(0.5 - width, 0.5 - height, 2 * width, 2 * height, confRestFps().coerceIn(0, 240), every, length, quiet, keptSeconds(), settleSeconds(), maxKeptSize())
            } else {
                null
            }
        } catch (e: IllegalArgumentException) {
            log.warn("background.moving_area cannot be used: ${e.message}")
            null
        }
    }

    private fun keptSeconds() = confKeptSeconds().coerceAtLeast(1.0)

    private fun settleSeconds() = confSettleSeconds().coerceAtLeast(0.0)

    private fun maxKeptSize() = confMaxKeptSize().coerceIn(0.25, 8.0)

    private fun quiet(box: List<Double>) = if (box.size == 4) MovingArea(box[0], box[1], box[2], box[3]) else null

    // newm's own dragon-eye (a file of yours says its own moving part).
    private fun isDragonEye(shader: WallpaperShader) = shader.path == null && shader.code.startsWith("// Dragon eye")

    // In the eye's units (its height about 1), and seconds of its time: see dragon-eye.glsl.
    private const val DRAGON_HALF_WIDTH = 1.35
    private const val DRAGON_HALF_HEIGHT = 0.8
    private const val DRAGON_BLINK_SECONDS = 0.7
    private const val DRAGON_OPENING_WIDTH = 1.12
    private const val DRAGON_OPENING_ABOVE = 0.46
    private const val DRAGON_OPENING_BELOW = 0.60

    // Whether they stand still now, and the battery's state as last looked at.
    private var paused = false
    private var holding = false
    private var onBattery = false
    private var batteryAsked = 0L

    /**
     * While walls change: nothing of the wallpaper is drawn anew, every moment goes to the frames
     * of the change (walls { holdWallpaper }).
     */
    fun hold(layout: Layout, on: Boolean) {
        val next = on && confHoldWallpaper()
        if (next == holding) return
        holding = next
        layout.caulis.desktop.wallpaperShadersPaused = paused || holding
    }

    /**
     * Once a second (with newm's idle clock): they stand still after background.pause_after
     * seconds without input or once the screen is dimmed ([idleFor], [dimmed]), and are drawn
     * at most background.fps_on_battery times a second on battery.
     */
    fun tick(layout: Layout, idleFor: Double, dimmed: Boolean) {
        val desktop = layout.caulis.desktop
        val after = confPauseAfter()
        val pause = configured() != null && (dimmed || (after > 0 && idleFor > after))
        if (pause != paused) {
            paused = pause
            log.info { if (pause) "The wallpaper stands still (nobody there)" else "The wallpaper moves again" }
            desktop.wallpaperShadersPaused = pause || holding
        }
        // (In case a change of wall ended without saying so.)
        hold(layout, layout.walls.sliding)
        val now = System.nanoTime()
        if (now - batteryAsked > 10_000_000_000L || batteryAsked == 0L) {
            batteryAsked = now
            val discharging = java.io.File("/sys/class/power_supply").listFiles { f -> f.name.startsWith("BAT") }.orEmpty()
                .any { runCatching { it.resolve("status").readText().trim() == "Discharging" }.getOrDefault(false) }
            if (discharging != onBattery) {
                onBattery = discharging
                log.info { if (discharging) "On battery: the wallpaper at most ${confFpsOnBattery()} frames a second" else "On power: the wallpaper at its own pace" }
            }
        }
        val limit = if (onBattery) confFpsOnBattery().coerceIn(0, 240) else 0
        if (desktop.wallpaperFpsLimit != limit) desktop.wallpaperFpsLimit = limit
    }
}
