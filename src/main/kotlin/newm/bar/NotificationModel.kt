package newm.bar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.caulis.log.Logger
import newm.Json

// A notification as newm keeps it, the rules for it and its history: plain values, no bus.

private val log = Logger("notifications")

/**
 * What the rules say of a notification as it comes (`notifications { rule { n -> if (n.app == "Spotify") mute() } }`):
 * [mute] — no card, the history only; [hide] — dropped, not kept at all; [urgency] (0 low,
 * 1 normal, 2 critical) and [seconds] (how long its card stays, 0: until closed) instead of the program's.
 */
class NotificationRule internal constructor() {
    internal var muted = false
    internal var hidden = false
    internal var urgencyNow: Int? = null
    internal var secondsNow: Int? = null

    /** No card: the history only. */
    fun mute() { muted = true }

    /** Not shown, not kept. */
    fun hide() { hidden = true }

    /** Its urgency: 0 low, 1 normal, 2 critical. */
    fun urgency(level: Int) { urgencyNow = level.coerceIn(0, 2) }

    /** How long its card stays, in seconds (0: until closed). */
    fun seconds(seconds: Int) { secondsNow = seconds.coerceAtLeast(0) }

    // A rule as a table (config.json, config.lua): what it matches (app, app_matches, entry, summary,
    // summary_matches, body_matches) and what it says (mute, hide, urgency, seconds).
    internal fun apply(table: Map<*, *>, n: Notification) {
        fun text(key: String) = table[key]?.toString()
        fun matches(key: String, value: String) = text(key)?.let { runCatching { Regex(it).containsMatchIn(value) }.getOrDefault(false) } ?: true
        if (text("app")?.let { !it.equals(n.app, ignoreCase = true) } == true) return
        if (text("entry")?.let { !it.equals(n.entry, ignoreCase = true) } == true) return
        if (text("summary")?.let { it != n.summary } == true) return
        if (!matches("app_matches", n.app) || !matches("summary_matches", n.summary) || !matches("body_matches", n.body)) return
        if (table["mute"] == true) mute()
        if (table["hide"] == true) hide()
        when (val u = table["urgency"]) {
            is Number -> urgency(u.toInt())
            "low" -> urgency(0)
            "normal" -> urgency(1)
            "critical" -> urgency(2)
        }
        (table["seconds"] as? Number)?.let { seconds(it.toInt()) }
    }
}

/** [n] as config.lua's functions see it: a table. */
internal fun Notification.asTable(): Map<String, Any?> = mapOf(
    "id" to id, "app" to app, "entry" to entry, "summary" to summary, "body" to body, "urgency" to urgency, "icon" to icon,
)

// The longest texts kept: a program may send a book.
internal const val LONGEST_APP = 64

internal const val LONGEST_SUMMARY = 200

internal const val LONGEST_BODY = 2000

internal const val LONGEST_LABEL = 40

internal const val MOST_ACTIONS = 6

internal const val LONGEST_KEY = 64

internal const val LONGEST_PATH = 1024

/**
 * A notification as newm keeps it: what the program sent (its words without markup), when,
 * and whether the program still knows it ([live]: not closed yet, not from an earlier run).
 */
data class Notification(
    val id: Int,
    /** The program's name, as it says it ("Telegram Desktop"). */
    val app: String,
    /** A picture: an icon's name or a file (app_icon, or the image-path hint). */
    val icon: String = "",
    /** The program's .desktop file's name (the desktop-entry hint: "org.telegram.desktop"). */
    val entry: String = "",
    val summary: String = "",
    val body: String = "",
    /** The buttons, key to label ("default" is the click on the card itself). */
    val actions: List<Pair<String, String>> = emptyList(),
    /** 0 low, 1 normal, 2 critical (stays until closed). */
    val urgency: Int = 1,
    /** How long its card stays, as the program asked (milliseconds; -1: newm's choice, 0: until closed). */
    val timeout: Int = -1,
    /** When it came (milliseconds since 1970). */
    val at: Long = 0,
    /** The process that sent it (0: not known yet). */
    val pid: Int = 0,
    /** Kept after an action is invoked (the resident hint). */
    val resident: Boolean = false,
    /** Never kept in the history (the transient hint): gone with its card. */
    val transient: Boolean = false,
    val live: Boolean = true,
    /** Seen in the bell's list (the badge counts the others). */
    val read: Boolean = false,
) {
    /** The "default" action is offered (a click on it means it). */
    val hasDefault: Boolean get() = actions.any { it.first == "default" }

    /** The buttons to show: the actions but "default". */
    val buttons: List<Pair<String, String>> get() = actions.filter { it.first != "default" }
}

/**
 * [this] belongs to the window of process [pid] and app id [appId]: the same process sent it,
 * or its .desktop name or its program's name is the window's app id (case aside), or its
 * name's first word is a part of it ("Telegram Desktop" and "org.telegram.desktop").
 */
