package newm

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.caulis.core.Monitor
import dev.caulis.geometry.Rect
import newm.bar.IconTheme
import newm.bar.SymbolIcon
import newm.bar.carriesIcon
import newm.bar.buttons
import newm.ui.kit.UiColors
import newm.ui.kit.kitSurface
import newm.ui.kit.ui

// The Dock's looks, in Compose (what it does: Dock.kt).

/** Its colours: the bar's, with what dock { } says. */
@Composable
internal fun dockColors(dock: Dock): UiColors {
    val base = dock.wm.barModel.colorsOf(confDockTheme())
    return base.copy(
        island = colourOf(confDockShelf()) ?: base.island,
        text = colourOf(confDockText()) ?: base.text,
        accent = colourOf(confDockAccent()) ?: base.accent,
    )
}

@Composable
internal fun DockContent(dock: Dock, monitor: Monitor) {
    val colors = dockColors(dock)
    val entries = dock.entries
    val density = LocalDensity.current.density
    val base = dock.baseOn(monitor)
    val spacing = dock.spacing
    val hoverHere = dock.hoverOn == monitor.name

    // Growing and shrinking with the pointer coming and going; drawn only meanwhile.
    val growth = remember { Animatable(0f) }
    LaunchedEffect(hoverHere) {
        growth.animateTo(if (hoverHere) 1f else 0f, NewmAnimations.spec("dockMagnify", 140)) { dock.grown = value }
    }
    fun sizes() = DockGeometry.sizes(entries.size, base, spacing, dock.magnification, dock.range, dock.pointerAt, dock.grown)

    val horizontal = dock.horizontal
    val start = dock.position == "left"
    Layout(
        modifier = Modifier.fillMaxSize().pointerInput(monitor.name, horizontal, entries.size, base) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val p = event.changes.firstOrNull()?.position ?: continue
                    when (event.type) {
                        PointerEventType.Exit -> dock.pointerLeft()
                        else -> {
                            val at = if (horizontal) p.x - size.width / 2f else p.y - size.height / 2f
                            dock.pointerMoved(monitor.name, at / density, sizes())
                        }
                    }
                }
            }
        },
        content = {
            // The shelf, first: below the icons.
            Box(Modifier.kitSurface(colors, RoundedCornerShape(confDockRadius().dp), confDockRadius().dp, ui().elevationLow, colors.island))
            for (entry in entries) key(entry.key) { DockIcon(dock, entry, colors, (base * dock.magnification * density).toInt().coerceAtLeast(16)) }
            // The name of the one under the pointer.
            val under = entries.getOrNull(dock.underPointer)
            if (under != null && confDockLabels() && hoverHere && !dock.menu.shown) DockLabel(dock.nameOf(under), colors) else Spacer(Modifier)
        },
    ) { children, constraints ->
        val sizes = sizes()
        val padding = dock.padding * density
        val gap = spacing * density
        val margin = dock.margin * density
        val px = FloatArray(sizes.size) { sizes[it] * density }
        val length = px.sum() + gap * (px.size - 1).coerceAtLeast(0) + 2 * padding
        val across = (base * density + 2 * padding)
        dock.shelfLength = length / density
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val shelfW = if (horizontal) length else across
        val shelfH = if (horizontal) across else length
        val shelf = children[0].measure(Constraints.fixed(shelfW.toInt().coerceAtLeast(1), shelfH.toInt().coerceAtLeast(1)))
        val icons = px.indices.map { i -> children[i + 1].measure(Constraints.fixed(px[i].toInt().coerceAtLeast(1), px[i].toInt().coerceAtLeast(1))) }
        val label = children[px.size + 1].measure(Constraints(maxWidth = w, maxHeight = h))
        layout(w, h) {
            // Along the edge from the middle, across it from the edge.
            val middle = (if (horizontal) w else h) / 2f
            var along = middle - length / 2 + padding
            fun put(item: androidx.compose.ui.layout.Placeable, a: Float, c: Float) {
                val thick = if (horizontal) item.height else item.width
                when {
                    horizontal -> item.place(a.toInt(), (h - c - thick).toInt())
                    start -> item.place(c.toInt(), a.toInt())
                    else -> item.place((w - c - thick).toInt(), a.toInt())
                }
            }
            put(shelf, middle - length / 2, margin)
            var underMiddle = middle
            var underSize = 0f
            for (i in px.indices) {
                put(icons[i], along, margin + padding)
                if (i == dock.underPointer) {
                    underMiddle = along + px[i] / 2
                    underSize = px[i]
                }
                along += px[i] + gap
            }
            if (dock.underPointer in px.indices) {
                val c = margin + padding + underSize + 6 * density
                if (horizontal) put(label, (underMiddle - label.width / 2f).coerceIn(0f, (w - label.width).toFloat().coerceAtLeast(0f)), c)
                else put(label, (underMiddle - label.height / 2f).coerceIn(0f, (h - label.height).toFloat().coerceAtLeast(0f)), c)
            }
        }
    }
}

