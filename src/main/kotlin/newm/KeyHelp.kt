package newm

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.caulis.compose.ComposeHandle
import dev.caulis.compose.compose
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger
import kotlinx.coroutines.launch
import newm.bar.BarColors
import newm.bar.tr
import newm.ui.kit.*

private val log = Logger("keys")

/**
 * The keys' help (Super+/): every key that does something now — the configuration's, newm's
 * defaults, Caulis's own, the mouse and the touchpad, the keys inside the menus, lines of plugins
 * and of keysHelp { line() } — by what they are for. The groups stand beside the list (on a
 * narrow screen only the list); typing searches; pressing a key with Super finds that key;
 * the arrows choose a line, Tab goes to the next group, Enter does what the line says.
 * Nothing of it is composed while it is closed, and its scene goes soon after.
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
                val (w, h) = keyHelpSize(m.area.width, m.area.height, confKeyHelpWidth(), confKeyHelpHeight(), confKeyHelpMargin())
                Rect(m.area.x + (m.area.width - w) / 2, m.area.y + (m.area.height - h) / 2, w, h)
            }
        },
    ) { _ -> if (keyHelpFade.visible || keyHelpShown) KeyHelpPanel(this) }

/** The help opened or closed: closed, its scene is let go after keysHelp { releaseSeconds }. */
internal fun Layout.keyHelpOpenedOrClosed(open: Boolean) {
    val widget = keyHelpHandle?.widget ?: return
    if (open) {
        widget.keepHiddenSeconds = null
        return
    }
    val seconds = confKeyHelpRelease().coerceIn(0, 3600)
    if (seconds > 0) {
        widget.keepHiddenSeconds = seconds
        log.trace { "The keys' help lets its scene go in $seconds s" }
    }
}

// The shadow's room around the panel in its scene.
private val OUTSIDE = 14.dp

