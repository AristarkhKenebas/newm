package newm

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import newm.bar.BarColors
import java.nio.file.Path
import newm.bar.forConfigured
import newm.ui.kit.*

// launcher { previewSize = 768; previewMaxMegabytes = 256; previewMaxPixels = 40_000_000; detailWidth = 0.56 }
private val confPreviewSize = configuredValue("panels.launcher.preview_size", 768)
private val confPreviewMaxMegabytes = configuredValue("panels.launcher.preview_max_megabytes", 256)
private val confPreviewMaxPixels = configuredValue("panels.launcher.preview_max_pixels", 40_000_000L)
private val confDetailWidth = configuredValue("panels.launcher.detail_width", 0.56)

// One picture decoded at a time, whatever goes by in the list.
private val decoding = Semaphore(1)

/**
 * Keeps the panel about the chosen result while it is open: it follows the choice (a moment
 * after it stops moving), reads what the provider says and decodes its picture, all of it away
 * from the compositor's thread; a choice moving on cancels what was on its way.
 */
@Composable
internal fun LauncherDetailLoader(extras: LauncherExtras, open: Boolean, chosen: State<DesktopApp?>, apps: () -> List<DesktopApp>, copy: (Layout, String) -> Unit) {
    LaunchedEffect(open) {
        if (!open) return@LaunchedEffect
        snapshotFlow { chosen.value }.distinctUntilChanged().collectLatest { app ->
            extras.actionAt = -1
            extras.preview = null
            extras.previewSize = null
            if (app == null || !LauncherDetails.available(app.kind)) {
                extras.detail = null
                extras.detailOf = app
                return@collectLatest
            }
            // (Waits while the arrows go on: a held key does not read a thing per row.)
            if (extras.detailOf != null) delay(90)
            val detail = withContext(Dispatchers.IO) { LauncherDetails.of(app, copy, apps()) }
            extras.detail = detail
            extras.detailOf = app
            val picture: Path = detail?.picture ?: return@collectLatest
            val made = decoding.withPermit {
                withContext(Dispatchers.IO) {
                    LauncherPreview.decode(picture, confPreviewSize().coerceIn(64, 4096), confPreviewMaxMegabytes().coerceAtLeast(1) * 1024L * 1024L, confPreviewMaxPixels())
                }
            }
            if (made != null) {
                extras.previewSize = made.fullWidth to made.fullHeight
                extras.heavy = true
                extras.preview = made.pixels.asComposeImageBitmap()
            }
        }
    }
}

/** The panel beside the list: its width follows [shown] (0..1) as the animation "launcherDetail" moves it. */
@Composable
internal fun LauncherDetailSide(extras: LauncherExtras, colors: BarColors, text: TextStyle, wm: Shell, modifier: Modifier = Modifier) {
    val open = extras.detailOpen
    val shown = remember { Animatable(0f) }
    LaunchedEffect(open) {
        val to = if (open) 1f else 0f
        if (NewmAnimations["launcherDetail"].on) shown.animateTo(to, NewmAnimations.spec("launcherDetail")) else shown.snapTo(to)
    }
    if (shown.value <= 0.001f) return
    val share = confDetailWidth().coerceIn(0.3, 0.75).toFloat()
    Box(modifier.fillMaxHeight().fillMaxWidth(share * shown.value)) {
        if (open) DetailContent(extras, colors, text, wm)
    }
}

@Composable
private fun DetailContent(extras: LauncherExtras, colors: BarColors, text: TextStyle, wm: Shell) {
    val detail = extras.detail
    Column(Modifier.padding(start = 10.dp).fillMaxSize().kitPanel(colors).clip(ui().shapeMd).padding(ui().spaceMd.dp)) {
        if (detail == null) {
            if (extras.detailOf != null) BasicText(newm.bar.tr("Nothing more about this"), style = text.copy(color = colors.dim))
            return@Column
        }
        val preview = extras.preview
        if (preview != null) {
            Box(Modifier.fillMaxWidth().weight(1f).heightIn(min = 80.dp).kitPanel(colors, ui().shapeSm).clip(ui().shapeSm), contentAlignment = Alignment.Center) {
                Image(preview, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium)
            }
            Spacer(Modifier.height(ui().spaceSm.dp))
        } else if (detail.picture != null) {
            Box(Modifier.fillMaxWidth().weight(1f).kitPanel(colors, ui().shapeSm), contentAlignment = Alignment.Center) {
                newm.bar.GlyphIcon(newm.bar.Glyph.PICTURE, colors.dim, 32.dp)
            }
            Spacer(Modifier.height(ui().spaceSm.dp))
        }
        BasicText(detail.title, style = text.copy(fontSize = ui().title, fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (detail.subtitle.isNotBlank() && detail.facts.none { it.second == detail.subtitle }) {
            BasicText(detail.subtitle, style = text.copy(color = colors.dim, fontSize = ui().label), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(ui().spaceSm.dp))
        val size = extras.previewSize
        for ((name, value) in detail.facts + listOfNotNull(size?.let { newm.bar.tr("Picture") to "${it.first} × ${it.second}" })) {
            Row(Modifier.fillMaxWidth().padding(vertical = 1.5.dp)) {
                BasicText(name, style = text.copy(color = colors.dim, fontSize = ui().label), modifier = Modifier.width(84.dp), maxLines = 1)
                BasicText(value, style = text.copy(fontSize = ui().label), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(ui().spaceSm.dp))
        val actions = detail.actions
        LazyColumn(if (preview == null && detail.picture == null) Modifier.weight(1f).fillMaxWidth() else Modifier.heightIn(max = 170.dp).fillMaxWidth()) {
            itemsIndexed(actions) { i, action ->
                val lit = extras.actionAt == i
                Box(
                    Modifier.fillMaxWidth().height(32.dp)
                        .background(if (lit) colors.selected else Color.Transparent, ui().shapeSm)
                        .pointerInput(action) {
                            awaitPointerEventScope {
                                while (true) when (awaitPointerEvent().type) {
                                    PointerEventType.Enter -> extras.actionAt = i
                                    PointerEventType.Release -> {
                                        wm.exitOverlay()
                                        action.run(wm.forConfigured())
                                    }
                                    else -> {}
                                }
                            }
                        }.padding(horizontal = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (lit) Marker(colors, 16.dp)
                        BasicText(newm.bar.tr(action.name), style = text.copy(fontSize = ui().body), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
