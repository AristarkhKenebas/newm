package newm.bar

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import dev.caulis.core.appearance.ColorScheme
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import newm.Bar
import newm.Layout
import newm.lockShown
import newm.move
import newm.ui.kit.*

// What newm's bars share: the tray, the computer's state, the popups.

private val log = Logger("bar")

// topBar { wheel { up { ... }; down { ... }; left { ... }; right { ... } } }: what the wheel over the
// clock and the bar's empty space does, each way (by default the focus goes to the next window
// that way, as Super+H/J/K/L). A way without an action does nothing.
internal val defaultWheel: Map<String, Any?> = mapOf<String, (newm.Layout) -> Unit>(
    "up" to { l -> l.move(0, -1) }, "down" to { l -> l.move(0, 1) },
    "left" to { l -> l.move(-1, 0) }, "right" to { l -> l.move(1, 0) },
)

internal val confWheelTop = newm.configuredValue("panels.top_bar.native.wheel", defaultWheel)

internal val confWheelBottom = newm.configuredValue("panels.bottom_bar.native.wheel", defaultWheel)

typealias BarColors = newm.ui.kit.UiColors

/** A newm wall, small: its windows' tiles and the part of it on screen (0..1 of [width] x [height] tile units). */
data class WallMap(val tiles: List<Tile>, val view: Tile?, val width: Float, val height: Float, val aspect: Float) {
    data class Tile(val x: Float, val y: Float, val w: Float, val h: Float, val focused: Boolean = false)

    companion object {
        val EMPTY = WallMap(emptyList(), null, 1f, 1f, 16f / 9f)
    }
}

/** The focused window: its title and app id (empty: none). */
data class Focused(val title: String, val appId: String)

/** What a bar's popup shows. */
enum class PopupKind { CALENDAR, VOLUME, NETWORK, BLUETOOTH, BATTERY, POWER, COLORS, QUICK, NOTIFICATIONS, TRAY_MENU, TOOLTIP }

/** An open popup: below [anchorX] (desktop units) of [bar]. */
class Popup(val kind: PopupKind, val bar: Bar, val anchorX: Double, val item: TrayItem? = null) {
    /** A tray menu's entries (read when it opens), and the submenus gone into. */
    var entries by mutableStateOf<List<MenuEntry>?>(null)
    var path by mutableStateOf<List<MenuEntry>>(emptyList())

    /** The power entry waiting for a second click. */
    var confirming by mutableStateOf<String?>(null)

    /** The month the calendar shows (0: this one). */
    var monthOffset by mutableStateOf(0)

    /** A tooltip's text. */
    var text by mutableStateOf("")

    /** The entry opened in place (a network asking for its password, a device's buttons), and the password typed. */
    var expanded by mutableStateOf<String?>(null)
    var password by mutableStateOf("")

    /** How tall it is now, measured (0: not yet). */
    internal var measured by mutableStateOf(0)

    /** What a hint is of. */
    internal var hintKey: Any? = null
}

/**
 * Everything newm's bars share: the tray, what the computer says (battery, network, volume),
 * the colours of the scheme in use, the popup open now. Made once and started with the
 * compositor: a reload of the configuration keeps the tray and its programs.
 */
class BarModel(val wm: newm.Shell) {
    val tray = Tray(wm.caulis)
    val status = Status(wm.caulis)
    val network = NetworkManager(wm.caulis)
    val bluetooth = Bluetooth(wm.caulis)
    val sound = Sound(wm.caulis)
    val powerProfiles = PowerProfiles(wm.caulis)

    /** The media players (MPRIS), the processor/memory/temperature and the weather: each started only while a bar shows it. */
    val media = Media(wm.caulis)

    /** The quick settings' night light, airplane mode and screen recording. */
    val quickExtras = QuickExtras(wm)
    val system = SystemStats({ action -> wm.caulis.post { action() } })

    /** The last readings of the processor and the memory, for topBar { systemGraph } (null: no bar shows a graph). */
    internal var cpuReadings: Readings? = null
    internal var memoryReadings: Readings? = null

    /** The module "focus" (it holds nothing but its time). */
    val focusTimer = FocusTimer(this)

    /** A new reading of the system: into the graphs, when any is shown. */
    private fun keepReadings(load: SystemLoad) {
        load.cpuPercent?.let { cpuReadings?.add(it.toFloat()) }
        load.memoryPercent?.let { memoryReadings?.add(it.toFloat()) }
    }
    var weather by mutableStateOf<String?>(null)
        private set
    private var weatherDue = 0L
    private var weatherAsking = false

