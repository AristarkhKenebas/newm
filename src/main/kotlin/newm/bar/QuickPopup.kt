package newm.bar

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import newm.ui.kit.*

// The bar's quick settings and colours popups.

/**
 * Quick settings, as Android 16 has them: the brightness, tall, on top; wide tiles (Wi-Fi,
 * Bluetooth, caffeine: the icon switches it, the words open more) and small round ones (dark
 * look, a screenshot, the clipboard, colours, keys, do not disturb, power saving). On: filled with the accent.
 * Which tiles, in which order, and tiles of one's own: quickSettings { tiles; tile(...) { } }.
 * Two wide ones make a row; a wide one alone shares its row with up to two small ones; other
 * small ones go five to a row.
 */
@Composable
internal fun QuickPopup(model: BarModel, popup: Popup, colors: BarColors, text: TextStyle) {
    val wm = model.wm
    val until = wm.caffeineUntil
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(until) {
        while (until != null) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(5000)
        }
    }
    val warming = newm.LocalWarmingUp.current
    LaunchedEffect(Unit) {
        if (!warming) {
            model.network.refresh(); model.bluetooth.refresh(); model.powerProfiles.refresh()
            val shown = confQuickTiles()
            if ("mic" in shown) model.sound.refresh()
            if ("media" in shown) model.media.start()
            if ("airplane" in shown) model.quickExtras.readAirplane()
        }
    }
    val caffeine = until != null && until > now
    // (The same test as the bar's: what the tile shows is what everything shows.)
    val dark = wm.caulis.colorSchemeNow == dev.caulis.core.appearance.ColorScheme.DARK
    val nm = model.network
    val bt = model.bluetooth
    val profiles = model.powerProfiles
    fun closeThen(action: () -> Unit) {
        model.close()
        // (A moment later: not the menu in a screenshot, nor its keys.)
        wm.caulis.after(220) { action() }
    }
    // Tiles of one's own: whether each is on (a command's answer comes later), asked again after a click.
    val custom = confQuickCustom()
    var asked by remember { mutableStateOf(0) }
    val commandSays = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(asked) {
        if (warming) return@LaunchedEffect // (no commands run while drawn ahead)
        for ((name, spec) in custom) {
            val check = (spec as? Map<*, *>)?.get("is_on") as? String ?: continue
            inBackground { val on = commandSucceeds(check); wm.caulis.post { commandSays[name] = on } }
        }
    }
    fun customOn(name: String): Boolean {
        @Suppress("UNUSED_VARIABLE") val again = asked
        return when (val check = (custom[name] as? Map<*, *>)?.get("is_on")) {
            null -> false
            is String -> commandSays[name] == true
            else -> runHook(check, null, { null }, "quick_settings.$name.is_on") == true
        }
    }
    fun customClick(name: String) {
        runAction((custom[name] as? Map<*, *>)?.get("on_click"), wm, "quick_settings.$name.on_click")
        asked++
        // (A command takes a moment: asked again a little later too.)
        wm.caulis.after(600) { asked++ }
    }
    val tiles = confQuickTiles().filter { name ->
        when (name) {
            "power_saver" -> "power-saver" in profiles.profiles
            "power_profile" -> profiles.profiles.isNotEmpty()
            "media" -> model.media.now != null
            "mic" -> model.sound.inputs.isNotEmpty()
            in QUICK_TILES, in MORE_QUICK_TILES -> true
            else -> name in custom
        }
    }
    fun wide(name: String) = name in setOf("wifi", "bluetooth", "caffeine", "media") ||
        (name !in QUICK_TILES && name !in MORE_QUICK_TILES && (custom[name] as? Map<*, *>)?.get("wide") == true)
    // The rows: two wide tiles; a wide one and up to two small ones; up to five small ones.
    val rows = ArrayList<List<String>>()
    var i = 0
    while (i < tiles.size) {
        val row = ArrayList<String>()
        if (wide(tiles[i])) {
            row += tiles[i++]
            if (i < tiles.size && wide(tiles[i])) row += tiles[i++]
            else while (i < tiles.size && !wide(tiles[i]) && row.size < 3) row += tiles[i++]
        } else while (i < tiles.size && !wide(tiles[i]) && row.size < 5) row += tiles[i++]
        rows += row
    }
    Column(Modifier.animateContentSize(newm.NewmAnimations.spec("popupsResize", 260, newm.NewmAnimations.FAST_OUT_SLOW_IN)),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // The screen's brightness (here, not with the battery: a computer without one has it too).
        model.status.brightness?.let { level ->
            // (The same slider as the volume's: one look for all of them.)
            Slider(Glyph.BRIGHTNESS, level / 100f, colors, text, "$level%", Modifier.padding(vertical = 2.dp)) { setBrightness(model, it) }
            Spacer(Modifier.height(2.dp))
        }
        // What does not work now is said here (the bar's sound shows it too, dimmed).
        model.status.volumeUnavailable?.let { why ->
            BasicText(tr("Sound is unavailable") + ": " + why, style = text.copy(color = colors.dim, fontSize = (text.fontSize.value - 1).sp), maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        for (row in rows) {
            val withWide = row.any(::wide)
            // (Beside a wide tile small ones are half as wide and as tall as it.)
            val smallWeight = if (withWide) 0.5f else 1f
            val smallHeight = if (withWide) 56.dp else 48.dp
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (name in row) when (name) {
                    "wifi" -> {
                        val ssid = nm.networks.firstOrNull { it.active }?.ssid
                        WideTile(model, if (nm.wifiEnabled) "wifi" else "wifi_off", "Wi-Fi", when {
                            nm.wired -> tr("Wired connection")
                            !nm.wifiEnabled -> tr("Off")
                            ssid != null -> ssid
                            else -> tr("Not connected")
                        }, nm.wifiEnabled, colors, text, Modifier.weight(1f), onOpen = { model.toggle(PopupKind.NETWORK, popup.bar, popup.anchorX) }) { nm.setWifi(!nm.wifiEnabled) }
                    }
                    "bluetooth" -> {
                        val device = bt.devices.firstOrNull { it.connected }?.name
                        WideTile(model, if (bt.powered) "bluetooth" else "bluetooth_disabled", "Bluetooth", when {
                            !bt.powered -> tr("Off")
                            device != null -> device
                            else -> tr("On")
                        }, bt.powered, colors, text, Modifier.weight(1f), onOpen = { model.toggle(PopupKind.BLUETOOTH, popup.bar, popup.anchorX) }) { bt.switchPower(!bt.powered) }
                    }
                    "caffeine" -> WideTile(model, "coffee", "Caffeine", when {
                        // (Off, but a program keeps the screen on: which one.)
                        !caffeine && wm.idleInhibit.reasons.isNotEmpty() -> newm.idleReasonsText(wm.idleInhibit.reasons)
                        !caffeine -> tr("Off")
                        until == Long.MAX_VALUE -> tr("On")
                        else -> tr("%s more").replace("%s", hoursOf(((until - now) / 60_000L).toInt() + 1))
                    }, caffeine, colors, text, Modifier.weight(1f), onOpen = { popup.expanded = if (popup.expanded == "caffeine") null else "caffeine" }) { wm.caffeine(if (caffeine) null else 0) }
                    "dark" -> SmallTile(model, if (dark) "dark_mode" else "light_mode", dark, colors, Modifier.weight(smallWeight), height = smallHeight) {
                        newm.ColorChoice.choose(wm.caulis, if (dark) dev.caulis.core.appearance.ColorScheme.LIGHT else dev.caulis.core.appearance.ColorScheme.DARK)
                        wm.caulis.applySettings()
                    }
                    "screenshot" -> SmallTile(model, "screenshot_region", false, colors, Modifier.weight(smallWeight), height = smallHeight) { closeThen { wm.screenshot() } }
                    "clipboard" -> SmallTile(model, "content_paste", false, colors, Modifier.weight(smallWeight), height = smallHeight) { closeThen { wm.toggleClipboard() } }
                    "colors" -> SmallTile(model, "palette", false, colors, Modifier.weight(smallWeight), height = smallHeight) { model.toggle(PopupKind.COLORS, popup.bar, popup.anchorX) }
                    "keys" -> SmallTile(model, "keyboard", false, colors, Modifier.weight(smallWeight), height = smallHeight) { closeThen { wm.toggleKeyHelp() } }
                    // Do not disturb: no notifications' cards (the history behind the bell keeps them).
                    "dnd" -> SmallTile(model, "do_not_disturb_on", model.notifications.doNotDisturb, colors, Modifier.weight(smallWeight), height = smallHeight) {
                        model.notifications.setDoNotDisturb(!model.notifications.doNotDisturb)
                    }
                    // Power saving, and back to the profile it came from.
                    "power_saver" -> {
                        val saving = profiles.active == "power-saver"
                        SmallTile(model, "energy_savings_leaf", saving, colors, Modifier.weight(smallWeight), height = smallHeight) { profiles.toggleSaver() }
                    }
                    // What plays (MPRIS): the icon plays or pauses, the words go to the next one.
                    "media" -> model.media.now?.let { m ->
                        WideTile(model, if (m.playing) "pause" else "play_arrow", verbatim(m.title.ifBlank { m.identity }), verbatim(m.artist.ifBlank { m.identity }), m.playing, colors, text,
                            Modifier.weight(1f), onOpen = if (m.canNext) { { model.media.press("Next") } } else null) { model.media.press("PlayPause") }
                    }
                    // The microphone off and on (the default input).
                    "mic" -> {
                        val input = model.sound.inputs.firstOrNull { it.isDefault } ?: model.sound.inputs.firstOrNull()
                        val muted = input?.muted == true
                        SmallTile(model, if (muted) "mic_off" else "mic", !muted, colors, Modifier.weight(smallWeight), height = smallHeight) {
                            input?.let { model.sound.toggleMute(it, output = false) }
                        }
                    }
                    // The night light: the screen warmer (quickSettings { nightLight }), and back.
                    "night_light" -> SmallTile(model, "nightlight", model.quickExtras.nightLight, colors, Modifier.weight(smallWeight), height = smallHeight) {
                        model.quickExtras.toggleNightLight()
                    }
                    // Airplane mode: rfkill's state, read; the click runs quickSettings { airplaneCommand }.
                    "airplane" -> SmallTile(model, "flight", model.quickExtras.airplane, colors, Modifier.weight(smallWeight), height = smallHeight) {
                        model.quickExtras.toggleAirplane()
                    }
                    // A screen recording: quickSettings { recordCommand } runs until the second click.
                    "record" -> SmallTile(model, "screen_record", model.quickExtras.recording, colors, Modifier.weight(smallWeight), height = smallHeight) {
                        model.quickExtras.toggleRecording()
                    }
                    // The power profile: the next one (power saver, balanced, performance).
                    "power_profile" -> SmallTile(model, when (profiles.active) { "power-saver" -> "energy_savings_leaf"; "performance" -> "bolt"; else -> "balance" },
                        profiles.active != "balanced", colors, Modifier.weight(smallWeight), height = smallHeight) {
                        val all = profiles.profiles
                        if (all.isNotEmpty()) profiles.use(all[(all.indexOf(profiles.active) + 1) % all.size])
                    }
                    else -> (custom[name] as? Map<*, *>)?.let { spec ->
                        val icon = spec["icon"] as? String ?: "settings"
                        val on = customOn(name)
                        if (wide(name)) WideTile(model, icon, (spec["label"] as? String) ?: name, tr(if (on) "On" else "Off"), on, colors, text, Modifier.weight(1f)) { customClick(name) }
                        else SmallTile(model, icon, on, colors, Modifier.weight(smallWeight), height = smallHeight) { customClick(name) }
                    }
                }
            }
            // The caffeine's times, below its row.
            if ("caffeine" in row && popup.expanded == "caffeine") Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val left = if (caffeine && until != Long.MAX_VALUE) ((until - now) / 60_000L).toInt() + 1 else -1
                // caffeine { choices }: minutes, 0 for until turned off; the one chosen is the shortest that still covers what is left.
                val choices = confCaffeineChoices().filter { it >= 0 }.distinct()
                val timed = choices.filter { it > 0 }.sorted()
                for (minutes in choices) {
                    val shorter = timed.lastOrNull { it < minutes } ?: 0
                    val chosen = caffeine && if (minutes == 0) until == Long.MAX_VALUE else left in (shorter + 1)..minutes
                    Chip(caffeineLabel(minutes), chosen, colors, text, Modifier.weight(1f)) { wm.caffeine(if (chosen) null else minutes) }
                }
            }
        }
    }
}

