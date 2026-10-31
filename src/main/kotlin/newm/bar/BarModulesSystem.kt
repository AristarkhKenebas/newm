package newm.bar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.caulis.log.Logger
import java.util.Locale
import newm.Bar
import newm.Layout
import newm.ui.kit.*

// The bar's modules about the computer: network, sound, battery, media, system, weather, power.

private val log = Logger("bar")

@Composable
internal fun BluetoothModule(bar: Bar, model: BarModel, colors: BarColors) {
    val bt = model.bluetooth
    if (!bt.available) return
    var x by remember { mutableStateOf(0.0) }
    val connected = bt.devices.any { it.connected }
    Chip(colors, model.clicksOf(bar, "bluetooth", Clicks(click = { model.toggle(PopupKind.BLUETOOTH, bar, bar.originX + x) })), onX = { x = it }, onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "bluetooth") { when { !bt.powered -> "Bluetooth is off"; else -> bt.devices.filter { it.connected }.joinToString("\n") { d -> verbatim(d.name + (d.battery?.let { " · $it%" } ?: "")) }.ifEmpty { "Bluetooth is on, nothing connected" } } } }) {
        GlyphIcon(Glyph.BLUETOOTH, if (connected) colors.accent else if (bt.powered) colors.text else colors.dim, bar.iconSize.dp, slash = !bt.powered)
    }
}

@Composable
internal fun NetworkModule(bar: Bar, model: BarModel, colors: BarColors, text: TextStyle) {
    val n = model.status.network
    var x by remember { mutableStateOf(0.0) }
    Chip(colors, model.clicksOf(bar, "network", Clicks(click = { model.toggle(PopupKind.NETWORK, bar, bar.originX + x) })), onX = { x = it },
        onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "network") { networkHint(model) } }) {
        when (if (model.network.wired) Network.Kind.WIRED else n.kind) {
            Network.Kind.WIFI -> GlyphIcon(Glyph.WIFI, colors.text, bar.iconSize.dp, level = n.strength / 100f)
            Network.Kind.WIRED -> GlyphIcon(Glyph.WIRED, colors.text, bar.iconSize.dp)
            Network.Kind.NONE -> GlyphIcon(Glyph.WIFI_OFF, colors.dim, bar.iconSize.dp)
        }
    }
}

@Composable
internal fun VolumeModule(bar: Bar, model: BarModel, colors: BarColors, text: TextStyle) {
    // (Not readable now — the sound server restarts, its tools fail: shown as unavailable, never hidden.)
    val v = model.status.volume
    val unavailable = model.status.volumeUnavailable
    if (v == null && unavailable == null) return
    var x by remember { mutableStateOf(0.0) }
    val clicks = model.clicksOf(bar, "volume", Clicks(
        click = { model.toggle(PopupKind.VOLUME, bar, bar.originX + x) },
        middle = { model.wm.caulis.run("volume mute"); model.status.refreshSoon() },
        scroll = { dy -> model.scrollVolume(dy) },
    ))
    Chip(
        colors,
        clicks,
        onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "volume") {
            model.status.volume?.let { v -> (if (v.muted) "Sound is off" else "Volume ${v.percent}%") + (model.sound.outputs.firstOrNull { it.isDefault }?.let { "\n" + verbatim(it.description) } ?: "") }
                ?: ("Sound is unavailable" + (model.status.volumeUnavailable?.let { "\n" + verbatim(it) } ?: ""))
        } },
        onX = { x = it },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (v == null) {
                GlyphIcon(Glyph.SPEAKER, colors.dim, bar.iconSize.dp, level = 0f, slash = true)
                return@Row
            }
            GlyphIcon(Glyph.SPEAKER, if (v.muted) colors.dim else colors.text, bar.iconSize.dp, level = v.percent / 100f, slash = v.muted)
            if (bar.showPercent) {
                Spacer(Modifier.width(5.dp))
                BasicText("${v.percent}%", style = text.copy(color = if (v.muted) colors.dim else colors.text))
            }
        }
    }
}

