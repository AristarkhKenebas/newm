package newm

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import newm.bar.Glyph
import newm.bar.GlyphIcon
import newm.ui.kit.*

// The clipboard's history as it shows: the panel and its parts (what it holds: Clipboard.kt).

// Where the keys are in the window: the search, the kinds, clearing, the list, the actions.
internal enum class Zone { SEARCH, KINDS, CLEAR, LIST, ACTIONS }

@Composable
internal fun ClipboardHistory.ClipboardPanel(history: ClipboardHistory, warm: Boolean = false) {
    if (!warm && !history.shown && !fade.visible) return
    val colors = wm.barModel.colorsNow()
    val text = TextStyle(color = colors.text, fontSize = ui().body)
    var query by remember(opened) { mutableStateOf("") }
    var filter by remember(opened) { mutableStateOf(ClipFilter.ALL) }
    var selected by remember(opened) { mutableIntStateOf(0) }
    var zone by remember(opened) { mutableStateOf(Zone.SEARCH) }
    var action by remember(opened) { mutableIntStateOf(0) }
    // The clearing menu: open, and its row in focus (0: everything, then text, pictures, files).
    var clearMenu by remember(opened) { mutableStateOf(false) }
    var clearRow by remember(opened) { mutableIntStateOf(0) }
    // clipboard { clearAtOnce = false }: "Clear" asked once (of which kind: [askedKind]), the next one clears.
    var clearAsked by remember(opened) { mutableStateOf(false) }
    var askedKind by remember(opened) { mutableStateOf<ClipKind?>(null) }
    val focus = remember { FocusRequester() }
    val list = rememberLazyListState()
    LaunchedEffect(opened) { runCatching { focus.requestFocus() } }
    // The pinned ones first, then the newest.
    val shown = history.entries.filter { e ->
        filter.has(e) && (query.isBlank() || e.text?.contains(query, ignoreCase = true) == true || e.source?.contains(query, ignoreCase = true) == true ||
            e.fileNames.any { it.contains(query, ignoreCase = true) } || (e.png != null && "picture image картинка изображение".contains(query.lowercase())))
    }.sortedByDescending { it.pinned }
    LaunchedEffect(shown.size) { if (selected >= shown.size) selected = (shown.size - 1).coerceAtLeast(0) }
    var byKeys by remember(opened) { mutableIntStateOf(0) }
    LaunchedEffect(byKeys) { if (byKeys > 0 && shown.isNotEmpty()) selected.coerceAtMost(shown.size - 1).let { if (NewmAnimations["scroll"].on) list.animateScrollToItem(it) else list.scrollToItem(it) } }
    // (Read when needed, not while composing: choosing another then redraws only the
    // preview and two rows — reading it here composed the whole window anew on each row
    // the pointer passed, and the pointer lagged.)
    fun current() = shown.getOrNull(selected)
    val clearKinds = listOf<ClipKind?>(null, ClipKind.TEXT, ClipKind.PICTURES, ClipKind.FILES)
    val actions = listOf<Pair<String, () -> Unit>>(
        "Copy" to { current()?.let(history::use) },
        "Pin" to { current()?.let(history::pin) },
        "Delete" to { current()?.let(history::remove) },
    )
    fun clearNow(kind: ClipKind?) {
        if (!history.canClear(kind)) return
        if (!confClipClearAtOnce() && !(clearAsked && askedKind == kind)) {
            clearAsked = true
            askedKind = kind
            return
        }
        history.clear(kind)
        clearAsked = false
        clearMenu = false
        selected = 0
    }
    fun ring(on: Boolean) = if (on) Modifier.border(2.dp, colors.accent, ui().shapeLg) else Modifier

    // All the keys of the window: Tab and Shift+Tab go from part to part; the arrows or
    // h j k l move within one; Enter does it; Escape closes the menu, then the window.
    fun onKey(e: androidx.compose.ui.input.key.KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown) return false
        // (Asked whether to clear: any other key than Enter is "no".)
        if (clearAsked && e.key != Key.Enter && e.key != Key.NumPadEnter) clearAsked = false
        // The hints first: Enter or Escape is "Got it".
        if (!hintsSeen && (e.key == Key.Enter || e.key == Key.NumPadEnter || e.key == Key.Escape)) {
            hintsDone(false)
            return true
        }
        val left = e.key == Key.DirectionLeft || zone != Zone.SEARCH && e.key == Key.H
        val right = e.key == Key.DirectionRight || zone != Zone.SEARCH && e.key == Key.L
        val down = e.key == Key.DirectionDown || zone != Zone.SEARCH && e.key == Key.J
        val up = e.key == Key.DirectionUp || zone != Zone.SEARCH && e.key == Key.K
        if (e.key == Key.Escape) {
            if (clearMenu) clearMenu = false else history.close()
            return true
        }
        if (e.key == Key.Tab) {
            clearMenu = false
            val zones = Zone.entries
            zone = zones[Math.floorMod(zone.ordinal + if (e.isShiftPressed) -1 else 1, zones.size)]
            return true
        }
        if (clearMenu) {
            when {
                down -> clearRow = (clearRow + 1).coerceAtMost(clearKinds.size - 1)
                up -> clearRow = (clearRow - 1).coerceAtLeast(0)
                e.key == Key.Enter || e.key == Key.NumPadEnter -> clearNow(clearKinds[clearRow])
                else -> return zone != Zone.SEARCH
            }
            return true
        }
        if (keyEventIs(confClipPinKey(), e)) { current()?.let(history::pin); return true }
        when (zone) {
            Zone.SEARCH, Zone.LIST -> when {
                down -> { selected = (selected + 1).coerceAtMost(shown.size - 1); byKeys++ }
                up -> { selected = (selected - 1).coerceAtLeast(0); byKeys++ }
                e.key == Key.Enter || e.key == Key.NumPadEnter -> current()?.let(history::use)
                e.key == Key.Delete -> current()?.let(history::remove)
                zone == Zone.LIST && (left || right) -> zone = if (right) Zone.ACTIONS else Zone.KINDS
                else -> return zone != Zone.SEARCH
            }
            Zone.KINDS -> when {
                left -> filter = ClipFilter.entries[(filter.ordinal - 1).coerceAtLeast(0)].also { selected = 0 }
                right -> filter = ClipFilter.entries[(filter.ordinal + 1).coerceAtMost(ClipFilter.entries.size - 1)].also { selected = 0 }
                down -> zone = Zone.LIST
                else -> {}
            }
            Zone.CLEAR -> when {
                e.key == Key.Enter || e.key == Key.NumPadEnter -> clearNow(null)
                down || e.key == Key.Spacebar -> { clearMenu = true; clearRow = 0 }
                else -> {}
            }
            Zone.ACTIONS -> when {
                left -> action = (action - 1).coerceAtLeast(0)
                right -> action = (action + 1).coerceAtMost(actions.size - 1)
                up || down -> { selected = (selected + if (down) 1 else -1).coerceIn(0, (shown.size - 1).coerceAtLeast(0)); byKeys++ }
                e.key == Key.Enter || e.key == Key.NumPadEnter -> actions[action].second()
                else -> {}
            }
        }
        return true
    }

    val shape = ui().shapeXl
    Box(
        Modifier.fillMaxSize().padding(16.dp)
            .kitSurface(colors, shape, ui().xl, ui().elevationHigh)
            .padding(16.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            // The search, and clearing (everything, or one kind from the menu).
            Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).fillMaxHeight().then(ring(zone == Zone.SEARCH)).background(colors.fill, ui().shapeMd).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    GlyphIcon(Glyph.SEARCH, colors.dim, 17.dp)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) BasicText(newm.bar.tr("Search what was copied"), style = text.copy(color = colors.dim, fontSize = ui().title))
                        BasicTextField(
                            query, { if (zone == Zone.SEARCH) { query = it; selected = 0 } }, singleLine = true, textStyle = text.copy(fontSize = ui().title), cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent(::onKey),
                        )
                    }
                    // Which kind: everything, texts, pictures, files, the pinned ones (a click: the next).
                    KindSwitch(filter, zone == Zone.KINDS, colors, text) { filter = ClipFilter.entries[(filter.ordinal + 1) % ClipFilter.entries.size]; selected = 0 }
                }
                Spacer(Modifier.width(10.dp))
                // Clearing, one button: the bin and the word, a line, the arrow (one kind only).
                ClearButton(history.canClear(), zone == Zone.CLEAR, colors, text, if (clearAsked && askedKind == null) "Really clear?" else "Clear",
                    onClear = { clearNow(null) }, onMenu = { clearMenu = !clearMenu; clearRow = 0; clearAsked = false })
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (shown.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            GlyphIcon(Glyph.COPY, colors.dim, 40.dp)
                            Spacer(Modifier.height(12.dp))
                            BasicText(newm.bar.tr(if (history.entries.isEmpty()) "Nothing copied yet — what you copy shows up here." else "Nothing here"), style = text.copy(color = colors.dim))
                        }
                    }
                } else Row(Modifier.fillMaxSize()) {
                    // The list.
                    LazyColumn(state = list, modifier = Modifier.width(380.dp).fillMaxHeight().then(ring(zone == Zone.LIST)).padding(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        itemsIndexed(shown, key = { _, e -> System.identityHashCode(e) }) { i, entry ->
                            EntryRow(entry, { selected == i }, colors, text, onHover = { selected = i }, onClick = { history.use(entry) },
                                onPin = { history.pin(entry) }, onRemove = { history.remove(entry) })
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    // What the chosen one is, whole, and what can be done with it.
                    Box(Modifier.weight(1f).fillMaxHeight()) { PreviewOf(::current) { current ->
                    Column(Modifier.fillMaxSize().background(colors.fill, ui().shapeLg).padding(16.dp)) {
                        if (current != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SourceIcon(current, colors, 22.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    BasicText(current.source ?: newm.bar.tr(when (current.kind) { ClipKind.PICTURES -> "Picture"; ClipKind.FILES -> "Files"; else -> "Text" }),
                                        style = text.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
                                    BasicText(listOfNotNull(
                                        current.ago(),
                                        current.files?.let { newm.bar.tr("%s files").replace("%s", it.size.toString()) }
                                            ?: current.text?.let { newm.bar.tr("%s characters").replace("%s", it.length.toString()) },
                                        current.picture?.let { "${current.width} × ${current.height}" },
                                    ).joinToString(" · "), style = text.copy(color = colors.dim, fontSize = ui().label))
                                }
                                // What can be done: copy, pin, delete (pictures alone; Tab reaches them too).
                                Row(Modifier.then(ring(zone == Zone.ACTIONS)).padding(2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    @Composable
                                    fun lit(i: Int) = zone == Zone.ACTIONS && action == i
                                    ActionIcon(Glyph.COPY, lit(0), true, colors) { history.use(current) }
                                    ActionIcon(if (current.pinned) Glyph.UNPIN else Glyph.PIN, lit(1), current.pinned, colors) { history.pin(current) }
                                    ActionIcon(Glyph.TRASH, lit(2), false, colors, danger = true) { history.remove(current) }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                when {
                                    current.picture != null -> Image(current.picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium)
                                    current.files != null -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        for ((name, uri) in current.fileNames.zip(current.files)) Row(verticalAlignment = Alignment.CenterVertically) {
                                            GlyphIcon(Glyph.FILE, colors.dim, 16.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Column {
                                                BasicText(name, style = text.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                BasicText(java.net.URLDecoder.decode(uri.removePrefix("file://").substringBeforeLast('/'), Charsets.UTF_8), style = text.copy(color = colors.dim, fontSize = ui().caption), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                    else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                        BasicText(current.text ?: "", style = text.copy(fontFamily = FontFamily.Monospace, fontSize = ui().body))
                                    }
                                }
                            }
                        }
                    }
                    } }
                }
                // The clearing menu, under its button.
                if (clearMenu) Column(
                    Modifier.align(Alignment.TopEnd).width(230.dp).kitSurface(colors, ui().shapeMd, ui().md).padding(6.dp),
                ) {
                    val labels = listOf("Clear everything", "Clear text", "Clear pictures", "Clear files")
                    val glyphs = listOf(Glyph.TRASH, Glyph.COPY, Glyph.PICTURE, Glyph.FILE)
                    for ((i, kind) in clearKinds.withIndex()) {
                        val can = history.canClear(kind)
                        ListRow(if (clearAsked && askedKind == kind) "Really clear?" else labels[i], colors, text, selected = clearRow == i, enabled = can, onClick = { clearNow(kind) },
                            leading = { GlyphIcon(glyphs[i], if (can) colors.text else colors.dim.copy(alpha = 0.5f), 15.dp) })
                    }
                }
            }

        }
        // How to use it: once, over the window, until "not again" is ticked (else again next session).
        if (!hintsSeen) HintsCard(this@ClipboardPanel, colors, text)
    }
}

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.HintsCard(history: ClipboardHistory, colors: newm.bar.BarColors, text: TextStyle) {
    var never by remember { mutableStateOf(false) }
    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.18f), ui().shapeLg), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(430.dp).kitSurface(colors, ui().shapeLg, ui().lg, ui().elevationHigh).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicText(newm.bar.tr("The clipboard's history"), style = text.copy(fontSize = ui().title, fontWeight = FontWeight.SemiBold))
            for ((keys, what) in listOf(
                "Enter" to if (confClipOnChoose().trim().lowercase() == "paste") "Paste the chosen one" else "Copy the chosen one again",
                "↑ ↓  ·  j k" to "Choose",
                "Tab" to "Go to the next part (kinds, Clear, the list, its buttons)",
                keyNames(confClipPinKey()).joinToString(" ") { it.joinToString("+") } to "Pin, so it stays",
                "Delete" to "Remove it",
                "Esc" to "Close",
            )) Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(110.dp)) {
                    KeyCap(keys, colors)
                }
                BasicText(newm.bar.tr(what), style = text.copy(fontSize = ui().label))
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).pointerInput(Unit) { awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Release) never = !never } },
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(18.dp).background(if (never) colors.accent else Color.Transparent, ui().shapeXs)
                        .border(1.5.dp, if (never) colors.accent else colors.dim, ui().shapeXs), contentAlignment = Alignment.Center) {
                        if (never) GlyphIcon(Glyph.CHECK, onAccent(colors), 12.dp)
                    }
                    Spacer(Modifier.width(8.dp))
                    BasicText(newm.bar.tr("Don't show again"), style = text.copy(fontSize = ui().label))
                }
                Button("Got it", colors, text, PillKind.PRIMARY) { history.hintsDone(never) }
            }
        }
    }
}

