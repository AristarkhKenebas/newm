package newm

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.caulis.log.Logger
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import newm.bar.tr
import newm.ui.kit.*

// newm's own lock screen as it shows (what it does: Panels.kt, AuthBackend).

private val log = Logger("panels")

internal fun Panels.lockArrangement() = LockArrangement.of(confLockPreset(), confLockTransparent(), confLockAlign(), confLockPosition())

// The lock screen's parts: on the card, or where the arrangement says.
@Composable
internal fun Panels.Panel(radius: Double, background: Color, way: LockArrangement, content: @Composable () -> Unit) {
    val place = when (way.position) {
        "top" -> if (way.align == "left") Alignment.TopStart else if (way.align == "right") Alignment.TopEnd else Alignment.TopCenter
        "bottom" -> if (way.align == "left") Alignment.BottomStart else if (way.align == "right") Alignment.BottomEnd else Alignment.BottomCenter
        else -> if (way.align == "left") Alignment.CenterStart else if (way.align == "right") Alignment.CenterEnd else Alignment.Center
    }
    Box(
        Modifier.fillMaxSize().then(if (way.card) Modifier.background(background, RoundedCornerShape(radius.dp)) else Modifier).padding(if (way.card) 32.dp else if (way.spread) 0.dp else 72.dp),
        contentAlignment = place,
    ) { content() }
}

// A text style of the lock screen: its own font if set, else lock { font }, else the system's.
internal fun Panels.lockText(color: Color, size: Double, weight: String, font: String) = TextStyle(
    color = color, fontSize = size.sp, fontWeight = lockWeightOf(weight),
    // (No card under the words: a soft shadow keeps them readable on any picture.)
    shadow = if (lockArrangement().card) null else androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.75f), androidx.compose.ui.geometry.Offset(0f, 1f), 8f),
    fontFamily = (font.ifBlank { confLockFont() }).takeIf { it.isNotBlank() }?.let { newm.bar.fontFamilyOf(it) },
)

// The picture of the user: lock { avatar }, else ~/.face; nothing when there is none.
@Composable
internal fun Panels.LockAvatar(size: androidx.compose.ui.unit.Dp) {
    var picture by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        picture = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val path = confLockAvatar().ifBlank { (System.getenv("HOME") ?: "") + "/.face" }
            try {
                val file = Path.of(path)
                if (Files.isRegularFile(file) && Files.size(file) < 16_000_000) org.jetbrains.skia.Image.makeFromEncoded(Files.readAllBytes(file)).toComposeImageBitmap() else null
            } catch (e: Exception) {
                log.warn("lock { avatar }: $path cannot be shown: $e")
                null
            }
        }
    }
    picture?.let {
        androidx.compose.foundation.Image(it, null, Modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        Spacer(Modifier.height(ui().spaceLg.dp))
    }
}

// lock { background, text, accent } over the bar's colours.
internal fun Panels.lockColors(): LockColors {
    val bar = wm.barModel.colorsNow()
    val text = colourOf(confLockText()) ?: bar.text
    return LockColors(
        background = colourOf(confLockBackground()) ?: bar.island.copy(alpha = 0.93f),
        text = text,
        dim = if (confLockText().isBlank()) bar.dim else text.copy(alpha = 0.6f),
        accent = colourOf(confLockAccent()) ?: bar.accent,
        field = text.copy(alpha = 0.08f),
    )
}

