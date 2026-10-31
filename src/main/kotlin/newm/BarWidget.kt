package newm

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.caulis.core.Monitor
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import kotlin.math.max
import kotlin.math.min

// newm's native bar on a monitor (its Compose parts: bar/IslandBar.kt).

private val log = Logger("widgets")

// A colour of the configuration, or [fallback] when it is not one.
private fun colorOr(text: String, fallback: String): dev.caulis.render.Color = try {
    color(text)
} catch (_: IllegalArgumentException) {
    log.warn("\"$text\" is not a colour (#RRGGBB or #RRGGBBAA)")
    color(fallback)
}

// --- the native bars ----------------------------------------------------------------------------------

// A setting of newm's own top or bottom bar (panels.top_bar.native.*, panels.bottom_bar.native.*).
private class BarSetting<T>(name: String, default: T) {
    val top = configuredValue("panels.top_bar.native.$name", default)
    val bottom = configuredValue("panels.bottom_bar.native.$name", default)
    operator fun invoke(isTop: Boolean): T = if (isTop) top() else bottom()
}

private val confHeight = BarSetting("height", 32)

private val confFontSize = BarSetting("font_size", 13)

private val confTexts = BarSetting<() -> List<String>>("texts") { emptyList() }

private val confFont = BarSetting<String?>("font", null)

private val confBackground = BarSetting("background", "#000000B3")

private val confForeground = BarSetting("foreground", "#FFFFFF")

private val confBlur = BarSetting("blur", true)

private val confStyle = BarSetting("style", "islands")

private val confMargin = BarSetting("margin", 6)

private val confRadius = BarSetting("corner_radius", 12)

private val confTheme = BarSetting("theme", "auto")

private val confLeft = BarSetting("left", listOf("window"))

private val confCenter = BarSetting("center", listOf("clock"))

private val confRight = BarSetting("right", listOf("tray", "layout", "bluetooth", "network", "volume", "battery", "notifications", "power"))

private val confClock = BarSetting("clock", "HH:mm")

private val confDate = BarSetting("date", "EEE d MMM")

private val confIslandColor = BarSetting<String?>("island_color", null)

private val confTextColor = BarSetting<String?>("text_color", null)

private val confAccentColor = BarSetting<String?>("accent_color", null)

private val confIconSize = BarSetting("icon_size", 16)

private val confShowPercent = BarSetting("show_percent", true)

private val confShowPassive = BarSetting("show_passive", false)

private val confTitleWidth = BarSetting("title_width", 360)

private val confTrayHide = BarSetting("tray_hide", listOf("nm-applet", "blueman"))

private val confMenuButton = BarSetting("menu_button", true)

private val confQuickButton = BarSetting("quick_button", true)

private val confNotificationsButton = BarSetting("notifications_button", true)

// layoutNames = mapOf("us" to "EN"): the keyboard layouts' labels at the bar (by the layout's name, or its code).
private val confLayoutNames = BarSetting<Map<String, Any?>>("layout_names", emptyMap())

/** The layouts' labels the bars were given (the top bar's first): the lock screen shows the same. */
internal fun barLayoutNames(): Map<String, Any?> = confLayoutNames(false) + confLayoutNames(true)

// outputs = listOf("eDP-1"): the monitors with the bar (empty: all).
private val confBarOutputs = BarSetting("outputs", emptyList<String>())

// showOn = "all": on every monitor, or "primary" only (primaryOutput, else the first monitor).
private val confShowOn = BarSetting("show_on", "all")

private val confPrimaryOutput = BarSetting("primary_output", "")

// perOutput = mapOf("HDMI-A-1" to mapOf("left" to listOf("window"))): a monitor's own modules.
private val confPerOutput = BarSetting<Map<String, Any?>>("per_output", emptyMap())

/**
 * Whether the bar shows on [monitor] of [monitors] with showOn = [showOn]: "all" (and
 * anything else) everywhere, "primary" on [primary] only (or the first monitor when it is "").
 */
internal fun barShownOn(showOn: String, primary: String, monitor: String, monitors: List<String>): Boolean =
    when (showOn.trim().lowercase()) {
        "primary" -> monitor == primary.trim().ifEmpty { monitors.firstOrNull() ?: monitor }
        else -> true
    }

