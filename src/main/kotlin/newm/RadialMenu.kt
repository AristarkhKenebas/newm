package newm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.caulis.compose.ComposeHandle
import dev.caulis.compose.compose
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import newm.bar.Fade
import newm.bar.Glyph
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private val log = Logger("mouse")

// radial { }: see RadialSection.
private val confItems = configuredValue<List<Map<String, Any?>>>("radial.items", emptyList())
private val confApps = configuredValue<Map<String, Any?>>("radial.apps", emptyMap())
private val confDeadZone = configuredValue("radial.dead_zone", 24.0)
private val confRadius = configuredValue("radial.radius", 130.0)
private val confShowDelay = configuredValue("radial.show_delay_ms", 90L)
private val confStayOpen = configuredValue("radial.stay_open", true)
private val confKeepSeconds = configuredValue("radial.keep_seconds", 60)

/** One thing in the radial menu: its words (translated when shown), its picture and what it does. */
class RadialItem(val label: String, val icon: Glyph? = null, val action: Layout.() -> Unit)

/**
 * What can be added to the radial menu from outside the configuration, plain as it is: a plugin
 * calls [add] and closes what it gets back when it goes away. Its items come after the configuration's.
 */
object RadialItems {
    private val added = ArrayList<RadialItem>()

    /** A menu has room for this many; what is beyond is left out, and said in the log. */
    const val MOST = 8

    fun add(item: RadialItem): AutoCloseable {
        added += item
        return AutoCloseable { added -= item }
    }

    internal fun added(): List<RadialItem> =
        added + newm.plugins.PluginRegistry.radial.map { RadialItem(it.label, it.icon, it.action) }
}

/** Which sector a direction falls in: the first straight up, then clockwise. */
internal object RadialGeometry {
    /** The item at the way ([dx], [dy]) of [count] items, or -1 within [deadZone] (or with none). */
    fun sectorAt(dx: Double, dy: Double, count: Int, deadZone: Double): Int {
        if (count <= 0 || hypot(dx, dy) < deadZone) return -1
        // (Clockwise from straight up, as a clock's hand.)
        val turn = (atan2(dx, -dy) / (2 * Math.PI) + 1.0) % 1.0
        return ((turn * count + 0.5).toInt()) % count
    }

    /** The way to the middle of [index] of [count] items, at [length]. */
    fun wayTo(index: Int, count: Int, length: Double): Pair<Double, Double> {
        val a = 2 * Math.PI * index / max(1, count)
        return Math.sin(a) * length to -Math.cos(a) * length
    }

    /** Where the middle goes so a circle of [reach] stays within [area] (as near [x], [y] as it can). */
    fun middle(x: Double, y: Double, reach: Double, area: Rect): Pair<Double, Double> {
        val nx = if (area.width <= 2 * reach) area.x + area.width / 2.0 else x.coerceIn(area.x + reach, area.right - reach)
        val ny = if (area.height <= 2 * reach) area.y + area.height / 2.0 else y.coerceIn(area.y + reach, area.bottom - reach)
        return nx to ny
    }
}

/**
 * The radial menu: opens at the pointer on a binding, the pointer's way from there chooses an item
 * (the pointer itself stands still), letting go of the button acts; or, opened from a key or let go
 * in the middle, the wheel or a click does. It exists from its first use; closed, nothing of it
 * is drawn (its widget is let go after radial { keepSeconds }).
 */
internal class RadialMenu(private val layout: Layout) {
    /** The items of this opening. */
    var items by mutableStateOf<List<RadialItem>>(emptyList())
        private set

    /** The chosen item (-1: none). */
    var selected by mutableIntStateOf(-1)
        private set

    /** Where the pointer has gone from the middle (for the dot in the circle). */
    var wayX by mutableStateOf(0f)
        private set
    var wayY by mutableStateOf(0f)
        private set

    var isOpen = false
        private set

    /** Each opening has its number (what is shown starts anew). */
    var openings by mutableIntStateOf(0)
        private set

