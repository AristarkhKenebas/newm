package newm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.caulis.compose.ComposeWidget
import dev.caulis.compose.SceneSize
import dev.caulis.core.DrawingLevel
import dev.caulis.core.Monitor
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import newm.bar.Fade

private val log = Logger("dock")

internal val confDockEnabled = configuredValue("dock.enabled", false)
private val confPosition = configuredValue("dock.position", "bottom")
private val confIconSize = configuredValue("dock.icon_size", 48)
private val confMagnification = configuredValue("dock.magnification", 1.5)
private val confRange = configuredValue("dock.magnify_range", 2.5)
private val confSpacing = configuredValue("dock.spacing", 6)
private val confPadding = configuredValue("dock.padding", 7)
private val confMargin = configuredValue("dock.margin", 6)
internal val confDockRadius = configuredValue("dock.corner_radius", 18)
private val confPinned = configuredValue<List<Any?>>("dock.pinned", emptyList())
private val confShowRunning = configuredValue("dock.show_running", true)
private val confScope = configuredValue("dock.scope", "all")
internal val confDockIndicator = configuredValue("dock.indicator", "dot")
private val confBounce = configuredValue("dock.bounce", true)
private val confBounceSeconds = configuredValue("dock.bounce_seconds", 5)
internal val confBounceHeight = configuredValue("dock.bounce_height", 14)
private val confAutoHide = configuredValue("dock.auto_hide", false)
private val confHideDelay = configuredValue("dock.hide_delay_ms", 500)
private val confEdge = configuredValue("dock.edge", 2)
private val confKeepRoom = configuredValue("dock.keep_room", true)
private val confOutputs = configuredValue("dock.outputs", emptyList<String>())
private val confShowOn = configuredValue("dock.show_on", "all")
private val confPrimary = configuredValue("dock.primary_output", "")
internal val confDockLabels = configuredValue("dock.labels", true)
internal val confDockTheme = configuredValue("dock.theme", "auto")
internal val confDockShelf = configuredValue("dock.shelf_color", "")
internal val confDockText = configuredValue("dock.text_color", "")
internal val confDockAccent = configuredValue("dock.accent_color", "")
private val confClick = configuredValue("dock.click", "focus-or-launch")
private val confMiddle = configuredValue("dock.middle_click", "new-window")
private val confRight = configuredValue("dock.right_click", "menu")

/** Something on the Dock from outside (a plugin): a name, an icon, what a click does. */
class DockItem(val name: String, val icon: String? = null, val action: (Layout) -> Unit)

/** What plugins put on the Dock, after the pinned programs. */
object DockItems {
    private val added = ArrayList<DockItem>()

    /** Adds [item] until the handle is closed. */
    fun add(item: DockItem): AutoCloseable {
        added += item
        return AutoCloseable { added -= item }
    }

    internal fun added(): List<DockItem> = added.toList()
}

/** One icon of the Dock: a program (pinned, running, or both), or something to do ([action]). */
internal data class DockEntry(
    val key: String,
    /** Its words as written; "": the program's own name. */
    val name: String,
    /** The icon as written; null: the program's own, by [appId]. */
    val icon: String?,
    val appId: String,
    val command: String?,
    val action: Any?,
    val pinned: Boolean,
    val windows: List<View>,
    val focused: Boolean,
)

/**
 * The Dock (dock { }): a shelf of programs at an edge of the screen, in Compose, on each monitor
 * it is on. Nothing of it exists until it is on. It works only when something happens: what it
 * shows is looked at when the bars look (a window came or went, the focus moved), growing,
 * bouncing and hiding draw only while they go on.
 *
 * Its picture stays where it is, big enough for the icons grown (the frame of a scene that grows
 * would jump); which part takes the pointer follows what is shown ([takesPointer]), so a click
 * beside the icons goes to the window below.
 */
class Dock(internal val wm: Shell, private val allViews: () -> List<View>, private val wallShown: (View) -> Boolean) {
    private var widget: ComposeWidget? = null
    private var added: AutoCloseable? = null
    internal val menu = DockMenu(this)

    internal var entries by mutableStateOf(emptyList<DockEntry>())
        private set

    // The programs starting: their key to how many windows they had then.
    internal val bouncing = mutableStateMapOf<String, Int>()