/** A monitor's own list [name] ("left", "center", "right") of perOutput, or null. */
internal fun perOutputList(perOutput: Map<String, Any?>, monitor: String, name: String): List<String>? =
    ((perOutput[monitor] as? Map<*, *>)?.get(name) as? List<*>)?.map { it.toString() }

// clockHint: the clock's hint (java.time's pattern).
private val confClockHint = BarSetting("clock_hint", "EEEE, d MMMM yyyy")

// hintDelayMs: how long the pointer stays on a part of the bar before its hint shows.
private val confHintDelay = BarSetting("hint_delay_ms", 800)

// module("name") { }: modules of one's own, by name (their text, icon, what clicks do).
private val confModules = BarSetting<Map<String, Any?>>("modules", emptyMap())

// on("window") { middle { } }: what a click, the middle and right buttons, the wheel do on a module (instead of newm's).
private val confOn = BarSetting<Map<String, Any?>>("on", emptyMap())

// The modules "media", "cpu", "memory", "temperature", "screens", "weather".
private val confMediaWidth = BarSetting("media_width", 220)

private val confSystemEvery = BarSetting("system_every_seconds", 2)

private val confSystemGraph = BarSetting("system_graph", emptyList<String>())

private val confSystemGraphLength = BarSetting("system_graph_length", 30)

private val confSystemGraphWidth = BarSetting("system_graph_width", 44)

private val confMemoryAs = BarSetting("memory_as", "percent")

private val confTemperatureSensor = BarSetting("temperature_sensor", "")

private val confTemperatureWarning = BarSetting("temperature_warning", 80)

private val confSystemMonitor = BarSetting("system_monitor", "auto")

private val confWeatherPlace = BarSetting("weather_place", "")

private val confWeatherEvery = BarSetting("weather_every_minutes", 30)

private val confWeatherUrl = BarSetting("weather_url", "https://wttr.in/%s?format=%c+%t")

// The configuration's label of layout [name] ("us", "de(neo)"), else "us" -> "EN", "ru" -> "RU", "de(neo)" -> "DE".
internal fun layoutLabel(name: String, labels: Map<String, Any?>): String {
    val code = name.substringBefore('(').trim().lowercase()
    (labels[name] ?: labels[code])?.let { return it.toString() }
    return when (code) {
        "us", "gb" -> "EN"
        else -> code.take(2).uppercase()
    }
}

// The configuration wrote the bar's list [name] itself ("left", "right" of the top or bottom bar).
private fun listWritten(top: Boolean, name: String) = Config.lookup("panels.${if (top) "top" else "bottom"}_bar.native.$name") != null

/**
 * The right island's modules: [right] with the quick actions' button before the power button
 * and the notifications' bell before that ([quick], [bell]: added) — also in a list of one's
 * own (the quick actions are where the sound, the brightness, Wi-Fi and the rest are reached:
 * a configuration from before them went without them) — unless placed elsewhere already.
 */
internal fun rightModules(right: List<String>, left: List<String>, center: List<String>, quick: Boolean, bell: Boolean): List<String> {
    val withQuick = if (!quick || "quick" in right || "quick" in left || "quick" in center) right
    else right.indexOf("power").let { at -> if (at < 0) right + "quick" else right.take(at) + "quick" + right.drop(at) }
    return if (!bell || "notifications" in withQuick || "notifications" in left || "notifications" in center) withQuick
    else (withQuick.indexOf("quick").takeIf { it >= 0 } ?: withQuick.indexOf("power")).let { at ->
        if (at < 0) withQuick + "notifications" else withQuick.take(at) + "notifications" + withQuick.drop(at)
    }
}

/** The bar's looks (topBar { style }): newm's islands, one strip along the edge, one floating bar, texts alone, a thin strip as macOS's, or the original newm's. */
internal val BAR_STYLES = listOf("islands", "solid", "floating", "minimal", "macos", "classic")

// The look of the top ([top]) or bottom bar ("macos-like" is "macos"; unknown: islands).
internal fun barStyleOf(top: Boolean): String = when (val s = confStyle(top).trim().lowercase()) {
    "macos-like", "mac" -> "macos"
    in BAR_STYLES -> s
    else -> "islands"
}