@Composable
internal fun BatteryModule(bar: Bar, model: BarModel, colors: BarColors, text: TextStyle) {
    val b = model.status.battery ?: return
    var x by remember { mutableStateOf(0.0) }
    val fill = when {
        b.charging || b.full || b.plugged -> colors.accent
        b.percent <= confBatteryCritical() -> colors.danger
        b.percent <= confBatteryLow() -> colors.warning
        else -> colors.text
    }
    Chip(colors, model.clicksOf(bar, "battery", Clicks(click = { model.toggle(PopupKind.BATTERY, bar, bar.originX + x) })), onX = { x = it },
        onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "battery") { batteryHint(b) + (if (model.wm.caffeineOn) "\n" + tr("Caffeine: the screen stays on") else "") + newm.idleReasonsLine(model.wm.idleInhibit.reasons) } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // (Caffeine in the accent; a program keeping the screen on, the cup in the text's colour.)
            if (model.wm.caffeineUntil != null || model.wm.idleInhibit.reasons.isNotEmpty()) {
                GlyphIcon(Glyph.COFFEE, if (model.wm.caffeineUntil != null) colors.accent else colors.text, bar.iconSize.dp)
                Spacer(Modifier.width(6.dp))
            }
            GlyphIcon(Glyph.BATTERY, colors.text, (bar.iconSize + 4).dp, level = b.percent / 100f, bolt = b.plugged, accent = fill)
            if (model.batteryPercent ?: bar.showPercent) {
                Spacer(Modifier.width(4.dp))
                BasicText("${b.percent}%", style = text.copy(color = if (b.percent <= confBatteryCritical() && !b.charging) colors.danger else colors.text))
            }
        }
    }
}

// The media player: the one before, play or pause with the title (and artist) and a thin line of
// where it is, the next one. Nothing while nothing plays.
@Composable
internal fun MediaModule(bar: Bar, model: BarModel, colors: BarColors, text: TextStyle) {
    val m = model.media.now ?: return
    val media = model.media
    // (Where it is: drawn anew once a second, only while it plays.)
    var tick by remember { mutableStateOf(System.nanoTime()) }
    LaunchedEffect(m.playing, m.atNanos) {
        while (m.playing) {
            kotlinx.coroutines.delay(1000)
            tick = System.nanoTime()
        }
    }
    if (m.canPrevious) Chip(colors, onPrimary = { media.press("Previous") }) { GlyphIcon(Glyph.SKIP_BACK, colors.text, (bar.iconSize - 3).dp) }
    val clicks = model.clicksOf(bar, "media", Clicks(click = { media.press("PlayPause") }, middle = { media.press("Next") },
        scroll = { dy -> val n = model.notches("${bar.top}/media", dy); if (n != 0) media.press(if (n > 0) "Next" else "Previous") }))
    Chip(colors, clicks, onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "media") {
        verbatim(listOf(m.title, m.artist).filter { it.isNotBlank() }.joinToString(" — ")) + "\n" + tr("%s · a click plays or pauses, the wheel goes on or back").replace("%s", verbatim(m.identity))
    } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(if (m.playing) Glyph.PAUSE else Glyph.PLAY, colors.text, (bar.iconSize - 2).dp)
            Spacer(Modifier.width(7.dp))
            androidx.compose.foundation.layout.Column(Modifier.widthIn(max = bar.mediaWidth.dp)) {
                BasicText(listOf(m.title, m.artist).filter { it.isNotBlank() }.joinToString(" · "), style = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (m.lengthMicros > 0) {
                    val done = m.progress(tick)
                    Canvas(Modifier.fillMaxWidth().height(2.dp)) {
                        drawRoundRect(colors.text.copy(alpha = 0.18f), Offset.Zero, size, CornerRadius(1.dp.toPx()))
                        drawRoundRect(colors.accent, Offset.Zero, Size(size.width * done, size.height), CornerRadius(1.dp.toPx()))
                    }
                }
            }
        }
    }
    if (m.canNext) Chip(colors, onPrimary = { media.press("Next") }) { GlyphIcon(Glyph.SKIP_FORWARD, colors.text, (bar.iconSize - 3).dp) }
}

