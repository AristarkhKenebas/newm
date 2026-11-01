package newm.bar

import newm.ui.kit.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.caulis.log.Logger
import newm.Bar

private val log = Logger("bar")

/**
 * newm's bar: three islands — the wall and the focused window, the clock, the tray and the
 * computer's state — floating at the screen's edge, in the light or dark scheme. Each part
 * opens a popup on a click (the calendar, the volume, the network, the battery, the power
 * menu, a tray icon's menu).
 */
@Composable
fun IslandBar(bar: Bar, model: BarModel) {
    val colors = model.colorsFor(bar)
    val family = bar.fontFamily
    val style = bar.style
    // Texts alone on the wallpaper (minimal): a soft shadow keeps them readable on any picture.
    val shadow = if (style == "minimal") androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(
        if (colors.text.luminance() > 0.5f) Color.Black.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.7f), Offset(0f, 1f), 5f)) else TextStyle()
    val text = TextStyle(color = colors.text, fontSize = bar.fontSize.sp, fontFamily = family, fontWeight = FontWeight.Medium).merge(shadow)
    val pad = bar.margin.dp
    // solid, macos: one strip along the screen's edge, a hairline on its inner side; floating: one rounded bar in the gaps.
    // thread: as thin and see-through as it gets, its line fading out towards both ends.
    val thread = style == "thread"
    val strip = style == "solid" || style == "macos" || thread
    val edge = colors.edge
    val stripLook = if (!strip) Modifier else Modifier.background(colors.island).drawBehind {
        val y = if (bar.top) size.height - 0.5f else 0.5f
        if (thread) {
            drawLine(androidx.compose.ui.graphics.Brush.horizontalGradient(0f to Color.Transparent, 0.3f to edge, 0.7f to edge, 1f to Color.Transparent), Offset(0f, y), Offset(size.width, y), 1f)
        } else {
            drawLine(edge, Offset(0f, y), Offset(size.width, y), 1f)
        }
    }
    val barShape = RoundedCornerShape(bar.cornerRadius.dp)
    val floatingLook = if (style != "floating") Modifier else Modifier.kitSurface(colors, barShape, bar.cornerRadius.dp, ui().elevationLow, colors.island)
    Box(Modifier.fillMaxSize().then(stripLook).wheelMovesFocus(model, bar.top).padding(start = pad, end = pad, top = if (bar.top) pad else 0.dp, bottom = if (bar.top) 0.dp else pad)) {
        Box(Modifier.fillMaxWidth().height(bar.height.dp).then(floatingLook).padding(horizontal = if (strip || style == "floating") 4.dp else 0.dp)) {
            Row(Modifier.align(Alignment.CenterStart).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (bar.left.isNotEmpty()) Island(bar, colors, 0) { Modules(bar.left, bar, model, colors, text) }
            }
            if (bar.center.isNotEmpty()) Row(Modifier.align(Alignment.Center).fillMaxHeight()) {
                Island(bar, colors, 1) { Modules(bar.center, bar, model, colors, text) }
            }
            Row(Modifier.align(Alignment.CenterEnd).fillMaxHeight()) {
                if (bar.right.isNotEmpty()) Island(bar, colors, 2) { Modules(bar.right, bar, model, colors, text) }
            }
        }
    }
}

@Composable
private fun Modules(names: List<String>, bar: Bar, model: BarModel, colors: BarColors, text: TextStyle) {
    for (name in names) when (name) {
        "wall" -> {
            WallNumbers(bar, model, colors)
            if (model.wm.wallMapShown()) WallModule(bar, model, colors)
        }
        "orbits" -> WallOrbits(bar, model, colors)
        "window" -> WindowModule(bar, model, colors, text)
        "app" -> AppModule(bar, model, colors, text)
        "clock" -> ClockModule(bar, model, colors, text)
        "tray" -> TrayModule(bar, model, colors)
        "layout" -> LayoutModule(bar, model, colors, text)
        "bluetooth" -> BluetoothModule(bar, model, colors)
        "network" -> NetworkModule(bar, model, colors, text)
        "volume" -> VolumeModule(bar, model, colors, text)
        "battery" -> BatteryModule(bar, model, colors, text)
        "power" -> PowerModule(bar, model, colors)
        "menu" -> MenuModule(bar, model, colors)
        "quick" -> QuickModule(bar, model, colors)
        "notifications" -> NotificationsModule(bar, model, colors)
        "texts" -> TextsModule(bar, colors, text)
        "media" -> MediaModule(bar, model, colors, text)
        "cpu", "memory", "temperature" -> SystemModule(name, bar, model, colors, text)
        "screens" -> ScreensModule(bar, model, colors, text)
        "weather" -> WeatherModule(bar, model, colors, text)
        "focus" -> FocusModule(bar, model, colors, text)
        // A module registered from outside, one of the configuration's own, else the name as it is.
        else -> if (BarModules[name] != null) BarModules[name]!!(BarModuleScope(bar, model, colors, text)) else if (name in bar.modules) CustomModule(name, bar, model, colors, text) else Chip(colors) { BasicText(name, style = text) }
    }
}