    /** The pointer along the shelf (units from the row's middle), on which monitor, and how far the icons have grown. */
    internal var pointerAt by mutableFloatStateOf(0f)
    internal var hoverOn by mutableStateOf<String?>(null)
    internal var grown by mutableFloatStateOf(0f)

    /** The icon under the pointer (-1: none), for its name. */
    internal var underPointer by mutableIntStateOf(-1)

    // Where the shelf is now, in its picture (units along the edge from the middle, and across from the edge): set as it is laid out.
    internal var shelfLength = 0f

    private val fade = Fade("dock", inMillis = 180, outMillis = 220)
    private var hideTimer: AutoCloseable? = null

    internal val horizontal: Boolean get() = position != "left" && position != "right"
    internal val position: String get() = confPosition().trim().lowercase()
    internal val iconSize: Float get() = confIconSize().coerceIn(16, 256).toFloat()
    internal val spacing: Float get() = confSpacing().coerceIn(0, 64).toFloat()
    internal val padding: Float get() = confPadding().coerceIn(0, 64).toFloat()
    internal val margin: Float get() = confMargin().coerceIn(0, 128).toFloat()
    internal val magnification: Float get() = confMagnification().toFloat().coerceIn(1f, 3f)
    internal val range: Float get() = confRange().toFloat().coerceIn(0.5f, 8f)
    private val autoHide: Boolean get() = confAutoHide()

    /** Its monitors: all, or as outputs and showOn say. */
    private fun shownOn(m: Monitor): Boolean =
        confOutputs().let { it.isEmpty() || m.name in it } && barShownOn(confShowOn(), confPrimary(), m.name, wm.caulis.desktop.monitors.map { it.name })

    // The icons' size on [m]: as written, smaller if they would not fit.
    internal fun baseOn(m: Monitor): Float = DockGeometry.fitted(iconSize, entries.size, spacing, padding, lengthOf(m) - 2 * DockGeometry.SHADOW)
    private fun lengthOf(m: Monitor) = (if (horizontal) m.area.width else m.area.height).toFloat()

    /** Across the edge, the shelf itself. */
    internal fun shelfThickness(base: Float = iconSize) = base + 2 * padding

    /**
     * The room windows leave on [ws]: which edge and how much; null: none (it is off, hides itself, or floats).
     * (No window is told to move for an auto-hiding one: it comes over them.)
     */
    internal fun roomOn(ws: Workspace): Pair<String, Double>? {
        if (!confKeepRoom() || autoHide) return null
        val m = ws.outputs.firstOrNull() ?: return null
        if (!shownOn(m)) return null
        return position.let { if (it == "left" || it == "right") it else "bottom" } to (margin + shelfThickness()).toDouble()
    }

    // --- on and off

    /** The settings changed (or newm started): made, closed, or as it is. */
    fun apply() {
        if (!confDockEnabled()) return close()
        if (widget == null) open()
        if (autoHide) { if (hoverOn == null) scheduleHide() } else show()
        refresh()
        widget?.let { wm.caulis.desktop.requestRedraw() }
    }

    private fun open() {
        log.info { "The Dock opens at the $position" }
        fade.show()
        val w = ComposeWidget(
            wm.caulis.desktop, { task -> wm.caulis.post { task.run() } },
            place = ::place,
            // (Above the windows, below the launcher, the menus and the lock screen.)
            level = DrawingLevel.ABOVE_WINDOWS,
            sceneSize = { m -> sceneOf(m) },
            appearance = { _ -> look() },
            moving = { fade.moving },
        ) { m -> DockContent(this, m) }
        w.pointerShape = ::takesPointer
        widget = w
        added = wm.caulis.addWidget(w)
    }

    /** Nothing of it left. */
    fun close() {
        if (widget == null) return
        log.info { "The Dock closes" }
        menu.close()
        hideTimer?.close()
        hideTimer = null
        added?.close()
        added = null
        widget = null
        hoverOn = null
        grown = 0f
        bouncing.clear()
    }

    // --- where it is

    /** Its picture's place on [m] now (for what opens beside it). */
    internal fun sceneRectOn(m: Monitor): Rect? = place(m)

    // Thick enough for an icon grown, its name, a bounce; as long as the icons want (in steps).
    private fun sceneOf(m: Monitor): SceneSize {
        val length = DockGeometry.sceneLength(entries.size, iconSize, spacing, padding, magnification, range, lengthOf(m).toInt())
        val across = thickness()
        return if (horizontal) SceneSize(length, across) else SceneSize(across, length)
    }

