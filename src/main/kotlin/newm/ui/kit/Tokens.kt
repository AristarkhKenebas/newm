package newm.ui.kit

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.caulis.log.Logger
import newm.configuredValue

private val log = Logger("bar")

// ui { }: the design tokens changed by hand, over the look's own (see docs: "The design tokens").
private val confUi = configuredValue<Map<String, Any?>>("ui", emptyMap())

/** How far something stands above what is behind it: its shadow's reach and strength. */
data class Elevation(val spread: Dp, val strength: Float)

/**
 * The design tokens: the one place where newm's bar, menus, cards, lock screen, launcher and the
 * screenshot tool get their corners, room, type sizes, shadows and states from. Each look of
 * newm's has its own ([newm.bar.NewmTheme.ui]); ui { } in the configuration changes single ones.
 */
data class UiTokens(
    val radiusXs: Float = 6f,
    val radiusSm: Float = 9f,
    val radiusMd: Float = 14f,
    val radiusLg: Float = 18f,
    val radiusXl: Float = 22f,
    val spaceXs: Float = 4f,
    val spaceSm: Float = 8f,
    val spaceMd: Float = 12f,
    val spaceLg: Float = 16f,
    val spaceXl: Float = 22f,
    val captionSize: Float = 11f,
    val labelSize: Float = 12f,
    val bodySize: Float = 13f,
    val titleSize: Float = 15f,
    val headlineSize: Float = 18f,
    val elevationLow: Elevation = Elevation(4.dp, 0.10f),
    val elevationMid: Elevation = Elevation(10.dp, 0.16f),
    val elevationHigh: Elevation = Elevation(14.dp, 0.16f),
    /** How strongly faint fills show (fields, quiet buttons), of the text's colour. */
    val fill: Float = 0.07f,
    /** The same for a fill under the pointer. */
    val fillHover: Float = 0.13f,
    /** How strongly something chosen is tinted, of the accent. */
    val selected: Float = 0.16f,
    /** How see-through menus and cards are (their opaqueness, 0..1). */
    val surfaceOpacity: Float = 0.97f,
    /** A thin line marks what is chosen, from the accent into the highlight (Jadefire's slit). */
    val marker: Boolean = false,
    /** Levels fill from the accent into the highlight. */
    val gradientLevels: Boolean = false,
    /** Edges lit from above, fainter below. */
    val litEdges: Boolean = false,
) {
    val xs get() = radiusXs.dp
    val sm get() = radiusSm.dp
    val md get() = radiusMd.dp
    val lg get() = radiusLg.dp
    val xl get() = radiusXl.dp
    val shapeXs get() = RoundedCornerShape(xs)
    val shapeSm get() = RoundedCornerShape(sm)
    val shapeMd get() = RoundedCornerShape(md)
    val shapeLg get() = RoundedCornerShape(lg)
    val shapeXl get() = RoundedCornerShape(xl)
    val pill get() = RoundedCornerShape(50)
    val caption: TextUnit get() = captionSize.sp
    val label: TextUnit get() = labelSize.sp
    val body: TextUnit get() = bodySize.sp
    val title: TextUnit get() = titleSize.sp
    val headline: TextUnit get() = headlineSize.sp

    /** These with the settings of ui { } over them; what is wrong is told to [problem]. */
    fun with(over: Map<String, Any?>, problem: (String) -> Unit = {}): UiTokens {
        fun number(key: String, usual: Float, range: ClosedFloatingPointRange<Float>): Float {
            val value = over[key] ?: return usual
            val n = (value as? Number)?.toFloat()
            if (n == null || n !in range) {
                problem("ui { $key }: a number from ${range.start} to ${range.endInclusive}, not $value")
                return usual
            }
            return n
        }
        fun flag(key: String, usual: Boolean): Boolean = (over[key] as? Boolean) ?: usual
        val corners = number("corner_scale", 1f, 0f..4f)
        val type = number("font_scale", 1f, 0.5f..3f)
        val room = number("space_scale", 1f, 0f..4f)
        val shadows = number("shadow_scale", 1f, 0f..4f)
        fun e(x: Elevation) = x.copy(strength = (x.strength * shadows).coerceIn(0f, 1f))
        return copy(
            radiusXs = number("radius_xs", radiusXs, 0f..100f) * corners,
            radiusSm = number("radius_sm", radiusSm, 0f..100f) * corners,
            radiusMd = number("radius_md", radiusMd, 0f..100f) * corners,
            radiusLg = number("radius_lg", radiusLg, 0f..100f) * corners,
            radiusXl = number("radius_xl", radiusXl, 0f..100f) * corners,
            spaceXs = spaceXs * room, spaceSm = spaceSm * room, spaceMd = spaceMd * room, spaceLg = spaceLg * room, spaceXl = spaceXl * room,
            captionSize = number("caption_size", captionSize, 6f..40f) * type,
            labelSize = number("label_size", labelSize, 6f..40f) * type,
            bodySize = number("body_size", bodySize, 6f..48f) * type,
            titleSize = number("title_size", titleSize, 6f..60f) * type,
            headlineSize = number("headline_size", headlineSize, 6f..80f) * type,
            elevationLow = e(elevationLow), elevationMid = e(elevationMid), elevationHigh = e(elevationHigh),
            fill = number("fill", fill, 0f..1f),
            fillHover = number("fill_hover", fillHover, 0f..1f),
            selected = number("selected", selected, 0f..1f),
            surfaceOpacity = number("surface_opacity", surfaceOpacity, 0f..1f),
            marker = flag("marker", marker),
            gradientLevels = flag("gradient_levels", gradientLevels),
            litEdges = flag("lit_edges", litEdges),
        )
    }

    companion object {
        /** newm's usual tokens (the classic and the wallpaper's colours). */
        @JvmField val DEFAULT = UiTokens()

        /** Jadefire: tighter corners, a dark deep shadow, a line of fire for what is chosen. */
        @JvmField val JADEFIRE = UiTokens(
            radiusXs = 5f, radiusSm = 8f, radiusMd = 12f, radiusLg = 16f, radiusXl = 20f,
            elevationLow = Elevation(4.dp, 0.16f), elevationMid = Elevation(12.dp, 0.30f), elevationHigh = Elevation(18.dp, 0.38f),
            fill = 0.06f, fillHover = 0.11f, selected = 0.14f, surfaceOpacity = 0.975f,
            marker = true, gradientLevels = true, litEdges = true,
        )
    }
}

