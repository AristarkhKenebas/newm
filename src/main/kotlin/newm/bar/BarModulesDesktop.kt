package newm.bar

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.caulis.log.Logger
import newm.Bar
import newm.Layout
import newm.ui.kit.*

// The bar's modules about the desktop: the wall, the window, the clock, the tray, the keyboard layout.

private val log = Logger("bar")

// The wall: each window a tile, the focused one in the accent colour, the screen's part outlined.
@Composable
internal fun WallModule(bar: Bar, model: BarModel, colors: BarColors) {
    val wall = bar.wall
    val mapH = (bar.height - 16).coerceAtLeast(10).toFloat()
    val unit = mapH / wall.height
    val mapW = (wall.width * unit * wall.aspect).coerceIn(mapH * 0.8f, mapH * 5f)
    val clicks = model.clicksOf(bar, "wall", Clicks(click = { model.wm.toggleOverview() }, scroll = { dy -> val n = model.notches("${bar.top}/wall", dy); repeat(Math.abs(n)) { model.wm.cycleViews(if (n > 0) 1 else -1) } }))
    Chip(colors, clicks, onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "wall") { if (clicks.changed.isEmpty()) "All windows · the wheel goes through them" else "All windows" } }) {
        // Its size glides as the wall grows; the part in view glides over it.
        val shownW by animateFloatAsState(mapW, newm.NewmAnimations.spec("toggles", 160))
        val spec = newm.NewmAnimations.spec<Float>("toggles", 160)
        val vx by animateFloatAsState(wall.view?.x ?: 0f, spec)
        val vy by animateFloatAsState(wall.view?.y ?: 0f, spec)
        val vw by animateFloatAsState(wall.view?.w ?: wall.width, spec)
        val vh by animateFloatAsState(wall.view?.h ?: wall.height, spec)
        Canvas(Modifier.width(shownW.dp).height(mapH.dp)) {
            val sx = size.width / wall.width
            val sy = size.height / wall.height
            val r = CornerRadius(ui().radiusXs.dp.toPx() * 0.5f)
            val gap = 1.dp.toPx()
            // The wall itself, faint: a bed the windows lie on.
            drawRoundRect(colors.fill, Offset.Zero, size, CornerRadius(ui().radiusXs.dp.toPx()))
            for (t in wall.tiles) {
                val at = Offset(t.x * sx + gap, t.y * sy + gap)
                val tile = Size((t.w * sx - 2 * gap).coerceAtLeast(2.dp.toPx()), (t.h * sy - 2 * gap).coerceAtLeast(2.dp.toPx()))
                if (t.focused && ui().gradientLevels) drawRoundRect(androidx.compose.ui.graphics.Brush.linearGradient(listOf(colors.accent, colors.warning), at, Offset(at.x + tile.width, at.y + tile.height)), at, tile, r)
                else drawRoundRect(if (t.focused) colors.accent else colors.text.copy(alpha = 0.26f), at, tile, r)
            }
            if (wall.view != null) {
                val at = Offset(vx * sx, vy * sy)
                val frame = Size(vw * sx, vh * sy)
                drawRoundRect(colors.accent.copy(alpha = 0.10f), at, frame, CornerRadius(ui().radiusXs.dp.toPx()))
                drawRoundRect(colors.accent.copy(alpha = 0.9f), at, frame, CornerRadius(ui().radiusXs.dp.toPx()), style = Stroke(1.dp.toPx()))
            }
        }
    }
}

// The focused window: its icon and its title.
@Composable
internal fun WindowModule(bar: Bar, model: BarModel, colors: BarColors, text: TextStyle) {
    val focused = bar.focused
    var icon by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    // (The icon's name is looked up away from the compositor's thread; a late one of a window no longer focused is dropped.)
    val shownFor = remember { java.util.concurrent.atomic.AtomicReference("") }
    LaunchedEffect(focused.appId) {
        icon = null
        val appId = focused.appId
        shownFor.set(appId)
        if (appId.isNotEmpty()) IconTheme.loadApp(appId, TRAY_ICON_PIXELS, post = { model.wm.caulis.post { it() } }) { picture ->
            if (shownFor.get() == appId) icon = picture else log.trace { "The icon of $appId came late: not shown" }
        }
    }
    val clicks = model.clicksOf(bar, "window", Clicks(click = { model.wm.toggleOverview() }, middle = { model.wm.closeFocusedView() }))
    Chip(colors, clicks, onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "window") { focused.title.takeIf { it.isNotEmpty() }?.let(::verbatim) ?: "No window" } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon?.let {
                Image(it, null, Modifier.size(16.dp), filterQuality = FilterQuality.High)
                Spacer(Modifier.width(7.dp))
            }
            BasicText(
                focused.title.ifEmpty { if (focused.appId.isEmpty()) tr("Desktop") else focused.appId },
                style = text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = bar.titleWidth.dp),
            )
        }
    }
}