// The looks along the edge: no gap to it, no corners (unless written).
private fun flush(style: String) = style == "solid" || style == "macos"

/** The bar's height: as written, else 32 (macos: 28). */
internal fun barHeightOf(top: Boolean): Int =
    (if (barStyleOf(top) == "macos" && !listWritten(top, "height")) 28 else confHeight(top)).coerceAtLeast(12)

/** The gap between the bar and the screen's edges: none for classic, solid and macos (unless written). */
internal fun barMarginOf(top: Boolean): Int = barStyleOf(top).let { style ->
    when {
        style == "classic" -> 0
        flush(style) && !listWritten(top, "margin") -> 0
        else -> confMargin(top)
    }.coerceAtLeast(0)
}

/** The room newm's own bar keeps at the top ([top]) or bottom: its height, and the gaps around it. */
internal fun nativeBarRoom(top: Boolean): Int = barHeightOf(top) + 2 * barMarginOf(top)

/**
 * newm's own bar at the top or bottom of an output, sliding in and out with the workspace
 * (gone in fullscreen, there in the overview). Two looks: "islands" (newm's: the wall, the
 * window, the clock, the tray and the computer's state, see newm.bar) and "classic" (the
 * original newm's: texts spread over a strip).
 */
class Bar(private val wm: Shell, val monitor: Monitor, val top: Boolean) : Animatable {
    // (The wall its monitor shows now.)
    private val workspace get() = wm.workspaces.firstOrNull { monitor in it.outputs } ?: wm.workspaces[0]

    /** The height of the bar (an island's, in the islands look). */
    val height: Int get() = barHeightOf(top)
    val fontSize: Int get() = confFontSize(top)
    val font: String? get() = confFont(top)
    val fontFamily: FontFamily get() = newm.bar.fontFamilyOf(font)
    val background: dev.caulis.render.Color get() = colorOr(confBackground(top), "#000000B3")
    val foreground: dev.caulis.render.Color get() = colorOr(confForeground(top), "#FFFFFF")

    /** What is behind it is blurred. */
    val blur: Boolean get() = confBlur(top)

    /** "islands" (newm's) or "classic" (the original newm's). */
    val islands: Boolean get() = style != "classic"

    /** Its look: "islands", "solid", "floating", "minimal", "macos" or "classic" (topBar { style }). */
    val style: String get() = barStyleOf(top)

    /** The gap between the islands and the screen's edges. */
    val margin: Int get() = barMarginOf(top)
    val cornerRadius: Int get() = if (flush(style) && !listWritten(top, "corner_radius")) 0 else confRadius(top)

    /** "auto" (the colour scheme of programs), "light" or "dark". */
    val theme: String get() = confTheme(top)
    val islandColor: String? get() = confIslandColor(top)
    val textColor: String? get() = confTextColor(top)
    val accentColor: String? get() = confAccentColor(top)

    /**
     * The modules of each island ("wall", "window", "clock", "tray", "network", "volume", "battery", "notifications", "power", "texts").
     * The menu's button is added to newm's own left list only (a left list the configuration
     * writes is shown as written). The quick actions' and notifications' buttons are always
     * there — also in a right list of one's own written before they existed — unless placed
     * elsewhere or turned off (topBar { quickButton = false; notificationsButton = false }).
     */
    val left: List<String> get() = withPlugins("left", perOutputList(confPerOutput(top), monitor.name, "left") ?: confLeft(top).let { left ->
        // The menu's button (three lines) first, unless it is placed elsewhere or turned off.
        if (confMenuButton(top) && !listWritten(top, "left") && "menu" !in left && "menu" !in confCenter(top) && "menu" !in confRight(top)) listOf("menu") + left else left
    })

