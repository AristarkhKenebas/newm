package newm.bar

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import newm.Bar
import newm.Layout
import newm.ui.kit.*

// The bar's small parts: chips, islands, clicks and the wheel.

private val log = Logger("bar")

internal fun composeColor(text: String): Color? = try {
    val c = newm.color(text)
    Color(c.red, c.green, c.blue, c.alpha)
} catch (_: IllegalArgumentException) {
    log.warn("\"$text\" is not a colour (#RRGGBB or #RRGGBBAA)")
    null
}

// --- the bar ------------------------------------------------------------------------------------

/** A button of the bar: what it does on a click of each button and on the wheel. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
internal fun Modifier.buttons(
    onPrimary: (() -> Unit)? = null,
    onSecondary: (() -> Unit)? = null,
    onMiddle: (() -> Unit)? = null,
    onScroll: ((Float) -> Unit)? = null,
): Modifier = pointerInput(onPrimary, onSecondary, onMiddle, onScroll) {
    awaitPointerEventScope {
        var pressed: PointerButton? = null
        while (true) {
            val event = awaitPointerEvent()
            when (event.type) {
                PointerEventType.Press -> pressed = event.button
                PointerEventType.Release -> {
                    val inside = event.changes.firstOrNull()?.position?.let { it.x >= 0 && it.y >= 0 && it.x <= size.width && it.y <= size.height } != false
                    if (inside && pressed == event.button) when (event.button) {
                        PointerButton.Primary -> onPrimary?.invoke()
                        PointerButton.Secondary -> (onSecondary ?: onPrimary)?.invoke()
                        PointerButton.Tertiary -> onMiddle?.invoke()
                        else -> {}
                    }
                    pressed = null
                }
                PointerEventType.Scroll -> {
                    val change = event.changes.firstOrNull()
                    val dy = change?.scrollDelta?.y ?: 0f
                    if (dy != 0f && onScroll != null) {
                        onScroll.invoke(dy)
                        change?.consume() // (its own wheel: not the bar's as well)
                    }
                }
                else -> {}
            }
        }
    }
}

/**
 * The wheel over the bar where nothing has a wheel of its own (the clock, the empty space):
 * what the configuration says for each way (topBar { wheel { } }) — by default the focus goes to
 * the next window that way, a horizontal wheel left and right, the usual one up and down.
 */
internal fun Modifier.wheelMovesFocus(model: BarModel, top: Boolean): Modifier = pointerInput(model, top) {
    var x = 0f
    var y = 0f
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
            if (event.type != PointerEventType.Scroll) continue
            val change = event.changes.firstOrNull() ?: continue
            if (change.isConsumed) continue
            // Added up: a mouse's notch is one step, a touchpad's small moves make one together.
            x += change.scrollDelta.x
            y += change.scrollDelta.y
            val sx = x.toInt()
            val sy = y.toInt()
            if (sx == 0 && sy == 0) continue
            x -= sx
            y -= sy
            val way = when {
                sx > 0 -> "right"
                sx < 0 -> "left"
                sy > 0 -> "down"
                else -> "up"
            }
            @Suppress("UNCHECKED_CAST")
            val action = (if (top) confWheelTop() else confWheelBottom())[way] as? (newm.Layout) -> Unit ?: continue
            log.trace { "The wheel on the bar: $way" }
            runCatching { action(model.wm.forConfigured()) }.onFailure { log.warn("The bar's wheel ($way) failed: $it") }
            change.consume()
        }
    }
}

/** What a module does on a click of each button and on the wheel ([scroll] gets the wheel's lines: down is more). */
internal class Clicks(
    val click: (() -> Unit)? = null,
    val right: (() -> Unit)? = null,
    val middle: (() -> Unit)? = null,
    val scroll: ((Float) -> Unit)? = null,
) {
    /** A slot the configuration changed (topBar { on(name) { } }): the hint does not tell newm's own any more. */
    var changed: Set<String> = emptySet()
}