// The focused program's name, in bold (a menu bar's first word); a click shows every window.
@Composable
internal fun AppModule(bar: Bar, model: BarModel, colors: BarColors, text: TextStyle) {
    val appId = bar.focused.appId
    LaunchedEffect(appId) { newm.AppNames.ask(appId, model.wm) }
    val clicks = model.clicksOf(bar, "app", Clicks(click = { model.wm.toggleOverview() }, middle = { model.wm.closeFocusedView() }))
    Chip(colors, clicks) {
        BasicText(
            if (appId.isEmpty()) tr("Desktop") else newm.AppNames.nameOf(appId),
            style = text.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = bar.titleWidth.dp),
        )
    }
}

@Composable
internal fun ClockModule(bar: Bar, model: BarModel, colors: BarColors, text: TextStyle) {
    var x by remember { mutableStateOf(0.0) }
    val clicks = model.clicksOf(bar, "clock", Clicks(click = { model.toggle(PopupKind.CALENDAR, bar, bar.originX + x) }))
    Chip(colors, clicks, onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "clock") { bar.clockHint.takeIf { it.isNotBlank() }?.let { verbatim(model.clock(it)) } ?: "" } }, onX = { x = it }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(model.clock(bar.clockPattern), style = text.copy(fontWeight = FontWeight.SemiBold))
            if (bar.datePattern.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                BasicText(model.clock(bar.datePattern), style = text.copy(color = colors.dim, fontWeight = FontWeight.Normal))
            }
        }
    }
}