// "🗑 Clear | ▾": one rounded button, a thin line between its two parts.
@Composable
internal fun ClipboardHistory.ClearButton(can: Boolean, ringed: Boolean, colors: newm.bar.BarColors, text: TextStyle, label: String, onClear: () -> Unit, onMenu: () -> Unit) {
    val fg = if (can) colors.danger else colors.dim
    val bg = if (can) colors.danger.copy(alpha = 0.12f) else colors.fill
    Row(
        Modifier.height(38.dp).then(if (ringed) Modifier.border(2.dp, colors.accent, ui().pill) else Modifier)
            .background(bg, ui().pill),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.fillMaxHeight().pointerInput(onClear) { awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Release) onClear() } }
            .padding(start = 14.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(Glyph.TRASH, fg, 15.dp)
            Spacer(Modifier.width(7.dp))
            BasicText(newm.bar.tr(label), style = text.copy(color = fg, fontSize = ui().body, fontWeight = FontWeight.SemiBold))
        }
        Box(Modifier.width(1.dp).height(20.dp).background(fg.copy(alpha = 0.35f)))
        Box(Modifier.fillMaxHeight().pointerInput(onMenu) { awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Release) onMenu() } }
            .padding(start = 8.dp, end = 12.dp), contentAlignment = Alignment.Center) {
            GlyphIcon(Glyph.CHEVRON_DOWN, fg, 15.dp)
        }
    }
}