    private fun thickness(): Int {
        val grownBy = iconSize * (magnification - 1f)
        val above = maxOf(grownBy, if (confBounce()) confBounceHeight().toFloat() else 0f)
        val label = if (!confDockLabels()) 0f else if (horizontal) 30f else 170f
        return (margin + shelfThickness() + above + label + DockGeometry.SHADOW).toInt()
    }

    // (Not over the lock screen, not over a fullscreen window: its monitor's alone is gone.)
    private fun place(m: Monitor): Rect? {
        if (!shownOn(m) || wm.lockShown() || entries.isEmpty()) return null
        val ws = wm.workspaces.firstOrNull { m in it.outputs } ?: return null
        if (wm.state.workspaceState(ws).isFullscreen()) return null
        val size = sceneOf(m)
        val a = m.area
        val topRoom = if (confNativeTopBarEnabled()) nativeBarRoom(top = true) else 0
        val bottomRoom = if (confNativeBottomBarEnabled()) nativeBarRoom(top = false) else 0
        return when (position) {
            "left" -> Rect(a.x, a.y + topRoom + (a.height - topRoom - bottomRoom - size.height) / 2, size.width, size.height)
            "right" -> Rect(a.right - size.width, a.y + topRoom + (a.height - topRoom - bottomRoom - size.height) / 2, size.width, size.height)
            else -> Rect(a.x + (a.width - size.width) / 2, a.bottom - bottomRoom - size.height, size.width, size.height)
        }
    }

    // Coming and going by the clock, drawn by the compositor: the picture is not made anew for it.
    private fun look(): dev.caulis.compose.WidgetLook {
        val away = (shelfThickness() + margin)
        val rise = if (position == "left") -away else away
        val l = fade.appearance(rise = rise, smallest = 1f)
        return if (horizontal || l === dev.caulis.compose.WidgetLook.SHOWN) l else dev.caulis.compose.WidgetLook(alpha = l.alpha, dx = l.dy)
    }

    /** What the pointer at [x], [y] of its picture is on: the shelf, the icon grown over it. */
    internal fun takesPointer(m: Monitor, x: Double, y: Double): Boolean {
        val size = sceneOf(m)
        val fromEdge = when (position) {
            "left" -> x
            "right" -> size.width - x
            else -> size.height - y
        }
        // Hidden: only the screen's edge, which brings it back.
        if (!fade.visible || isAway) {
            if (fromEdge < confEdge().coerceAtLeast(1)) wm.caulis.post { show() }
            return false
        }
        val along = (if (horizontal) x - size.width / 2.0 else y - size.height / 2.0).toFloat()
        if (along < -shelfLength / 2 || along > shelfLength / 2) return false
        val base = iconSize
        return fromEdge < margin + shelfThickness() + base * (magnification - 1f) * grown
    }

    // --- the pointer

    private var isAway = false

    private fun show() {
        hideTimer?.close()
        hideTimer = null
        isAway = false
        fade.show()
        wm.caulis.desktop.requestRedraw()
    }

    private fun scheduleHide() {
        hideTimer?.close()
        hideTimer = wm.caulis.after(confHideDelay().coerceIn(0, 60_000).toLong()) {
            hideTimer = null
            // (Not while the pointer is on it, its menu is open, or a program is starting on it.)
            if (autoHide && hoverOn == null && !menu.shown && bouncing.isEmpty()) {
                log.trace { "The Dock goes out of sight" }
                isAway = true
                fade.hide()
                wm.caulis.desktop.requestRedraw()
            }
        }
    }

    internal fun pointerMoved(monitor: String, at: Float, sizes: FloatArray) {
        if (hoverOn != monitor) hoverOn = monitor
        if (pointerAt != at) pointerAt = at
        val i = DockGeometry.indexAt(sizes, spacing, at)
        if (i != underPointer) underPointer = i
        hideTimer?.close()
        hideTimer = null
    }

    internal fun pointerLeft() {
        hoverOn = null
        underPointer = -1
        if (autoHide) scheduleHide()
    }

    // --- what it shows