    // [list] with the modules plugins put here (those the configuration places itself stay where it says).
    private fun withPlugins(where: String, list: List<String>): List<String> {
        val added = newm.plugins.PluginRegistry.barModules
        if (added.isEmpty()) return list
        val placed = confLeft(top) + confCenter(top) + confRight(top)
        return added.entries.filter { it.value.where == where && it.key !in placed }.map { it.key }.let { names -> if (where == "right") names + list else list + names }
    }
    // (macos: the clock at the right end and nothing in the middle, unless the middle is written.)
    private val macosClock: Boolean get() = style == "macos" && !listWritten(top, "center")
    val center: List<String> get() = withPlugins("center", perOutputList(confPerOutput(top), monitor.name, "center") ?: if (macosClock) emptyList() else confCenter(top))
    val right: List<String> get() = rightModules(perOutputList(confPerOutput(top), monitor.name, "right") ?: confRight(top), left, center, confQuickButton(top), confNotificationsButton(top)).let { r ->
        withPlugins("right", if (macosClock && confCenter(top).any { it == "clock" } && "clock" !in r && "clock" !in left) r + "clock" else r)
    }
    val clockPattern: String get() = confClock(top)
    val datePattern: String get() = confDate(top)
    val iconSize: Int get() = confIconSize(top)
    val showPercent: Boolean get() = confShowPercent(top)
    val showPassive: Boolean get() = confShowPassive(top)
    val titleWidth: Int get() = confTitleWidth(top)

    /** The clock's hint (java.time's pattern), and how long the pointer stays before a hint shows (ms). */
    val clockHint: String get() = confClockHint(top)
    val hintDelayMs: Int get() = confHintDelay(top).coerceAtLeast(0)

    /** Modules of the configuration's own, by name: {text | command, every_seconds, icon, on_click, ...}. */
    val modules: Map<String, Any?> get() = newm.plugins.withPluginModules(confModules(top))

    /** What clicks and the wheel do on a module instead of newm's (module name -> click, middle, right, scroll_up, scroll_down). */
    val clicks: Map<String, Any?> get() = confOn(top)

    /** The media module's title at its widest (dp). */
    val mediaWidth: Int get() = confMediaWidth(top).coerceIn(60, 800)

    /** How often the processor, memory and temperature are read (seconds). */
    val systemEverySeconds: Int get() = confSystemEvery(top).coerceIn(1, 60)

    /** The memory as "percent" or "used" (GB). */
    val memoryAs: String get() = confMemoryAs(top)

    /** The temperature's sensor ("k10temp", "coretemp"; "": the first known), and from how many °C it is shown as a warning. */
    val temperatureSensor: String get() = confTemperatureSensor(top)
    val temperatureWarning: Int get() = confTemperatureWarning(top)

    /** What a click on the processor, memory or temperature starts ("auto": btop in the terminal, else GNOME's system monitor; "": nothing). */
    val systemMonitor: String get() = confSystemMonitor(top)

    /** The weather (only with the module "weather" placed): the place ("" lets the service guess it), how often (minutes), the address asked (%s: the place). */
    val weatherPlace: String get() = confWeatherPlace(top)
    val weatherEveryMinutes: Int get() = confWeatherEvery(top).coerceIn(5, 24 * 60)
    val weatherUrl: String get() = confWeatherUrl(top)

    /** All its modules (left, center and right). */
    val allModules: List<String> get() = left + center + right

    /** The modules with a small graph beside their number ("cpu", "memory"), of how many readings, how wide. */
    val systemGraph: List<String> get() = confSystemGraph(top)
    val systemGraphLength: Int get() = confSystemGraphLength(top).coerceIn(4, 240)
    val systemGraphWidth: Int get() = confSystemGraphWidth(top).coerceIn(12, 240)

    /** This monitor has the bar (topBar { outputs }: empty is all). */
    val shownHere: Boolean get() = confBarOutputs(top).let { it.isEmpty() || monitor.name in it } &&
        barShownOn(confShowOn(top), confPrimaryOutput(top), monitor.name, wm.caulis.desktop.monitors.map { it.name })

    /** Tray icons not shown, by their name or title (those the bar shows itself: nm-applet's Wi-Fi, blueman's Bluetooth). */
    val trayHide: List<String> get() = confTrayHide(top)

    /** The room it keeps at the edge: windows stay out of it. */
    val room: Int get() = height + 2 * margin

    /** The screen's corners' radius (the classic bar is rounded there too). */
    val screenCornerRadius: Int get() = confScreenCornerRadius()