@Composable
internal fun TrayModule(bar: Bar, model: BarModel, colors: BarColors) {
    val hidden = bar.trayHide.map { it.lowercase() }
    val items = model.tray.items.filter { item ->
        (item.status != "Passive" || bar.showPassive) &&
            hidden.none { h -> h.isNotEmpty() && (item.id.lowercase().contains(h) || item.title.lowercase().contains(h) || item.service.lowercase().contains(h)) }
    }
    for (item in items) {
        var x by remember(item) { mutableStateOf(0.0) }
        fun screenX() = (bar.originX + x).toInt()
        fun screenY() = bar.place()?.let { if (bar.top) it.y + it.height else it.y } ?: 0
        val showMenu = { model.toggle(PopupKind.TRAY_MENU, bar, bar.originX + x, item) }
        Chip(
            colors,
            onX = { x = it },
            onPrimary = { model.close(); model.tray.activate(item, screenX(), screenY(), showMenu) },
            onSecondary = { if (model.tray.hasMenu(item)) showMenu() else model.tray.contextMenu(item, screenX(), screenY()) },
            onMiddle = { model.tray.secondaryActivate(item, screenX(), screenY()) },
            onScroll = { dy -> val n = model.notches("tray/${item.key}", dy); if (n != 0) model.tray.scroll(item, n) },
            onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, item) { verbatim(item.tooltip.ifBlank { item.title }) } },
        ) {
            val picture = item.icon
            if (picture != null) {
                Image(picture, item.title, Modifier.size(bar.iconSize.dp), filterQuality = FilterQuality.High)
            } else {
                // No picture (yet): the program's first letter.
                Box(Modifier.size(bar.iconSize.dp).background(colors.accent.copy(alpha = 0.3f), ui().shapeXs), contentAlignment = Alignment.Center) {
                    BasicText(item.title.take(1).uppercase().ifEmpty { "•" }, style = TextStyle(color = colors.text, fontSize = ui().caption, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

// The keyboard layout ("EN", "RU"): a click or the wheel switches it.
@Composable
internal fun LayoutModule(bar: Bar, model: BarModel, colors: BarColors, text: TextStyle) {
    val name = bar.keyboardLayout
    if (name.isEmpty()) return
    val caulis = model.wm.caulis
    val clicks = model.clicksOf(bar, "layout", Clicks(click = { caulis.switchKeyboardLayout(caulis.keyboardLayoutNow + 1); bar.look() },
        scroll = { dy ->
            val n = model.notches("${bar.top}/layout", dy)
            if (n != 0) {
                caulis.switchKeyboardLayout(caulis.keyboardLayoutNow + n)
                bar.look()
            }
        }))
    Chip(colors, clicks, onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "layout") {
        val names = verbatim(caulis.keyboardLayoutNames.joinToString(" · "))
        if ("click" in clicks.changed) "Keyboard: $names" else "Keyboard: $names (a click switches)"
    } }) {
        BasicText(name, style = text.copy(fontWeight = FontWeight.SemiBold, fontSize = (bar.fontSize - 1).sp))
    }
}

// The screens of the wall (screens { }): a dot for each, the one in view lit; a click goes to one.
@Composable
internal fun ScreensModule(bar: Bar, model: BarModel, colors: BarColors, text: TextStyle) {
    val (count, now) = bar.screens
    if (count <= 0) return
    Chip(colors, model.clicksOf(bar, "screens", Clicks(scroll = { dy -> val n = model.notches("${bar.top}/screens", dy); if (n != 0) model.wm.focusScreen(n) })),
        onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "screens") { tr("Screen %s").replace("%s", "${now + 1} / $count") } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            for (k in 0 until count) {
                val on = k == now
                Box(
                    Modifier.padding(horizontal = 2.dp).width(if (on) 18.dp else 12.dp).height(10.dp)
                        .background(if (on) colors.accent else colors.text.copy(alpha = 0.28f), ui().shapeXs)
                        .onClick { if (k != now) model.wm.focusScreen(k - now) },
                )
            }
        }
    }
}

// The menu's button: three lines; a click opens the launcher (again: closes it).
@Composable
internal fun MenuModule(bar: Bar, model: BarModel, colors: BarColors) {
    Chip(colors, model.clicksOf(bar, "menu", Clicks(click = { model.wm.enterLauncherOverlay() })), onHint = { on, mx -> model.hint(on, bar, bar.originX + mx, "menu") { tr("Programs") } }) {
        GlyphIcon(Glyph.MENU, colors.text, (bar.iconSize + 1).dp)
    }
}

// The configuration's own texts (texts { ... }), each a part of its own.
@Composable
internal fun TextsModule(bar: Bar, colors: BarColors, text: TextStyle) {
    for (t in bar.texts.filter { it.isNotBlank() }) Chip(colors) { BasicText(t, style = text, maxLines = 1) }
}

/**
 * A module of the configuration's own (topBar { module("name") { } }): its icon and its text
 * (asked every few seconds), and what its clicks and wheel do. Nothing to show: not there.
 */
@Composable
internal fun CustomModule(name: String, bar: Bar, model: BarModel, colors: BarColors, text: TextStyle) {
    val spec = bar.modules[name] as? Map<*, *> ?: return
    val shown = model.moduleTexts[name].orEmpty()
    val icon = spec["icon"] as? String
    if (shown.isEmpty() && icon.isNullOrBlank()) return
    val wm = model.wm
    val where = "${if (bar.top) "top" else "bottom"}_bar.modules.$name"
    fun action(key: String): (() -> Unit)? = spec[key]?.let { a -> { runAction(a, wm, "$where.$key") } }
    // The wheel: on_scroll gets the notches (down: more), else on_scroll_up / on_scroll_down.
    val onScroll = spec["on_scroll"]
    val up = spec["on_scroll_up"]
    val down = spec["on_scroll_down"]
    val scroll: ((Float) -> Unit)? = if (onScroll == null && up == null && down == null) null else { dy ->
        val steps = model.notches("${bar.top}/$name/own", dy)
        if (steps != 0) {
            @Suppress("UNCHECKED_CAST")
            when (onScroll) {
                null -> repeat(Math.abs(steps).coerceAtMost(5)) { runAction(if (steps > 0) down else up, wm, "$where.scroll") }
                is newm.LuaCallable -> runCatching { onScroll(steps) }.onFailure { log.warn("$where.on_scroll failed: $it") }
                is Function2<*, *, *> -> runCatching { (onScroll as (newm.Layout, Int) -> Unit)(wm.forConfigured(), steps) }.onFailure { log.warn("$where.on_scroll failed: $it") }
                else -> log.warn("$where.on_scroll: a function of the notches is wanted")
            }
        }
    }
    val clicks = model.clicksOf(bar, name, Clicks(click = action("on_click"), right = action("on_right"), middle = action("on_middle"), scroll = scroll))
    Chip(colors, clicks) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!icon.isNullOrBlank()) {
                NamedIcon(icon, colors.text, bar.iconSize.dp, model)
                if (shown.isNotEmpty()) Spacer(Modifier.width(6.dp))
            }
            if (shown.isNotEmpty()) BasicText(shown, style = text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = bar.titleWidth.dp))
        }
    }
}
