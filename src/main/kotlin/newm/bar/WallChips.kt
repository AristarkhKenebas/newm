package newm.bar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import newm.Bar
import newm.WallChip
import newm.ui.kit.ui

// The bar's numbers of the walls (walls { barShows }): those with windows and those shown; the one
// worked on in the accent colour, one wanting attention marked. A click goes there, the wheel on.
@Composable
internal fun WallNumbers(bar: Bar, model: BarModel, colors: BarColors) {
    val chips = bar.wallChips
    if (chips.isEmpty()) return
    val wheel = { dy: Float ->
        val n = model.notches("${bar.top}/walls", dy)
        repeat(Math.abs(n)) { model.wm.stepWall(if (n > 0) 1 else -1) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (chip in chips) {
            Chip(colors, Clicks(click = { model.wm.goToWall(chip.number) }, scroll = wheel)) {
                WallNumber(chip, colors)
            }
        }
    }
}

@Composable
private fun WallNumber(chip: WallChip, colors: BarColors) {
    val back = when {
        chip.focused -> colors.accent
        chip.urgent -> colors.warning
        chip.shown -> colors.text.copy(alpha = 0.22f)
        else -> Color.Transparent
    }
    val fore = if (chip.focused || chip.urgent) colors.island.copy(alpha = 1f) else colors.text.copy(alpha = if (chip.windows > 0 || chip.shown) 0.95f else 0.5f)
    Box(Modifier.padding(horizontal = 2.dp).size(18.dp).clip(ui().shapeSm).background(back, ui().shapeSm), contentAlignment = Alignment.Center) {
        BasicText(chip.number.toString(), style = TextStyle(color = fore, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
    }
}
