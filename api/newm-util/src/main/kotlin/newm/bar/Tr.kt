package newm.bar

import newm.configuredValue
import java.util.Locale

// language = "auto" (the system's: LANG), "en" or "ru".
private val confLanguage = configuredValue("language", "auto")

/**
 * newm's words in your language: English as written, Russian from [RU] when the system's
 * language is Russian (LANGUAGE, LC_ALL, LC_MESSAGES, LANG) or the configuration says language = "ru".
 * Words with "%s" in them stand for any text there ("Connected to %s"). Words from outside
 * (a window's title, a network's or a device's name) given through [verbatim] stay as they are.
 */
fun tr(english: String): String {
    val out = translate(english)
    return if (KEEP_START in out || KEEP_END in out) out.filterNot { it == KEEP_START || it == KEEP_END } else out
}

// Around words from outside (Unicode's isolate marks: nothing to see even when left in).
private const val KEEP_START = '\u2068'
private const val KEEP_END = '\u2069'

/**
 * [text] as it is, never translated by [tr]: a window's title, a network's or a device's name,
 * alone or in the place of a "%s" ("Connected to %s"). [tr] takes the marks out again.
 */
fun verbatim(text: String): String = text.lines().joinToString("\n") { "$KEEP_START$it$KEEP_END" }

// Words marked by [verbatim], as a whole (a line of them, or what stands for a "%s").
private fun isVerbatim(text: String): Boolean =
    text.length >= 2 && text.first() == KEEP_START && text.last() == KEEP_END && text.indexOf(KEEP_START, 1) < 0

// The longest text matched against the "%s" sentences.
private const val MAX_TEMPLATE_TEXT = 1000

private fun translate(english: String): String {
    if (english.isEmpty() || language() != "ru" || isVerbatim(english)) return english
    RU[english]?.let { return it }
    // (newm's own sentences are short; a long text is someone else's words, and the patterns'
    // lazy "(.+?)" parts would only spend time going through it.)
    if (english.length <= MAX_TEMPLATE_TEXT) for ((_, regex, russian) in templates) {
        val m = regex.matchEntire(english) ?: continue
        var out = russian
        for (g in m.groupValues.drop(1)) out = out.replaceFirst("%s", translate(g))
        return out
    }
    // Several lines: each on its own.
    if ('\n' in english) return english.lines().joinToString("\n") { translate(it) }
    return english
}

/** The language of newm's words now: "en" or "ru". */
fun language(): String {
    val conf = runCatching { confLanguage() }.getOrDefault("auto").lowercase()
    if (conf != "auto") return if (conf.startsWith("ru")) "ru" else "en"
    return systemLanguage
}

/**
 * The locale of dates (the bar's clock, the calendar, the notifications' times): Russian with
 * newm's Russian words; with English ones the system's, unless that is Russian (English then).
 */
fun dateLocale(): Locale = when {
    language() == "ru" -> RUSSIAN
    Locale.getDefault().language == "ru" -> Locale.ENGLISH
    else -> Locale.getDefault()
}

private val RUSSIAN: Locale = Locale.forLanguageTag("ru")

// The first of LANGUAGE, LC_ALL, LC_MESSAGES and LANG that says one (as gettext reads them; the template's notes too).
private val systemLanguage: String by lazy { if (newm.TemplateText.systemLanguage() == "ru") "ru" else "en" }

private val templates: List<Triple<String, Regex, String>> by lazy {
    RU.filterKeys { "%s" in it }.map { (en, ru) ->
        Triple(en, Regex(en.split("%s").joinToString("(.+?)") { Regex.escape(it) }), ru)
    }
}
