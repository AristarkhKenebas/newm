package newm.bar

// What programs send as text with a little markup, as plain text.

/**
 * The markup the specification allows (<b>, <i>, <u>, <a href>, <img>) taken out: the words alone, entities read.
 *
 * One pass over the characters, no regular expressions: a notification's body comes from any
 * program, and a pattern that backtracks let a crafted body freeze the desktop for seconds.
 * A tag runs from "<" to the first ">" ("<br>" is a new line, "<img … alt="…">" says its
 * alt text, every other tag goes); a "<" with no ">" after it stays as written.
 */
fun plainText(markup: String): String {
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
