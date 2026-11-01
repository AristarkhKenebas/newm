package newm

import newm.ui.kit.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toComposeImageBitmap
import dev.caulis.compose.ComposeWidget
import dev.caulis.core.BytesOnClipboard
import dev.caulis.core.ClipboardData
import dev.caulis.core.TextOnClipboard
import dev.caulis.core.DrawingLevel
import dev.caulis.core.readClipboard
import dev.caulis.geometry.Rect
import dev.caulis.log.Logger

private val log = Logger("clipboard")

internal val confClipEnabled = configuredValue("clipboard.enabled", true)
internal val confClipSize = configuredValue("clipboard.size", 50)
internal val confClipPictures = configuredValue("clipboard.pictures", true)
internal val confClipFiles = configuredValue("clipboard.files", true)
internal val confClipKeepPins = configuredValue("clipboard.keep_pins", true)
internal val confClipIgnore = configuredValue("clipboard.ignore", listOf("keepassxc", "bitwarden", "1password"))
internal val confClipMaxPictureMb = configuredValue("clipboard.max_picture_mb", 16)
// clipboard { picturesTotalMb = 64 }: all pictures kept, in all (their PNGs, in newm's memory: a
// photo's PNG may be many times its JPEG); the oldest unpinned ones go first.
internal val confClipPicturesTotalMb = configuredValue("clipboard.pictures_total_mb", 64)
internal val confClipMaxText = configuredValue("clipboard.max_text", 200_000)
// clipboard { clearAtOnce = true; onChoose = "copy" | "paste"; pasteKey = "C-v"; terminalPasteKey = "C-S-v"; width; height; top; pinKey = "C-p" }
internal val confClipClearAtOnce = configuredValue("clipboard.clear_at_once", true)
internal val confClipOnChoose = configuredValue("clipboard.on_choose", "copy")
internal val confClipPasteKey = configuredValue("clipboard.paste_key", "C-v")
internal val confClipTerminalPasteKey = configuredValue("clipboard.terminal_paste_key", "C-S-v")
internal val confClipWidth = configuredValue("clipboard.width", 980)
internal val confClipHeight = configuredValue("clipboard.height", 620)
internal val confClipTop = configuredValue("clipboard.top", 0.13)
internal val confClipPinKey = configuredValue("clipboard.pin_key", "C-p")
// clipboard { pasteOnLatinLayout = true }: the paste keys in the first Latin layout (see sendKeys).
internal val confClipPasteOnLatinLayout = configuredValue("clipboard.paste_on_latin_layout", true)

// Keys by their xkb names (as in keys { }) as evdev codes, for pasting: the modifiers, letters, Insert.
internal val EVDEV_MODIFIERS = mapOf("C" to 29, "S" to 42, "A" to 56, "1" to 56, "L" to 125)
internal const val EVDEV_LETTERS = "qwertyuiop" // 16..25
internal const val EVDEV_LETTERS2 = "asdfghjkl" // 30..38
internal const val EVDEV_LETTERS3 = "zxcvbnm" // 44..50

internal const val KEY_A = 30

/**
 * The clipboard's history (Logo+V, as Windows has it): what was copied lately — texts and
 * pictures — kept in memory only (never on disk), the newest first. Choosing one copies it
 * again; Delete takes it away. Things password managers mark as secret are not kept.
 * clipboard { enabled = false } turns it off; clipboard { size = 100 } keeps more.
 */
class ClipboardHistory(internal val wm: Shell) {
    internal companion object {
        // A picture bigger than this is not decoded at all (20000×20000 would be gigabytes).
        const val MAX_PIXELS = 40_000_000L

        // What is shown of a picture: at most this wide and high.
        const val THUMBNAIL = 640

        // Every picture kept, in all, at most (clipboard { picturesTotalMb } is less).
        const val MAX_PICTURE_BYTES = 256L shl 20
    }

    val entries = mutableStateListOf<ClipEntry>()
    var shown by mutableStateOf(false)
        internal set
    internal var opened by mutableIntStateOf(0)
    internal var widget: ComposeWidget? = null

    // Its coming and going (done by the compositor).
    internal val fade = newm.bar.Fade("clipboard", inMillis = 260, outMillis = 180)

    // What newm itself put back on the clipboard (not kept again as new).
    internal var ours: ClipboardData? = null

    // The programs' names (read once, apart: for "copied from").
    @Volatile private var apps: List<DesktopApp> = emptyList()