// An icon, its mark for running, its bounce; the mark sits in the shelf's padding.
@Composable
private fun DockIcon(dock: Dock, entry: DockEntry, colors: UiColors, pixels: Int) {
    val bouncing = entry.key in dock.bouncing
    val bounce = remember { Animatable(0f) }
    LaunchedEffect(bouncing) {
        val up = NewmAnimations.resolve("dockBounce", 300, dev.caulis.core.Curve.EASE_OUT)
        if (bouncing && up.on) {
            while (true) {
                bounce.animateTo(1f, NewmAnimations.spec<Float>("dockBounce", 300, dev.caulis.core.Curve.EASE_OUT))
                bounce.animateTo(0f, NewmAnimations.spec<Float>("dockBounce", 300, dev.caulis.core.Curve.EASE_OUT))
            }
        } else bounce.snapTo(0f)
    }
    val density = LocalDensity.current
    val height = confBounceHeight().toFloat()
    val position = dock.position
    var where by remember { mutableStateOf<Rect?>(null) }
    val indicator = confDockIndicator().trim().lowercase()
    val count = entry.windows.size
    val mark = if (entry.focused) colors.accent else colors.text.copy(alpha = 0.75f)
    Box(
        Modifier
            .onGloballyPositioned { c ->
                val p = c.positionInRoot()
                with(density) { where = Rect(p.x.toDp().value.toInt(), p.y.toDp().value.toInt(), c.size.width.toDp().value.toInt(), c.size.height.toDp().value.toInt()) }
            }
            .buttons(onPrimary = { dock.click(entry) }, onSecondary = { dock.rightClick(entry, where) }, onMiddle = { dock.middleClick(entry) })
            .drawBehind {
                if (count == 0 || indicator == "none") return@drawBehind
                val u = this@drawBehind.density
                val pad = dock.padding * u
                val dot = 4f * u
                fun at(along: Float): Offset = when (position) {
                    "left" -> Offset(-pad / 2, along)
                    "right" -> Offset(size.width + pad / 2, along)
                    else -> Offset(along, size.height + pad / 2)
                }
                val length = if (dock.horizontal) size.width else size.height
                if (indicator == "line") {
                    val c = at(length / 2)
                    val long = (length * 0.4f).coerceAtLeast(dot)
                    val s = if (dock.horizontal) Size(long, 2.5f * u) else Size(2.5f * u, long)
                    drawRoundRect(mark, Offset(c.x - s.width / 2, c.y - s.height / 2), s, CornerRadius(1.5f * u))
                } else {
                    val shown = if (indicator == "dots") count.coerceAtMost(3) else 1
                    val first = length / 2 - (shown - 1) * dot * 0.8f
                    for (i in 0 until shown) drawCircle(mark, dot / 2, at(first + i * dot * 1.6f))
                }
            },
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            val by = bounce.value * height * this.density
            when (position) {
                "left" -> translationX = by
                "right" -> translationX = -by
                else -> translationY = -by
            }
        }) { DockPicture(dock, entry, colors, pixels) }
    }
}

// The picture of an icon: newm's own symbol, the icon theme's, else a tile with its first letter.
@Composable
private fun DockPicture(dock: Dock, entry: DockEntry, colors: UiColors, pixels: Int) {
    val icon = entry.icon
    if (icon != null && carriesIcon("material/$icon")) {
        Box(Modifier.fillMaxSize().background(colors.accent.copy(alpha = 0.22f), RoundedCornerShape(22)), contentAlignment = Alignment.Center) {
            SymbolIcon(icon, colors.text, (dock.iconSize * 0.62f).dp)
        }
        return
    }
    var picture by remember(icon, entry.appId) { mutableStateOf<ImageBitmap?>(null) }
    var looked by remember(icon, entry.appId) { mutableStateOf(false) }
    LaunchedEffect(icon, entry.appId, pixels) {
        val post: (() -> Unit) -> Unit = { task -> dock.wm.caulis.post { task() } }
        val done: (ImageBitmap?) -> Unit = { p ->
            picture = p
            looked = true
        }
        if (icon != null) IconTheme.load(icon.removePrefix("file://"), pixels, null, post, done) else IconTheme.loadApp(entry.appId, pixels, post, done)
    }
    val shown = picture
    when {
        shown != null -> Image(shown, null, Modifier.fillMaxSize(), filterQuality = FilterQuality.Medium)
        looked -> Box(Modifier.fillMaxSize().background(colors.accent.copy(alpha = 0.55f), RoundedCornerShape(22)), contentAlignment = Alignment.Center) {
            BasicText(dock.nameOf(entry).take(1).uppercase(), style = TextStyle(color = Color.White, fontSize = (dock.iconSize * 0.45f).sp))
        }
    }
}

@Composable
private fun DockLabel(name: String, colors: UiColors) {
    Box(Modifier.kitSurface(colors, RoundedCornerShape(7.dp), 7.dp, ui().elevationLow, colors.surface).padding(horizontal = 9.dp, vertical = 3.dp)) {
        BasicText(name, style = TextStyle(color = colors.text, fontSize = ui().label), maxLines = 1)
    }
}