// A caffeine time's words: "30 min", "1 h", "∞" (until turned off).
internal fun caffeineLabel(minutes: Int): String = when {
    minutes <= 0 -> "∞"
    minutes % 60 == 0 -> "${minutes / 60} h"
    minutes > 60 -> "${minutes / 60} h ${minutes % 60} min"
    else -> "$minutes min"
}

// A wide tile and a small one of quick settings, with newm's icons by name.
@Composable
internal fun WideTile(model: BarModel, symbol: String, title: String, state: String, on: Boolean, colors: BarColors, text: TextStyle, modifier: Modifier,
                     onOpen: (() -> Unit)? = null, onToggle: () -> Unit) =
    QuickTile(tr(title), state, on, colors, text, modifier, onOpen, onToggle) { tint -> NamedIcon(symbol, tint, 20.dp, model) }

@Composable
internal fun SmallTile(model: BarModel, symbol: String, on: Boolean, colors: BarColors, modifier: Modifier, height: androidx.compose.ui.unit.Dp = 48.dp, onClick: () -> Unit) =
    QuickIconTile(on, colors, modifier, height, onClick) { tint -> NamedIcon(symbol, tint, 22.dp, model) }

/** What the battery does, in words (translated): charging and how long, held, how long it lasts. */
internal fun batteryWords(b: Battery): String {
    val minutes = b.minutesLeft
    return when {
        b.full -> tr("Fully charged")
        b.charging && minutes != null -> tr("Charging · full in %s").replace("%s", hoursOf(minutes))
        b.charging -> tr("Charging")
        b.plugged -> tr("Plugged in · held at its charge limit")
        minutes != null -> tr("%s left").replace("%s", hoursOf(minutes))
        else -> tr("On battery")
    }
}

