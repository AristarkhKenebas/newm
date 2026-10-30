package newm

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.caulis.log.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import newm.bar.BarColors
import kotlin.math.exp

private val log = Logger("launcher")

// launcher { graphs { enabled, prefixes, bare, openDelay, width, height, ... } }: see LauncherGraphsSection.
private val confEnabled = configuredValue("panels.launcher.graphs.enabled", true)
private val confPrefixes = configuredValue("panels.launcher.graphs.prefixes", listOf("plot", "graph", "график"))
private val confBare = configuredValue("panels.launcher.graphs.bare", true)
private val confOpenDelay = configuredValue("panels.launcher.graphs.open_delay", 250)
private val confWidth = configuredValue("panels.launcher.graphs.width", 1180)
private val confHeight = configuredValue("panels.launcher.graphs.height", 760)
private val confPerColumn = configuredValue("panels.launcher.graphs.samples_per_column", 2)
private val confPoints = configuredValue("panels.launcher.graphs.points", 4096)
private val confMaxCurves = configuredValue("panels.launcher.graphs.max_curves", 8)
private val confRange = configuredValue("panels.launcher.graphs.range", 10.0)
private val confSliderMin = configuredValue("panels.launcher.graphs.slider_min", -10.0)
private val confSliderMax = configuredValue("panels.launcher.graphs.slider_max", 10.0)
private val confZoomSpeed = configuredValue("panels.launcher.graphs.zoom_speed", 0.18)
private val confTMin = configuredValue("panels.launcher.graphs.t_min", 0.0)
private val confTMax = configuredValue("panels.launcher.graphs.t_max", 2 * Math.PI)
private val confSpacing = configuredValue("panels.launcher.graphs.grid_spacing", 70)
private val confColors = configuredValue("panels.launcher.graphs.colors", emptyList<String>())

// After the accent, in turn (settled, readable on the dark and the light look).
private val MORE_COLORS = listOf(0xFFE8A33D, 0xFF4FB3BF, 0xFFD9648A, 0xFF8BC34A, 0xFFB08CF2).map { Color(it) }

/** What the graphs keep while they show: the query read, the sliders' values, the view. Dropped when they close. */
internal class GraphSession(query: GraphQuery) {
    var query by mutableStateOf(query)
    val values = mutableStateMapOf<Char, Double>()
    /** Null until its size is known. */
    var view by mutableStateOf<GraphView?>(null)
    var size by mutableStateOf(IntSize.Zero)
    // Where the pointer is over the graph (fingers zoom about it), in pixels.
    var pointer: Offset? = null
    var pinchLast = 1.0
    /** Moved or zoomed by hand. */
    var moved = false

    /** Fingers apart by [scale] since they began. */
    fun pinch(scale: Double) {
        val v = view ?: return
        moved = true
        val by = scale / pinchLast.coerceAtLeast(0.01)
        pinchLast = scale
        val at = pointer ?: Offset(size.width / 2f, size.height / 2f)
        view = v.zoomed(by, at.x.toDouble(), at.y.toDouble(), size.width, size.height)
    }

    fun start(width: Int) {
        view = GraphView(0.0, 0.0, width / (2 * confRange().coerceIn(1e-3, 1e6)))
    }
}

/** The settings and small words around the graphs, for the launcher. */
internal object LauncherGraphs {
    fun enabled() = confEnabled()
    fun prefixes() = confPrefixes()

    /** What is typed read as graphs (null: none, or they are off). */
    fun read(query: String): GraphQuery? = if (!confEnabled()) null else GraphQueries.read(query, confPrefixes(), confBare(), confMaxCurves().coerceIn(1, 16))

    /** What is typed while the graphs are open: whatever it is, its parts. */
    fun readOpen(query: String): GraphQuery? = GraphQueries.read(query, confPrefixes(), true, confMaxCurves().coerceIn(1, 16), forced = true)

    /** The line in the results that opens them. */
    fun resultFor(query: String) = DesktopApp(query.trim(), "Draw the graph", "", "", id = "graph:", kind = "graph")

    /** The size the launcher grows to on a screen of [screenW] x [screenH], from its own [w] x [h]. */
    fun grownSize(screenW: Int, screenH: Int, w: Int, h: Int): Pair<Int, Int> =
        minOf(confWidth(), (screenW * 0.9).toInt()).coerceAtLeast(w) to minOf(confHeight(), (screenH * 0.9).toInt()).coerceAtLeast(h)