    val radius: Double get() = confRadius().coerceIn(60.0, 400.0)
    private val deadZone: Double get() = confDeadZone().coerceIn(0.0, radius - 10)
    private val room: Int get() = 24

    /** Coming and going (the animations radialIn, radialOut). */
    val fade = Fade("radial", inMillis = 160, outMillis = 110)

    private var triggerButton: Int? = null
    private var middleX = 0.0
    private var middleY = 0.0
    private var dx = 0.0
    private var dy = 0.0
    private var wheelParts = 0.0
    private var handle: ComposeHandle? = null
    private var showing: AutoCloseable? = null
    private var letGo: AutoCloseable? = null

    /** The items now: the focused window's program's own, or the configuration's (or the usual), then what plugins added. */
    fun itemsNow(): List<RadialItem> {
        val app = layout.focusedView?.appId
        @Suppress("UNCHECKED_CAST")
        val own = (confApps()[app] as? Map<String, Any?>)?.get("items") as? List<Map<String, Any?>>
        val given = (own ?: confItems()).mapNotNull(::itemOf)
        val all = given.ifEmpty { USUAL } + RadialItems.added()
        if (all.size > RadialItems.MOST) log.warn("radial: ${all.size} items, room for ${RadialItems.MOST}: the rest is left out")
        return all.take(RadialItems.MOST)
    }

    @Suppress("UNCHECKED_CAST")
    private fun itemOf(m: Map<String, Any?>): RadialItem? {
        val run = m["run"] as? (Layout) -> Unit ?: return null
        val icon = (m["icon"] as? String)?.let { name -> Glyph.entries.firstOrNull { it.name.equals(name.replace('-', '_'), ignoreCase = true) }.also { if (it == null) log.warn("radial: there is no icon \"$name\"") } }
        return RadialItem(m["label"]?.toString().orEmpty(), icon) { run(this) }
    }

    /** Opens it, or closes it if it is open; [button]: the button held (let go, it acts). */
    fun toggle(button: Int? = null) {
        if (isOpen) close() else open(button)
    }

    fun open(button: Int? = null) {
        if (layout.isLocked() || layout.lockShown() || layout.overlay != null) return
        val list = itemsNow()
        if (list.isEmpty()) return
        items = list
        val d = layout.caulis.desktop
        val monitor = d.monitors.firstOrNull { it.area.contains(Rect(d.pointerX.toInt(), d.pointerY.toInt(), 1, 1)) } ?: d.monitors.firstOrNull() ?: return
        val (x, y) = RadialGeometry.middle(d.pointerX, d.pointerY, radius + room, monitor.area)
        middleX = x
        middleY = y
        dx = 0.0
        dy = 0.0
        wayX = 0f
        wayY = 0f
        wheelParts = 0.0
        selected = -1
        triggerButton = button
        isOpen = true
        openings++
        log.info { "The radial menu opens (${list.size} items)" }
        letGo?.close()
        letGo = null
        // A quick flick with the button held chooses before anything needs drawing.
        val delay = if (button != null) confShowDelay().coerceAtLeast(0) else 0
        showing?.close()
        showing = null
        if (delay == 0L) show() else showing = layout.caulis.after(delay) { if (isOpen) show() }
    }

    private fun show() {
        showing = null
        fade.show()
        // (Made at the first opening: nothing of it exists before.)
        if (handle == null) handle = layout.radialWidget(this)
        layout.damage()
    }

    /** Closes it, doing nothing. */
    fun close() {
        if (!isOpen) return
        isOpen = false
        triggerButton = null
        showing?.close()
        showing = null
        fade.hide()
        layout.damage()
        log.trace { "The radial menu closes" }
        val keep = confKeepSeconds().coerceAtLeast(0).toLong()
        letGo?.close()
        letGo = layout.caulis.after(keep * 1000 + 400) {
            if (!isOpen) {
                handle?.close()
                handle = null
                log.trace { "The radial menu's widget let go" }
            }
        }
    }

