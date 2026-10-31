package newm.bar

import newm.ui.kit.*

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// --- Wi-Fi ---------------------------------------------------------------------------------------

/** Wi-Fi from the bar: on and off, the networks in reach (more than five scroll), a password asked for in a window of its own. */
@Composable
internal fun WifiPopup(model: BarModel, popup: Popup, colors: BarColors, text: TextStyle) {
    val nm = model.network
    // (Not while drawn ahead at the start: no scan at every login.)
    val warming = newm.LocalWarmingUp.current
    LaunchedEffect(Unit) { if (!warming) { nm.refresh(); if (nm.wifiEnabled && confScanOnOpen()) nm.scan() } }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SheetHeader("Wi-Fi", colors, text) {
            if (nm.wifiEnabled) IconButton(Glyph.REFRESH, colors, spinning = nm.scanning) { nm.scan() }
            Spacer(Modifier.width(10.dp))
            Toggle(nm.wifiEnabled, colors) { nm.setWifi(it) }
        }
        if (!nm.available) return@Column Note("NetworkManager is not running.", colors, text)
        nm.problem?.let { BasicText(tr(it), style = text.copy(color = colors.danger, fontSize = ui().label), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) }
        if (nm.wired) TileRow(Glyph.WIRED, "Wired connection", colors, text, subtitle = "Connected", active = true)
        if (!nm.wifiEnabled) return@Column Note("Wi-Fi is off.", colors, text)
        if (nm.networks.isEmpty()) return@Column Note("Looking for networks…", colors, text)
        ScrollingRows(colors, nm.networks.size + if (popup.expanded != null) 1 else 0) {
            for (n in nm.networks) {
                val connecting = nm.connecting == n.ssid
                val open = popup.expanded == n.ssid
                TileRow(
                    Glyph.WIFI, verbatim(n.ssid), colors, text,
                    subtitle = when {
                        connecting -> "Connecting…"
                        n.active -> "Connected"
                        n.known -> "Saved"
                        n.secure -> null
                        else -> "Open network"
                    },
                    active = n.active, level = n.strength / 100f, expanded = open, busy = connecting,
                    onClick = {
                        when {
                            n.active || n.known -> popup.expanded = if (open) null else n.ssid
                            nm.needsPassword(n) -> model.askPassword(n)
                            else -> nm.connect(n)
                        }
                    },
                    trailing = { if (n.secure) GlyphIcon(Glyph.LOCK, colors.dim, 13.dp) },
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (n.active) Button("Disconnect", colors, text) { nm.disconnect(); popup.expanded = null }
                        else Button("Connect", colors, text, PillKind.PRIMARY) { nm.connect(n); popup.expanded = null }
                        Button("Forget", colors, text, PillKind.DANGER, glyph = Glyph.TRASH) { nm.forget(n); popup.expanded = null }
                    }
                }
            }
        }
    }
}

@Composable
private fun Note(words: String, colors: BarColors, text: TextStyle) {
    BasicText(tr(words), style = text.copy(color = colors.dim), modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp))
}

// --- Bluetooth -----------------------------------------------------------------------------------

/** Bluetooth from the bar: on and off, your devices, finding and pairing new ones. */
@Composable
internal fun BluetoothPopup(model: BarModel, popup: Popup, colors: BarColors, text: TextStyle) {
    val bt = model.bluetooth
    val warming = newm.LocalWarmingUp.current
    LaunchedEffect(Unit) { if (!warming) bt.refresh() }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SheetHeader("Bluetooth", colors, text) {
            if (bt.powered) IconButton(Glyph.REFRESH, colors, spinning = bt.scanning) { bt.scan() }
            Spacer(Modifier.width(10.dp))
            Toggle(bt.powered, colors) { bt.switchPower(it) }
        }
        bt.problem?.let { BasicText(tr(it), style = text.copy(color = colors.danger, fontSize = ui().label), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) }
        if (!bt.powered) return@Column Note("Bluetooth is off.", colors, text)
        val paired = bt.devices.filter { it.paired }
        val found = bt.devices.filter { !it.paired }
        ScrollingRows(colors, bt.devices.size + (if (found.isNotEmpty() || bt.scanning) 1 else 0) + (if (popup.expanded != null) 1 else 0)) {
            if (paired.isNotEmpty()) SectionTitle("Your devices", colors, text)
            for (d in paired) DeviceRow(model, popup, d, colors, text)
            if (bt.scanning || found.isNotEmpty()) SectionTitle(if (bt.scanning) "Nearby (looking…)" else "Nearby", colors, text)
            for (d in found) DeviceRow(model, popup, d, colors, text)
        }
        if (paired.isEmpty() && found.isEmpty() && !bt.scanning) Note("No devices yet: the refresh button above looks for them.", colors, text)
    }
}

@Composable
private fun DeviceRow(model: BarModel, popup: Popup, d: BluetoothDevice, colors: BarColors, text: TextStyle) {
    val bt = model.bluetooth
    val busy = bt.busy == d.path
    val open = popup.expanded == d.path
    TileRow(
        glyphOfDevice(d.icon), verbatim(d.name), colors, text,
        subtitle = when {
            busy && d.connected -> "Disconnecting…"
            busy -> if (d.paired) "Connecting…" else "Pairing…"
            d.connected -> d.battery?.let { "Connected · battery ${verbatim("$it%")}" } ?: "Connected"
            d.paired -> null
            else -> "Click to pair"
        },
        active = d.connected, expanded = open, busy = busy,
        onClick = { if (d.paired) popup.expanded = if (open) null else d.path else bt.connect(d) },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (d.connected) Button("Disconnect", colors, text) { bt.disconnect(d); popup.expanded = null }
            else Button("Connect", colors, text, PillKind.PRIMARY) { bt.connect(d); popup.expanded = null }
            Button("Forget", colors, text, PillKind.DANGER, glyph = Glyph.TRASH) { bt.forget(d); popup.expanded = null }
        }
    }
}