    /** [field] with another part after it ([more]: what it starts with), the caret at the end. */
    fun appended(field: TextFieldValue, more: String): TextFieldValue {
        val t = field.text.trimEnd()
        val out = (if (t.isEmpty() || t.endsWith(";")) "$t " else "$t; ") + more
        return TextFieldValue(out, TextRange(out.length))
    }
}

/**
 * Opens and closes the graphs as the typing goes: the launcher grows a moment after the last key
 * (nothing grows at each letter of a word on its way to being something else), follows what is
 * typed while open, goes back when all is deleted (or by Escape, until the text changes).
 */
@Composable
internal fun LauncherGraphDriver(extras: LauncherExtras, query: String, read: GraphQuery?) {
    extras.typed = query
    val open = extras.graph != null
    LaunchedEffect(query, open) {
        val g = extras.graph
        if (query.isBlank()) {
            extras.closeGraph()
            extras.graphDismissed = null
            return@LaunchedEffect
        }
        if (g != null) {
            LauncherGraphs.readOpen(query)?.let { g.query = it }
            return@LaunchedEffect
        }
        if (read == null || read.curves.isEmpty() || query == extras.graphDismissed) return@LaunchedEffect
        delay(confOpenDelay().toLong().coerceIn(0, 5000))
        log.info { "Graphs open: ${read.curves.size} curves" }
        extras.openGraph(read)
    }
    // The launcher grows and comes back (the animation "launcherGrow"; off: at once).
    val grow = remember { Animatable(extras.grow) }
    LaunchedEffect(open) {
        val to = if (open) 1f else 0f
        if (NewmAnimations["launcherGrow"].on) grow.animateTo(to, NewmAnimations.spec("launcherGrow")) { extras.grow = value } else {
            grow.snapTo(to)
            extras.grow = to
        }
    }
}