    fun start() {
        val caulis = wm.caulis
        loadPins()
        Thread({ apps = DesktopApp.installed() }, "newm-clipboard-apps").apply { isDaemon = true }.start()
        caulis.clipboard.onClipboardChanged { data -> if (data != null && data !== ours && confClipEnabled()) take(data) }
        val w = ComposeWidget(caulis.desktop, { task -> caulis.post { task.run() } }, place = { m ->
            // (Never over the lock screen.)
            if (!fade.visible || wm.lockShown()) null else {
                val d = caulis.desktop
                val target = d.monitors.firstOrNull { it.area.contains(Rect(d.pointerX.toInt(), d.pointerY.toInt(), 1, 1)) } ?: d.monitors.firstOrNull()
                if (m !== target) null else {
                    // clipboard { width; height; top } (pixels at most; a part of the screen's height).
                    val width = minOf(confClipWidth().coerceAtLeast(400), m.area.width - 80)
                    val height = minOf(confClipHeight().coerceAtLeast(240), m.area.height - 120)
                    val y = minOf(m.area.y + (m.area.height * confClipTop().coerceIn(0.0, 1.0)).toInt(), m.area.y + m.area.height - height).coerceAtLeast(m.area.y)
                    Rect(m.area.x + (m.area.width - width) / 2, y, width, height)
                }
            }
        }, level = DrawingLevel.ON_TOP, takesKeyboard = true,
            appearance = { _ -> fade.appearance(rise = -12f, smallest = 0.95f) }, moving = { fade.moving }) { ClipboardPanel(this) }
        widget = w
        caulis.addWidget(w)
        // A click elsewhere closes it.
        caulis.onPointerButton { _, pressed ->
            if (pressed && shown) {
                val d = caulis.desktop
                val area = d.monitors.firstNotNullOfOrNull { w.area(it) }
                if (area == null || !area.contains(Rect(d.pointerX.toInt(), d.pointerY.toInt(), 1, 1))) close()
            }
            false
        }
    }

