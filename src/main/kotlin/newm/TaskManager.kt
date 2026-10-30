package newm

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.caulis.compose.ComposeWidget
import dev.caulis.compose.SceneSize
import dev.caulis.core.DrawingLevel
import dev.caulis.core.Monitor
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import newm.bar.BarColors
import newm.bar.Glyph
import newm.bar.GlyphIcon
import newm.ui.kit.softShadow
import newm.bar.tr
import newm.bar.verbatim

private val log = Logger("taskmanager")

// taskManager { enabled, width, height, refresh, history, perCore, maxProcesses, sort, pinned }
private val confEnabled = configuredValue("task_manager.enabled", true)
private val confWidth = configuredValue("task_manager.width", 860)
private val confHeight = configuredValue("task_manager.height", 600)
private val confMaxWidth = configuredValue("task_manager.max_width", 1280)
private val confMaxHeight = configuredValue("task_manager.max_height", 900)
private val confRefresh = configuredValue("task_manager.refresh", 2.0)
private val confHistory = configuredValue("task_manager.history", 60)
private val confPerCore = configuredValue("task_manager.per_core", false)
private val confMost = configuredValue("task_manager.max_processes", 4000)
private val confSort = configuredValue("task_manager.sort", "cpu")
private val confPinned = configuredValue("task_manager.pinned", false)
private val confConfirm = configuredValue("task_manager.confirm", true)

/**
 * newm's task manager: a panel of newm's own that floats above the windows, moved by its top
 * and resized by its corner (pinned: it stays while you work elsewhere; else a click beside it
 * closes it). It is no client window: it does not tile, and it stays where it is on the screen
 * as the view moves. A window of its own would be a program of its own, a second JVM and its
 * ~150 MB, to show a table: not worth it, by newm's memory budget.
 *
 * Nothing exists while it is closed: the widget, its scene and its reads of /proc begin with
 * [open] and end with [close]. It is drawn when its numbers change, every `refresh` seconds.
 */
internal class TaskManager(private val wm: Layout) {
    private var widget: ComposeWidget? = null
    private var added: AutoCloseable? = null
    private var motion: AutoCloseable? = null
    private var buttons: AutoCloseable? = null

    private var pinned by mutableStateOf(false)
    private var x by mutableIntStateOf(Int.MIN_VALUE)
    private var y by mutableIntStateOf(0)
    private var width by mutableIntStateOf(0)
    private var height by mutableIntStateOf(0)
    private var monitorName: String? = null

    // A drag: moving by the top, or resizing by the corner; where it began.
    private class Drag(val resize: Boolean, val px: Double, val py: Double, val a: Int, val b: Int)
    private var drag: Drag? = null

    val shown: Boolean get() = widget != null

    fun toggle() = if (shown) close() else open()

    fun open() {
        if (shown) return
        if (!confEnabled()) return log.info { "The task manager is off (taskManager { enabled = false })" }
        if (wm.lockShown()) return
        val caulis = wm.caulis
        val desktop = caulis.desktop
        val monitor = desktop.focusedMonitor
        monitorName = monitor.name
        pinned = confPinned()
        // Its place stays as you left it, within the screen; the first time, the middle.
        width = (if (width > 0) width else confWidth()).coerceIn(MIN_W, minOf(sceneWidth(monitor), monitor.area.width))
        height = (if (height > 0) height else confHeight()).coerceIn(MIN_H, minOf(sceneHeight(monitor), monitor.area.height))
        if (x == Int.MIN_VALUE) {
            x = monitor.area.x + (monitor.area.width - width) / 2
            y = monitor.area.y + (monitor.area.height - height) / 3
        }
        log.info { "The task manager opens" }
        val w = ComposeWidget(
            desktop, { task -> caulis.post { task.run() } },
            place = { m -> if (m.name != monitorName || wm.lockShown()) null else placed(m) },
            level = DrawingLevel.ABOVE_WINDOWS, takesKeyboard = true,
            sceneSize = { m -> SceneSize(sceneWidth(m), sceneHeight(m)) },
            onPressOutside = { _, _, _ ->
                // (The click goes on to what is under it.)
                if (!pinned) caulis.post { close() } else desktop.focusWidget(null)
                false
            },
        ) { _ -> Box(Modifier.size(width.dp, height.dp)) { TaskManagerPanel() } }
        widget = w
        added = caulis.addWidget(w)
        // (Told before the pointer has moved by it.)
        motion = caulis.onPointerMotion { dx, dy -> dragged(dx, dy); false }
        // (A button let go anywhere ends a drag, also when the pointer ran ahead of the panel.)
        buttons = caulis.onPointerButton { _, pressed -> if (!pressed) drag = null; false }
        desktop.focusWidget(w)
    }