    /** newm's notifications: their cards and the bell's history (started by the layout, with or without this bar). */
    val notifications = NotificationCenter(this)

    /** The popups' part of the screen (a click on it gives it the keyboard: a password). */
    internal var popupWidget: dev.caulis.compose.ComposeWidget? = null

    var scheme by mutableStateOf(ColorScheme.DEFAULT)
        private set

    var popup by mutableStateOf<Popup?>(null)

    /** The popup on screen: the open one, or the one fading away. */
    var shownPopup by mutableStateOf<Popup?>(null)
        internal set

    // The battery's percent at the bar, as chosen in its popup (~/.local/state/newm/battery-percent; null: the configuration's).
    private val percentFile by lazy {
        val state = System.getenv("XDG_STATE_HOME")?.takeIf { it.startsWith("/") } ?: "${System.getenv("HOME") ?: System.getProperty("user.home")}/.local/state"
        java.nio.file.Path.of(state, "newm", "battery-percent")
    }
    var batteryPercent by mutableStateOf(runCatching { java.nio.file.Files.readString(percentFile).trim().toBooleanStrictOrNull() }.getOrNull())
        private set

    /** Shows the battery's percent at the bar or not (kept). */
    fun showBatteryPercent(on: Boolean) {
        batteryPercent = on
        runCatching {
            java.nio.file.Files.createDirectories(percentFile.parent)
            java.nio.file.Files.writeString(percentFile, on.toString())
        }.onFailure { log.warn("The battery percent setting cannot be kept in $percentFile: $it") }
    }

    /** The computer can hibernate (the power menu offers it). */
    var canHibernate by mutableStateOf(false)
        private set

    /** The card in the middle of the screen (a network or device came or went). */
    var card by mutableStateOf<OsdCard?>(null)

    /** The card's coming and going (done by the compositor). */
    val cardFade = Fade("osd", inMillis = 260, outMillis = 300)

    // The brightness asked for last and when (quick wheel steps add up before the system says it back).
    private var brightnessWanted = 0
    private var brightnessAt = 0L

    /** The screen's brightness [by] percent brighter (darker when negative), shown at the bottom. */
    fun stepBrightness(by: Int) {
        val now = System.currentTimeMillis()
        val base = if (now - brightnessAt < 1500) brightnessWanted else status.brightness ?: return
        val next = (base + by).coerceIn(brightnessMinimum(), 100)
        brightnessWanted = next
        brightnessAt = now
        setBrightness(this, next / 100f)
        showLevel(Glyph.BRIGHTNESS, "Brightness", next / 100.0)
    }

    /** The window asking for a Wi-Fi password. */
    val passwordDialog = WifiPasswordDialog(this)

    /** Asks for [network]'s password in a window in the middle of the screen. */
    fun askPassword(network: WifiNetwork) = passwordDialog.ask(network)

    // Another popup on screen: its scene starts over (one scene changing its whole content
    // tripped Compose up).
    internal fun showPopup(next: Popup) {
        if (shownPopup !== next) popupWidget?.restart()
        shownPopup = next
        popupFade.show()
    }

    /** The popups' coming and going (done by the compositor). */
    val popupFade = Fade("popups", inMillis = 280, outMillis = 180)

    /** The colours made from the wallpaper (or a colour of yours); null: the classic Nord ones. */
    var palette by mutableStateOf<dev.caulis.core.appearance.Palette?>(null)

    /** The look of newm's own in use (colors.source = "jadefire"), or null. */
    var theme by mutableStateOf<NewmTheme?>(null)
        private set

    /** Makes the palette anew (the wallpaper, the configuration or the colours menu changed) and writes it out. */
    fun refreshPalette() {
        val next = NewmColors.palette(wm.wallpaperSeed)
        Ui.refresh(NewmColors.theme()?.ui ?: UiTokens.DEFAULT)
        val look = NewmColors.theme()
        if (next == null && palette != null && look == null) log.warn("The colours went back to the plain ones (no wallpaper colour now)")
        if (next != palette || look != theme) {
            palette = next
            theme = look
            NewmColors.export(next, look)
            wm.focusBorders.update()
            applyNoticeStyle()
        }
    }