// sound { maxVolume = 150 }: how loud the volume's slider goes (100..150; past 100 the sound is amplified).
private val confMaxVolume = newm.configuredValue("sound.max_volume", 150)

/** How loud the output may be set (percent, 100..150): the slider's end, and the wheel's and keys' too. */
internal fun maxVolume(): Int = confMaxVolume().coerceIn(100, 150)

// --- sound ---------------------------------------------------------------------------------------

/** Sound from the bar: the volume and the device it plays on; the microphone and the device it hears with. */
@Composable
internal fun SoundPopup(model: BarModel, colors: BarColors, text: TextStyle) {
    val sound = model.sound
    val warming = newm.LocalWarmingUp.current
    LaunchedEffect(Unit) { if (!warming) sound.refresh() }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val out = sound.outputs.firstOrNull { it.isDefault } ?: sound.outputs.firstOrNull()
        SheetHeader("Sound", colors, text)
        if (out == null) return@Column Note("No sound device", colors, text)
        LevelRow(Glyph.SPEAKER, out.volume, out.muted, colors, text, onMute = { sound.toggleMute(out, true) }, max = maxVolume()) { sound.setVolume(out, it, true) }
        DevicePicker(out, sound.outputs, { it.description }, { outputGlyph(it.description) }, { it.isDefault }, colors, text) { sound.use(it, true) }
        val mic = sound.inputs.firstOrNull { it.isDefault } ?: sound.inputs.firstOrNull()
        if (mic != null) {
            SectionTitle("Microphone", colors, text)
            LevelRow(Glyph.MIC, mic.volume, mic.muted, colors, text, onMute = { sound.toggleMute(mic, false) }) { sound.setVolume(mic, it, false) }
            DevicePicker(mic, sound.inputs, { it.description }, { inputGlyph(it.description) }, { it.isDefault }, colors, text) { sound.use(it, false) }
        }
    }
}

// What kind of input a device's name says it is.
private fun inputGlyph(name: String): Glyph {
    val n = name.lowercase()
    return when {
        "headset" in n || "buds" in n || "bluez" in n || "headphone" in n -> Glyph.HEADPHONES
        "camera" in n || "webcam" in n -> Glyph.CAMERA
        else -> Glyph.MIC
    }
}

// What kind of output a device's name says it is.
private fun outputGlyph(name: String): Glyph {
    val n = name.lowercase()
    return when {
        "headphone" in n || "headset" in n || "buds" in n || "bluez" in n || "airpods" in n -> Glyph.HEADPHONES
        "hdmi" in n || "displayport" in n -> Glyph.MONITOR
        else -> Glyph.SPEAKER_DEVICE
    }
}

// A device to choose: its picture, its name, a check on the one in use.
@Composable
private fun DeviceChoice(name: String, glyph: Glyph, chosen: Boolean, colors: BarColors, text: TextStyle, onClick: () -> Unit) {
    ListRow(verbatim(name), colors, text, selected = chosen, onClick = onClick,
        leading = { GlyphIcon(glyph, if (chosen) colors.accent else colors.dim, 16.dp) },
        trailing = { if (chosen) GlyphIcon(Glyph.CHECK, colors.accent, 14.dp) })
}

// A level: a Pixel's wide slider, its icon inside (a click on it mutes), the percent at the right.
@Composable
private fun LevelRow(glyph: Glyph, percent: Int, muted: Boolean, colors: BarColors, text: TextStyle, onMute: (() -> Unit)?, max: Int = 100, onSet: (Int) -> Unit) {
    var live by remember { mutableStateOf<Int?>(null) }
    Slider(glyph, percent / 100f, colors, text, "${live ?: percent}%", Modifier.padding(vertical = 2.dp), dim = muted, max = max / 100f, onIcon = onMute) { level ->
        val p = Math.round(level * 100)
        live = p
        onSet(p)
    }
}

// --- battery and power profiles ----------------------------------------------------------------------

@Composable
internal fun BatteryAndPowerPopup(model: BarModel, popup: Popup, colors: BarColors, text: TextStyle) {
    val b = model.status.battery
    val profiles = model.powerProfiles
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (b != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(48.dp)) {
            GlyphIcon(Glyph.BATTERY, colors.text, 38.dp, level = b.percent / 100f, bolt = b.plugged,
                accent = if (b.charging || b.full) colors.accent else if (b.percent <= confBatteryLow()) colors.warning else colors.text)
            Spacer(Modifier.width(12.dp))
            Column {
                BasicText(tr("${b.percent}%"), style = text.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold))
                BasicText(batteryWords(b), style = text.copy(color = colors.dim, fontSize = ui().label))
            }
        }
        if (b != null) Row(Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(tr("Percent at the bar"), style = text, modifier = Modifier.weight(1f))
            Toggle(model.batteryPercent ?: popup.bar.showPercent, colors) { model.showBatteryPercent(it) }
        }
        if (profiles.profiles.isNotEmpty()) {
            SectionTitle("Power mode", colors, text)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (p in profiles.profiles) {
                    val (glyph, name) = when (p) {
                        "power-saver" -> Glyph.LEAF to "Power saver"
                        "balanced" -> Glyph.GAUGE to "Balanced"
                        "performance" -> Glyph.BOLT to "Performance"
                        else -> Glyph.POWER to verbatim(p)
                    }
                    Tile(glyph, name, p == profiles.active, colors, text, Modifier.weight(1f)) { profiles.use(p) }
                }
            }
        }
    }
}

// --- quick actions --------------------------------------------------------------------------