/**
 * newm's [defaults] for module [name], with what the configuration says instead
 * (topBar { on(name) { middle { ... } } }; "on": { name: { "middle": "..." } }): each of click,
 * middle, right, scroll_up and scroll_down an action, or null for nothing. A slot not given
 * stays newm's (the right button: as a click, unless it has its own).
 */
internal fun BarModel.clicksOf(bar: Bar, name: String, defaults: Clicks): Clicks {
    val conf = bar.clicks[name] as? Map<*, *> ?: return defaults
    val where = "${if (bar.top) "top" else "bottom"}_bar.on.$name"
    fun slot(key: String, default: (() -> Unit)?): (() -> Unit)? =
        if (key !in conf) default else actionOf(conf[key], wm, "$where.$key")?.let { run -> { log.trace { "$where.$key" }; runAction(run, wm, "$where.$key") } }
    // The wheel: a notch at a time (a touchpad's small moves add up), up or down.
    val up = conf["scroll_up"]
    val down = conf["scroll_down"]
    val scroll: ((Float) -> Unit)? = if ("scroll_up" !in conf && "scroll_down" !in conf) defaults.scroll else { dy ->
        val steps = notches("${bar.top}/$name", dy)
        val action = if (steps > 0) down else up
        repeat(Math.abs(steps)) { runAction(action, wm, "$where.${if (steps > 0) "scroll_down" else "scroll_up"}") }
    }
    return Clicks(
        click = slot("click", defaults.click),
        // (Nothing given for the right button: an empty action, not the click's.)
        right = slot("right", defaults.right ?: defaults.click) ?: {},
        middle = slot("middle", defaults.middle),
        scroll = scroll,
    ).also { it.changed = conf.keys.map { k -> k.toString() }.toSet() }
}