    /**
     * The compositor's notices (a mistake in the configuration, a program's error) in the bar's
     * look: its colours (the wallpaper's), light or dark as everything, its soft corners.
     */
    fun applyNoticeStyle() {
        val c = colorsNow()
        fun of(x: Color, alpha: Float = x.alpha) = dev.caulis.render.Color(x.red, x.green, x.blue, alpha)
        val dark = wm.caulis.colorSchemeNow == ColorScheme.DARK
        // (Where the notifications' cards are — below the bar, at the right, by default — as wide.)
        val corner = cardsCorner()
        val width = cardsWidth()
        noticePlace = Triple(corner, width, cardsGap())
        val cards = dev.caulis.core.NoticeStyle.cards(width = width, dark = dark)
        val reach = if (corner.top) wm.topBarReach() else wm.barsNow().filter { !it.top }.mapNotNull { b -> b.place()?.let { b.monitor.area.bottom - it.y } }.maxOrNull() ?: 0
        wm.caulis.noticeStyle = cards.copy(
            placement = dev.caulis.core.NoticePlacement.Toast(corner.notices, width = width, margin = (reach + cardsGap()).coerceIn(14, 500)),
            radius = ui().radiusLg.toInt(),
            padding = ui().spaceLg.toInt() - 2,
            info = dev.caulis.core.NoticeColors(of(c.accent, 1f), of(c.text, 1f)),
            warning = dev.caulis.core.NoticeColors(of(c.warning, 1f), of(c.text, 1f)),
            error = dev.caulis.core.NoticeColors(of(c.danger, 1f), of(c.text, 1f)),
            painter = dev.caulis.core.CardNoticePainter(of(c.island, 0.97f), of(c.text, 1f)),
        )
    }

    // Where the notices were put last (notifications { corner; width; gap }): a reload changing it puts them anew.
    private var noticePlace: Triple<CardsCorner, Int, Int>? = null

    // The part of the bar the pointer is on, waiting for its hint.
    internal var hintWanted: Any? = null

    /** The on-screen display (a level at the bottom) and a toast (words in the middle) shown now. */
    var osd by mutableStateOf<OsdShow?>(null)
    var toast by mutableStateOf<OsdShow?>(null)

    /** The time for the clock: changed when the clock's text changes (each minute, or second when it shows seconds), and each day. */
    var now by mutableStateOf(LocalDateTime.now())
        private set

    private var started = false

    /** Starts the tray and the status readers (once; at the compositor's start). */
    fun start() {
        if (started) return
        started = true
        scheme = wm.caulis.colorSchemeNow
        wm.caulis.onColorSchemeChanged {
            scheme = it
            applyNoticeStyle()
        }
        applyNoticeStyle()
        network.onConnection = { connectionChanged(it) }
        network.onPasswordWanted = { askPassword(it) }
        network.networksShown = { popup?.kind == PopupKind.NETWORK || popup?.kind == PopupKind.QUICK }
        bluetooth.onConnection = { connectionChanged(it) }
        tray.start()
        status.start()
        // Hibernation offered only where the computer can (logind says "yes").
        wm.caulis.systemBus?.call("org.freedesktop.login1", dev.caulis.core.dbus.ObjectPath("/org/freedesktop/login1"), "org.freedesktop.login1.Manager", "CanHibernate") { reply ->
            canHibernate = reply.body.firstOrNull() == "yes"
        }
        // The charger plugged in or out, the level changed: read at once (not at the next look, seconds later).
        // (UPower's own signals only: another program could send the same ones.)
        wm.caulis.systemBus?.let { bus ->
            val upower = NameWatch(bus, "org.freedesktop.UPower") { owner -> status.batteryFollowed = owner != null; log.trace { "UPower ${if (owner != null) "is running" else "is not running"}" } }
            bus.onSignal(PROPERTIES_IFACE, "PropertiesChanged", sender = "org.freedesktop.UPower") { m ->
                if (upower.sent(m) && m.path?.startsWith("/org/freedesktop/UPower") == true) status.refreshSoon()
            }
        }
        network.start()
        bluetooth.start()
        powerProfiles.onRefused = { _ ->
            notifications.ask(tr("The power mode did not change"), tr("The system refused it: see power-profiles-daemon in journalctl."), emptyList()) { }
        }
        powerProfiles.start()
        wm.every(1000) {
            // The clock changes only when what it shows would: once a minute with "HH:mm" (the
            // bar is not drawn anew every second for seconds nobody sees), each second with seconds shown.
            val t = LocalDateTime.now()
            if (t.toLocalDate() != now.toLocalDate() || clockPatterns.any { clockText(it, t) != clockText(it, now) }) now = t
            refreshModules()
            followModules()
            watchBattery()
            if (noticePlace != Triple(cardsCorner(), cardsWidth(), cardsGap())) applyNoticeStyle()
        }
        // A click anywhere else closes the popup.
        wm.caulis.onPointerButton { _, pressed ->
            val open = popup
            if (pressed && open != null && open.kind != PopupKind.TOOLTIP) {
                val d = wm.caulis.desktop
                val inPopup = popupRect(open)?.let { r -> d.pointerX >= r.x && d.pointerX < r.right && d.pointerY >= r.y && d.pointerY < r.bottom } == true
                val onBar = open.bar.place()?.let { r -> d.pointerX >= r.x && d.pointerX < r.right && d.pointerY >= r.y && d.pointerY < r.bottom } == true
                if (!inPopup && !onBar) close()
            }
            false
        }
        log.info { "newm's bar: tray and status started" }
    }