// The kind shown, a small pill at the search's end ("All ▾").
@Composable
internal fun ClipboardHistory.KindSwitch(filter: ClipFilter, ringed: Boolean, colors: newm.bar.BarColors, text: TextStyle, onClick: () -> Unit) {
    Row(
        Modifier.height(30.dp).then(if (ringed) Modifier.border(2.dp, colors.accent, ui().pill) else Modifier)
            .background(colors.fill, ui().pill)
            .pointerInput(onClick) { awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Release) onClick() } }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(newm.bar.tr(filter.title), style = text.copy(fontSize = ui().label, fontWeight = FontWeight.Medium))
        Spacer(Modifier.width(6.dp))
        GlyphIcon(Glyph.CHEVRON_DOWN, colors.dim, 13.dp)
    }
}

// An action as a picture alone, round (lit when [on]; ringed when the keys are on it).
@Composable
internal fun ClipboardHistory.ActionIcon(glyph: Glyph, ringed: Boolean, on: Boolean, colors: newm.bar.BarColors, danger: Boolean = false, onClick: () -> Unit) =
    IconButton(glyph, colors, 34.dp, tint = if (danger) colors.danger else if (on) colors.accent else colors.text, ringed = ringed, onClick = onClick)

/** The window as it looks, for drawing it once ahead (see Warmup). */
@Composable
internal fun ClipboardHistory.WarmPanel() = ClipboardPanel(this, warm = true)

