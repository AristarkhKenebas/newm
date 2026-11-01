package newm

import dev.caulis.core.OverlayCanvas
import dev.caulis.geometry.Rect
import dev.caulis.render.Paint

private val confFocusD = configuredValue("focus.distance", 4.0)
private val confFocusW = configuredValue("focus.width", 2.0)
// The border's own glide (the animation "border"): its usual time.
private val confAnimTime = configuredValue("focus.anim_time", 0.3)
private val confAnimateOnChange = configuredValue("focus.animate_on_change", true)
private val confEnabled = configuredValue("focus.enabled", true)
// "auto": the colours' accent (the palette's, else newm's light blue).
private val confColor = configuredValue("focus.color", "auto")
// A window wanting attention: its border while it has not the focus ("": none; the focus takes the wish away).
private val confUrgentColor = configuredValue("focus.urgent_color", "")
// A GLSL file of one's own (vec4 paint(vec2 at), read again when saved); "": the colour.
private val confShader = configuredValue("focus.shader", "")
// False: a shader's own time (and a turning gradient) stands still.
private val confAnimate = configuredValue("focus.animate", true)
// A moving border drawn anew at most this often a second (0: every frame of the screen).
internal val confFocusFps = configuredValue("focus.fps", 0)
// A living glow outward from the border: how far it reaches, pixels (0: none), how strong (0..2),
// its colour ("auto": the colours' accent, its waves turning to a look's highlight).
private val confGlowSize = configuredValue("focus.glow_size", 0.0)
private val confGlowIntensity = configuredValue("focus.glow_intensity", 0.8)
private val confGlowColor = configuredValue("focus.glow_color", "auto")

// Zoomed out (the overview): the border's distance and width and the glow's reach shrink with the
// windows, down to this share of them at most (false: always as set).
private val confScaleWithZoom = configuredValue("focus.scale_with_zoom", true)
private val confMinZoomScale = configuredValue("focus.min_zoom_scale", 0.4)

// No border while a window is moved or resized.
private val confHideWhileMoving = configuredValue("focus.hide_while_moving", false)

private val log = dev.caulis.log.Logger("focus")

/**
 * newm's widget/focus_border.py: the line around the focused view, a little outside it, gliding
 * along when the view moves or the focus changes. pywm drew one widget per output; Caulis draws
 * it once, just below the focused window (the director's decoration of it).
 */
class FocusBorders(private val wm: Layout) : Animatable {

    // (z index, the box: x, y, width, height; and the workspace it is on). NONE: no border.
    // (z index, the box, its workspace, and how opaque the window is: the border fades with it.)
    private data class Current(val z: Double, val box: Box, val workspace: Box?, val alpha: Double = 1.0) {
        companion object {
            val NONE = Current(-999.0, Box.ZERO, null)
        }
    }

    var currentView: View? = null
        private set
    private var current = Current.NONE

    // The glide under way, what was drawn last and before (for where a new glide starts, and at what speed).
    private var glide: BorderGlide? = null
    private var shown: Box? = null
    // (Compared to the window then: the window's own moving is no speed of the border's.)
    private var offWindow = Box.ZERO
    private var offWindowBefore = Box.ZERO
    private var shownAt = 0L
    private var shownBeforeAt = 0L

    /** For tests: told at each frame where the window is and where its border is drawn (around it, as a box). */
    internal var onDrawn: ((dev.caulis.core.WindowPlace, Box) -> Unit)? = null

    /** The configuration changed (pywm: the widgets are made anew). */
    fun update() = damage()

    // How far the border is from the window as last drawn (it shrinks with the windows).
    private var shownDistance = confFocusD()

    // How much smaller [place] is than the size the window was asked for (a window drawn at
    // another size than asked is no zoom), for what goes with the window.
    private fun zoomOf(place: dev.caulis.core.WindowPlace): Double {
        if (!confScaleWithZoom()) return 1.0
        val (w, h) = currentView?.window?.let(wm::askedSize) ?: return 1.0
        if (w <= 0 || h <= 0) return 1.0
        return minOf(1.0, place.width / w, place.height / h).coerceAtLeast(confMinZoomScale().coerceIn(0.0, 1.0))
    }

    private fun boxOf(c: Current): Box {
        val d = shownDistance
        return Box(c.box.x - d, c.box.y - d, c.box.w + 2 * d, c.box.h + 2 * d)
    }