    /** The colours of the scheme in use, for what belongs to no bar (the on-screen display). */
    fun colorsNow(): BarColors = wm.barsNow().firstOrNull()?.let(::colorsFor) ?: run {
        val dark = wm.caulis.colorSchemeNow == ColorScheme.DARK
        palette?.let { NewmColors.barColors(it, dark) } ?: NewmColors.plain(dark)
    }

    // --- the volume from the bar's wheel and the keys: steps added up, one change at a time ---

    private var wheel = 0f

    // The volume asked for last and when (compositor's thread: quick steps add up before the system says it back).
    private var volumeWanted = 0
    private var volumeAt = 0L

    // The value the worker is to set next (-1: none waiting); a step while one waits only changes it.
    private val volumeNext = java.util.concurrent.atomic.AtomicInteger(-1)
    private val volumeWorker = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "newm-volume").apply { isDaemon = true } }

    /** The wheel over the volume: [dy] lines (up: louder), sound.wheel_step percent a notch (2). */
    fun scrollVolume(dy: Float) {
        wheel -= dy
        val steps = wheel.toInt()
        if (steps == 0) return
        wheel -= steps
        changeVolume(steps * confVolumeStep())
    }

    /** The volume by [delta] percent: shown at once, set by one command for all the steps that came meanwhile. */
    fun changeVolume(delta: Int) {
        val time = System.currentTimeMillis()
        val now = if (time - volumeAt < 1500) volumeWanted else status.volume?.percent ?: return
        // Up to the popup's most (sound.max_volume); a step up never makes it quieter (set louder elsewhere).
        val next = if (delta > 0) maxOf(now, (now + delta).coerceAtMost(maxVolume())) else (now + delta).coerceAtLeast(0)
        volumeWanted = next
        volumeAt = time
        status.showVolume(next)
        showLevel(Glyph.SPEAKER, "Volume $next %", next / 100.0)
        // (A change waiting takes the new value; none waiting: the worker gets one.)
        if (volumeNext.getAndSet(next) != -1) return
        volumeWorker.execute {
            val target = volumeNext.getAndSet(-1)
            if (target == -1) return@execute
            // sound { setVolume = "..." }: the configuration's command; else wpctl, else pactl.
            val own = confSetVolume()
            val done = if (own != null) commandSucceeds(fillIn(own, "percent" to target)) else {
                runQuietly("wpctl", "set-mute", "@DEFAULT_AUDIO_SINK@", "0")
                runQuietly("wpctl", "set-volume", "@DEFAULT_AUDIO_SINK@", "$target%") || runQuietly("pactl", "set-sink-volume", "@DEFAULT_SINK@", "$target%")
            }
            if (done) log.trace { "Volume $target%" } else log.warn(if (own != null) "The volume cannot be set: \"$own\" failed" else "The volume cannot be set (neither wpctl nor pactl answered)")
            Thread.sleep(40)
            status.refreshSoon()
        }
    }

    /** The colours of [theme] ("auto": light or dark as everything, "light", "dark"). */
    fun colorsOf(theme: String): BarColors {
        val dark = when (theme) {
            "dark" -> true
            "light" -> false
            else -> scheme == ColorScheme.DARK
        }
        return palette?.let { NewmColors.barColors(it, dark) } ?: NewmColors.plain(dark)
    }

    fun colorsFor(bar: Bar): BarColors {
        val base = colorsOf(bar.theme)
        return base.copy(
            island = bar.islandColor?.let(::composeColor) ?: base.island,
            text = bar.textColor?.let(::composeColor) ?: base.text,
            accent = bar.accentColor?.let(::composeColor) ?: base.accent,
        )
    }

    /** Opens [kind] below [anchorX] of [bar], or closes it when it is open already. */
    fun toggle(kind: PopupKind, bar: Bar, anchorX: Double, item: TrayItem? = null) {
        // (Nothing of the bar opens over the lock screen.)
        if (wm.lockShown()) return close()
        val open = popup
        if (open != null && open.kind == kind && open.item === item && open.bar === bar) return close()
        close()
        val next = Popup(kind, bar, anchorX, item)
        popup = next
        showPopup(next)
        if (kind == PopupKind.TRAY_MENU && item != null) tray.menuOf(item) { entries -> if (popup === next) next.entries = entries }
        when (kind) {
            PopupKind.VOLUME -> { status.refreshSoon(); sound.refresh() }
            PopupKind.BATTERY -> { status.refreshSoon(); powerProfiles.refresh() }
            PopupKind.NETWORK -> network.refresh()
            PopupKind.BLUETOOTH -> bluetooth.refresh()
            else -> {}
        }
    }

    /** The open popup takes the keys (a password is to be typed). */
    fun wantKeyboard() {
        popupWidget?.let { wm.caulis.desktop.focusWidget(it) }
    }

    fun close() {
        val open = popup ?: return
        popup = null
        // (Still shown while it fades away.)
        popupFade.hide()
        // The keys go back to the window that had them.
        val d = wm.caulis.desktop
        if (popupWidget != null && d.keyboardWidget === popupWidget) d.focusWidget(null)
        if (open.kind == PopupKind.TRAY_MENU && open.item != null) tray.menuClosed(open.item)
    }

    /** Where [popup] is on the screen (desktop units), or null. */
    fun popupRect(popup: Popup): Rect? {
        val bar = popup.bar
        val place = bar.place() ?: return null
        // As tall as what it shows now (measured; at first a guess), growing and shrinking smoothly.
        val (w0, h0) = popupSize(popup)
        val w = w0.coerceAtMost(POPUP_WIDEST)
        val h = (popup.measured.takeIf { it > 0 } ?: h0).coerceAtMost(POPUP_TALLEST)
        val area = bar.monitor.area
        // (A screen narrower than the popup: at its left edge, never an error.)
        val x = (popup.anchorX - w / 2.0).coerceIn(area.x + 8.0, maxOf(area.x + 8.0, area.right - 8.0 - w)).toInt()
        val y = if (bar.top) place.y + place.height - bar.margin + 6 else place.y - h - 6 + bar.margin
        // (With room around it for its shadow.)
        return Rect(x - POPUP_SHADOW, y - POPUP_SHADOW, w + 2 * POPUP_SHADOW, h + 2 * POPUP_SHADOW)
    }

    /** How wide [popup] is (desktop units, without its shadow). */
    fun popupWidth(popup: Popup): Int = popupSize(popup).first.coerceAtMost(POPUP_WIDEST)

    private fun popupSize(popup: Popup): Pair<Int, Int> = when (popup.kind) {
        PopupKind.CALENDAR -> 292 to 282
        PopupKind.VOLUME -> 340 to (34 + 36 + (if (sound.outputs.size > 1) 26 + sound.outputs.size * 34 else 0) +
            (if (sound.inputs.isNotEmpty()) 26 + 36 + (if (sound.inputs.size > 1) sound.inputs.size * 34 else 0) else 0) +
            (if (status.brightness != null) 26 + 36 else 0) + 26).coerceAtMost(560)
        PopupKind.NETWORK -> 350 to (34 + (if (network.problem != null) 20 else 0) + (if (network.wired) 42 else 0) +
            (if (!network.wifiEnabled || network.networks.isEmpty()) 32 else network.networks.size.coerceAtMost(8) * 42) +
            (if (popup.expanded != null) 76 else 0) + 26).coerceAtMost(520)
        PopupKind.BLUETOOTH -> 350 to (34 + (if (bluetooth.problem != null) 20 else 0) + (if (!bluetooth.powered) 32 else {
            val shown = bluetooth.devices.take(9)
            shown.sumOf { if (it.connected || !it.paired || bluetooth.busy == it.path) 42 else 34 } +
                (if (shown.any { it.paired }) 26 else 0) + (if (bluetooth.scanning || shown.any { !it.paired }) 26 else 0) + (if (shown.isEmpty()) 30 else 0)
        }) + (if (popup.expanded != null) 34 else 0) + 28).coerceAtMost(520)
        PopupKind.BATTERY -> 310 to ((if (status.battery != null) 56 + 8 else 0) + (if (status.brightness != null) 26 + 36 + 8 else 0) +
            (if (powerProfiles.profiles.isNotEmpty()) 26 + 8 + powerProfiles.profiles.size * (34 + 8) else 0) + 26).coerceAtLeast(60)
        PopupKind.POWER -> 240 to (confPowerEntries().size.coerceAtLeast(1) * 34 + 24)
        PopupKind.QUICK -> 296 to (if (status.brightness != null) 280 else 230) + (if (status.volumeUnavailable != null) 24 else 0)
        PopupKind.COLORS -> 340 to (34 + 6 * 42 + 28)
        PopupKind.NOTIFICATIONS -> 380 to (34 + 38 + 26 + notifications.history.items.let { items ->
            if (items.isEmpty()) 80 else (items.size * 50 + items.map { it.entry.ifBlank { it.app }.lowercase() }.distinct().size * 26).coerceAtMost(7 * 56 + 28)
        }).coerceAtMost(POPUP_TALLEST)
        PopupKind.TOOLTIP -> (popup.text.lines().maxOfOrNull { it.length } ?: 10).coerceIn(4, 60) * 7 + 28 to popup.text.lines().size * 18 + 18
        PopupKind.TRAY_MENU -> {
            val shown = (popup.path.lastOrNull()?.children ?: popup.entries).orEmpty()
            val rows = shown.sumOf { if (it.separator) 9 else 30 } + (if (popup.path.isNotEmpty()) 30 else 0)
            val longest = shown.maxOfOrNull { it.label.length } ?: 12
            (longest * 8 + 64).coerceIn(180, 380) to (rows + 14).coerceIn(44, 600)
        }
    }

    /** The bar's text of the clock ([pattern], java.time's), in the language of newm's words. */
    fun clock(pattern: String): String {
        if (pattern !in clockPatterns) clockPatterns += pattern
        return clockText(pattern, now)
    }

    // The clock patterns the bars use (what [now] changes for).
    private val clockPatterns = java.util.concurrent.CopyOnWriteArraySet<String>()

    private fun clockText(pattern: String, at: LocalDateTime): String = try {
        at.format(DateTimeFormats.of(pattern))
    } catch (_: IllegalArgumentException) {
        at.format(DateTimeFormatter.ofPattern("HH:mm"))
    }

    // --- modules of the configuration's own (topBar { module("name") { } }) ---

    /** Their texts now, by name. */
    val moduleTexts = androidx.compose.runtime.mutableStateMapOf<String, String>()

    // When each is due next (ms), and those whose command runs now.
    private val moduleDue = HashMap<String, Long>()
    private val moduleRunning = java.util.Collections.synchronizedSet(HashSet<String>())

    // Each second: the modules whose time has come ask their text again (a command away from the compositor's thread).
    private fun refreshModules() {
        val now = System.currentTimeMillis()
        val all = wm.barsNow().flatMap { it.modules.entries }.distinctBy { it.key }
        for ((name, spec) in all) {
            val m = spec as? Map<*, *> ?: continue
            if (now < (moduleDue[name] ?: 0L)) continue
            val every = ((m["every_seconds"] as? Number)?.toDouble() ?: 5.0).coerceAtLeast(0.5)
            moduleDue[name] = now + (every * 1000).toLong()
            val text = m["text"]
            val command = m["command"] as? String
            when {
                text is Function0<*> -> {
                    val shown = try { text()?.toString().orEmpty() } catch (e: Exception) { log.warn("The module $name's text failed: $e"); continue }
                    if (moduleTexts[name] != shown) moduleTexts[name] = shown
                }
                text != null -> if (moduleTexts[name] != text.toString()) moduleTexts[name] = text.toString()
                command != null -> {
                    if (!moduleRunning.add(name)) continue
                    val timeout = (m["timeout_seconds"] as? Number)?.toLong() ?: 5L
                    inBackground {
                        try {
                            // Its first line (a failed command's output too: a script may say something and end with 1); nothing on a timeout.
                            val out = commandOutput(command, timeout.coerceAtLeast(1), needSuccess = false)?.lines()?.firstOrNull { it.isNotBlank() }?.trim()
                            log.trace { "Module $name: \"$out\"" }
                            if (out != null) wm.caulis.post { if (moduleTexts[name] != out) moduleTexts[name] = out }
                        } finally {
                            moduleRunning.remove(name)
                        }
                    }
                }
            }
        }
    }

    // --- newm's modules that read something only while shown: media, cpu/memory/temperature, weather ---

    // Each second: what the bars show now starts (or stops) what they need.
    private fun followModules() {
        val bars = wm.barsNow()
        val shown = bars.flatMap { it.allModules }.toSet()
        if ("media" in shown) media.start()
        val systemBar = bars.firstOrNull { b -> b.allModules.any { it == "cpu" || it == "memory" || it == "temperature" } }
        if (systemBar != null && !system.running) {
            system.sensor = systemBar.temperatureSensor
            system.start(systemBar.systemEverySeconds.toLong())
        } else if (systemBar == null && system.running) {
            log.info { "No bar shows the processor, memory or temperature: no longer read" }
            system.stop()
        }
        // The graphs' readings exist only while a bar draws one.
        val graphs = bars.firstOrNull { it.systemGraph.isNotEmpty() }
        val length = graphs?.systemGraphLength ?: 0
        fun wanted(name: String) = bars.any { name in it.systemGraph && name in it.allModules }
        cpuReadings = if (wanted("cpu")) cpuReadings?.takeIf { it.size == length } ?: Readings(length) else null
        memoryReadings = if (wanted("memory")) memoryReadings?.takeIf { it.size == length } ?: Readings(length) else null
        system.onReading = if (cpuReadings != null || memoryReadings != null) ::keepReadings else null
        val weatherBar = bars.firstOrNull { "weather" in it.allModules }
        val now = System.currentTimeMillis()
        if (weatherBar != null && !weatherAsking && now >= weatherDue) {
            weatherDue = now + weatherBar.weatherEveryMinutes * 60_000L
            weatherAsking = true
            val url = weatherUrl(weatherBar.weatherUrl, weatherBar.weatherPlace)
            // (Only the place is sent, as the configuration says; nothing else of the computer.)
            log.info { "Asking the weather (every ${weatherBar.weatherEveryMinutes} min)" }
            inBackground {
                val text = try { fetchWeather(url) } catch (e: Exception) { log.trace { "The weather: $e" }; null }
                wm.caulis.post {
                    weatherAsking = false
                    if (text != null) weather = text else if (weather == null) weatherDue = System.currentTimeMillis() + 5 * 60_000L
                }
            }
        }
    }

    // --- the battery nearly empty: battery { onCritical { } }, once each time ---

    private var criticalDone = false

    private fun watchBattery() {
        val b = status.battery ?: return
        val critical = !b.charging && !b.plugged && b.percent <= confBatteryCritical()
        if (critical && !criticalDone) {
            criticalDone = true
            log.warn("The battery is nearly empty: ${b.percent}%")
            runAction(confBatteryOnCritical(), wm, "battery.on_critical")
        } else if (!critical) criticalDone = false
    }

    // Sums of the wheel over modules whose wheel the configuration chose (by bar and module): a notch at a time.
    internal val wheelSums = HashMap<String, Float>()

    /**
     * The whole steps the wheel made over [key] with [dy] lines more (mouse { barWheelLines }
     * lines a step, 1): a hi-res wheel's and a touchpad's small moves add up to one; the rest is kept.
     */
    internal fun notches(key: String, dy: Float): Int {
        val lines = confBarWheelLines().toFloat().coerceIn(0.1f, 20f)
        val sum = (wheelSums[key] ?: 0f) + dy / lines
        val steps = sum.toInt()
        wheelSums[key] = sum - steps
        // (A fling of a touchpad: a few steps at most.)
        return steps.coerceIn(-5, 5)
    }
}

/** The room around a popup for its shadow. */
internal const val POPUP_SHADOW = 14

/** The widest a popup gets. */
internal const val POPUP_WIDEST = 400

/** The tallest a popup gets (its rows scroll beyond). */
internal const val POPUP_TALLEST = 600
