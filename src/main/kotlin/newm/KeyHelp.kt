package newm

import newm.ui.kit.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.caulis.compose.ComposeHandle
import dev.caulis.compose.compose
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import kotlinx.coroutines.launch
import newm.bar.BarColors
import newm.bar.tr

private val log = Logger("keys")

/**
 * The keys' help (Super+/): every key that does something now — the configuration's, newm's
 * defaults, Caulis's own (the laptop's keys, the text consoles, quitting), the mouse and the
 * touchpad, and the keys inside the launcher, the clipboard's history and the screenshot
 * chooser — in groups, with words in the user's language. Typing searches it; it scrolls.
 */
internal fun Layout.showKeyHelp(): ComposeHandle =
    caulis.compose(
        appearance = { _ -> keyHelpFade.appearance(rise = 10f, smallest = 0.95f) }, moving = { keyHelpFade.moving },
        // It takes the keyboard while open (the search); a press elsewhere closes it.
        takesKeyboard = true,
        onPressOutside = { _, _, _ ->
            if (keyHelpShown) keyHelpShown = false
            false
        },
        place = { m ->
            // On the monitor with the pointer.
            val d = caulis.desktop
            val target = d.monitors.firstOrNull { it.area.contains(Rect(d.pointerX.toInt(), d.pointerY.toInt(), 1, 1)) } ?: d.monitors.firstOrNull()
            // (Never over the lock screen.)
            if (!keyHelpFade.visible || m !== target || lockShown()) {
                null
            } else {
                // (As wide as before; at most this high: the rest scrolls.)
                val w = minOf(1060, m.area.width - 80)
                val h = minOf(820, m.area.height - 80)
                Rect(m.area.x + (m.area.width - w) / 2, m.area.y + (m.area.height - h) / 2, w, h)
            }
        },
    ) { _ -> if (keyHelpFade.visible || keyHelpShown) KeyHelpPanel(this) }

@Composable
internal fun KeyHelpPanel(wm: Layout) {
    val colors = wm.barModel.colorsNow()
    val surface = colors.surface
    val text = TextStyle(color = colors.text, fontSize = ui().body)
    val shape = ui().shapeLg
    val opened = wm.keyHelpOpened
    // Read once each time it opens; only the rows in sight are drawn (a lazy list).
    val entries = remember(opened) { wm.keyHelpEntries() }
    var query by remember(opened) { mutableStateOf("") }
    val shown = remember(entries, query) { entries.filter { keyHelpMatches(it, query) } }
    // Its rows: a group's title, then its lines two by two.
    val rows = remember(shown) {
        buildList<Any> {
            for ((group, lines) in shown.groupBy { it.group }) {
                add(group)
                addAll(lines.chunked(2))
            }
        }
    }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    LaunchedEffect(opened) { runCatching { focus.requestFocus() } }
    LaunchedEffect(query) { list.scrollToItem(0) }
    Box(
        Modifier.fillMaxSize().padding(14.dp)
            .kitSurface(colors, shape, ui().lg, ui().elevationHigh, surface)
            .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 10.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(newm.bar.Glyph.CLOSE, colors, 28.dp) { wm.keyHelpShown = false }
                Spacer(Modifier.width(10.dp))
                BasicText(tr("Keys"), style = text.copy(fontSize = ui().headline, fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.width(18.dp))
                // The search: typing filters the lines (keys, words, groups).
                Box(
                    Modifier.weight(1f).height(32.dp).background(colors.fill, ui().shapeSm)
                        .border(1.dp, colors.fill, ui().shapeSm).padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) BasicText(tr("Type to search keys"), style = text.copy(color = colors.dim))
                    BasicTextField(
                        query, { query = it },
                        Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            val by = when (e.key) {
                                Key.Escape -> {
                                    if (query.isNotEmpty()) query = "" else wm.keyHelpShown = false
                                    return@onPreviewKeyEvent true
                                }
                                Key.DirectionDown -> 1
                                Key.DirectionUp -> -1
                                Key.PageDown -> 8
                                Key.PageUp -> -8
                                else -> return@onPreviewKeyEvent false
                            }
                            scope.launch { list.scrollToItem((list.firstVisibleItemIndex + by).coerceIn(0, (rows.size - 1).coerceAtLeast(0))) }
                            true
                        },
                        singleLine = true,
                        textStyle = text,
                        cursorBrush = SolidColor(colors.accent),
                    )
                }
                Spacer(Modifier.width(14.dp))
                BasicText(tr("Esc closes"), style = text.copy(color = colors.dim, fontSize = ui().label))
            }
            Spacer(Modifier.height(8.dp))
            if (rows.isEmpty()) BasicText(tr("No key does “%s”").replace("%s", query), style = text.copy(color = colors.dim), modifier = Modifier.padding(12.dp))
            LazyColumn(state = list, modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(rows.size) { i ->
                    when (val row = rows[i]) {
                        is KeyHelpGroup -> BasicText(
                            tr(row.title), style = text.copy(fontSize = ui().body, fontWeight = FontWeight.SemiBold, color = colors.accent),
                            modifier = Modifier.padding(top = if (i == 0) 2.dp else 12.dp, bottom = 4.dp),
                        )
                        is List<*> -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            for (line in row) KeyRow(line as KeyHelpEntry, colors, text, Modifier.weight(1f))
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyRow(entry: KeyHelpEntry, colors: BarColors, text: TextStyle, modifier: Modifier) {
    Row(modifier.heightIn(min = 30.dp).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        val faint = text.copy(color = colors.dim, fontSize = ui().caption)
        // The keys: each combination a keycap; long ones one under the other.
        val stacked = entry.keys.size > 1 && entry.keys.sumOf { it.length } > 24
        Box(Modifier.width(250.dp)) {
            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { for (k in entry.keys) KeyCap(keyHelpKeyText(k), colors) }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    entry.keys.forEachIndexed { n, k ->
                        if (n > 0) BasicText(" / ", style = faint)
                        KeyCap(keyHelpKeyText(k), colors)
                    }
                }
            }
        }
        BasicText(tr(entry.what), style = text, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
