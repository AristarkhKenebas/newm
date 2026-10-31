package newm.bar

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import newm.ui.kit.Elevation
import newm.ui.kit.UiTokens

/** Glacier's design tokens: soft round corners, cool wide shadows, a edges lit from above. */
val GLACIER_TOKENS = UiTokens(
    radiusXs = 7f, radiusSm = 10f, radiusMd = 15f, radiusLg = 20f, radiusXl = 24f,
    elevationLow = Elevation(5.dp, 0.14f), elevationMid = Elevation(14.dp, 0.26f), elevationHigh = Elevation(22.dp, 0.34f),
    fill = 0.07f, fillHover = 0.13f, selected = 0.20f, surfaceOpacity = 0.965f,
    marker = false, gradientLevels = false, litEdges = true,
)

/**
 * Glacier: old blue ice in the dark — a clear glacier blue and a pale sky blue over a deep night
 * blue, frost for what stands out, a cold coral for what is urgent. On its wallpaper the crystals
 * near the pointer wake up.
 */
val GLACIER = NewmTheme(
    name = "glacier",
    dark = BarColors(
        island = Color(0xD90E1730), text = Color(0xFFE6EFFA), dim = Color(0xFFA2B4CE), accent = Color(0xFF7EBAE4),
        hover = Color(0x1EE6EFFA), edge = Color(0x427EBAE4), warning = Color(0xFFF0C674), danger = Color(0xFFF2777A),
    ),
    light = BarColors(
        island = Color(0xDEF1F6FC), text = Color(0xFF12203C), dim = Color(0xFF4A5B7A), accent = Color(0xFF3F64AE),
        hover = Color(0x1412203C), edge = Color(0x80FFFFFF), warning = Color(0xFFA9700F), danger = Color(0xFFC53B45),
    ),
    tokens = linkedMapOf(
        "deep" to "#060b18", "night" to "#0a1122", "ice_shadow" to "#0e1730", "ice_dusk" to "#17233f", "ice_slate" to "#24355a",
        "blue_deep" to "#2f4a8a", "blue" to "#5277c3", "pale" to "#7ebae4", "pale_light" to "#b7daf3", "frost" to "#deeefb",
        "sun" to "#f0c674", "coral" to "#f2777a",
        "snow" to "#e6effa", "mist" to "#a2b4ce", "haze" to "#64769a",
        "background" to "#0a1122", "surface" to "#0e1730", "text" to "#e6effa", "accent" to "#7ebae4", "highlight" to "#5277c3", "alert" to "#f2777a",
    ),
    lightTokens = linkedMapOf(
        "paper" to "#f1f6fc", "mist" to "#e2ebf6", "stone" to "#c8d6e8",
        "blue_deep" to "#2f4a8a", "blue" to "#3f64ae", "pale" to "#3f8fc9",
        "sun" to "#a9700f", "coral" to "#c53b45", "ink" to "#12203c", "haze" to "#4a5b7a",
        "background" to "#f1f6fc", "surface" to "#e2ebf6", "text" to "#12203c", "accent" to "#3f64ae", "highlight" to "#3f8fc9", "alert" to "#c53b45",
    ),
    settings = mapOf(
        "colors" to mapOf("source" to "glacier"),
        "focus" to mapOf("shader" to "glacier", "width" to 2.5, "fps" to 30, "animate_on_change" to true, "glow_size" to 14.0, "glow_intensity" to 0.9, "glow_color" to "#7ebae4"),
        "special_workspace" to mapOf("glow_size" to -1.0, "glow_intensity" to 1.2),
        "background" to mapOf("shader" to "ice-lattice"),
        "panels" to mapOf("lock" to mapOf("background" to "#0a1122F2", "text" to "#e6effa", "accent" to "#7ebae4")),
    ),
    ui = GLACIER_TOKENS,
)