internal fun hoursOf(minutes: Int): String = tr(if (minutes >= 60) "${minutes / 60} h ${minutes % 60} min" else "$minutes min")

// --- colours ---------------------------------------------------------------------------------

/** The colours: made from the wallpaper in one of five styles (as a Pixel's), or the classic Nord ones; a palette's code to copy. */
@Composable
internal fun ColorsPopup(model: BarModel, colors: BarColors, text: TextStyle) {
    val seed = model.wm.wallpaperSeed
    val (source, style) = NewmColors.setting()
    val dark = model.scheme == dev.caulis.core.appearance.ColorScheme.DARK
    Column {
        SheetHeader("Colors", colors, text) {
            model.palette?.let { p -> Button("Copy code", colors, text, small = true) { model.wm.caulis.desktop.copyText?.invoke(p.code); model.toast("Palette copied: ${verbatim(p.code)}") } }
        }
        val styles = listOf(
            dev.caulis.core.appearance.PaletteStyle.TONAL_SPOT to "Tonal",
            dev.caulis.core.appearance.PaletteStyle.VIBRANT to "Vibrant",
            dev.caulis.core.appearance.PaletteStyle.EXPRESSIVE to "Expressive",
            dev.caulis.core.appearance.PaletteStyle.NEUTRAL to "Neutral",
            dev.caulis.core.appearance.PaletteStyle.MONOCHROME to "Monochrome",
        )
        for ((s, name) in styles) {
            val palette = seed?.let { dev.caulis.core.appearance.Palette(it, s) }
            ListRow(name, colors, text, subtitle = if (seed == null) "The wallpaper is not read yet" else "From the wallpaper",
                selected = source == "wallpaper" && style == s, enabled = seed != null,
                onClick = { NewmColors.choose("wallpaper:${s.name.lowercase()}"); model.refreshPalette() },
                leading = { palette?.let { Swatches(it.scheme(dark)) } })
        }
        ListRow("Jadefire", colors, text, subtitle = "newm's own look: jade, amber, ember", selected = source == "jadefire",
            onClick = { NewmColors.choose("jadefire"); model.refreshPalette() },
            leading = { Swatches(null, NewmThemes.JADEFIRE) })
        ListRow("Glacier", colors, text, subtitle = "newm's own look: glacier blue, pale ice, frost", selected = source == "glacier",
            onClick = { NewmColors.choose("glacier"); model.refreshPalette() },
            leading = { Swatches(null, GLACIER) })
        ListRow("Classic", colors, text, subtitle = "newm's Nord colours", selected = source == "nord" || source == "classic",
            onClick = { NewmColors.choose("nord"); model.refreshPalette() },
            leading = { Swatches(null) })
    }
}

// Four colours of a scheme (or Nord's) in a little square.
@Composable
internal fun Swatches(scheme: dev.caulis.core.appearance.PaletteScheme?, look: NewmTheme? = null) {
    fun c(x: dev.caulis.render.Color) = androidx.compose.ui.graphics.Color(x.red, x.green, x.blue)
    val four = scheme?.let { listOf(c(it.primary), c(it.secondary), c(it.tertiary), c(it.surfaceContainer)) }
        ?: look?.let { listOf(it.dark.accent, it.dark.warning, it.dark.danger, it.dark.island.copy(alpha = 1f)) }
        ?: listOf(androidx.compose.ui.graphics.Color(0xFF88C0D0), androidx.compose.ui.graphics.Color(0xFF5E81AC), androidx.compose.ui.graphics.Color(0xFFB48EAD), androidx.compose.ui.graphics.Color(0xFFECEFF4))
    androidx.compose.foundation.Canvas(Modifier.size(20.dp)) {
        val h = size.width / 2
        val r = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
        four.forEachIndexed { k, color ->
            drawRoundRect(color, androidx.compose.ui.geometry.Offset((k % 2) * h, (k / 2) * h), androidx.compose.ui.geometry.Size(h - 1, h - 1), r)
        }
    }
}