    private fun setBox(layoutState: LayoutState? = null) {
        val state = layoutState ?: wm.state
        val view = currentView
        val up = view?.upState
        current = if (view != null && up != null) {
            val down = view.reducer(up, state)
            if (down.isFullscreen) Current.NONE else Current(down.zIndex - 0.01, down.logicalBox, down.workspace, down.opacity)
        } else Current.NONE
    }

    /**
     * The focus goes to [view]: the border glides there from where it is shown now. [presentStates]:
     * what the layout's animation that goes with it starts from and ends at; a window opening
     * (the first of them) brings its border along, nothing glides.
     */
    fun updateFocus(view: View, presentStates: Pair<LayoutState?, LayoutState?>? = null) {
        if (view === currentView) return
        val animate = presentStates != null || confAnimateOnChange()
        val had = currentView != null && current !== Current.NONE
        setBox()
        val atRest = !animating && !wm.animating
        // (At rest the old window's place, in case it was not drawn lately; moving: what is on the screen.)
        val from = if (!had || current === Current.NONE) null else if (atRest) boxOf(current) else shown
        currentView = view
        setBox(presentStates?.second)
        if (!animate || from == null || presentStates?.first != null) {
            glide = null
            wm.damage()
            return
        }
        val (seconds, curve) = if (presentStates != null) wm.runningAnimation
        else NewmAnimations.resolveSeconds("border", confAnimTime()).let { it.seconds to it.curve }
        val speed = if (atRest) Box.ZERO else BorderGlide.speed(offWindowBefore, offWindow, (shownAt - shownBeforeAt) / 1e9)
        log.trace { "Border: to $view from $from${if (atRest) "" else " (on its way: it goes on from there)"}" }
        glide = if (seconds > 0.0) BorderGlide(from, seconds, curve, speed) else null
        wm.damage()
    }

    fun unfocus() {
        currentView = null
        glide = null
        setBox()
    }

    // (The border follows the window as it is drawn: a layout's animation needs nothing of it.)
    override fun animate(oldState: LayoutState, newState: LayoutState, dt: Double, curve: dev.caulis.core.Curve) {}

    // (Its glide ends by its own time, not with the layout's animation.)
    override fun flushAnimation() {}

    fun damage() {
        setBox()
        wm.damage()
    }

    /** True while it glides, or fades as a menu of newm's comes or goes. */
    val animating: Boolean get() = glide?.over(System.nanoTime()) == false || menuFade(System.nanoTime()) != (if (menuOpen) 0.0 else 1.0)

    // A menu of newm's has the keys (the launcher, the clipboard): no window looks chosen; the
    // border fades away as it comes and back as it goes.
    private var menuOpen = false
    private var menuFadeFrom = 1.0
    private var menuFadeAt = 0L

    // How much of the border shows at [now] (0..1).
    private fun menuFade(now: Long): Double {
        val to = if (menuOpen) 0.0 else 1.0
        val anim = NewmAnimations.resolveSeconds("border", confAnimTime())
        val t = if (anim.seconds <= 0.0) 1.0 else (now - menuFadeAt) / 1e9 / anim.seconds
        return if (t >= 1.0) to else menuFadeFrom + (to - menuFadeFrom) * anim.at(t.coerceAtLeast(0.0)).coerceIn(0.0, 1.0)
    }

    private fun seeMenu(now: Long) {
        val open = wm.caulis.desktop.keyboardWidget != null
        if (open == menuOpen) return
        menuFadeFrom = menuFade(now)
        menuOpen = open
        menuFadeAt = now
    }

    /** Draws the border around [place], where the focused window is drawn now, or on its way there. */
    fun draw(place: dev.caulis.core.WindowPlace, canvas: OverlayCanvas) {
        if (!confEnabled()) return
        val now = System.nanoTime()
        seeMenu(now)
        val menu = menuFade(now)
        if (menu <= 0.0) return
        // A window being moved or resized: the border goes along, unless focus { hideWhileMoving } says none.
        if (confHideWhileMoving() && (wm.overlay is MoveResizeOverlay || wm.overlay is MoveResizeFloatingOverlay)) return
        setBox()
        if (current === Current.NONE || place.alpha <= 0f) {
            glide = null
            return
        }
        val zoom = zoomOf(place)
        val d = confFocusD() * zoom
        shownDistance = d
        val target = Box(place.x - d, place.y - d, place.width + 2 * d, place.height + 2 * d)
        val moving = glide
        val b = moving?.at(target, now) ?: target
        if (moving != null && moving.over(now)) glide = null
        offWindowBefore = offWindow
        offWindow = Box(b.x - target.x, b.y - target.y, b.w - target.w, b.h - target.h)
        shownBeforeAt = shownAt
        shown = b
        shownAt = now
        onDrawn?.invoke(place, b)
        val (x, y, w) = BorderGlide.pixels(b)
        val h = BorderGlide.pixels(b)[3]
        if (w <= 0 || h <= 0) return
        log.trace { "Border at $x,$y ${w}x$h" }
        val urgent = currentView?.window?.urgent == true
        val radius = (place.cornerRadius?.toDouble() ?: confViewCornerRadius()) + d
        val rect = Rect(x, y, w, h)
        val alpha = place.alpha * menu.toFloat()
        drawGlow(rect, radius.toFloat(), zoom, alpha, canvas)
        canvas.border(rect, (confFocusW() * zoom).coerceAtLeast(1.0).toFloat(), borderPaint(urgent), radius.toFloat(), alpha, dev.caulis.render.PaintState(focused = true, urgent = urgent), confAnimate())
    }