// The processor's use, the memory's, a temperature: a glyph and a number (a warning's colour when high). A click starts a system monitor.
@Composable
internal fun SystemModule(name: String, bar: Bar, model: BarModel, colors: BarColors, text: TextStyle) {
    val load = model.system.load
    val (glyph, value, high) = when (name) {
        "cpu" -> Triple(Glyph.CPU, load.cpuPercent?.let { "$it%" }, (load.cpuPercent ?: 0) >= 90)
        "memory" -> Triple(Glyph.MEMORY, if (bar.memoryAs == "used") load.memoryUsedKib?.let { String.format(java.util.Locale.ROOT, "%.1f GB", it / 1048576.0) } else load.memoryPercent?.let { "$it%" }, (load.memoryPercent ?: 0) >= 90)
        else -> Triple(Glyph.THERMOMETER, load.celsius?.let { "$it°" }, (load.celsius ?: 0) >= bar.temperatureWarning)
    }
    if (value == null && name == "temperature") return
    val monitor = bar.systemMonitor.trim()
    val clicks = model.clicksOf(bar, name, Clicks(click = if (monitor.isEmpty()) null else { { startSystemMonitor(monitor, model.wm) } }))
    Chip(colors, clicks, onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, name) {
        when (name) {
            "cpu" -> "Processor"
            "memory" -> load.memoryUsedKib?.let { used -> tr("Memory: %s").replace("%s", String.format(java.util.Locale.ROOT, "%.1f / %.1f GB", used / 1048576.0, (load.memoryTotalKib ?: 0) / 1048576.0)) } ?: "Memory"
            else -> "Temperature"
        }
    } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(glyph, if (high) colors.warning else colors.text, (bar.iconSize - 1).dp)
            Spacer(Modifier.width(5.dp))
            // topBar { systemGraph = listOf("cpu") }: its last readings beside the number.
            val readings = if (name in bar.systemGraph) (if (name == "cpu") model.cpuReadings else if (name == "memory") model.memoryReadings else null) else null
            if (readings != null) {
                Sparkline(readings, load, if (high) colors.warning else colors.accent, bar.systemGraphWidth, (bar.height - 16).coerceAtLeast(8))
                Spacer(Modifier.width(5.dp))
            }
            // (Digits of one width: the bar does not jump as they change.)
            BasicText(value ?: "…", style = text.copy(color = if (high) colors.warning else colors.text, fontFeatureSettings = "tnum"))
        }
    }
}

// What a click on the processor, memory or temperature starts: "auto" is btop in the terminal, else GNOME's system monitor.
internal fun startSystemMonitor(monitor: String, wm: newm.Shell) {
    val command = if (monitor != "auto") monitor else when {
        newm.onPath("btop") -> "${newm.defaultTerminal()} -e btop"
        newm.onPath("gnome-system-monitor") -> "gnome-system-monitor"
        newm.onPath("htop") -> "${newm.defaultTerminal()} -e htop"
        else -> return log.info { "No system monitor installed (btop, gnome-system-monitor, htop): topBar { systemMonitor } names one" }
    }
    log.info { "Starting the system monitor" }
    wm.launch(command)
}

// The weather (only when placed: it asks a service on the internet, see topBar { weatherUrl }).
@Composable
internal fun WeatherModule(bar: Bar, model: BarModel, colors: BarColors, text: TextStyle) {
    val w = model.weather ?: return
    Chip(colors, model.clicksOf(bar, "weather", Clicks()), onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "weather") {
        if (bar.weatherPlace.isBlank()) "The weather here (wttr.in)" else tr("The weather in %s").replace("%s", verbatim(bar.weatherPlace))
    } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(Glyph.WEATHER, colors.text, (bar.iconSize - 1).dp)
            Spacer(Modifier.width(5.dp))
            BasicText(w, style = text, maxLines = 1)
        }
    }
}