@Composable
internal fun KeyHelpPanel(wm: Shell) {
    val colors = wm.barModel.colorsNow()
    val text = TextStyle(color = colors.text, fontSize = ui().body)
    val opened = wm.keyHelpOpened
    // Read once each time it opens; only the rows in sight are drawn (lazy lists).
    val entries = remember(opened) { wm.keyHelpEntries() }
    var query by remember(opened) { mutableStateOf("") }
    val shown = remember(entries, query) { keyHelpSearch(entries, query) }
    val rows = remember(shown) { keyHelpRows(shown) }
    val sections = remember(rows) { keyHelpSections(rows) }
    val rowOfLine = remember(rows) { rows.withIndex().filter { it.value is KeyHelpRow.Line }.map { it.index } }
    var selected by remember(opened) { mutableIntStateOf(0) }
    // (Read while drawing and by what depends on it, so that choosing another line redraws two rows.)
    val current by remember(sections) { derivedStateOf { sections.lastOrNull { it.firstLine <= selected }?.title } }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    var byKeys by remember(opened) { mutableIntStateOf(0) }
    var following by remember(opened) { mutableStateOf(false) }

    LaunchedEffect(query) {
        selected = 0
        list.scrollToItem(0)
    }
    // A key pressed with Super: its line (or the words that nothing does it).
    LaunchedEffect(wm.keyHelpPressed) {
        wm.keyHelpPressed?.let { combo ->
            query = keyHelpWords(combo)
            wm.keyHelpPressed = null
        }
    }
    // Chosen with the keys: scrolled into sight, its group's title too when it is the first line.
    LaunchedEffect(byKeys) {
        if (byKeys != 0) rowOfLine.getOrNull(selected)?.let { row ->
            following = true
            scrollRowIntoSight(list, row, rows)
            following = false
        }
    }
    // Scrolled with the wheel: the choice stays among the rows in sight, and the side list follows.
    LaunchedEffect(rowOfLine) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo.let { v -> (v.firstOrNull()?.index ?: 0) to (v.lastOrNull()?.index ?: 0) } }.collect { (first, last) ->
            val row = rowOfLine.getOrNull(selected) ?: return@collect
            if (following || row in first..last) return@collect
            val at = rowOfLine.indexOfFirst { it >= first + 1 }.takeIf { it >= 0 } ?: rowOfLine.lastIndex
            selected = if (row < first) at else rowOfLine.indexOfLast { it <= last - 1 }.coerceAtLeast(0)
        }
    }

    fun step(by: Int) {
        if (rowOfLine.isEmpty()) return
        selected = (selected + by).coerceIn(0, rowOfLine.lastIndex)
        byKeys++
    }
    fun toSection(line: Int) {
        selected = line
        // (Its title at the top: the whole group in sight, as far as it goes.)
        val row = rowOfLine.getOrElse(line) { 0 }
        scope.launch { list.scrollToItem((row - 1).coerceAtLeast(0)) }
    }
    fun run(entry: KeyHelpEntry) {
        val action = entry.run ?: return
        log.info { "A line of the keys' help run" }
        wm.keyHelpShown = false
        action()
    }

    Box(
        Modifier.fillMaxSize().padding(OUTSIDE)
            .kitSurface(colors, ui().shapeLg, ui().lg, ui().elevationHigh, colors.surface)
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val empty = query.isEmpty()
                when (e.key) {
                    Key.Escape -> if (query.isNotEmpty()) query = "" else wm.keyHelpShown = false
                    Key.DirectionDown -> step(1)
                    Key.DirectionUp -> step(-1)
                    Key.PageDown -> step(8)
                    Key.PageUp -> step(-8)
                    Key.Tab -> toSection(keyHelpNextSection(sections, selected, if (e.isShiftPressed) -1 else 1))
                    // (With something typed these move the caret.)
                    Key.DirectionRight -> if (empty) toSection(keyHelpNextSection(sections, selected, 1)) else return@onPreviewKeyEvent false
                    Key.DirectionLeft -> if (empty) toSection(keyHelpNextSection(sections, selected, -1)) else return@onPreviewKeyEvent false
                    Key.MoveHome -> if (empty || e.isCtrlPressed) step(-rowOfLine.size) else return@onPreviewKeyEvent false
                    Key.MoveEnd -> if (empty || e.isCtrlPressed) step(rowOfLine.size) else return@onPreviewKeyEvent false
                    Key.Enter, Key.NumPadEnter -> (rows.getOrNull(rowOfLine.getOrElse(selected) { -1 }) as? KeyHelpRow.Line)?.let { run(it.entry) }
                    else -> return@onPreviewKeyEvent false
                }
                true
            }
            .padding(horizontal = ui().spaceLg.dp, vertical = ui().spaceMd.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val shape = keyHelpShape(maxWidth.value.toInt(), maxHeight.value.toInt(), confKeyHelpSideListFrom(), confKeyHelpStackBelow())
            // (Here, not above: the search's field exists only once this part is composed.)
            LaunchedEffect(opened) { runCatching { focus.requestFocus() }.onFailure { log.warn("The keys' help's search could not take the keys: $it") } }
            Column(Modifier.fillMaxSize()) {
                Header(wm, shape, colors, text, query, entries.size, focus) { query = it }
                Spacer(Modifier.height(ui().spaceSm.dp))
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    if (shape.sideList) {
                        SideList(sections, { current }, colors, text, ::toSection)
                        Spacer(Modifier.width(ui().spaceMd.dp))
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        if (rows.isEmpty()) NothingFound(query, colors, text)
                        LazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
                            items(rows.size, key = { i ->
                                when (val r = rows[i]) {
                                    is KeyHelpRow.Title -> "title:${r.section}"
                                    is KeyHelpRow.Line -> "line:${r.index}:${r.entry.what}"
                                }
                            }) { i ->
                                when (val row = rows[i]) {
                                    is KeyHelpRow.Title -> GroupTitle(row.section, i == 0, colors, text)
                                    is KeyHelpRow.Line -> LineRow(row, query, shape.stacked, { selected == row.index }, colors, text,
                                        onChoose = { selected = row.index }, onRun = { run(row.entry) })
                                }
                            }
                        }
                    }
                }
                if (shape.hints) Hints(colors, text)
            }
        }
    }
}