    // The glow: a ring outside the border only (so only the ring is drawn anew each time it moves),
    // and it moves only as often as the border does (focus { fps }).
    private fun drawGlow(rect: Rect, radius: Float, zoom: Double, opacity: Float, canvas: OverlayCanvas) {
        val size = confGlowSize() * zoom
        if (size <= 0.0) return
        canvas.shadow(rect, size.toFloat(), glowPaint(), radius, confGlowIntensity().coerceIn(0.0, 2.0).toFloat() * opacity)
    }

    // The glow's shader (made once) and what it was last handed: asked for at every frame.
    private val glowShader: Paint.Shader? by lazy { builtInShader("glow") }
    private val glowPaintsNow = HashMap<String, Triple<dev.caulis.render.Color, dev.caulis.render.Color, Paint>>()

    private fun glowPaint(wanted: String = confGlowColor()): Paint {
        val configured = wanted.trim()
        val first = (if (configured == "auto") null else runCatching { color(configured) }.getOrElse {
            if (badColor != configured) {
                badColor = configured
                log.warn("focus: glowColor \"$configured\" is no colour")
            }
            null
        }) ?: borderColor().withAlpha(1f)
        val second = if (configured == "auto") newm.bar.NewmColors.theme()?.let { look -> (if (wm.caulis.colorSchemeNow == dev.caulis.core.appearance.ColorScheme.DARK) look.dark else look.light).warning.let { w -> dev.caulis.render.Color(w.red, w.green, w.blue, 1f) } } ?: first else first
        glowPaintsNow[configured]?.let { (a, b, paint) -> if (a == first && b == second && (paint is Paint.Shader) == confAnimate()) return paint }
        val shader = glowShader
        val paint: Paint = if (shader != null && confAnimate()) shader.withColors(first, second) else Paint.solid(first.withAlpha(0.7f))
        if (glowPaintsNow.size > 8) glowPaintsNow.clear()
        glowPaintsNow[configured] = Triple(first, second, paint)
        return paint
    }

    /**
     * Draws the border of a window wanting attention that has not the focus (as Hyprland does:
     * the focus takes a window's wish for attention away, so the focused one never shows it)
     * around [place], where the window is drawn now — when focus { urgentColor } is set.
     */
    fun drawUrgent(place: dev.caulis.core.WindowPlace, canvas: OverlayCanvas) {
        if (!confEnabled() || confUrgentColor().isBlank() || place.alpha <= 0f) return
        val d = confFocusD()
        val rect = Rect(Math.round(place.x - d).toInt(), Math.round(place.y - d).toInt(), Math.round(place.width + 2 * d).toInt(), Math.round(place.height + 2 * d).toInt())
        if (rect.width <= 0 || rect.height <= 0) return
        val radius = (place.cornerRadius?.toDouble() ?: confViewCornerRadius()) + d
        canvas.border(rect, confFocusW().toFloat(), borderPaint(true), radius.toFloat(), place.alpha, dev.caulis.render.PaintState(focused = false, urgent = true), confAnimate())
    }

    /**
     * The focus border as Caulis draws it around the windows of a special workspace (they have
     * no view of newm's, so no border of this class): as wide, the same paint (the colour, a
     * gradient, the shader; the urgent colour), nothing around the windows without the focus.
     * Null with focus { enabled = false }.
     */
    internal fun caulisBorder(): dev.caulis.core.Border? {
        if (!confEnabled()) return null
        return dev.caulis.core.Border(
            width = Math.round(confFocusW()).toInt().coerceAtLeast(1),
            focused = borderPaint(false),
            unfocused = Paint.solid(dev.caulis.render.Color.TRANSPARENT),
            urgent = confUrgentColor().takeIf { it.isNotBlank() }?.let(::paintOf),
            animate = confAnimate(),
        )
    }