/** The graphs: the expressions and sliders on the left, the graph on the right. */
@Composable
internal fun GraphPanel(session: GraphSession, colors: BarColors, text: TextStyle, modifier: Modifier, onAppend: (String) -> Unit, onRemove: (Int) -> Unit) {
    val palette = remember(colors.accent) {
        confColors().mapNotNull { colourOf(it) }.ifEmpty { listOf(colors.accent) + MORE_COLORS }
    }
    Row(modifier) {
        GraphSide(session, palette, colors, text, onAppend, onRemove, Modifier.width(290.dp).fillMaxHeight())
        Spacer(Modifier.width(10.dp))
        GraphCanvas(session, palette, colors, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun GraphSide(session: GraphSession, palette: List<Color>, colors: BarColors, text: TextStyle, onAppend: (String) -> Unit, onRemove: (Int) -> Unit, modifier: Modifier) {
    val query = session.query
    Column(modifier.padding(end = 2.dp)) {
        // The calculators: each adds a curve of its kind.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((label, more) in listOf("y(x)" to "sin(x)", "Parametric" to "(cos(3t), sin(2t))", "Polar" to "r = 1 + cos(t)")) {
                Chip(newm.bar.tr(label), colors, text) { onAppend(more) }
            }
        }
        Spacer(Modifier.height(10.dp))
        var color = 0
        query.items.forEachIndexed { i, item ->
            val curve = item.curve
            val tint = if (curve != null) palette[color++ % palette.size] else colors.warning
            Row(Modifier.fillMaxWidth().height(if (curve == null) 44.dp else 32.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(tint, CircleShape))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    BasicText(item.source, style = text.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (item.error != null) BasicText(newm.bar.tr(item.error), style = text.copy(color = colors.warning, fontSize = 11.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.size(24.dp).clicks { onRemove(i) }, contentAlignment = Alignment.Center) { newm.bar.GlyphIcon(newm.bar.Glyph.CLOSE, colors.dim, 14.dp) }
            }
        }
        Spacer(Modifier.height(10.dp))
        val variables = query.variables
        if (variables.isNotEmpty()) {
            BasicText(newm.bar.tr("Variables").uppercase(), style = text.copy(color = colors.dim, fontSize = 10.sp))
            Spacer(Modifier.height(4.dp))
            // (Few, and scrolled away from nothing: more than fit are not drawn.)
            for (letter in variables.take(8)) VariableSlider(session, letter, colors, text)
        }
        Spacer(Modifier.weight(1f))
        BasicText(newm.bar.tr("The wheel or fingers zoom, a drag moves, Esc goes back"), style = text.copy(color = colors.dim, fontSize = 11.sp))
        Spacer(Modifier.height(6.dp))
        Chip(newm.bar.tr("Back to the start"), colors, text) {
            session.moved = false
            session.start(session.size.width)
        }
    }
}

private fun Modifier.clicks(action: () -> Unit): Modifier = this.pointerInput(action) {
    awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Release) action() }
}

@Composable
private fun Chip(label: String, colors: BarColors, text: TextStyle, action: () -> Unit) {
    Box(Modifier.height(26.dp).background(colors.text.copy(alpha = 0.08f), RoundedCornerShape(8.dp)).clicks(action).padding(horizontal = 9.dp), contentAlignment = Alignment.Center) {
        BasicText(label, style = text.copy(fontSize = 12.sp), maxLines = 1)
    }
}

@Composable
private fun VariableSlider(session: GraphSession, letter: Char, colors: BarColors, text: TextStyle) {
    val low = confSliderMin()
    val high = confSliderMax().let { if (it > low) it else low + 1 }
    val value = session.values[letter] ?: 1.0
    Row(Modifier.fillMaxWidth().height(28.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(letter.toString(), style = text.copy(fontSize = 13.sp), modifier = Modifier.width(16.dp))
        val part = ((value - low) / (high - low)).toFloat().coerceIn(0f, 1f)
        val track = colors.text.copy(alpha = 0.16f)
        val accent = colors.accent
        Box(Modifier.weight(1f).fillMaxHeight().pointerInput(letter, low, high) {
            fun set(x: Float) {
                val v = low + (high - low) * (x / size.width).coerceIn(0f, 1f)
                session.values[letter] = Math.round(v * 100) / 100.0
            }
            awaitPointerEventScope {
                var held = false
                while (true) {
                    val e = awaitPointerEvent()
                    val c = e.changes.firstOrNull() ?: continue
                    when (e.type) {
                        PointerEventType.Press -> { held = true; set(c.position.x); c.consume() }
                        PointerEventType.Move -> if (held) { set(c.position.x); c.consume() }
                        PointerEventType.Release -> held = false
                        else -> {}
                    }
                }
            }
        }.drawBehind {
            val y = size.height / 2
            val r = 3.dp.toPx()
            drawRoundRect(track, Offset(0f, y - 2.dp.toPx()), Size(size.width, 4.dp.toPx()), CornerRadius(r))
            drawRoundRect(accent, Offset(0f, y - 2.dp.toPx()), Size(size.width * part, 4.dp.toPx()), CornerRadius(r))
            drawCircle(accent, 6.dp.toPx(), Offset(size.width * part, y))
        })
        BasicText(graphLabel(value), style = text.copy(fontSize = 12.sp, color = colors.dim), modifier = Modifier.width(44.dp).padding(start = 8.dp), maxLines = 1)
    }
}

/**
 * The picture: drawn only when the curves, the sliders, the view or its size changed (Compose
 * draws nothing otherwise, no frame keeps coming). The samples are worked out on another thread,
 * bounded (see [GraphSampling]); the old ones stay until the new are there.
 */
@Composable
private fun GraphCanvas(session: GraphSession, palette: List<Color>, colors: BarColors, modifier: Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 48)
    var lines by remember { mutableStateOf<List<GraphSampling.Line>>(emptyList()) }
    val curves = session.query.curves
    val size = session.size
    val view = session.view
    val values = session.values.toMap()
    LaunchedEffect(curves.map { it.source }, view, size, values) {
        if (view == null || size.width <= 0 || size.height <= 0) return@LaunchedEffect
        val perColumn = confPerColumn()
        val points = confPoints()
        val from = confTMin()
        val to = confTMax()
        lines = withContext(Dispatchers.Default) {
            val vars = DoubleArray(26) { 1.0 }
            for ((k, v) in values) vars[GraphExpr.slot(k)] = v
            curves.map { c ->
                when (c.mode) {
                    GraphMode.FUNCTION -> GraphSampling.function(c.first, vars, view, size.width, size.height, perColumn)
                    GraphMode.PARAMETRIC -> GraphSampling.parametric(c.first, c.second!!, vars, view, size.width, size.height, from, to, points)
                    GraphMode.POLAR -> GraphSampling.polar(c.first, vars, view, size.width, size.height, from, to, points)
                }
            }
        }
    }
    val paths = remember { ArrayList<Path>() }
    val latest by rememberUpdatedState(lines)
    val shape = RoundedCornerShape(14.dp)
    val zoomSpeed = confZoomSpeed()
    val spacing = confSpacing().coerceIn(30, 400).toDouble()
    val labelStyle = TextStyle(color = colors.dim, fontSize = 10.sp)
    Box(
        modifier.clip(shape).background(colors.text.copy(alpha = 0.04f), shape)
            .onSizeChanged { s ->
                session.size = s
                // (It grows: the first view keeps fitting until someone moves it.)
                if (!session.moved && s.width > 0) session.start(s.width)
            }
            .pointerInput(session) {
                awaitPointerEventScope {
                    var held: Offset? = null
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        val c = e.changes.firstOrNull() ?: continue
                        val v = session.view ?: continue
                        session.pointer = c.position
                        when (e.type) {
                            PointerEventType.Press -> {
                                held = c.position
                                session.moved = true
                            }
                            PointerEventType.Release -> held = null
                            PointerEventType.Move -> held?.let { from ->
                                session.view = v.panned((c.position.x - from.x).toDouble(), (c.position.y - from.y).toDouble())
                                held = c.position
                            }
                            PointerEventType.Scroll -> {
                                session.moved = true
                                val by = exp(-c.scrollDelta.y.toDouble() * zoomSpeed)
                                session.view = v.zoomed(by, c.position.x.toDouble(), c.position.y.toDouble(), session.size.width, session.size.height)
                            }
                            else -> {}
                        }
                        c.consume()
                    }
                }
            }
            .drawBehind {
                val v = session.view ?: return@drawBehind
                grid(v, spacing, colors, measurer, labelStyle)
                val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                latest.forEachIndexed { i, line ->
                    while (paths.size <= i) paths += Path()
                    val p = paths[i]
                    p.rewind()
                    var pen = false
                    val pts = line.points
                    var k = 0
                    while (k + 1 < line.count) {
                        val x = pts[k]
                        val y = pts[k + 1]
                        k += 2
                        if (x.isNaN()) { pen = false; continue }
                        if (pen) p.lineTo(x, y) else { p.moveTo(x, y); pen = true }
                    }
                    drawPath(p, palette[i % palette.size], style = stroke)
                }
            },
    )
}