// The row in sight: below, the last in sight; above, the first (with the title over a group's first line).
private suspend fun scrollRowIntoSight(list: LazyListState, row: Int, rows: List<KeyHelpRow>) {
    val info = list.layoutInfo
    val whole = info.visibleItemsInfo.filter { it.offset >= 0 && it.offset + it.size <= info.viewportEndOffset }.map { it.index }
    if (row in whole && (row == 0 || rows[row - 1] !is KeyHelpRow.Title || row - 1 in whole)) return
    val top = if (row > 0 && rows[row - 1] is KeyHelpRow.Title) row - 1 else row
    val first = whole.firstOrNull() ?: list.firstVisibleItemIndex
    val target = if (row > (whole.lastOrNull() ?: first)) (row - whole.size.coerceAtLeast(1) + 1).coerceAtLeast(0) else top
    if (NewmAnimations["scroll"].on) list.animateScrollToItem(target) else list.scrollToItem(target)
}

@Composable
private fun Header(wm: Shell, shape: KeyHelpShape, colors: BarColors, text: TextStyle, query: String, total: Int, focus: FocusRequester, onQuery: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicText(tr("Keys"), style = text.copy(fontSize = ui().headline, fontWeight = FontWeight.SemiBold), maxLines = 1)
        if (shape.sideList) {
            Spacer(Modifier.width(ui().spaceSm.dp))
            BasicText("$total", style = text.copy(color = colors.dim, fontSize = ui().label), maxLines = 1)
        }
        Spacer(Modifier.width(ui().spaceMd.dp))
        Field(
            query, onQuery, colors, text, Modifier.weight(1f), placeholder = tr(if (shape.sideList) "Type to search keys" else "Search"), height = 32.dp, ring = false, focus = focus,
            leading = { newm.bar.GlyphIcon(newm.bar.Glyph.SEARCH, colors.dim, 16.dp) },
        )
        Spacer(Modifier.width(ui().spaceSm.dp))
        IconButton(newm.bar.Glyph.CLOSE, colors, 28.dp, quiet = true) { wm.keyHelpShown = false }
    }
}

@Composable
private fun SideList(sections: List<KeyHelpSectionInfo>, current: () -> String?, colors: BarColors, text: TextStyle, onChoose: (Int) -> Unit) {
    LazyColumn(Modifier.width(KEY_HELP_SIDE_WIDTH.dp).fillMaxHeight()) {
        items(sections.size, key = { sections[it].title }) { i ->
            val s = sections[i]
            // The groups of the menus apart from those of the desktop.
            if (s.inside && (i == 0 || !sections[i - 1].inside)) SectionTitle("Inside menus", colors, text)
            SideRow(s, { current() == s.title }, colors, text) { onChoose(s.firstLine) }
        }
    }
}

@Composable
private fun SideRow(section: KeyHelpSectionInfo, chosen: () -> Boolean, colors: BarColors, text: TextStyle, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val lit = chosen()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 30.dp).background(if (lit) colors.selected else if (hovered) colors.hover else Color.Transparent, ui().shapeSm)
            .hoverable(source).onClick(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(tr(section.title), style = text.copy(fontSize = ui().label, fontWeight = if (lit) FontWeight.SemiBold else FontWeight.Normal), modifier = Modifier.weight(1f))
        Spacer(Modifier.width(6.dp))
        BasicText("${section.count}", style = text.copy(color = colors.dim, fontSize = ui().caption), maxLines = 1)
    }
}

@Composable
private fun GroupTitle(title: String, first: Boolean, colors: BarColors, text: TextStyle) {
    BasicText(
        tr(title), style = text.copy(fontWeight = FontWeight.SemiBold, color = colors.accent),
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = if (first) 2.dp else ui().spaceMd.dp, bottom = ui().spaceXs.dp),
    )
}