internal fun Notification.belongsTo(pid: Int, appId: String): Boolean {
    if (this.pid > 0 && this.pid == pid) return true
    val id = appId.lowercase().trim()
    if (id.isEmpty()) return false
    val entry = entry.lowercase().removeSuffix(".desktop")
    val name = app.lowercase().trim()
    if (entry.isNotEmpty() && (entry == id || entry.substringAfterLast('.') == id)) return true
    if (name.isEmpty()) return false
    if (name == id || name.replace(" ", "") == id || name.replace(' ', '-') == id) return true
    val first = name.split(' ', '-', '_').firstOrNull().orEmpty()
    return first.length >= 3 && first in id.split('.', '-', '_')
}

/**
 * The markup the specification allows (<b>, <i>, <u>, <a href>, <img>) taken out: the words alone, entities read.
 *
 * One pass over the characters, no regular expressions: a notification's body comes from any
 * program, and a pattern that backtracks let a crafted body freeze the desktop for seconds.
 * A tag runs from "<" to the first ">" ("<br>" is a new line, "<img … alt="…">" says its
 * alt text, every other tag goes); a "<" with no ">" after it stays as written.
 */
internal fun plainText(markup: String): String {
    val text = StringBuilder(markup.length)
    var i = 0
    while (i < markup.length) {
        val c = markup[i]
        if (c != '<') { text.append(c); i++; continue }
        val end = markup.indexOf('>', i + 1)
        // (No ">" after this one means none after any later "<" either: the rest is words.)
        if (end < 0) { text.append(markup, i, markup.length); break }
        tagText(markup, i + 1, end)?.let(text::append)
        i = end + 1
    }
    return readEntities(text).trim()
}

// What the tag between [from] and [to] (without its "<" and ">") stands for: a new line for <br>,
// the alt text for <img>, else nothing.
internal fun tagText(markup: String, from: Int, to: Int): String? {
    val tag = markup.substring(from, to)
    val name = tag.trimEnd().removeSuffix("/").trimEnd()
    if (name.equals("br", ignoreCase = true)) return "\n"
    if (!tag.startsWith("img", ignoreCase = true)) return null
    val alt = tag.indexOf("alt=\"", ignoreCase = true).takeIf { it >= 0 } ?: return null
    val close = tag.indexOf('"', alt + 5).takeIf { it >= 0 } ?: return null
    return tag.substring(alt + 5, close)
}

// [text] with the entities newm knows (&amp; &lt; &gt; &quot; &apos; &nbsp; &#N; &#xN;) read; any other "&" stays.
internal fun readEntities(text: CharSequence): String {
    if ('&' !in text) return text.toString()
    val out = StringBuilder(text.length)
    var i = 0
    while (i < text.length) {
        val c = text[i]
        // (The longest known entity, "&#x10FFFF;", is ten long: the ";" is looked for no further.)
        val semi = if (c == '&') (i + 2..minOf(i + 10, text.length - 1)).firstOrNull { text[it] == ';' } else null
        val read = semi?.let { entity(text.substring(i + 1, it)) }
        if (read == null) { out.append(c); i++; continue }
        out.append(read)
        i = semi + 1
    }
    return out.toString()
}

internal fun entity(name: String): String? = when (name) {
    "amp" -> "&"
    "lt" -> "<"
    "gt" -> ">"
    "quot" -> "\""
    "apos" -> "'"
    "nbsp" -> " "
    else -> {
        val code = when {
            name.startsWith("#x") || name.startsWith("#X") -> name.drop(2).takeIf { it.isNotEmpty() && it.all { d -> d.isDigit() || d.lowercaseChar() in 'a'..'f' } }?.toIntOrNull(16)
            name.startsWith("#") -> name.drop(1).takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.toIntOrNull()
            else -> null
        }
        code?.let { runCatching { String(Character.toChars(it)) }.getOrNull() }
    }
}

/**
 * The history and its rules, without the compositor (so the rules can be tested): newest
 * first; a notification replacing another keeps its number; the read ones (their program's
 * window looked at long enough), the old ones and those over the most kept go.
 */
class NotificationHistory {
    /** Every notification kept, newest first. */
    var items by mutableStateOf(listOf<Notification>())
        private set

    private var nextId = 1

    /** How many are not read yet (the bell's badge). */
    val unread: Int get() = items.count { !it.read }

    fun find(id: Int): Notification? = items.firstOrNull { it.id == id }

    /**
     * Takes [n] (its id is given here): in the place of [replaces] when that one is still
     * here (the same number then), else as a new one on top.
     */
    fun add(n: Notification, replaces: Int = 0): Notification {
        val old = replaces.takeIf { it > 0 }?.let(::find)
        if (old != null) {
            val updated = n.copy(id = old.id, pid = if (n.pid > 0) n.pid else old.pid)
            // (Newest first: the changed one goes on top, as it is new again.)
            items = listOf(updated) + items.filter { it.id != old.id }
            return updated
        }
        val added = n.copy(id = nextId++)
        if (nextId <= 0) nextId = 1 // (never 0: 0 means "none" on the bus)
        items = listOf(added) + items
        return added
    }