// The grid, the axes and the numbers on them (only the lines that are in sight, a bounded number).
private fun DrawScope.grid(v: GraphView, spacing: Double, colors: BarColors, measurer: androidx.compose.ui.text.TextMeasurer, label: TextStyle) {
    val w = size.width.toInt()
    val h = size.height.toInt()
    val step = GraphSampling.step(v.pxPerUnit, spacing)
    val line = colors.text.copy(alpha = 0.08f)
    val fine = colors.text.copy(alpha = 0.035f)
    val axis = colors.text.copy(alpha = 0.45f)
    val xs = GraphSampling.ticks(v.xOf(0.0, w), v.xOf(w.toDouble(), w), step)
    val ys = GraphSampling.ticks(v.yOf(h.toDouble(), h), v.yOf(0.0, h), step)
    val fx = GraphSampling.ticks(v.xOf(0.0, w), v.xOf(w.toDouble(), w), step / 5)
    val fy = GraphSampling.ticks(v.yOf(h.toDouble(), h), v.yOf(0.0, h), step / 5)
    for (x in fx) drawLine(fine, Offset(v.columnOf(x, w).toFloat(), 0f), Offset(v.columnOf(x, w).toFloat(), size.height))
    for (y in fy) drawLine(fine, Offset(0f, v.rowOf(y, h).toFloat()), Offset(size.width, v.rowOf(y, h).toFloat()))
    for (x in xs) drawLine(line, Offset(v.columnOf(x, w).toFloat(), 0f), Offset(v.columnOf(x, w).toFloat(), size.height))
    for (y in ys) drawLine(line, Offset(0f, v.rowOf(y, h).toFloat()), Offset(size.width, v.rowOf(y, h).toFloat()))
    val ax = v.columnOf(0.0, w).toFloat()
    val ay = v.rowOf(0.0, h).toFloat()
    drawLine(axis, Offset(ax, 0f), Offset(ax, size.height), 1.5f)
    drawLine(axis, Offset(0f, ay), Offset(size.width, ay), 1.5f)
    // The numbers stay in sight along the edge when an axis has gone off.
    val labelY = ay.coerceIn(4f, size.height - 18f)
    val labelX = ax.coerceIn(4f, size.width - 40f)
    for (x in xs) {
        if (x == 0.0 || kotlin.math.abs(x) < step / 2) continue
        drawText(measurer, graphLabel(x), Offset(v.columnOf(x, w).toFloat() + 3f, labelY + 2f), label)
    }
    for (y in ys) {
        if (kotlin.math.abs(y) < step / 2) continue
        drawText(measurer, graphLabel(y), Offset(labelX + 3f, v.rowOf(y, h).toFloat() + 2f), label)
    }
}