    /** Its left edge on the desktop (for popups below a part of it). */
    val originX: Double get() = monitor.area.x.toDouble()

    /** The texts of the configuration (texts { ... }), asked for every second. */
    var texts by mutableStateOf(listOf<String>())
        private set

    /** The wall, small, and the focused window (the islands look). */
    var wall by mutableStateOf(newm.bar.WallMap.EMPTY)

    /** The walls' numbers, as the bar's "wall" module shows them. */
    var wallChips by mutableStateOf(emptyList<WallChip>())
        private set
    var focused by mutableStateOf(newm.bar.Focused("", ""))
        private set

    /** The keyboard layout in use ("EN", "RU"), empty while there is only one. */
    var keyboardLayout by mutableStateOf("")
        private set

    /** Its workspace's screens (screens { }): how many there are, and the one in view (0-based; 0 to -1 without screens). */
    var screens by mutableStateOf(0 to -1)
        private set

    // The islands where they are (relative to the bar): blurred behind.
    private val islandRects = arrayOfNulls<Rect>(3)

    internal fun setIsland(index: Int, rect: Rect) {
        islandRects[index] = rect
    }

    /** The parts of the screen behind it to blur, with their corners' radius. */
    fun blurAreas(): List<Pair<Rect, Float>> {
        val place = place() ?: return emptyList()
        return when (style) {
            "classic", "solid", "macos" -> listOf(place to 0f)
            // One bar inside the gaps.
            "floating" -> listOf(Rect(place.x + margin, place.y + (if (top) margin else 0), place.width - 2 * margin, height) to cornerRadius.toFloat())
            // Texts alone: nothing behind them.
            "minimal" -> emptyList()
            else -> islandRects.filterNotNull().map { r -> Rect(place.x + r.x, place.y + r.y, r.width, r.height) to cornerRadius.toFloat() }
        }
    }

    private val animation = object : Animate<WidgetDown>() {
        fun at(default: WidgetDown) = process(default)
        fun start(from: WidgetDown, to: WidgetDown, dt: Double, curve: dev.caulis.core.Curve) = startAnimation(WidgetDownInterpolation(from, to, workspace.preventAnim), dt, curve)
        override fun animDamage() = wm.damage()
    }

    fun reducer(state: LayoutState): WidgetDown {
        val wsState = state.workspaceState(workspace)
        val a = monitor.area
        val h = room.toDouble()
        val box = if (top) {
            Box(a.x.toDouble(), a.y + wsState.topBarDy * h - h, a.width.toDouble(), h)
        } else {
            Box(a.x.toDouble(), a.y + a.height - wsState.bottomBarDy * h, a.width.toDouble(), h)
        }
        return WidgetDown(1000.0, box)
    }

    override fun animate(oldState: LayoutState, newState: LayoutState, dt: Double, curve: dev.caulis.core.Curve) = animation.start(reducer(oldState), reducer(newState), dt, curve)

    override fun flushAnimation() = animation.flushAnimationOwn()

    val animating: Boolean get() = animation.animating

    /** Its monitor shows another wall now (a fullscreen one, without bars, or the other way round): it glides from [before]. */
    internal fun slideFrom(before: WidgetDown, seconds: Double, curve: dev.caulis.core.Curve) {
        val to = reducer(wm.state)
        if (to != before) animation.start(before, to, seconds, curve)
    }

    /** Where it is this frame (null: out of sight). */
    fun place(): Rect? {
        // (Never over the lock screen: what windows are open, the tray, the network are nobody's business there.)
        if (!shownHere || wm.lockShown()) return null
        val b = animation.at(reducer(wm.state)).box
        val rect = Rect(Math.round(b.x).toInt(), Math.round(b.y).toInt(), Math.round(b.w).toInt(), Math.round(b.h).toInt())
        return rect.intersect(monitor.area)?.takeIf { it.height > 0 }?.let { rect }
    }

    fun refresh() {
        texts = try {
            confTexts(top)()
        } catch (e: Exception) {
            log.warn("The bar's texts failed: $e")
            texts
        }
    }