@Composable
internal fun PowerModule(bar: Bar, model: BarModel, colors: BarColors) {
    var x by remember { mutableStateOf(0.0) }
    Chip(colors, model.clicksOf(bar, "power", Clicks(click = { model.toggle(PopupKind.POWER, bar, bar.originX + x) })), onX = { x = it },
        onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "power") { "Lock, sleep, log out, restart, shut down" } }) {
        GlyphIcon(Glyph.POWER, colors.text, bar.iconSize.dp)
    }
}

// Quick actions: a grid; a click opens their tiles (caffeine, a screenshot, the clipboard, the scheme, ...).
@Composable
internal fun QuickModule(bar: Bar, model: BarModel, colors: BarColors) {
    var x by remember { mutableStateOf(0.0) }
    // The wheel: the screen's brightness (brightness.wheel_step a notch).
    val clicks = model.clicksOf(bar, "quick", Clicks(click = { model.toggle(PopupKind.QUICK, bar, bar.originX + x) },
        scroll = { dy -> val n = model.notches("${bar.top}/quick", dy); if (n != 0) model.stepBrightness(-n * confBrightnessStep()) }))
    val wheelHint = clicks.changed.none { it.startsWith("scroll") }
    Chip(colors, clicks, onX = { x = it }, onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "quick") {
        "Quick actions" + (model.status.brightness?.let { "\n" + tr("Brightness %s").replace("%s", "$it%") + if (wheelHint) " · " + tr("the wheel changes it") else "" } ?: "") + (if (model.status.battery == null) newm.idleReasonsLine(model.wm.idleInhibit.reasons) else "")
    } }) {
        // Its own picture: caffeine shows beside the battery (here only on a computer without one).
        val cup = (model.wm.caffeineOn || model.wm.idleInhibit.reasons.isNotEmpty()) && model.status.battery == null
        GlyphIcon(if (cup) Glyph.COFFEE else Glyph.GRID, if (cup) colors.accent else colors.text, bar.iconSize.dp)
    }
}

// The bell: the notifications' history (a click), do not disturb (the middle button); a badge counts the new ones.
@Composable
internal fun NotificationsModule(bar: Bar, model: BarModel, colors: BarColors) {
    val center = model.notifications
    var x by remember { mutableStateOf(0.0) }
    val unread = center.history.unread
    val quiet = center.doNotDisturb
    val clicks = model.clicksOf(bar, "notifications", Clicks(click = { model.toggle(PopupKind.NOTIFICATIONS, bar, bar.originX + x) }, middle = { center.setDoNotDisturb(!quiet) }))
    Chip(colors, clicks, onHint = { on, mx ->
        model.hint(on, bar, bar.originX + mx, "notifications") {
            val other = center.otherDaemon?.takeIf { !center.serving }
            listOfNotNull(
                when {
                    other != null -> tr("Notifications go to %s — newm's own are off").replace("%s", verbatim(other))
                    unread > 0 -> tr("New notifications: %s").replace("%s", "$unread")
                    else -> "No new notifications"
                },
                if (quiet) "Do not disturb is on" else null,
                if ("middle" !in clicks.changed) "The middle button: do not disturb" else null,
            ).joinToString("\n")
        }
    }, onX = { x = it }) {
        Box {
            GlyphIcon(if (quiet) Glyph.BELL_OFF else Glyph.BELL, if (quiet) colors.dim else colors.text, bar.iconSize.dp)
            if (unread > 0 && !quiet) Box(
                Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-5).dp).height(14.dp).widthIn(min = 14.dp)
                    .background(colors.accent, ui().shapeXs).border(1.5.dp, colors.island.copy(alpha = 1f), ui().shapeXs)
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(if (unread > 9) "9+" else "$unread", style = TextStyle(color = onAccent(colors), fontSize = 8.5.sp, fontWeight = FontWeight.Bold))
            }
        }
    }
}
