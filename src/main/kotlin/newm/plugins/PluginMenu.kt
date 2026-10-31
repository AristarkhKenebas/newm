package newm.plugins

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import dev.caulis.compose.compose
import dev.caulis.geometry.Rect
import newm.Layout
import newm.bar.tr
import newm.ui.kit.MenuRow
import newm.ui.kit.kitSurface
import newm.ui.kit.ui

/** A menu of a plugin's own, at the pointer: closes on a choice, or a press outside. */
internal object PluginMenu {
    private const val WIDTH = 280
    private const val ROW = 36

    fun show(layout: Layout, title: String, items: List<PluginMenuItem>): AutoCloseable {
        val open = mutableStateOf(true)
        val desktop = layout.caulis.desktop
        val x = desktop.pointerX.toInt()
        val y = desktop.pointerY.toInt()
        val height = (items.size + 1) * ROW + 24
        lateinit var handle: AutoCloseable
        var closed = false
        fun close() {
            if (closed) return
            closed = true
            open.value = false
            // (Not from inside its own click.)
            layout.caulis.post { handle.close() }
        }
        handle = layout.caulis.compose(
            onPressOutside = { _, _, _ ->
                close()
                false
            },
            place = { m ->
                if (!open.value || !m.area.contains(Rect(x, y, 1, 1)) || layout.isLocked()) null else Rect(
                    x.coerceAtMost(m.area.x + m.area.width - WIDTH), y.coerceAtMost(m.area.y + m.area.height - height), WIDTH, height,
                )
            },
        ) { _ ->
            val colors = layout.barModel.colorsNow()
            val text = TextStyle(color = colors.text, fontSize = ui().body)
            Column(Modifier.kitSurface(colors, ui().shapeMd, ui().md, ui().elevationHigh, colors.surface).padding(8.dp)) {
                BasicText(tr(title), style = text.copy(color = colors.dim), modifier = Modifier.padding(8.dp))
                for (item in items) {
                    MenuRow(colors, onClick = {
                        close()
                        item.action(layout)
                    }) { BasicText(tr(item.label), style = text) }
                }
            }
        }
        return AutoCloseable { close() }
    }
}