// The chosen one, read here alone: only this part recomposes when another is chosen.
@Composable
internal fun ClipboardHistory.PreviewOf(chosen: () -> ClipEntry?, content: @Composable (ClipEntry?) -> Unit) = content(chosen())

// The program it came from (its icon), or what it is.
@Composable
internal fun ClipboardHistory.SourceIcon(entry: ClipEntry, colors: newm.bar.BarColors, size: androidx.compose.ui.unit.Dp) {
    var icon by remember(entry.sourceApp) { mutableStateOf<ImageBitmap?>(null) }
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { size.roundToPx() }
    LaunchedEffect(entry.sourceApp) { entry.sourceApp?.let { app -> newm.bar.IconTheme.load(app, px, null, post = { wm.caulis.post { it() } }) { icon = it } } }
    val picture = icon
    if (picture != null) Image(picture, null, Modifier.size(size))
    else GlyphIcon(when (entry.kind) { ClipKind.PICTURES -> Glyph.PICTURE; ClipKind.FILES -> Glyph.FILE; else -> Glyph.COPY }, colors.dim, size)
}

@Composable
internal fun ClipboardHistory.EntryRow(entry: ClipEntry, selected: () -> Boolean, colors: newm.bar.BarColors, text: TextStyle, onHover: () -> Unit, onClick: () -> Unit, onPin: () -> Unit, onRemove: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    LaunchedEffect(hovered) { if (hovered) onHover() }
    val lit = colors.selected
    Row(
        Modifier.fillMaxWidth().height(if (entry.picture != null) 72.dp else 58.dp)
            .drawBehind { if (selected()) drawRoundRect(lit, cornerRadius = androidx.compose.ui.geometry.CornerRadius(14.dp.toPx())) }
            .hoverable(source)
            .pointerInput(onClick) { awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Release) onClick() } }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (entry.picture != null) {
            Image(entry.picture, null, Modifier.size(56.dp).background(colors.fill, ui().shapeSm), contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium)
        } else {
            Box(Modifier.size(34.dp).background(colors.fill, ui().shapeSm), contentAlignment = Alignment.Center) { SourceIcon(entry, colors, 18.dp) }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            BasicText(if (entry.files != null) entry.fileNames.joinToString(", ") else entry.text?.lines()?.firstOrNull { it.isNotBlank() }?.trim() ?: newm.bar.tr("Picture"), style = text.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val lines = if (entry.files != null) 0 else entry.text?.trimEnd()?.lines()?.size ?: 0
            BasicText(listOfNotNull(entry.source, entry.ago(), entry.files?.let { newm.bar.tr("%s files").replace("%s", it.size.toString()) }, if (lines > 1) newm.bar.tr("%s lines").replace("%s", lines.toString()) else null).joinToString(" · "),
                style = text.copy(color = colors.dim, fontSize = ui().label), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (entry.pinned) GlyphIcon(Glyph.PIN, colors.accent, 14.dp)
        if (hovered) {
            Spacer(Modifier.width(4.dp))
            IconButton(if (entry.pinned) Glyph.UNPIN else Glyph.PIN, colors, 28.dp, onClick = onPin)
            Spacer(Modifier.width(4.dp))
            IconButton(Glyph.TRASH, colors, 28.dp, onClick = onRemove)
        }
    }
}