    private fun act() {
        val item = items.getOrNull(selected)
        close()
        if (item == null) return
        log.info { "Radial menu: ${item.label}" }
        try {
            item.action(layout)
        } catch (e: Exception) {
            log.error("The radial menu's item \"${item.label}\" failed", e)
        }
    }

    /** The pointer's movement: the way chooses (it is kept short, so turning back is quick). */
    fun onMotion(mx: Double, my: Double): Boolean {
        dx += mx
        dy += my
        val length = hypot(dx, dy)
        if (length > radius) {
            dx *= radius / length
            dy *= radius / length
        }
        wayX = dx.toFloat()
        wayY = dy.toFloat()
        selected = RadialGeometry.sectorAt(dx, dy, items.size, deadZone)
        return true
    }

    /** A button; true: taken. Every button is the menu's while it is open. */
    fun onButton(button: Int, pressed: Boolean): Boolean {
        if (!pressed) {
            if (button != triggerButton) return true
            triggerButton = null
            // Chosen: done. In the middle: open for a click, if so set (else closed, nothing done).
            if (selected >= 0 || !confStayOpen()) act()
            else {
                showing?.close()
                show()
            }
            return true
        }
        when (button) {
            BTN_RIGHT -> close()
            else -> act()
        }
        return true
    }

    /** The wheel goes through the items, a notch an item. */
    fun onScroll(steps: Double): Boolean {
        wheelParts += steps
        val whole = wheelParts.toInt()
        if (whole == 0) return true
        wheelParts -= whole
        val n = items.size
        if (n == 0) return true
        val from = if (selected < 0) (if (whole > 0) -1 else 0) else selected
        val to = Math.floorMod(from + whole, n)
        val (x, y) = RadialGeometry.wayTo(to, n, min(radius * 0.6, max(deadZone * 1.5, 1.0)))
        dx = x
        dy = y
        wayX = x.toFloat()
        wayY = y.toFloat()
        selected = to
        return true
    }

    /** A key while open; true: taken. Escape closes, Return acts, the arrows go through the items. */
    fun onKey(pressed: Boolean, keysym: String): Boolean {
        when (keysym) {
            "Escape" -> if (pressed) close()
            "Return", "KP_Enter" -> if (pressed) act()
            "Left", "Up" -> if (pressed) onScroll(-1.0)
            "Right", "Down" -> if (pressed) onScroll(1.0)
            else -> return false
        }
        return true
    }

    /** Where it is on the desktop (units), its shadow's room around it. */
    fun rect(): Rect {
        val reach = (radius + room).toInt()
        return Rect(middleX.toInt() - reach, middleY.toInt() - reach, 2 * reach, 2 * reach)
    }

    companion object {
        const val BTN_RIGHT = 273

        private fun usual(label: String, icon: Glyph, action: String) = RadialItem(label, icon) { KeyActions.byName(action)!!.run(this, emptyList()) }

        /** With no items of the configuration's. */
        val USUAL = listOf(
            usual("Terminal", Glyph.TERMINAL, "terminal"),
            usual("Fullscreen", Glyph.MONITOR, "fullscreen"),
            usual("Screenshot", Glyph.CAMERA, "screenshot"),
            usual("Float", Glyph.PIN, "float"),
            usual("Close", Glyph.CLOSE, "close-window"),
            usual("Clipboard", Glyph.CLIPBOARD, "clipboard"),
            usual("All windows", Glyph.GRID, "overview"),
            usual("Find", Glyph.SEARCH, "launcher"),
        )
    }
}

/** The widget of [menu] (on the pointer's monitor, only while it shows). */
internal fun Layout.radialWidget(menu: RadialMenu): ComposeHandle =
    caulis.compose(
        appearance = { _ -> menu.fade.appearance(rise = 0f, smallest = 0.82f) },
        moving = { menu.fade.moving },
        place = { m ->
            val r = menu.rect()
            if (menu.fade.visible && !lockShown() && m.area.contains(Rect(r.x + r.width / 2, r.y + r.height / 2, 1, 1))) r else null
        },
    ) { _ -> if (menu.fade.visible) RadialPanel(menu, this) }