    /**
     * The glow as Caulis draws it around the focused window of a special workspace (as with
     * [caulisBorder]: they have no view of newm's); null without one.
     */
    internal fun caulisGlow(): dev.caulis.core.Shadow? {
        val size = confGlowSize()
        if (!confEnabled() || size <= 0.0) return null
        val paint = glowPaint()
        val strength = confGlowIntensity().coerceIn(0.0, 2.0).toFloat()
        return dev.caulis.core.Shadow(softness = Math.round(size).toInt().coerceAtLeast(1), offsetX = 0, offsetY = 0, color = (paint as? Paint.Shader)?.faded(strength) ?: paint)
    }

    /**
     * The special workspace's own glow: [size] pixels, [strength] 0..2, [color] as focus { glowColor }.
     * Moves as often as the border, only its ring drawn anew (Caulis's moving shadow).
     */
    internal fun specialGlow(size: Int, strength: Double, color: String): dev.caulis.core.Shadow? {
        if (!confEnabled() || size <= 0) return null
        return dev.caulis.core.Shadow(softness = size, offsetX = 0, offsetY = 0, color = glowPaint(color).faded(strength.coerceIn(0.0, 2.0).toFloat()))
    }

    // The shader of focus.shader, made once per file (it reads the file again when it is saved).
    private var shader: Pair<String, Paint.Shader>? = null

    // What the border is filled with: the shader (handed the colour and the urgent one), the
    // urgent colour, or the colour — each a colour, a gradient or Hyprland's text
    // ("rgba(33ccffee) rgba(00ff99ee) 45deg").
    private fun borderPaint(urgent: Boolean): Paint {
        val usual = paintOf(confColor()) ?: Paint.solid(borderColor())
        val urgentPaint = confUrgentColor().takeIf { it.isNotBlank() }?.let(::paintOf)
        val file = confShader().trim()
        if (file.isNotEmpty()) {
            val made = shader?.takeIf { it.first == file }?.second ?: builtInShader(file)?.also { shader = file to it }
                ?: dev.caulis.core.Paints.file(wm.caulis.file(file)).also { shader = file to it }
            return made.withColors(usual.firstColor(), (urgentPaint ?: usual).firstColor())
        }
        return if (urgent && urgentPaint != null) urgentPaint else usual
    }

    // One of newm's own border shaders by name ("jadefire": jade flowing into amber, a spark going round), or null.
    private fun builtInShader(name: String): Paint.Shader? {
        if (!name.matches(Regex("[a-z0-9-]+"))) return null
        val code = newm.bar.ThemeFolders.text(name, "border.glsl") ?: FocusBorders::class.java.getResourceAsStream("/newm/borders/$name.glsl")?.use { String(it.readAllBytes()) } ?: return null
        log.info { "Focus border shader: $name (newm's own)" }
        return Paint.Shader({ code }, name)
    }

    // A colour or gradient as configured (null for "auto" or a mistake, which is logged once).
    // (Read once per text, not each frame.)
    private var badColor: String? = null
    private val paints = HashMap<String, Paint?>()
    private fun paintOf(text: String): Paint? {
        if (text == "auto") return null
        if (text in paints) return paints[text]
        if (paints.size > 16) paints.clear()
        return readPaint(text).also { paints[text] = it }
    }

    private fun readPaint(text: String): Paint? {
        runCatching { color(text) }.getOrNull()?.let { return Paint.solid(it) }
        return try {
            Paint.parse(text)
        } catch (e: IllegalArgumentException) {
            if (badColor != text) {
                badColor = text
                log.warn("focus: \"$text\" is no colour: ${e.message}")
            }
            null
        }
    }

    // The configured colour, or for "auto" the palette's accent (a little see-through).
    private fun borderColor(): dev.caulis.render.Color {
        val configured = confColor()
        if (configured != "auto") return runCatching { color(configured) }.getOrElse { runCatching { Paint.parse(configured).firstColor() }.getOrElse { color("#88C0D0B0") } }
        val dark = wm.caulis.colorSchemeNow == dev.caulis.core.appearance.ColorScheme.DARK
        // (A look of newm's own: its accent.)
        newm.bar.NewmColors.theme()?.let { look -> (if (dark) look.dark else look.light).accent.let { a -> return dev.caulis.render.Color(a.red, a.green, a.blue, 0.85f) } }
        val accent = wm.barModel.palette?.scheme(dark)?.primary ?: return color("#88C0D0B0")
        return accent.withAlpha(0.8f)
    }
}
