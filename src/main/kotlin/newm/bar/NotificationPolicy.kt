package newm.bar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import dev.caulis.log.Logger
import newm.configuredValue

// What decides about notifications: taking over the bus name, quiet hours, how many cards, a picture's size.

private val log = Logger("notifications")

// notifications { takeOver }: another daemon holding the name — "stale" (the default: one left
// from another session, whose display no compositor serves any more, is closed),
// "always" (any is closed), "never" (left alone; newm's own stay off until it quits).
// Only on the screen: nested or headless newm never closes another daemon (see takeOverDecision).
internal val confTakeOver = configuredValue("notifications.take_over", "stale")

/**
 * Whether another notification daemon is closed for newm's own (notifications.takeOver [mode]):
 * only when newm is the session's compositor (on the screen — never nested or headless, nor
 * before it knows), then any with "always", with "stale" one of the same user whose Wayland
 * display is gone: on newm's own socket only one started before newm, on another socket only
 * when no compositor listens there; "never" (or anything else) leaves it alone.
 */
internal fun takeOverDecision(
    mode: String,
    backend: dev.caulis.wm.Caulis.Backend?,
    alive: Boolean,
    sameUser: Boolean,
    startedBefore: Boolean,
    otherDisplay: String?,
    ourDisplay: String?,
    otherDisplayLive: Boolean,
): Boolean {
    if (backend != dev.caulis.wm.Caulis.Backend.SCREEN || !alive) return false
    return when (mode.trim().lowercase()) {
        "always" -> true
        "stale" -> sameUser && otherDisplay != null && if (otherDisplay == ourDisplay) startedBefore else !otherDisplayLive
        else -> false
    }
}

internal fun displaySocket(waylandDisplay: String?, runtimeDir: String?): String? {
    val name = waylandDisplay?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (name.startsWith("/")) return name
    val dir = runtimeDir?.trim()?.takeIf { it.startsWith("/") } ?: return null
    return "${dir.trimEnd('/')}/$name"
}

internal fun listening(procNetUnix: String?, path: String): Boolean = procNetUnix.orEmpty().lineSequence().drop(1).any { line ->
    val fields = line.trim().split(Regex("\\s+"), limit = 8)
    fields.size == 8 && fields[7] == path && (fields[3].toLongOrNull(16) ?: 0L) and ACCEPTING != 0L
}

private const val ACCEPTING = 0x10000L

// notifications { quietFrom = "22:00"; quietUntil = "07:00" }: do not disturb by itself every day between them ("": never).
internal val confQuietFrom = configuredValue("notifications.quiet_from", "")

internal val confQuietUntil = configuredValue("notifications.quiet_until", "")

/**
 * Whether [now] is in the quiet hours from [from] to [until] ("22:00" to "07:00" goes past
 * midnight; "HH:mm"); false when either is empty or not a time.
 */
internal fun inQuietHours(from: String, until: String, now: java.time.LocalTime): Boolean {
    if (from.isBlank() || until.isBlank()) return false
    val a = runCatching { java.time.LocalTime.parse(from.trim()) }.onFailure { log.warn("notifications: quiet hours from \"$from\" is not a time (\"22:00\"): they are off") }.getOrNull() ?: return false
    val b = runCatching { java.time.LocalTime.parse(until.trim()) }.onFailure { log.warn("notifications: quiet hours until \"$until\" is not a time (\"07:30\"): they are off") }.getOrNull() ?: return false
    return when {
        a == b -> false
        a < b -> now >= a && now < b
        else -> now >= a || now < b
    }
}

// notifications { maxCards = 3 }: the most cards on screen at once (the oldest one goes to the history when one more comes).
private val confMaxCards = configuredValue("notifications.max_cards", 3)

/** The most cards on screen at once (1..10). */
internal fun mostCards(): Int = confMaxCards().coerceIn(1, 10)

// image-data (iiibiiay): width, height, bytes a row, alpha, bits, channels, the pixels (RGB or RGBA).
internal fun pictureOf(data: Any?): ImageBitmap? {
    val v = (data as? dev.caulis.core.dbus.Variant)?.value ?: data
    val parts = v as? List<*> ?: return null
    if (parts.size < 7) return null
    return try {
        val w = (parts[0] as Number).toInt()
        val h = (parts[1] as Number).toInt()
        val stride = (parts[2] as Number).toInt()
        val channels = (parts[5] as Number).toInt()
        val bytes = parts[6] as List<*>
        // (Checked before anything is made of it: a picture of a sensible size, its bytes all there.)
        if (w <= 0 || h <= 0 || w.toLong() * h > MAX_NOTIFICATION_PIXELS || bytes.size.toLong() > MAX_NOTIFICATION_PIXELS * 4) return null
        IconTheme.fromRgba(w, h, stride, channels, ByteArray(bytes.size) { (bytes[it] as Number).toByte() }, NOTIFICATION_PICTURE)
    } catch (e: Exception) {
        log.trace { "A notification's picture cannot be read: $e" }
        null
    }
}

/** The biggest picture a notification may send along (image-data, pixels): an avatar or a screenshot, drawn at 96 pixels anyway. */
internal const val MAX_NOTIFICATION_PIXELS = 2048L * 2048

internal const val MOST_PICTURES_MAKING = 4

/** A notification's picture, in pixels (drawn smaller, sharp on scaled screens). */
internal const val NOTIFICATION_PICTURE = 96