/** The tokens in use: read by everything drawn (a change draws it anew). */
object Ui {
    var tokens by mutableStateOf(UiTokens.DEFAULT)
        private set

    /** The tokens anew: the look's or the configuration changed. */
    fun refresh(base: UiTokens) {
        val next = base.with(confUi()) { log.warn(it) }
        if (next != tokens) {
            tokens = next
            log.info { "Design tokens changed" }
        }
    }
}

/** The tokens in use. */
fun ui(): UiTokens = Ui.tokens

/** The bar's and menus' colours: its islands, text, faint text, accent, hover, the islands' edge, warnings. */
data class UiColors(
    val island: Color,
    val text: Color,
    val dim: Color,
    val accent: Color,
    val hover: Color,
    val edge: Color,
    val warning: Color,
    val danger: Color,
) {
    /** A menu's or a card's background: as the bar's, as opaque as the tokens say. */
    val surface: Color get() = island.copy(alpha = ui().surfaceOpacity)

    /** A faint fill of the text's colour (a field, a quiet button). */
    val fill: Color get() = text.copy(alpha = ui().fill)

    /** The same under the pointer. */
    val fillHover: Color get() = text.copy(alpha = ui().fillHover)

    /** The tint of something chosen. */
    val selected: Color get() = accent.copy(alpha = ui().selected)

    companion object {
        /** Light: Nord's snow, as newm's look. */
        val LIGHT = UiColors(
            island = Color(0xC8ECEFF4), text = Color(0xFF2E3440), dim = Color(0xFF4C566A), accent = Color(0xFF5E81AC),
            hover = Color(0x162E3440), edge = Color(0x80FFFFFF), warning = Color(0xFFD08770), danger = Color(0xFFBF616A),
        )

        /** Dark: Nord's polar night. */
        val DARK = UiColors(
            island = Color(0xC82E3440), text = Color(0xFFECEFF4), dim = Color(0xFFB8C0CE), accent = Color(0xFF88C0D0),
            hover = Color(0x1EECEFF4), edge = Color(0x22FFFFFF), warning = Color(0xFFEBCB8B), danger = Color(0xFFE06C75),
        )
    }
}