    // A new thing on the clipboard: read (a picture, else text) and kept first.
    internal fun take(data: ClipboardData) {
        val types = data.mimeTypes
        // A password manager's secret: not kept.
        if (types.any { it.startsWith("x-kde-passwordManagerHint") }) return log.trace { "Not kept: marked secret" }
        val (source, sourceApp) = sourceOf(data.pid)
        // Programs never kept (password managers).
        if (confClipIgnore().any { ignored -> ignored.equals(source, true) || ignored.equals(sourceApp, true) }) return log.trace { "Not kept: from $source" }
        // Copied files: their addresses.
        if (confClipFiles() && "text/uri-list" in types) {
            readClipboard(data, "text/uri-list", 1 shl 20) { bytes ->
                val uris = bytes?.let { String(it, Charsets.UTF_8) }?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() && !it.startsWith("#") }.orEmpty()
                if (uris.isNotEmpty()) wm.caulis.post { add(ClipEntry(uris.joinToString("\n"), null, null, 0, 0, source, sourceApp, files = uris)) }
            }
            return
        }
        val picture = if (!confClipPictures()) null else types.firstOrNull { it == "image/png" } ?: types.firstOrNull { it.startsWith("image/") && it != "image/svg+xml" }
        val text = types.firstOrNull { it == "text/plain;charset=utf-8" } ?: types.firstOrNull { it == "UTF8_STRING" } ?: types.firstOrNull { it == "text/plain" } ?: types.firstOrNull { it.startsWith("text/") }
        val mime = picture ?: text ?: return
        val limit = if (mime == picture) confClipMaxPictureMb().coerceIn(1, 256) shl 20 else confClipMaxText().coerceAtLeast(1) * 4
        readClipboard(data, mime, limit) { bytes ->
            if (bytes == null || bytes.isEmpty()) return@readClipboard
            val entry = if (mime == picture) {
                pictureEntry(bytes, mime, source, sourceApp) ?: return@readClipboard
            } else {
                val s = String(bytes, Charsets.UTF_8).trimEnd('\u0000')
                if (s.isBlank()) return@readClipboard
                ClipEntry(s, null, null, 0, 0, source, sourceApp)
            }
            wm.caulis.post { add(entry) }
        }
    }

    // A copied picture: its size read first (one too big is not decoded at all), kept as PNG
    // (what is copied back) with a small picture of it to show — never the whole one decoded.
    internal fun pictureEntry(bytes: ByteArray, mime: String, source: String?, sourceApp: String?): ClipEntry? = runCatching {
        val (width, height) = pictureSize(bytes) ?: return null.also { log.trace { "Not kept: an unreadable picture ($mime)" } }
        if (width <= 0 || height <= 0 || width.toLong() * height > MAX_PIXELS) return null.also { log.info { "Not kept: a picture of ${width}x$height is too big" } }
        val image = org.jetbrains.skia.Image.makeFromEncoded(bytes)
        try {
            // (Kept as PNG: what is copied back is a PNG.)
            val png = if (mime == "image/png") bytes else image.encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)?.bytes ?: return null
            ClipEntry(null, png, thumbnail(image).toComposeImageBitmap(), width, height, source, sourceApp)
        } finally {
            image.close()
        }
    }.getOrElse { e ->
        log.info { "Not kept: the picture could not be read ($e)" }
        null
    }

    // The picture's width and height from its header (PNG, JPEG, ...: skia's codec reads only that).
    internal fun pictureSize(bytes: ByteArray): Pair<Int, Int>? {
        val data = org.jetbrains.skia.Data.makeFromBytes(bytes)
        return try {
            val codec = runCatching { org.jetbrains.skia.Codec.makeFromData(data) }.getOrNull() ?: return null
            try {
                codec.width to codec.height
            } finally {
                codec.close()
            }
        } finally {
            data.close()
        }
    }

    // [image] at most THUMBNAIL px wide and high (as it is, when smaller).
    internal fun thumbnail(image: org.jetbrains.skia.Image): org.jetbrains.skia.Image {
        val scale = minOf(1.0, THUMBNAIL.toDouble() / maxOf(image.width, image.height))
        val w = (image.width * scale).toInt().coerceAtLeast(1)
        val h = (image.height * scale).toInt().coerceAtLeast(1)
        val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
        try {
            surface.canvas.drawImageRect(
                image, org.jetbrains.skia.Rect.makeWH(image.width.toFloat(), image.height.toFloat()), org.jetbrains.skia.Rect.makeWH(w.toFloat(), h.toFloat()),
                org.jetbrains.skia.SamplingMode.LINEAR, null, true,
            )
            return surface.makeImageSnapshot()
        } finally {
            surface.close()
        }
    }

    // The program of [pid]: a window's (its title's program, its app id for the icon), else the process' name.
    internal fun sourceOf(pid: Int): Pair<String?, String?> {
        if (pid <= 0) return null to null
        val window = wm.caulis.desktop.allWindows.firstOrNull { it.pid == pid }
        if (window != null) {
            val app = window.appId.ifEmpty { null }
            val name = app?.let { id -> apps.firstOrNull { it.id.equals(id, true) || it.id.substringAfterLast('.').equals(id, true) }?.name } ?: app
            return name to app
        }
        val comm = runCatching { java.nio.file.Files.readString(java.nio.file.Path.of("/proc/$pid/comm")).trim() }.getOrNull()
        return comm to null
    }

    internal fun add(entry: ClipEntry) {
        val before = entries.firstOrNull { it.same(entry) }
        if (before?.pinned == true) entry.pinned = true
        entries.removeAll { it.same(entry) }
        entries.add(0, entry)
        // Pinned ones are never pushed out.
        while (entries.size > confClipSize().coerceIn(1, 500)) {
            val last = entries.indexOfLast { !it.pinned }
            if (last < 0) break
            entries.removeAt(last)
        }
        // Pictures in all: at most clipboard { picturesTotalMb } (the oldest unpinned ones go).
        val most = (confClipPicturesTotalMb().toLong().coerceIn(1, MAX_PICTURE_BYTES shr 20)) shl 20
        while (entries.sumOf { it.png?.size?.toLong() ?: 0L } > most) {
            val last = entries.indexOfLast { !it.pinned && it.png != null }
            if (last < 0) break
            entries.removeAt(last)
        }
        // (Never what was copied: only what kind of thing.)
        log.trace { "Kept: ${when (entry.kind) { ClipKind.TEXT -> "a text"; ClipKind.FILES -> "${entry.files?.size} files"; ClipKind.PICTURES -> "a picture ${entry.width}x${entry.height}" }}" }
    }

    /** Copies [entry] again (and closes). */
    fun use(entry: ClipEntry) {
        val files = entry.files
        val data: ClipboardData = when {
            files != null -> BytesOnClipboard(linkedMapOf(
                "text/uri-list" to (files.joinToString("\r\n") + "\r\n").toByteArray(),
                "x-special/gnome-copied-files" to ("copy\n" + files.joinToString("\n")).toByteArray(),
                "text/plain;charset=utf-8" to files.joinToString("\n").toByteArray(),
            ))
            entry.png != null -> BytesOnClipboard("image/png", entry.png)
            else -> TextOnClipboard(entry.text ?: "")
        }
        ours = data
        wm.caulis.clipboard.setClipboard(data)
        entries.remove(entry)
        entries.add(0, entry)
        close()
        // clipboard { onChoose = "paste" }: then pasted into the window that has the keyboard.
        if (confClipOnChoose().trim().lowercase() == "paste") paste()
    }

    // Sends the paste keys (Ctrl+V; Ctrl+Shift+V to a terminal) to the focused window, a moment
    // after the panel gave the keyboard back (through Caulis' input, as a keyboard would).
    internal fun paste() {
        wm.caulis.after(120) {
            val window = desktop.focusedWindow ?: return@after log.info { "Not pasted: no window has the keyboard" }
            if (wm.lockShown()) return@after
            val combo = if (isTerminalApp(window.appId)) confClipTerminalPasteKey() else confClipPasteKey()
            log.info { "Pasting into ${window.appId} with $combo" }
            if (!sendKeys(this, combo, confClipPasteOnLatinLayout())) log.warn("clipboard.paste_key: \"$combo\" cannot be sent (modifiers C, S, A, L and a letter, or Insert)")
        }
    }

    fun remove(entry: ClipEntry) {
        entries.remove(entry)
        if (entry.pinned) savePins()
    }

    /** Everything (of [kind], or all) but the pinned ones goes. */
    fun clear(kind: ClipKind? = null) {
        entries.removeAll { !it.pinned && (kind == null || it.kind == kind) }
    }

    /** Something of [kind] (or anything) could be cleared. */
    fun canClear(kind: ClipKind? = null) = entries.any { !it.pinned && (kind == null || it.kind == kind) }

    /** Pins [entry] (it stays, also after a restart: pinned texts are kept on disk) or lets go of it. */
    fun pin(entry: ClipEntry) {
        entry.pinned = !entry.pinned
        savePins()
    }

    // Pinned texts, kept in ~/.local/state/newm/clipboard-pins.json (what you pinned only).
    internal val pinsFile by lazy {
        val state = System.getenv("XDG_STATE_HOME")?.takeIf { it.startsWith("/") } ?: "${System.getenv("HOME") ?: System.getProperty("user.home")}/.local/state"
        java.nio.file.Path.of(state, "newm", "clipboard-pins.json")
    }

    internal fun savePins() {
        if (!confClipKeepPins()) return
        try {
            // (Only its user may read it: a pinned text may be a secret.)
            privateFolder(pinsFile.parent)
            writePrivately(pinsFile, Json.write(entries.filter { it.pinned && it.text != null }.map { it.text }))
        } catch (e: Exception) {
            log.warn("The pinned clipboard entries cannot be kept: $e")
        }
    }

    internal fun loadPins() {
        if (!confClipKeepPins()) return
        val texts = try {
            (Json.parse(java.nio.file.Files.readString(pinsFile)) as? List<*>).orEmpty().filterIsInstance<String>()
        } catch (_: java.nio.file.NoSuchFileException) {
            return
        } catch (e: Exception) {
            // (Its size and kind, never what is in it.)
            log.warn("The pinned clipboard entries in $pinsFile cannot be read: ${e.javaClass.simpleName}")
            return
        }
        for (t in texts) entries += ClipEntry(t, null, null, 0, 0, at = 0L).also { it.pinned = true }
    }

    fun toggle() = if (shown) close() else open()

    fun open() {
        // (Not over the lock screen: the keyboard stays its own.)
        if (wm.lockShown()) return log.trace { "Not opened: locked" }
        if (!confClipEnabled()) return run { wm.caulis.notify(newm.bar.tr("The clipboard's history is off (clipboard { enabled = true } turns it on)."), title = "newm") }
        opened++
        if (!hintsLoaded) {
            hintsLoaded = true
            hintsSeen = java.nio.file.Files.exists(hintsFile)
        }
        shown = true
        fade.show()
        widget?.let { wm.caulis.desktop.focusWidget(it) }
    }

    // The hints: never again once "not again" was ticked (~/.local/state/newm/clipboard-hints-seen);
    // else once a session.
    internal val hintsFile by lazy {
        val state = System.getenv("XDG_STATE_HOME")?.takeIf { it.startsWith("/") } ?: "${System.getenv("HOME") ?: System.getProperty("user.home")}/.local/state"
        java.nio.file.Path.of(state, "newm", "clipboard-hints-seen")
    }
    internal var hintsSeen by mutableStateOf(false)
    internal var hintsLoaded = false

    internal fun hintsDone(never: Boolean) {
        hintsSeen = true
        if (never) runCatching {
            privateFolder(hintsFile.parent)
            java.nio.file.Files.writeString(hintsFile, "")
        }
    }

    fun close() {
        if (!shown) return
        shown = false
        fade.hide()
        if (wm.caulis.desktop.keyboardWidget === widget) wm.caulis.desktop.focusWidget(null)
    }


}