    /** Changes [id] by [change] (where it is). */
    fun update(id: Int, change: (Notification) -> Notification) {
        items = items.map { if (it.id == id) change(it) else it }
    }

    fun remove(id: Int): Notification? = find(id)?.also { gone -> items = items.filter { it.id != gone.id } }

    /** Takes out those [which] says; gives them back. */
    fun removeAll(which: (Notification) -> Boolean): List<Notification> {
        val gone = items.filter(which)
        if (gone.isNotEmpty()) items = items.filter { !which(it) }
        return gone
    }

    fun markAllRead() {
        if (items.any { !it.read }) items = items.map { if (it.read) it else it.copy(read = true) }
    }

    /**
     * The old ones out: older than [keepHours] (critical ones too), and past the [keep] newest;
     * gives back those that went.
     */
    fun trim(keepHours: Int, keep: Int, now: Long): List<Notification> {
        val oldest = now - keepHours.coerceAtLeast(0) * 3_600_000L
        val keptCount = keep.coerceAtLeast(0)
        val gone = items.filterIndexed { i, n -> n.at < oldest || i >= keptCount }
        if (gone.isNotEmpty()) items = items - gone.toSet()
        return gone
    }

    // The window focused now (its process and app id) and since when; null: none (or locked).
    private var focusPid = 0
    private var focusApp = ""
    private var focusSince = 0L
    private var focusing = false

    /** The window of [pid] with [appId] has the focus from [now] on (pid 0 and "": none). */
    fun focus(pid: Int, appId: String, now: Long) {
        if (focusing && pid == focusPid && appId == focusApp) return
        focusPid = pid
        focusApp = appId
        focusSince = now
        focusing = pid > 0 || appId.isNotEmpty()
    }

    /**
     * The notifications of the focused window's program it has had for [readAfterMillis]
     * (a glance is not reading; one that came while it was focused, that long after it came):
     * read, out of the history; gives them back.
     */
    fun readByFocus(readAfterMillis: Long, now: Long): List<Notification> {
        if (!focusing) return emptyList()
        return removeAll { n -> n.belongsTo(focusPid, focusApp) && now - maxOf(focusSince, n.at) >= readAfterMillis }
    }

    /** The history as JSON (newest first; [keep] at most, the transient ones never). */
    fun toJson(keep: Int, extra: Map<String, Any?> = emptyMap()): String = Json.write(extra + mapOf(
        "notifications" to items.filter { !it.transient }.take(keep.coerceAtLeast(0)).map { n ->
            mapOf(
                "id" to n.id, "app" to n.app, "icon" to n.icon, "entry" to n.entry, "summary" to n.summary, "body" to n.body,
                "urgency" to n.urgency, "at" to n.at, "read" to n.read,
            )
        },
    ))

    /** Takes back a history written by [toJson] (its programs know none of them any more); gives the rest of what was there. */
    fun fromJson(text: String): Map<String, Any?> {
        val json = Json.parseObject(text)
        val list = (json["notifications"] as? List<*>).orEmpty().mapNotNull { e ->
            val m = e as? Map<*, *> ?: return@mapNotNull null
            Notification(
                id = (m["id"] as? Number)?.toInt() ?: return@mapNotNull null,
                app = m["app"] as? String ?: "",
                icon = m["icon"] as? String ?: "",
                entry = m["entry"] as? String ?: "",
                summary = m["summary"] as? String ?: "",
                body = m["body"] as? String ?: "",
                urgency = (m["urgency"] as? Number)?.toInt() ?: 1,
                at = (m["at"] as? Number)?.toLong() ?: 0L,
                read = m["read"] as? Boolean ?: false,
                live = false,
            )
        }
        items = (list + items.filter { n -> list.none { it.id == n.id } }).sortedByDescending { it.at }
        nextId = maxOf(nextId, (items.maxOfOrNull { it.id } ?: 0) + 1)
        return json - "notifications"
    }
}

/** Why a notification closed, as the specification numbers them (NotificationClosed's reason). */
enum class ClosedBecause(val code: Int) { EXPIRED(1), DISMISSED(2), CLOSED_BY_CALL(3), UNDEFINED(4) }

/** A card on screen: the notification it shows ([id]), how long it has left, the pointer over it. */
class NotificationCard(val id: Int, var left: Long) {
    var hovered by mutableStateOf(false)

    /** Going away (its last frames). */
    var leaving by mutableStateOf(false)

    /** How tall it is (desktop units; 0: not measured yet). */
    var height by mutableStateOf(0)

    /** Changed each time its notification is replaced (its look starts again). */
    var serial by mutableStateOf(0)
}