@Composable
internal fun Panels.LockScreen() {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            // (Drawn anew only when the clock's or the date's text changes: each minute unless it shows seconds.)
            val t = LocalDateTime.now()
            val pattern = confLockClock() ?: confTimeFormat()
            if (formatted(t, pattern) != formatted(now, pattern) || formatted(t, confLockDate()) != formatted(now, confLockDate())) now = t
            delay(1000)
        }
    }
    var password by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val req = request
    LaunchedEffect(req) { runCatching { focus.requestFocus() } }
    // pam_faillock's state: read when asked anew, and each second while the account is locked (the countdown).
    var faillock by remember { mutableStateOf<FaillockState?>(null) }
    var notes by remember { mutableStateOf(lockNotes(null)) }
    LaunchedEffect(req) {
        while (true) {
            faillock = currentFaillock()
            notes = lockNotes(faillock)
            if (faillock?.locked != true) break
            delay(1000)
        }
    }
    // The layout and Caps Lock change with keys the lock screen does not see as text: looked at often.
    LaunchedEffect(req, message) {
        while (true) {
            val n = lockNotes(faillock)
            if (n != notes) notes = n
            delay(200)
        }
    }
    // The field learns of a new text only when it is drawn anew: until then its keys go on from what it had, so
    // a key typed right after Enter would bring back the password just sent, and the next Enter send it with the key.
    val sentOff = remember { SentPassword() }
    fun submit() {
        if (submitPassword(password, faillock)) {
            sentOff.text = password
            password = ""
        }
    }
    val c = lockColors()
    val panelText = c.text
    val panelDim = c.dim
    val panelAccent = c.accent
    val fieldBackground = c.field
    val way = lockArrangement()
    val clockSize = confLockClockSize().takeIf { it > 0.0 } ?: if (way.small) 40.0 else 72.0
    val message = lockText(panelDim, confLockMessageSize(), confLockMessageWeight(), confLockMessageFont())
    val shows = confShowOnLock().map { it.lowercase() }
    val clockPart: @Composable () -> Unit = {
            if (confLockShowAvatar()) LockAvatar(if (way.small) 56.dp else 88.dp)
            val clock = if ("clock" in shows) formatted(now, confLockClock() ?: confTimeFormat()) else ""
            val date = if ("clock" in shows) formatted(now, confLockDate()) else ""
            if (clock.isNotEmpty()) BasicText(clock, style = lockText(panelText, clockSize, confLockClockWeight(), confLockClockFont()))
            if (date.isNotEmpty() && !way.small) BasicText(date, style = lockText(panelDim, confLockDateSize(), confLockDateWeight(), confLockDateFont()))
    }
    val batteryPart: @Composable () -> Unit = {
            // The battery, if there is one (text only: nothing here but the password field takes input).
            if ("battery" in shows) wm.barModel.status.battery?.let { b ->
                Spacer(Modifier.height(6.dp))
                BasicText("${b.percent} %${if (b.charging) " ⚡" else ""}", style = message)
            }
    }
    val fieldPart: @Composable () -> Unit = {
            if (req?.data?.get("kind") == "auth_request_user") {
                @Suppress("UNCHECKED_CAST")
                val users = req.data["users"] as? List<String> ?: emptyList()
                BasicText(tr(this@LockScreen.message), style = message)
                Spacer(Modifier.height(12.dp))
                for (user in users) {
                    BasicText(
                        user,
                        Modifier.clickable { reply(req, mapOf("user" to user)) }.padding(8.dp),
                        style = TextStyle(color = panelText, fontSize = ui().headline),
                    )
                }
            } else {
                if (confLockShowUser() && !way.small) {
                    BasicText(confLockDisplayName().ifBlank { (req?.data?.get("user") as String?) ?: SystemInfo.user() }, style = lockText(panelText, confLockMessageSize() + 4.0, confLockMessageWeight(), confLockMessageFont()))
                    Spacer(Modifier.height(ui().spaceLg.dp))
                }
                val fieldShape = when (confLockFieldShape().trim().lowercase()) {
                    "pill" -> ui().pill
                    "square" -> androidx.compose.ui.graphics.RectangleShape
                    "underline" -> androidx.compose.ui.graphics.RectangleShape
                    else -> ui().shapeMd
                }
                val underline = confLockFieldShape().trim().lowercase() == "underline"
                val fieldFill = colourOf(confLockFieldFill()) ?: if (underline) Color.Transparent else if (way.card) fieldBackground else wm.barModel.colorsNow().island.copy(alpha = 0.72f)
                val fieldBorder = colourOf(confLockFieldBorder()) ?: panelAccent
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // The keyboard layout ("EN", "RU"): a click switches it (the layout keys work here too).
                    if (notes.layout.isNotEmpty()) {
                        BasicText(
                            notes.layout,
                            Modifier.background(fieldBackground, fieldShape).clickable { wm.caulis.switchKeyboardLayout(wm.caulis.keyboardLayoutNow + 1) }
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            style = TextStyle(color = panelText, fontSize = ui().title, fontWeight = FontWeight.SemiBold),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Box(contentAlignment = Alignment.Center) {
                    if (password.isEmpty() && confLockPlaceholder().isNotEmpty()) BasicText(confLockPlaceholder(), style = message)
                    // (Here: this part is drawn anew with each new text, the field with it.)
                    SideEffect { sentOff.text = null }
                    BasicTextField(
                        password, { password = sentOff.without(it) },
                        Modifier.width(confLockFieldWidth().coerceIn(80.0, 1200.0).dp).focusRequester(focus)
                            .then(if (underline) Modifier.drawBehind { val w = confLockFieldBorderWidth().coerceAtLeast(1.0).toFloat() * density; drawLine(fieldBorder, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), w) }
                            else if (confLockFieldBorderWidth() > 0.0) Modifier.border(confLockFieldBorderWidth().dp, fieldBorder, fieldShape) else Modifier)
                            .background(fieldFill, fieldShape).padding(horizontal = 16.dp, vertical = 12.dp)
                            .onPreviewKeyEvent { e ->
                                if (e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter)) {
                                    // (While a password is checked or the account is locked, what was typed stays.)
                                    submit()
                                    true
                                } else {
                                    false
                                }
                            },
                        singleLine = true,
                        visualTransformation = if (reveal) VisualTransformation.None else lockMaskOf(confLockMask()),
                        textStyle = lockText(panelText, confLockMessageSize() + 4.0, "normal", confLockMessageFont()).copy(textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(panelAccent),
                    )
                    }
                    if (confRevealButton()) {
                        Spacer(Modifier.width(8.dp))
                        RevealEye(panelDim) { reveal = it }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (notes.capsLock) LockNote(tr("Caps Lock is on"), panelAccent, bold = true)
                LockNote(if (req != null && req.replied) tr("Checking…") else notes.message, panelDim)
                LockNote(notes.lockout, panelAccent, bold = true)
                LockNote(notes.failures, panelDim)
                if (confOnScreenKeyboard()) {
                    Spacer(Modifier.height(12.dp))
                    OnScreenKeyboard(
                        wm.caulis, notes.layout, panelText, fieldBackground,
                        onText = { password += it }, onBackspace = { password = password.dropLast(1) }, onEnter = { submit() },
                        onLayout = { wm.caulis.switchKeyboardLayout(wm.caulis.keyboardLayoutNow + 1) },
                    )
                }
            }
    }
    Panel(confLockCornerRadius(), c.background, way) {
        if (way.spread) {
            // Over the whole screen: the time at a corner, the password low in the middle, the battery at the other corner.
            val margin = confLockSpreadMargin().coerceAtLeast(0.0).dp
            Box(Modifier.fillMaxSize()) {
                val right = way.align == "right"
                Column(Modifier.align(if (right) Alignment.TopEnd else Alignment.TopStart).padding(margin), horizontalAlignment = if (right) Alignment.End else Alignment.Start) { clockPart() }
                Column(Modifier.align(Alignment.BottomCenter).padding(bottom = margin), horizontalAlignment = Alignment.CenterHorizontally) { fieldPart() }
                Column(Modifier.align(if (right) Alignment.BottomStart else Alignment.BottomEnd).padding(margin), horizontalAlignment = if (right) Alignment.Start else Alignment.End) { batteryPart() }
            }
        } else {
            Column(
                horizontalAlignment = when (way.align) { "left" -> Alignment.Start; "right" -> Alignment.End; else -> Alignment.CenterHorizontally },
                verticalArrangement = Arrangement.Center,
            ) {
                clockPart()
                batteryPart()
                Spacer(Modifier.height(if (way.small) ui().spaceXl.dp else 40.dp))
                fieldPart()
            }
        }
    }
}
