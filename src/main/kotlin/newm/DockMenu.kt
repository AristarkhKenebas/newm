package newm

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.caulis.compose.ComposeWidget
import dev.caulis.compose.SceneSize
import dev.caulis.core.DrawingLevel
import dev.caulis.core.Monitor
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import newm.bar.tr
import newm.bar.verbatim
import newm.ui.kit.MenuRow
import newm.ui.kit.kitSurface
import newm.ui.kit.ui

private val log = Logger("dock")

/** An icon's menu (the right button): its windows, a new one, closing them. Exists only while it is open. */
internal class DockMenu(private val dock: Dock) {
    private var widget: ComposeWidget? = null
    private var added: AutoCloseable? = null

    // (State: the name over the icon gives way while it is open.)
    var shown by androidx.compose.runtime.mutableStateOf(false)
        private set

    fun open(entry: DockEntry, icon: Rect) {
        close()
        val wm = dock.wm
        val monitor = wm.caulis.desktop.monitors.firstOrNull { it.name == dock.hoverOn } ?: return
        val rows = entry.windows.size + (if (entry.action == null) 1 else 0) + (if (entry.windows.isEmpty()) 0 else 1)
        if (rows == 0) return
        val height = (rows.coerceAtMost(MOST) * ROW + 2 * ROOM + 2 * SHADOW)
        val width = WIDTH + 2 * SHADOW
        val place = placeBeside(monitor, icon, width, height)
        log.info { "The Dock's menu opens" }
        val w = ComposeWidget(
            wm.caulis.desktop, { task -> wm.caulis.post { task.run() } },
            place = { m -> if (m === monitor && !wm.lockShown()) place else null },
            level = DrawingLevel.ON_TOP,
            sceneSize = { _ -> SceneSize(width, height) },
            onPressOutside = { _, _, _ ->
                wm.caulis.post { close() }
                false
            },
        ) { _ ->
            val colors = dockColors(dock)
            val text = TextStyle(color = colors.text, fontSize = ui().body)
            Box(Modifier.size(width.dp, height.dp).padding(SHADOW.dp).kitSurface(colors, RoundedCornerShape(12.dp), 12.dp, ui().elevationMid, colors.surface).padding(ROOM.dp)) {
                Column(Modifier.fillMaxWidth()) {
                    for (view in entry.windows.take(MOST - 2)) {
                        MenuRow(colors, onClick = { close(); wm.focusView(view) }) {
                            BasicText(verbatim(view.title.ifEmpty { dock.nameOf(entry) }), style = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (entry.action == null) MenuRow(colors, onClick = { close(); dock.launch(entry) }) {
                        BasicText(tr("New window"), style = text, maxLines = 1)
                    }
                    if (entry.windows.isNotEmpty()) MenuRow(colors, onClick = { close(); entry.windows.forEach(View::close) }) {
                        BasicText(tr(if (entry.windows.size > 1) "Close all" else "Close"), style = text, maxLines = 1)
                    }
                }
            }
        }
        widget = w
        shown = true
        added = wm.caulis.addWidget(w)
    }

    // Beside the icon (given in the Dock's picture), towards the screen's middle, inside the screen.
    private fun placeBeside(m: Monitor, icon: Rect, width: Int, height: Int): Rect {
        val a = m.area
        val across = dock.margin.toInt() + dock.shelfThickness().toInt()
        val scene = (dock.sceneRectOn(m) ?: a)
        val x = scene.x + icon.x + icon.width / 2 - width / 2
        val y = scene.y + icon.y + icon.height / 2 - height / 2
        return when (dock.position) {
            "left" -> Rect(a.x + across, y.coerceIn(a.y, a.bottom - height), width, height)
            "right" -> Rect(a.right - across - width, y.coerceIn(a.y, a.bottom - height), width, height)
            else -> Rect(x.coerceIn(a.x, a.right - width), a.bottom - across - height, width, height)
        }
    }

    fun close() {
        if (widget == null) return
        added?.close()
        added = null
        widget = null
        shown = false
    }

    private companion object {
        const val WIDTH = 240
        const val ROW = 30
        const val ROOM = 6
        const val SHADOW = 18
        const val MOST = 12
    }
}
