package newm.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A surface's edge, lit from above where the tokens say so. */
fun Modifier.kitEdge(colors: UiColors, shape: Shape): Modifier =
    if (ui().litEdges) border(1.dp, Brush.verticalGradient(0f to colors.edge.copy(alpha = (colors.edge.alpha * 2.2f).coerceAtMost(1f)), 0.4f to colors.edge, 1f to colors.edge.copy(alpha = colors.edge.alpha * 0.6f)), shape)
    else border(1.dp, colors.edge, shape)

/** The look of everything that stands above the desktop: shadow, background, edge. */
fun Modifier.kitSurface(colors: UiColors, shape: Shape, radius: Dp, elevation: Elevation = ui().elevationMid, background: Color = colors.surface, shown: () -> Float = { 1f }): Modifier =
    softShadow(radius, elevation.spread, elevation.strength, shown).background(background, shape).kitEdge(colors, shape)

/** A card: a surface within its place, with room around it for its shadow. */
@Composable
fun Card(colors: UiColors, modifier: Modifier = Modifier, room: Dp = 14.dp, inner: Dp = ui().spaceLg.dp, radius: Dp = ui().lg, elevation: Elevation = ui().elevationHigh, content: @Composable BoxScope.() -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(radius)
    Box(modifier.fillMaxSize().padding(room).kitSurface(colors, shape, radius, elevation).padding(inner), content = content)
}

/** A dialog's card: the largest corners, the deepest shadow. */
@Composable
fun Dialog(colors: UiColors, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) =
    Card(colors, modifier, radius = ui().xl, content = content)

/** A quiet panel inside a surface (a preview, a group). */
fun Modifier.kitPanel(colors: UiColors, radius: Shape = ui().shapeMd): Modifier = background(colors.fill, radius)

/** A thin line marking what is chosen, where the tokens want one. */
@Composable
fun Marker(colors: UiColors, height: Dp = 20.dp) {
    if (!ui().marker) return
    Box(Modifier.padding(end = 6.dp).width(3.dp).height(height).background(Brush.verticalGradient(listOf(colors.accent, colors.warning)), CircleShape))
}

/** A level that only shows (the on-screen display). */
@Composable
fun LevelBar(level: Float, colors: UiColors, modifier: Modifier = Modifier, off: Boolean = false) {
    androidx.compose.foundation.Canvas(modifier) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(colors.fillHover, Offset.Zero, size, r)
        val filled = Size(size.width * level.coerceIn(0f, 1f), size.height)
        if (off) drawRoundRect(colors.dim, Offset.Zero, filled, r)
        else if (ui().gradientLevels) drawRoundRect(Brush.horizontalGradient(0f to colors.accent, 0.7f to colors.accent, 1f to colors.warning, endX = size.width), Offset.Zero, filled, r)
        else drawRoundRect(colors.accent, Offset.Zero, filled, r)
    }
}

/** A key's name in a little cap (the keys' help, the clipboard's first look). */
@Composable
fun KeyCap(name: String, colors: UiColors, maxLines: Int = 1) {
    Box(Modifier.background(colors.fill, ui().shapeXs).border(1.dp, colors.fillHover, ui().shapeXs).padding(horizontal = 7.dp, vertical = 2.dp)) {
        BasicText(name, style = TextStyle(color = colors.text, fontSize = ui().label, fontWeight = FontWeight.Medium), maxLines = maxLines)
    }
}

/**
 * Its children in a row, wrapped onto more rows when they do not fit; [end]: pushed to the right.
 * (A child wider than the room gets the room: its text wraps inside it, nothing runs out.)
 */
@Composable
fun WrapRow(modifier: Modifier = Modifier, gap: Dp = 4.dp, end: Boolean = false, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, modifier) { children, limits ->
        val space = gap.roundToPx()
        val placeables = children.map { it.measure(limits.copy(minWidth = 0, minHeight = 0)) }
        class Line(val items: MutableList<androidx.compose.ui.layout.Placeable>, var width: Int, var height: Int)
        val lines = ArrayList<Line>()
        for (p in placeables) {
            val line = lines.lastOrNull()
            if (line != null && line.width + space + p.width <= limits.maxWidth) {
                line.items += p
                line.width += space + p.width
                line.height = maxOf(line.height, p.height)
            } else lines += Line(mutableListOf(p), p.width, p.height)
        }
        val width = (lines.maxOfOrNull { it.width } ?: 0).coerceIn(limits.minWidth, limits.maxWidth)
        val height = (lines.sumOf { it.height } + space * (lines.size - 1).coerceAtLeast(0)).coerceIn(limits.minHeight, limits.maxHeight)
        layout(width, height) {
            var y = 0
            for (line in lines) {
                var x = if (end) width - line.width else 0
                for (p in line.items) {
                    p.place(x, y + (line.height - p.height) / 2)
                    x += p.width + space
                }
                y += line.height + space
            }
        }
    }
}

/** A hint's few words. */
@Composable
fun Tooltip(words: String, text: TextStyle) = BasicText(words, style = text.copy(fontSize = ui().label))

/** A round number or dot on a corner (unread). */
@Composable
fun Dot(colors: UiColors, size: Dp = 7.dp) = Box(Modifier.size(size).background(colors.accent, CircleShape))

/**
 * A text field: [placeholder] while empty, [mask] hiding the letters, [ring] drawn when the keys
 * are in it; [leading] before the text, [trailing] after it; [onKey] sees keys first (true: taken).
 * Without [caretWhenEmpty] no caret until something is typed (its blinking redraws all around it).
 */
@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    colors: UiColors,
    text: TextStyle,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    mask: Boolean = false,
    height: Dp = 30.dp,
    ring: Boolean = true,
    focus: FocusRequester? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    caretWhenEmpty: Boolean = true,
    onKey: (Key) -> Boolean = { false },
) {
    val shape = ui().shapeSm
    androidx.compose.foundation.layout.Row(
        modifier.fillMaxWidth().height(height).background(colors.fill, shape)
            .then(if (ring) Modifier.border(1.dp, colors.accent.copy(alpha = 0.7f), shape) else Modifier).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            androidx.compose.foundation.layout.Spacer(Modifier.width(ui().spaceSm.dp))
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty() && placeholder.isNotEmpty()) BasicText(placeholder, style = text.copy(color = colors.dim))
            BasicTextField(
                value, onChange, singleLine = true, textStyle = text, cursorBrush = SolidColor(if (value.isEmpty() && !caretWhenEmpty) Color.Unspecified else colors.accent),
                visualTransformation = if (mask) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardActions = KeyboardActions(),
                modifier = Modifier.fillMaxWidth().then(if (focus != null) Modifier.focusRequester(focus) else Modifier).onPreviewKeyEvent { e -> e.type == KeyEventType.KeyDown && onKey(e.key) },
            )
        }
        trailing?.invoke()
    }
}