    /** The wall and the focused window as they are now (set only when they changed). */
    fun look() {
        val wsState = wm.state.workspaceState(workspace)
        val focusedView = wm.findFocusedView()
        val tiles = ArrayList<Triple<Double, Double, Pair<Double, Double>>>()
        val focusedFlags = ArrayList<Boolean>()
        for ((handle, s) in wsState.viewStates) {
            if (!s.isTiled || s.w <= 0.0 || s.h <= 0.0) continue
            tiles += Triple(s.i, s.j, s.w to s.h)
            focusedFlags += focusedView?.handle == handle
        }
        val view = (wsState.stateBeforeOverview?.let { it.i to it.j } ?: (wsState.i to wsState.j)) to (wsState.stateBeforeOverview?.size ?: wsState.size)
        val minI = (tiles.map { it.first } + view.first.first).min()
        val minJ = (tiles.map { it.second } + view.first.second).min()
        val maxI = (tiles.map { it.first + it.third.first } + (view.first.first + view.second)).max()
        val maxJ = (tiles.map { it.second + it.third.second } + (view.first.second + view.second)).max()
        val map = newm.bar.WallMap(
            tiles = tiles.mapIndexed { k, t -> newm.bar.WallMap.Tile((t.first - minI).toFloat(), (t.second - minJ).toFloat(), t.third.first.toFloat(), t.third.second.toFloat(), focusedFlags[k]) },
            view = newm.bar.WallMap.Tile((view.first.first - minI).toFloat(), (view.first.second - minJ).toFloat(), view.second.toFloat(), view.second.toFloat()),
            width = (maxI - minI).toFloat().coerceAtLeast(1f),
            height = (maxJ - minJ).toFloat().coerceAtLeast(1f),
            aspect = workspace.width.toFloat() / workspace.height.coerceAtLeast(1),
        )
        if (map != wall) wall = map
        wm.wallChips(monitor).let { if (it != wallChips) wallChips = it }
        val f = focusedView?.let { newm.bar.Focused(it.title, it.appId) } ?: newm.bar.Focused("", "")
        if (f != focused) focused = f
        val names = wm.caulis.keyboardLayoutNames
        val k = if (names.size > 1) names.getOrNull(wm.caulis.keyboardLayoutNow)?.let { layoutLabel(it, confLayoutNames(top)) }.orEmpty() else ""
        if (k != keyboardLayout) keyboardLayout = k
        // (Read without placing the windows not yet on a screen: that is the layout's to do.)
        val s = if (!Screens.on()) 0 to -1 else {
            // (In reading order; the screen in view counts even with nothing on it yet.)
            val now = Screens.cellAt(wsState.i + .5, wsState.j + .5)
            val cells = (wsState.viewStates.values.filter { it.isTiled && it.swallowed == null }.mapNotNull { it.screen } + now).distinct().sortedWith(Screens.READING)
            cells.size to cells.indexOf(now)
        }
        if (s != screens) screens = s
    }
}

/** A bar's look: the texts spread evenly, white on a dark strip (Compose). */
@androidx.compose.runtime.Composable
fun BarContent(bar: Bar) {
    val bg = bar.background
    val fg = bar.foreground
    val family = bar.font?.let { name ->
        org.jetbrains.skia.FontMgr.default.matchFamilyStyle(name, org.jetbrains.skia.FontStyle.NORMAL)?.let { FontFamily(androidx.compose.ui.text.platform.Typeface(it)) }
    } ?: FontFamily.Monospace
    // (Rounded where the screen's corners are: they show through.)
    val r = bar.screenCornerRadius.dp
    val shape = if (bar.top) androidx.compose.foundation.shape.RoundedCornerShape(topStart = r, topEnd = r) else androidx.compose.foundation.shape.RoundedCornerShape(bottomStart = r, bottomEnd = r)
    Row(
        Modifier.fillMaxSize().background(Color(bg.red, bg.green, bg.blue, bg.alpha), shape),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (t in bar.texts.filter { it.isNotEmpty() }) BasicText(t, style = TextStyle(color = Color(fg.red, fg.green, fg.blue, fg.alpha), fontSize = bar.fontSize.sp, fontFamily = family))
    }
}