/** A part of an island that lights up under the pointer. */
@Composable
internal fun Chip(
    colors: BarColors,
    modifier: Modifier = Modifier,
    onX: (Double) -> Unit = {},
    onPrimary: (() -> Unit)? = null,
    onSecondary: (() -> Unit)? = null,
    onMiddle: (() -> Unit)? = null,
    onScroll: ((Float) -> Unit)? = null,
    onHover: ((Boolean) -> Unit)? = null,
    /** Told when the pointer comes and goes, with the chip's middle (for a hint below it). */
    onHint: ((Boolean, Double) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val bg by animateColorAsState(if (hovered && (onPrimary != null || onScroll != null)) colors.hover else Color.Transparent, newm.NewmAnimations.spec("hover", 120))
    var middle by remember { mutableStateOf(0.0) }
    LaunchedEffect(hovered) {
        onHover?.invoke(hovered)
        onHint?.invoke(hovered, middle)
    }
    val density = LocalDensity.current
    Box(
        modifier
            .fillMaxHeight()
            .padding(vertical = 3.dp)
            .background(bg, ui().shapeSm)
            .hoverable(source)
            .onGloballyPositioned { c -> with(density) { middle = c.boundsInRoot().center.x.toDp().value.toDouble(); onX(middle) } }
            .buttons(onPrimary, onSecondary, onMiddle, onScroll)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** A chip whose buttons and wheel do what [clicks] says. */
@Composable
internal fun Chip(colors: BarColors, clicks: Clicks, onX: (Double) -> Unit = {}, onHint: ((Boolean, Double) -> Unit)? = null, content: @Composable () -> Unit) =
    Chip(colors, onX = onX, onPrimary = clicks.click, onSecondary = clicks.right, onMiddle = clicks.middle, onScroll = clicks.scroll, onHint = onHint, content = content)

/** An island: a rounded, see-through piece of the bar (what is behind it is blurred); in the other looks only a group of modules. */
@Composable
internal fun Island(bar: Bar, colors: BarColors, index: Int, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val shape = RoundedCornerShape(bar.cornerRadius.dp)
    val own = bar.style == "islands"
    Row(
        Modifier
            .fillMaxHeight()
            .then(if (own) Modifier.kitSurface(colors, shape, bar.cornerRadius.dp, ui().elevationLow, colors.island) else Modifier)
            .onGloballyPositioned { c ->
                val b = c.boundsInRoot()
                with(density) { bar.setIsland(index, Rect(b.left.toDp().value.toInt(), b.top.toDp().value.toInt(), b.width.toDp().value.toInt(), b.height.toDp().value.toInt())) }
            }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

/** A hint below a part of the bar ([key] says which), after the pointer stayed a moment; [text] is asked then. */
internal fun BarModel.hint(on: Boolean, bar: Bar, x: Double, key: Any, text: () -> String) {
    val open = popup
    if (!on) {
        if (hintWanted === key) hintWanted = null
        if (open?.kind == PopupKind.TOOLTIP && open.hintKey == key) close()
        return
    }
    hintWanted = key
    if (open != null && open.kind != PopupKind.TOOLTIP) return
    // (A moment later: not for a pointer passing by.)
    wm.caulis.after(bar.hintDelayMs.toLong()) {
        if (hintWanted !== key) return@after
        val current = popup
        if (current != null && current.kind != PopupKind.TOOLTIP) return@after
        val words = tr(text().trim())
        if (words.isEmpty()) return@after
        val hint = Popup(PopupKind.TOOLTIP, bar, x).also {
            it.text = words.take(300)
            it.hintKey = key
        }
        popup = hint
        showPopup(hint)
    }
}

// The network's hint: what it is connected to, and the address it has (English: the hint translates it line by line).
internal fun networkHint(model: BarModel): String {
    val n = model.status.network
    val ip = model.status.address?.let { "\nAddress ${verbatim(it)}" } ?: ""
    return when {
        model.network.wired -> "Wired connection$ip"
        n.kind == Network.Kind.WIFI -> "Wi-Fi: ${n.name.takeIf { it.isNotEmpty() }?.let(::verbatim) ?: "connected"} · ${verbatim("${n.strength}%")}$ip"
        else -> "Not connected"
    }
}

// The battery's hint, translated here (the percent first, then the words of its popup), kept as it is after.
internal fun batteryHint(b: Battery): String = verbatim("${b.percent}% · " + batteryWords(b))

/**
 * An icon by its name: a Material symbol or an icon newm carries ("wifi", "coffee", "bell"),
 * else one of the icon theme ("firefox", "audio-volume-high") or a picture's file.
 */
@Composable
internal fun NamedIcon(name: String, color: Color, size: androidx.compose.ui.unit.Dp, model: BarModel) {
    if (carriesIcon("material/$name")) return SymbolIcon(name, color, size)
    // (A name newm's icons had before: "plane", "sunset".)
    OLD_ICON_NAMES[name]?.let { return SymbolIcon(it, color, size) }
    var picture by remember(name) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(name) {
        IconTheme.load(name.removePrefix("file://"), TRAY_ICON_PIXELS, null, post = { model.wm.caulis.post { it() } }) { p ->
            if (p == null) log.warn("No icon \"$name\" (newm's own, the icon theme's, or a file)")
            picture = p
        }
    }
    picture?.let { Image(it, null, Modifier.size(size), filterQuality = FilterQuality.High) } ?: Spacer(Modifier.size(size))
}

/** The fonts of the bar: the configured one, else the system's sans-serif. */
internal fun fontFamilyOf(name: String?): FontFamily = configuredFont(name) ?: FontFamily.SansSerif

/**
 * The font called [name] (null: there is none). Each asked for once: a new FontFamily each time
 * looks like another font to Compose, whose every text was laid out anew at each recomposition.
 */
internal fun configuredFont(name: String?): FontFamily? {
    if (name == null) return null
    return fontsByName.getOrPut(name) {
        java.util.Optional.ofNullable(org.jetbrains.skia.FontMgr.default.matchFamilyStyle(name, org.jetbrains.skia.FontStyle.NORMAL)?.let { face -> FontFamily(androidx.compose.ui.text.platform.Typeface(face)) })
    }.orElse(null)
}

private val fontsByName = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<FontFamily>>()

/** Fonts may have been installed meanwhile: each asked for anew (a configuration read again). */
internal fun forgetFonts() = fontsByName.clear()