    /** Looks at the windows now (set only when something changed). */
    fun refresh() {
        if (widget == null) return
        val views = allViews().filter { !it.isPanel() && it.appId.isNotEmpty() && (confScope() != "wall" || wallShown(it)) }
        val focused = wm.findFocusedView()
        val out = ArrayList<DockEntry>()
        val left = views.toMutableList()
        for (spec in confPinned()) {
            val s = pinOf(spec) ?: continue
            val app = s.appId
            val mine = if (app.isEmpty()) emptyList() else left.filter { DockGeometry.sameProgram(app, it.appId) }
            left -= mine.toSet()
            out += s.copy(windows = mine, focused = focused in mine)
        }
        for (item in DockItems.added()) out += DockEntry("item:${item.name}", item.name, item.icon, "", null, item.action, true, emptyList(), false)
        if (confShowRunning()) for ((app, mine) in left.groupBy { it.appId.lowercase() }) {
            out += DockEntry(app, "", null, mine[0].appId, null, null, false, mine, focused in mine)
        }
        if (out != entries) {
            log.trace { "The Dock shows ${out.size} programs" }
            entries = out
            out.forEach { if (it.appId.isNotEmpty()) AppNames.ask(it.appId, wm) }
        }
        // A window of a starting program came: it stops.
        for ((key, had) in bouncing.toMap()) if ((out.firstOrNull { it.key == key }?.windows?.size ?: 0) > had) bouncing.remove(key)
    }

    // A line of dock { pinned }: a name, or a table.
    private fun pinOf(spec: Any?): DockEntry? = when (spec) {
        is String -> if (spec.isBlank()) null else DockEntry(spec.lowercase(), "", null, spec, null, null, true, emptyList(), false)
        is Map<*, *> -> {
            val app = spec["app"]?.toString().orEmpty()
            val name = spec["name"]?.toString().orEmpty()
            if (app.isEmpty() && name.isEmpty()) null.also { log.warn("dock.pinned: a line without app or name is left out") }
            else DockEntry(app.lowercase().ifEmpty { "item:$name" }, name, spec["icon"]?.toString(), app, spec["command"]?.toString(), spec["action"], true, emptyList(), false)
        }
        else -> null.also { log.warn("dock.pinned: \"$spec\" is neither a name nor a table: left out") }
    }

    /** The name it shows for [entry]. */
    internal fun nameOf(entry: DockEntry): String = entry.name.ifEmpty { AppNames.nameOf(entry.appId) }

    // --- what the buttons do

    internal fun click(entry: DockEntry) = run(confClick(), entry)
    internal fun middleClick(entry: DockEntry) = run(confMiddle(), entry)
    internal fun rightClick(entry: DockEntry, at: Rect?) = run(confRight(), entry, at)

    private fun run(what: String, entry: DockEntry, at: Rect? = null) {
        log.trace { "Dock: $what on ${entry.key}" }
        when (what.trim().lowercase()) {
            "focus-or-launch" -> focusOrLaunch(entry)
            "new-window" -> launch(entry)
            "close" -> entry.windows.forEach(View::close)
            "menu" -> if (at != null) menu.open(entry, at) else log.warn("dock: a menu only opens with the right button")
            "none", "" -> {}
            else -> log.warn("dock: there is no \"$what\" (there are: focus-or-launch, new-window, close, menu, none)")
        }
    }

    /** Its window (the next one when one of them has the focus), or it starts. */
    internal fun focusOrLaunch(entry: DockEntry) {
        if (entry.action != null) return newm.bar.runAction(entry.action, wm, "dock ${entry.key}")
        val windows = entry.windows
        if (windows.isEmpty()) return launch(entry)
        val now = windows.indexOfFirst { it.isFocused() }
        wm.focusView(windows[(now + 1) % windows.size])
    }

    /** Starts it (once more), the icon bouncing until its window comes. */
    internal fun launch(entry: DockEntry) {
        if (entry.action != null) return newm.bar.runAction(entry.action, wm, "dock ${entry.key}")
        AppNames.commandOf(entry.command, entry.appId, wm) { command ->
            log.info { "The Dock starts ${entry.key}" }
            wm.launchApp(command)
            if (confBounce()) bounce(entry)
        }
    }

    private fun bounce(entry: DockEntry) {
        val key = entry.key
        bouncing[key] = entry.windows.size
        wm.caulis.after(confBounceSeconds().coerceIn(1, 60) * 1000L) {
            bouncing.remove(key)
            if (autoHide && hoverOn == null) scheduleHide()
        }
    }
}
