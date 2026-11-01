package newm

import dev.caulis.core.MovingPart
import dev.caulis.core.MovingParts
import java.util.SplittableRandom
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What moves over a night sky: chosen from [seed], never the same twice. Planets with rings, moons
 * going round them, stars twinkling, clouds of glowing dust, a satellite now and then, a meteor.
 * Each only changes when that shows: its place is rounded to half a pixel of a 1200-high screen,
 * its strength to steps the eye cannot tell; a star changes in turn with others. So a frame redraws
 * a few hundred pixels, and most of them only move a small kept picture.
 *
 * The numbers are the settings of `background { shaderValues }`; see [from].
 */
data class OrbitParts(
    val seed: Long,
    override val framesPerSecond: Int = 12,
    val planets: Int = 3,
    val moons: Int = 3,
    val twinkles: Int = 48,
    val turns: Int = 6,
    val clouds: Int = 2,
    /** How much planets and moons move (1: as made; 0: not at all). */
    val drift: Double = 1.0,
    /** Seconds between meteors, about (0: none). */
    val meteorEvery: Double = 45.0,
    /** Seconds between satellites, about (0: none). */
    val satelliteEvery: Double = 240.0,
    /** Meteors' frames a second, for the moment they last. */
    val meteorFps: Int = 30,
    /** How bright planets are (1: as made). */
    val planetLight: Double = 0.7,
    /** How fast planets turn on their axes (1: a turn in about two to four minutes; 0: they stand still, drawn once). */
    val spin: Double = 1.0,
    override val keptSeconds: Double = 600.0,
    override val settleSeconds: Double = 0.3,
    override val maxKeptSize: Double = 2.0,
) : MovingParts {
    private class Planet(
        val x: Double, val y: Double, val radius: Double, val kind: Int, val colorA: Float, val colorB: Float, val number: Float, val ringTilt: Float,
        val light: Float,
    )

    private class Moon(val planet: Int, val distance: Double, val period: Double, val phase: Double, val flat: Double, val size: Double, val number: Float, val tone: Float)

    private class Star(val x: Double, val y: Double, val strength: Float, val period: Double, val phase: Double, val width: Float, val cross: Float, val warmth: Float)

    private class Cloud(val x: Double, val y: Double, val width: Double, val height: Double, val number: Float, val color: Float, val period: Double, val phase: Double)

    private inner class Scene(aspect: Double) {
        private val r = SplittableRandom(seed xor 0x5DEECE66DL)
        val planetsNow = ArrayList<Planet>()
        val moonsNow = ArrayList<Moon>()
        val stars = ArrayList<Star>()
        val cloudsNow = ArrayList<Cloud>()

        init {
            // Planets far from each other, more often along the edges, where windows hide them less.
            val taken = ArrayList<DoubleArray>()
            repeat(planets) {
                var x = 0.0
                var y = 0.0
                var radius = 0.0
                for (attempt in 0 until 24) {
                    radius = (0.028 + 0.085 * r.nextDouble() * r.nextDouble()) * (if (it == 0) 1.6 else 1.0)
                    x = r.nextDouble(0.1, 0.9) * aspect
                    y = r.nextDouble(0.14, 0.88)
                    if (taken.all { t -> sqrt((t[0] - x) * (t[0] - x) + (t[1] - y) * (t[1] - y)) > t[2] + radius + 0.14 }) break
                }
                taken += doubleArrayOf(x, y, radius)
                val rings = r.nextDouble() < 0.45
                planetsNow += Planet(
                    x / aspect, y, radius, r.nextInt(3), r.nextDouble().toFloat(), r.nextDouble().toFloat(), r.nextDouble().toFloat(), if (rings) r.nextDouble(0.16, 0.4).toFloat() else 0f,
                    (r.nextDouble(-0.4, 0.4) + if (x / aspect > 0.5) PI * 0.85 else PI * 0.15).toFloat(),
                )
            }
            if (planetsNow.isNotEmpty()) repeat(moons) {
                val planet = r.nextInt(planetsNow.size)
                moonsNow += Moon(planet, planetsNow[planet].radius * r.nextDouble(1.5, 2.6) + 0.015, r.nextDouble(70.0, 200.0) / max(drift, 0.01), r.nextDouble(0.0, 2 * PI), r.nextDouble(0.25, 0.7), r.nextDouble(0.006, 0.014), r.nextDouble().toFloat(), r.nextDouble(0.55, 1.0).toFloat())
            }
            repeat(twinkles) {
                val bright = r.nextDouble()
                stars += Star(r.nextDouble(), r.nextDouble(), (0.35 + 0.65 * bright * bright).toFloat(), r.nextDouble(3.5, 9.0), r.nextDouble(0.0, 2 * PI), (0.8 + 0.8 * bright).toFloat(), if (bright > 0.8) 1f else 0f, r.nextDouble().toFloat())
            }
            repeat(clouds) {
                val w = r.nextDouble(0.45, 0.75)
                cloudsNow += Cloud(r.nextDouble(-0.1, 0.8), r.nextDouble(-0.1, 0.7), w, w * aspect * r.nextDouble(0.7, 1.0), r.nextDouble().toFloat(), r.nextDouble().toFloat(), r.nextDouble(90.0, 220.0), r.nextDouble(0.0, 2 * PI))
            }
        }

        // The meteors' and satellites' own times: one for each interval, from the seed.
        val eventSeed = seed * 31 + 7
    }

    @Transient private var scene: Pair<Double, Scene>? = null

    private fun scene(aspect: Double): Scene = scene?.takeIf { it.first == aspect }?.second ?: Scene(aspect).also { scene = aspect to it }

    /** Half a pixel of a screen 1200 high: nearer than that is the same place. */
    private fun round(v: Double) = floor(v * ROUND + 0.5) / ROUND

    private fun meteorIn(s: Scene, seconds: Double, aspect: Double): MovingPart? {
        if (meteorEvery <= 0) return null
        val slot = floor(seconds / meteorEvery).toLong()
        val r = SplittableRandom(s.eventSeed xor slot * 2654435761L)
        val start = slot * meteorEvery + r.nextDouble(0.0, max(meteorEvery - METEOR_SECONDS, 0.1))
        val t = (seconds - start) / METEOR_SECONDS
        if (t < 0 || t >= 1) return null
        val x0 = r.nextDouble(0.05, 0.95)
        val y0 = r.nextDouble(0.04, 0.5)
        val angle = r.nextDouble(0.25, 0.8) + if (r.nextBoolean()) 0.0 else PI - 1.05
        val way = r.nextDouble(0.14, 0.28)
        val dx = cos(angle)
        val dy = sin(angle)
        val x = x0 + dx * way * t / aspect
        val y = y0 + dy * way * t
        val length = 0.08 + 0.05 * r.nextDouble()
        val left = min(x, x - dx * length / aspect) - GLOW / aspect
        val top = min(y, y - dy * length) - GLOW
        val wide = Math.abs(dx) * length / aspect + 2 * GLOW / aspect
        val high = Math.abs(dy) * length + 2 * GLOW
        val light = sin(t * PI).toFloat() * 0.75f
        return MovingPart(ID_METEOR, left, top, wide, high, 3, floatArrayOf(x.toFloat(), y.toFloat(), dx.toFloat(), dy.toFloat(), length.toFloat(), light))
    }

    private fun satelliteIn(s: Scene, seconds: Double): MovingPart? {
        if (satelliteEvery <= 0) return null
        val slot = floor(seconds / satelliteEvery).toLong()
        val r = SplittableRandom(s.eventSeed xor slot * 40503L)
        val length = satelliteEvery.coerceAtMost(90.0)
        val start = slot * satelliteEvery + r.nextDouble(0.0, max(satelliteEvery - length, 0.1))
        // (A few times a second is enough for what crosses a sky in a minute and more.)
        val at = floor(seconds * SATELLITE_FPS) / SATELLITE_FPS
        val t = (at - start) / length
        if (t < 0 || t >= 1) return null
        val y0 = r.nextDouble(0.1, 0.8)
        val y1 = r.nextDouble(0.1, 0.8)
        val ltr = r.nextBoolean()
        val x = if (ltr) t else 1 - t
        val y = y0 + (y1 - y0) * t
        // It catches the sun now and then.
        val glint = (0.35 + 0.35 * (sin(at * 1.9 + slot.toDouble()) * 0.5 + 0.5)).toFloat()
        return MovingPart(ID_SATELLITE, round(x), round(y), 0.008, 0.008, 4, floatArrayOf(round(glint.toDouble()).toFloat()))
    }

    override fun framesPerSecondAt(seconds: Double): Int = if (scene != null && meteorEvery > 0 && meteorIn(scene!!.second, seconds, scene!!.first) != null) max(meteorFps, framesPerSecond) else framesPerSecond

    override fun at(seconds: Double, aspect: Double): List<MovingPart> {
        val s = scene(aspect)
        val out = ArrayList<MovingPart>(twinkles + planets + moons + clouds + 2)
        // Clouds first: behind all. Their strength in steps too small to see, so they rarely change.
        for ((i, c) in s.cloudsNow.withIndex()) {
            val breath = 0.65 + 0.35 * sin(seconds * 2 * PI / c.period + c.phase)
            out += MovingPart(ID_CLOUD + i, c.x, c.y, c.width, c.height, 5, floatArrayOf(c.number, c.color), (floor(breath * CLOUD_STEPS) / CLOUD_STEPS).toFloat(), kept = true, keptScale = CLOUD_SCALE)
        }
        // A planet stands in its place and turns on its axis: all of its picture anew at each frame of its own.
        val px = DoubleArray(s.planetsNow.size) { s.planetsNow[it].x }
        val py = DoubleArray(s.planetsNow.size) { s.planetsNow[it].y }
        val spinAt = floor(seconds * framesPerSecond) / framesPerSecond
        // A moon passing behind its planet: before it in the list. Each in turn, to spare frames.
        fun moon(i: Int, m: Moon): MovingPart {
            val at = floor(seconds * framesPerSecond) / framesPerSecond
            val a = at * 2 * PI / m.period + m.phase
            val x = px[m.planet] + cos(a) * m.distance / aspect
            val y = py[m.planet] + sin(a) * m.distance * m.flat
            val h = m.size * 2.2
            val w = h / aspect
            return MovingPart(ID_MOON + i, round(x - w / 2), round(y - h / 2), w, h, 2, floatArrayOf(m.number, s.planetsNow[m.planet].light, m.tone), kept = true, keptScale = 1f)
        }
        for ((i, m) in s.moonsNow.withIndex()) if (sin(seconds * 2 * PI / m.period + m.phase) < 0) out += moon(i, m)
        for ((i, p) in s.planetsNow.withIndex()) {
            val reach = if (p.ringTilt > 0f) p.radius * RING_REACH else p.radius * HALO_REACH
            val h = reach * 2
            val w = h / aspect
            out += MovingPart(
                ID_PLANET + i, round(px[i] - w / 2), round(py[i] - h / 2), w, h, 1,
                floatArrayOf(
                    // (Its kind and how bright in one number: eight is all a part has.)
                    (p.kind + planetLight.coerceIn(0.0, 1.98) / 2).toFloat(), p.colorA, p.colorB, p.number, (p.radius / h).toFloat(), p.ringTilt, p.light,
                    if (spin > 0.0) ((spinAt * spin * 2 * PI / (SPIN_SECONDS * (1 + p.number))) % (2 * PI)).toFloat() else 0f,
                ),
                kept = spin <= 0.0,
            )
        }
        for ((i, m) in s.moonsNow.withIndex()) if (sin(seconds * 2 * PI / m.period + m.phase) >= 0) out += moon(i, m)
        // Stars take turns: one in [turns] in a frame.
        val frame = floor(seconds * framesPerSecond).toLong()
        for ((i, star) in s.stars.withIndex()) {
            val own = (i % turns).toLong()
            val last = frame - ((frame - own) % turns + turns) % turns
            val t = last.toDouble() / framesPerSecond
            val wave = 0.5 + 0.5 * sin(t * 2 * PI / star.period + star.phase)
            val h = STAR_BOX
            val light = (star.strength * (0.25 + 0.75 * wave * wave)).toFloat()
            out += MovingPart(ID_STAR + i, star.x, star.y, h / aspect, h, 0, floatArrayOf(light, star.width, star.cross, star.warmth))
        }
        satelliteIn(s, seconds)?.let { out += it }
        meteorIn(s, seconds, aspect)?.let { out += it }
        return out
    }

    companion object {
        /** Values of `background { shaderValues }` read here, and their defaults. */
        val DEFAULTS = linkedMapOf(
            "planets" to 3.0, "moons" to 3.0, "twinkles" to 48.0, "turns" to 6.0, "clouds" to 2.0, "drift" to 1.0, "meteorEvery" to 45.0, "satelliteEvery" to 240.0, "meteorFps" to 30.0, "planetLight" to 0.7,
            "spin" to 1.0, "nebula" to 1.0, "stars" to 1.0,
        )

        /** The parts for a shader's [values] (missing ones: [DEFAULTS]), at [fps]. */
        fun from(seed: Long, fps: Int, values: Map<String, Float>, keptSeconds: Double, settleSeconds: Double, maxKeptSize: Double): OrbitParts {
            fun v(name: String) = (values[name]?.toDouble() ?: DEFAULTS.getValue(name))
            return OrbitParts(
                seed, fps.coerceIn(1, 60), v("planets").toInt().coerceIn(0, 8), v("moons").toInt().coerceIn(0, 12), v("twinkles").toInt().coerceIn(0, 200), v("turns").toInt().coerceIn(1, 60), v("clouds").toInt().coerceIn(0, 4),
                (v("drift") * (values["speed"]?.toDouble() ?: 1.0)).coerceIn(0.0, 10.0), v("meteorEvery").coerceAtLeast(0.0), v("satelliteEvery").coerceAtLeast(0.0), v("meteorFps").toInt().coerceIn(1, 60), v("planetLight").coerceIn(0.0, 2.0),
                spin = (v("spin") * (values["speed"]?.toDouble() ?: 1.0)).coerceIn(0.0, 20.0), keptSeconds = keptSeconds, settleSeconds = settleSeconds, maxKeptSize = maxKeptSize,
            )
        }

        private const val ROUND = 2400.0
        private const val SPIN_SECONDS = 110.0
        private const val CLOUD_STEPS = 20.0
        private const val CLOUD_SCALE = 0.22f
        private const val SATELLITE_FPS = 5.0
        private const val METEOR_SECONDS = 0.9
        private const val GLOW = 0.006
        private const val STAR_BOX = 0.011
        private const val RING_REACH = 2.25
        private const val HALO_REACH = 1.35
        private const val ID_CLOUD = 1000
        private const val ID_PLANET = 2000
        private const val ID_MOON = 3000
        private const val ID_STAR = 4000
        private const val ID_METEOR = 9000
        private const val ID_SATELLITE = 9001
    }
}