    fun close() {
        val w = widget ?: return
        log.info { "The task manager closes" }
        if (wm.caulis.desktop.keyboardWidget === w) wm.caulis.desktop.focusWidget(null)
        widget = null
        drag = null
        motion?.close()
        buttons?.close()
        added?.close()
        motion = null
        buttons = null
        added = null
        w.close()
    }

    private fun sceneWidth(m: Monitor) = confMaxWidth().coerceIn(MIN_W, m.area.width).coerceAtLeast(minOf(confWidth(), m.area.width))
    private fun sceneHeight(m: Monitor) = confMaxHeight().coerceIn(MIN_H, m.area.height).coerceAtLeast(minOf(confHeight(), m.area.height))

    private fun placed(m: Monitor): Rect {
        val a = m.area
        // (Always a piece of its top within the screen: never lost.)
        val px = x.coerceIn(a.x - width + 80, a.x + a.width - 80)
        val py = y.coerceIn(a.y, a.y + a.height - 40)
        return Rect(px, py, width, height)
    }

    private fun startDrag(resize: Boolean) {
        val d = wm.caulis.desktop
        drag = Drag(resize, d.pointerX, d.pointerY, if (resize) width else x, if (resize) height else y)
    }

    private fun dragged(byX: Double, byY: Double) {
        val g = drag ?: return
        val d = wm.caulis.desktop
        val dx = (d.pointerX + byX - g.px).toInt()
        val dy = (d.pointerY + byY - g.py).toInt()
        val m = d.monitors.firstOrNull { it.name == monitorName } ?: return
        if (g.resize) {
            width = (g.a + dx).coerceIn(MIN_W, sceneWidth(m))
            height = (g.b + dy).coerceIn(MIN_H, sceneHeight(m))
        } else {
            x = g.a + dx
            y = g.b + dy
        }
        d.requestRedraw()
    }