@Composable
private fun LineRow(row: KeyHelpRow.Line, query: String, stacked: Boolean, chosen: () -> Boolean, colors: BarColors, text: TextStyle, onChoose: () -> Unit, onRun: () -> Unit) {
    val entry = row.entry
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val isChosen by remember { derivedStateOf(chosen) }
    val lit = colors.selected
    val hover = colors.hover
    val marker = ui().marker
    val accent = colors.accent
    val highlight = colors.warning
    val radius = ui().sm
    val words = remember(entry.what, query) { keyHelpHighlighted(tr(entry.what), query, accent) }
    val caps: @Composable () -> Unit = {
        WrapRow(end = !stacked) { for (k in entry.keys) KeyCap(keyHelpCapText(k), colors, maxLines = 3) }
    }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 32.dp)
            .drawBehind {
                if (chosen()) {
                    drawRoundRect(lit, cornerRadius = CornerRadius(radius.toPx()))
                    if (marker) drawRoundRect(Brush.verticalGradient(listOf(accent, highlight)), Offset(0f, size.height * 0.2f), Size(3.dp.toPx(), size.height * 0.6f), CornerRadius(2.dp.toPx()))
                } else if (hovered) drawRoundRect(hover, cornerRadius = CornerRadius(radius.toPx()))
            }
            .hoverable(source).onClick(onClick = onChoose).padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                BasicText(words, style = text)
                caps()
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(words, style = text, modifier = Modifier.weight(3f))
                Spacer(Modifier.width(ui().spaceMd.dp))
                // (At most two parts of five: a line with many keys wraps them, its words keep their room.)
                Box(Modifier.weight(2f), contentAlignment = Alignment.CenterEnd) { caps() }
                // (Its room is always kept: the keys do not move as the choice goes by.)
                if (confKeyHelpEnterRuns()) Box(Modifier.padding(start = ui().spaceXs.dp).size(22.dp)) {
                    if (entry.run != null && isChosen) IconButton(newm.bar.Glyph.PLAY, colors, 22.dp, quiet = true, onClick = onRun)
                }
            }
        }
    }
}

// [words] with what [query] found in them in the accent's colour.
private fun keyHelpHighlighted(words: String, query: String, accent: Color): AnnotatedString {
    val found = query.trim().split(Regex("\\s+")).filter { it.length > 1 }
    if (found.isEmpty()) return AnnotatedString(words)
    val marks = BooleanArray(words.length)
    for (f in found) {
        var at = words.indexOf(f, ignoreCase = true)
        while (at >= 0) {
            for (i in at until at + f.length) marks[i] = true
            at = words.indexOf(f, at + f.length, ignoreCase = true)
        }
    }
    return buildAnnotatedString {
        var i = 0
        while (i < words.length) {
            var end = i
            while (end < words.length && marks[end] == marks[i]) end++
            if (marks[i]) withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) { append(words.substring(i, end)) } else append(words.substring(i, end))
            i = end
        }
    }
}

@Composable
private fun NothingFound(query: String, colors: BarColors, text: TextStyle) {
    BasicText(tr("No key does “%s”").replace("%s", query), style = text.copy(color = colors.dim), modifier = Modifier.padding(ui().spaceMd.dp))
}

@Composable
private fun Hints(colors: BarColors, text: TextStyle) {
    val hints = buildList {
        add("↑ ↓ choose")
        add("Tab: next group")
        if (confKeyHelpEnterRuns()) add("Enter runs it")
        if (confKeyHelpPressToFind()) add("Super + a key finds it")
        add("Esc closes")
    }
    BasicText(
        hints.joinToString("  ·  ") { tr(it) }, style = text.copy(color = colors.dim, fontSize = ui().caption), maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = ui().spaceSm.dp, start = 8.dp),
    )
}
