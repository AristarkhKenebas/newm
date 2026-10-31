package newm.ui.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import newm.bar.Glyph
import newm.bar.GlyphIcon
import newm.bar.tr
import newm.bar.verbatim

// The kit's tiles, chips and pickers.

/** A tile of a row of choices (the power modes): an icon above its name, filled when chosen. */
@Composable
internal fun Tile(glyph: Glyph, label: String, chosen: Boolean, colors: UiColors, text: TextStyle, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val onAccent = if (colors.accent.luminance() > 0.55f) Color(0xFF1B1B1F) else Color.White
    val bg by animateColorAsState(
        when {
            chosen -> colors.accent
            hovered -> colors.accent.copy(alpha = ui().selected + 0.08f)
            else -> colors.accent.copy(alpha = ui().selected * 0.65f)
        }, newm.NewmAnimations.spec("hover", 140),
    )
    Column(
        modifier.height(62.dp).clip(ui().shapeMd).background(bg).hoverable(source).onClick(onClick = onClick).padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        GlyphIcon(glyph, if (chosen) onAccent else colors.text, 18.dp)
        Spacer(Modifier.height(5.dp))
        BasicText(tr(label), style = text.copy(color = if (chosen) onAccent else colors.text, fontSize = ui().caption, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A small rounded choice ("30 min", "1 h"), filled when chosen. */
@Composable
internal fun Chip(label: String, chosen: Boolean, colors: UiColors, text: TextStyle, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val onAccent = if (colors.accent.luminance() > 0.55f) Color(0xFF1B1B1F) else Color.White
    val bg = when {
        chosen -> colors.accent
        hovered -> colors.accent.copy(alpha = ui().selected + 0.08f)
        else -> colors.accent.copy(alpha = ui().selected * 0.65f)
    }
    Box(modifier.height(28.dp).clip(ui().pill).background(bg).hoverable(source).onClick(onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center) {
        BasicText(tr(label), style = text.copy(color = if (chosen) onAccent else colors.text, fontSize = ui().label, fontWeight = FontWeight.Medium), maxLines = 1)
    }
}

/**
 * A row as quick settings have them: [glyph] in a round badge (the accent's when [active]), a
 * title and a line below it, [trailing] at the right. Opened ([expanded]) it becomes a card
 * with [details] below, growing smoothly.
 */
@Composable
internal fun TileRow(
    glyph: Glyph,
    title: String,
    colors: UiColors,
    text: TextStyle,
    subtitle: String? = null,
    active: Boolean = false,
    level: Float = 1f,
    expanded: Boolean = false,
    busy: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
    details: @Composable () -> Unit = {},
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val bg by animateColorAsState(
        when {
            expanded -> colors.fill
            hovered && onClick != null -> colors.hover
            else -> Color.Transparent
        }, newm.NewmAnimations.spec("hover", 120),
    )
    val badge by animateColorAsState(if (active) colors.accent else colors.fill, newm.NewmAnimations.spec("toggles", 160))
    Column(
        Modifier.fillMaxWidth().clip(ui().shapeMd).background(bg)
            .animateContentSize(newm.NewmAnimations.spec("popupsResize", null, newm.NewmAnimations.CONTROL_SPRING)),
    ) {
        Row(
            Modifier.fillMaxWidth().height(50.dp).hoverable(source)
                .then(if (onClick != null) Modifier.onClick(onClick = onClick) else Modifier)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(badge), contentAlignment = Alignment.Center) {
                GlyphIcon(glyph, if (active) onAccent(colors) else colors.text, 17.dp, level = level)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                BasicText(tr(title), style = text.copy(fontSize = ui().body, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) BasicText(tr(subtitle), style = text.copy(color = if (busy) colors.accent else colors.dim, fontSize = ui().caption), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            trailing()
        }
        if (expanded) Box(Modifier.fillMaxWidth().padding(start = 54.dp, end = 10.dp, bottom = 10.dp)) { details() }
    }
}

/**
 * The device in use, a row with an arrow ("🎧 Redmi Buds ▾"): a click unfolds the others below
 * it (smoothly), each with its picture, the one in use checked; choosing one folds it again.
 */
@Composable
internal fun <T> DevicePicker(
    current: T?,
    devices: List<T>,
    name: (T) -> String,
    glyph: (T) -> Glyph,
    chosen: (T) -> Boolean,
    colors: UiColors,
    text: TextStyle,
    onChoose: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val turn by animateFloatAsState(if (open) 180f else 0f, newm.NewmAnimations.spec("spinner", 260, newm.NewmAnimations.FAST_OUT_SLOW_IN))
    Column(
        Modifier.fillMaxWidth().clip(ui().shapeMd)
            .background(if (open) colors.fill else Color.Transparent)
            .animateContentSize(newm.NewmAnimations.spec("popupsResize", 260, newm.NewmAnimations.FAST_OUT_SLOW_IN)),
    ) {
        Row(
            Modifier.fillMaxWidth().height(38.dp).clip(ui().shapeMd).background(if (hovered) colors.hover else Color.Transparent)
                .hoverable(source).onClick(enabled = devices.size > 1) { open = !open }.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (current != null) GlyphIcon(glyph(current), colors.dim, 16.dp)
            Spacer(Modifier.width(10.dp))
            BasicText(current?.let(name) ?: "", style = text.copy(fontSize = ui().label), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (devices.size > 1) Box(Modifier.graphicsLayer { rotationZ = turn }) { GlyphIcon(Glyph.CHEVRON_DOWN, colors.dim, 15.dp) }
        }
        if (open) Column(Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp)) {
            for (d in devices) {
                val on = chosen(d)
                ListRow(verbatim(name(d)), colors, text, selected = on, onClick = { onChoose(d); open = false },
                    leading = { GlyphIcon(glyph(d), if (on) colors.accent else colors.dim, 16.dp) },
                    trailing = { if (on) GlyphIcon(Glyph.CHECK, colors.accent, 14.dp) })
            }
        }
    }
}

/** A wide tile of quick settings: its icon in a rounded square (the switch), its name and state (more, on a click). */
@Composable
internal fun QuickTile(title: String, state: String, on: Boolean, colors: UiColors, text: TextStyle, modifier: Modifier, onOpen: (() -> Unit)?, onToggle: () -> Unit, icon: @Composable (Color) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val bg by animateColorAsState(
        when {
            on -> colors.accent.copy(alpha = ui().selected + if (hovered) 0.08f else 0f)
            hovered -> colors.fillHover
            else -> colors.fill
        }, newm.NewmAnimations.spec("toggles", 160),
    )
    val square by animateColorAsState(if (on) colors.accent else colors.fill, newm.NewmAnimations.spec("toggles", 160))
    Row(modifier.height(56.dp).clip(ui().shapeLg).background(bg).hoverable(source)
        .onClick(onClick = onOpen ?: onToggle).padding(horizontal = ui().spaceSm.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(ui().shapeMd).background(square).onClick(onClick = onToggle), contentAlignment = Alignment.Center) {
            icon(if (on) onAccent(colors) else colors.text)
        }
        Spacer(Modifier.width(ui().spaceSm.dp))
        Column(Modifier.weight(1f)) {
            BasicText(title, style = text.copy(fontSize = ui().body, fontWeight = FontWeight.SemiBold), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            BasicText(state, style = text.copy(color = colors.dim, fontSize = ui().caption), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A small tile: a soft square with its icon alone, filled with the accent when on. */
@Composable
internal fun QuickIconTile(on: Boolean, colors: UiColors, modifier: Modifier, height: Dp, onClick: () -> Unit, icon: @Composable (Color) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val bg by animateColorAsState(
        when {
            on -> if (hovered) colors.accent.copy(alpha = 0.88f) else colors.accent
            hovered -> colors.fillHover
            else -> colors.fill
        }, newm.NewmAnimations.spec("toggles", 160),
    )
    Box(modifier.height(height).clip(ui().shapeMd).background(bg).hoverable(source).onClick(onClick = onClick), contentAlignment = Alignment.Center) {
        icon(if (on) onAccent(colors) else colors.text)
    }
}