    @Composable
    private fun TaskManagerPanel() {
        val colors = wm.barModel.colorsNow()
        val text = remember(colors) { TextStyle(color = colors.text, fontSize = 13.sp) }
        var snapshot by remember { mutableStateOf<ProcessSnapshot?>(null) }
        val historyCpu = remember { History(confHistory()) }
        val historyMemory = remember { History(confHistory()) }
        var tick by remember { mutableIntStateOf(0) }
        // The look at /proc: away from the compositor's thread, only while this composition lives.
        LaunchedEffect(Unit) {
            // (newm's own tests and pictures only: a made-up /proc, never someone's real processes.)
            val pretend = System.getenv("NEWM_TEST_PROC")?.takeIf { System.getenv("NEWM_TEST_INPUT") == "1" }
            val sampler = if (pretend != null) ProcessSampler(java.nio.file.Path.of(pretend)) else ProcessSampler()
            val ms = (confRefresh().coerceIn(0.25, 60.0) * 1000).toLong()
            var first = true
            while (true) {
                if (!wm.lockShown()) {
                    val s = withContext(Dispatchers.IO) { sampler.sample(confMost().coerceAtLeast(1), confPerCore()) }
                    historyCpu.add(s.cpu / 100f)
                    historyMemory.add(if (s.memoryTotal > 0) s.memoryUsed.toFloat() / s.memoryTotal else 0f)
                    snapshot = s
                    tick++
                }
                // (A share needs two looks: the second soon after the first.)
                delay(if (first) 400 else ms)
                first = false
            }
        }
        var search by remember { mutableStateOf("") }
        var column by remember { mutableStateOf(confSort().trim().lowercase().takeIf { it in setOf(TaskTable.NAME, TaskTable.PID, TaskTable.CPU, TaskTable.MEMORY) } ?: TaskTable.CPU) }
        var descending by remember { mutableStateOf(column != TaskTable.NAME && column != TaskTable.PID) }
        var chosen by remember { mutableStateOf<Long?>(null) }
        var asking by remember { mutableStateOf<ProcessRow?>(null) }
        var said by remember { mutableStateOf("") }
        val rows = snapshot?.rows.orEmpty()
        val shownRows = remember(rows, search, column, descending) { TaskTable.shown(rows, search, column, descending) }
        val list = rememberLazyListState()
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        val ownPid = remember { ProcessHandle.current().pid() }
        val ownUid = rows.firstOrNull { it.pid == ownPid }?.uid
        fun row() = shownRows.firstOrNull { it.pid == chosen }
        fun end(force: Boolean, r: ProcessRow) {
            val ok = TaskTable.end(r, force, ::processStartTime)
            log.info { "End task (${if (force) "forced" else "asked"}): ${if (ok) "done" else "it had gone"}" }
            said = if (ok) "" else tr("It has already ended")
            asking = null
        }
        fun ask() {
            val r = row() ?: return
            val why = TaskTable.whyNot(r, ownPid, ownUid, rows)
            if (why != null) {
                said = tr(why)
                return
            }
            said = ""
            if (confConfirm()) asking = r else end(false, r)
        }
        fun step(by: Int) {
            if (shownRows.isEmpty()) return
            val at = shownRows.indexOfFirst { it.pid == chosen }
            chosen = shownRows[(at + by).coerceIn(0, shownRows.size - 1)].pid
            said = ""
        }
        LaunchedEffect(chosen) {
            val at = shownRows.indexOfFirst { it.pid == chosen }
            if (at < 0) return@LaunchedEffect
            val seen = list.layoutInfo.visibleItemsInfo
            if (seen.none { it.index == at && it.offset >= 0 && it.offset + it.size <= list.layoutInfo.viewportEndOffset }) {
                list.scrollToItem((if (at > (seen.lastOrNull()?.index ?: 0)) at - seen.size + 2 else at).coerceAtLeast(0))
            }
        }

        val shape = RoundedCornerShape(16.dp)
        Box(Modifier.fillMaxSize().padding(14.dp).softShadow(16.dp, 12.dp).background(colors.island.copy(alpha = 0.98f), shape).border(1.dp, colors.edge, shape).clip(shape)) {
            Column(Modifier.fillMaxSize().padding(12.dp)) {
                // The top: moves it.
                Row(Modifier.fillMaxWidth().height(34.dp).pointerInput(Unit) {
                    awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Press) startDrag(false) }
                }, verticalAlignment = Alignment.CenterVertically) {
                    GlyphIcon(Glyph.GAUGE, colors.accent, 18.dp)
                    Spacer(Modifier.width(8.dp))
                    BasicText(tr("Task manager"), style = text.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                    Spacer(Modifier.weight(1f))
                    IconButton(if (pinned) Glyph.UNPIN else Glyph.PIN, if (pinned) colors.accent else colors.dim) { pinned = !pinned }
                    Spacer(Modifier.width(4.dp))
                    IconButton(Glyph.CLOSE, colors.dim) { close() }
                }
                Spacer(Modifier.height(8.dp))
                // The whole machine.
                val s = snapshot
                Row(Modifier.fillMaxWidth().height(92.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Overview(tr("Processor"), if (s == null) "" else "${Math.round(s.cpu)} %", tr("%s cores").replace("%s", (s?.cores ?: 0).toString()), historyCpu, tick, colors.accent, colors, text, Modifier.weight(1f))
                    Overview(tr("Memory"), if (s == null) "" else LauncherDetails.sizeWords(s.memoryUsed), if (s == null) "" else tr("of %s").replace("%s", LauncherDetails.sizeWords(s.memoryTotal)), historyMemory, tick, colors.warning, colors, text, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                // The search (the keys are here while it shows).
                Row(Modifier.fillMaxWidth().height(34.dp).background(colors.text.copy(alpha = 0.06f), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlyphIcon(Glyph.SEARCH, colors.dim, 16.dp)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (search.isEmpty()) BasicText(tr("Search processes"), style = text.copy(color = colors.dim))
                        BasicTextField(search, { search = it }, Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            val q = asking
                            if (q != null) return@onPreviewKeyEvent when (e.key) {
                                Key.Enter, Key.NumPadEnter -> { end(false, q); true }
                                Key.Escape -> { asking = null; true }
                                else -> true
                            }
                            when (e.key) {
                                Key.DirectionDown -> { step(1); true }
                                Key.DirectionUp -> { step(-1); true }
                                Key.Delete -> { ask(); true }
                                Key.Escape -> {
                                    if (search.isNotEmpty()) search = "" else close()
                                    true
                                }
                                else -> false
                            }
                        }, singleLine = true, textStyle = text,
                            // (No caret until something is typed: its blinking redrew the whole table twice a second.)
                            cursorBrush = SolidColor(if (search.isEmpty()) Color.Unspecified else colors.accent))
                    }
                    BasicText(shownRows.size.toString(), style = text.copy(color = colors.dim, fontSize = 12.sp))
                }
                Spacer(Modifier.height(6.dp))
                // The table.
                Row(Modifier.fillMaxWidth().height(26.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    fun sortBy(c: String) {
                        if (column == c) descending = !descending else {
                            column = c
                            descending = c == TaskTable.CPU || c == TaskTable.MEMORY
                        }
                    }
                    val arrow = if (descending) " ↓" else " ↑"
                    Heading(tr("Name") + if (column == TaskTable.NAME) arrow else "", colors, text, Modifier.weight(1f), TextAlign.Start) { sortBy(TaskTable.NAME) }
                    Heading(tr("Number") + if (column == TaskTable.PID) arrow else "", colors, text, Modifier.width(90.dp), TextAlign.End) { sortBy(TaskTable.PID) }
                    Heading(tr("Processor") + if (column == TaskTable.CPU) arrow else "", colors, text, Modifier.width(110.dp), TextAlign.End) { sortBy(TaskTable.CPU) }
                    Heading(tr("Memory") + if (column == TaskTable.MEMORY) arrow else "", colors, text, Modifier.width(110.dp), TextAlign.End) { sortBy(TaskTable.MEMORY) }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
                    items(shownRows, key = { it.pid }) { r ->
                        val on = r.pid == chosen
                        Row(
                            Modifier.fillMaxWidth().height(28.dp)
                                .background(if (on) colors.accent.copy(alpha = 0.2f) else Color.Transparent, RoundedCornerShape(7.dp))
                                .pointerInput(r.pid) {
                                    awaitPointerEventScope {
                                        while (true) if (awaitPointerEvent().type == PointerEventType.Press) {
                                            chosen = r.pid
                                            said = ""
                                        }
                                    }
                                }.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BasicText(r.name, style = text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            BasicText(r.pid.toString(), style = text.copy(color = colors.dim, textAlign = TextAlign.End), modifier = Modifier.width(90.dp))
                            BasicText(String.format(java.util.Locale.ROOT, "%.1f %%", r.cpu), style = text.copy(textAlign = TextAlign.End), modifier = Modifier.width(110.dp))
                            BasicText(LauncherDetails.sizeWords(r.memory), style = text.copy(textAlign = TextAlign.End), modifier = Modifier.width(110.dp))
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                // The bottom: what is said, end task, the corner to resize by.
                Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicText(said, style = text.copy(color = colors.warning, fontSize = 12.sp), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val can = row() != null
                    Box(Modifier.height(30.dp).background(if (can) colors.danger.copy(alpha = 0.85f) else colors.text.copy(alpha = 0.06f), RoundedCornerShape(9.dp)).pointerInput(can) {
                        awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Release && can) ask() }
                    }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        BasicText(tr("End task"), style = text.copy(color = if (can) Color.White else colors.dim))
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(20.dp).pointerInput(Unit) {
                        awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Press) startDrag(true) }
                    }.drawBehind {
                        val c = colors.dim
                        for (i in 1..3) drawLine(c, Offset(size.width - i * 5f, size.height - 2f), Offset(size.width - 2f, size.height - i * 5f), 1.5f)
                    })
                }
            }
            // The question before ending anything.
            asking?.let { r ->
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                    Column(Modifier.width(380.dp).background(colors.island, RoundedCornerShape(14.dp)).border(1.dp, colors.edge, RoundedCornerShape(14.dp)).padding(16.dp)) {
                        BasicText(tr("End “%s”?").replace("%s", verbatim(r.name)).let(::tr), style = text.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        BasicText(tr("What it has not saved may be lost."), style = text.copy(color = colors.dim))
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Spacer(Modifier.weight(1f))
                            DialogButton(tr("Cancel"), colors.text.copy(alpha = 0.1f), colors.text) { asking = null }
                            DialogButton(tr("Force"), colors.text.copy(alpha = 0.1f), colors.danger) { end(true, r) }
                            DialogButton(tr("End task"), colors.danger, Color.White) { end(false, r) }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun IconButton(glyph: Glyph, tint: Color, action: () -> Unit) {
        Box(Modifier.size(28.dp).pointerInput(action) {
            awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Release) action() }
        }, contentAlignment = Alignment.Center) { GlyphIcon(glyph, tint, 16.dp) }
    }

    @Composable
    private fun DialogButton(words: String, fill: Color, ink: Color, action: () -> Unit) {
        Box(Modifier.height(30.dp).background(fill, RoundedCornerShape(9.dp)).pointerInput(action) {
            awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Release) action() }
        }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            BasicText(words, style = TextStyle(color = ink, fontSize = 13.sp))
        }
    }

    @Composable
    private fun Heading(words: String, colors: BarColors, text: TextStyle, modifier: Modifier, align: TextAlign, action: () -> Unit) {
        Box(modifier.fillMaxHeight().pointerInput(action) {
            awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Release) action() }
        }, contentAlignment = Alignment.CenterStart) {
            BasicText(words, style = text.copy(color = colors.dim, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = align), modifier = Modifier.fillMaxWidth(), maxLines = 1)
        }
    }

    // A card: a name, a number, and its last minutes as a line (redrawn when [tick] says there is a new value).
    @Composable
    private fun Overview(name: String, value: String, note: String, history: History, tick: Int, tint: Color, colors: BarColors, text: TextStyle, modifier: Modifier) {
        val path = remember { Path() }
        Box(modifier.fillMaxHeight().background(colors.text.copy(alpha = 0.05f), RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)).drawBehind {
            @Suppress("UNUSED_EXPRESSION") tick
            val n = history.size
            if (n < 2) return@drawBehind
            val stepX = size.width / (history.capacity - 1)
            path.rewind()
            val left = size.width - (n - 1) * stepX
            for (i in 0 until n) {
                val px = left + i * stepX
                val py = size.height - 4f - history[i].coerceIn(0f, 1f) * (size.height - 8f)
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(path, tint, style = Stroke(1.5.dp.toPx()))
            path.lineTo(size.width, size.height)
            path.lineTo(left, size.height)
            path.close()
            drawPath(path, tint.copy(alpha = 0.14f))
        }.padding(10.dp)) {
            Column {
                BasicText(name, style = text.copy(color = colors.dim, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
                BasicText(value, style = text.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold))
                BasicText(note, style = text.copy(color = colors.dim, fontSize = 11.sp))
            }
        }
    }

    // The last values, oldest first (a ring: a fixed number of floats, whatever runs how long).
    private class History(wanted: Int) {
        val capacity = wanted.coerceIn(2, 600)
        private val values = FloatArray(capacity)
        private var next = 0
        var size = 0
            private set
        fun add(v: Float) {
            values[next] = v
            next = (next + 1) % capacity
            if (size < capacity) size++
        }
        operator fun get(i: Int): Float = values[(next - size + i + capacity) % capacity]
    }

    private companion object {
        const val MIN_W = 520
        const val MIN_H = 380
    }
}
