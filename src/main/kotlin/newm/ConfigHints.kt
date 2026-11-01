package newm

/**
 * What to do about a failure, in words a beginner can act on: the frequent mistakes in a
 * configuration and what else cards say. The words are looked up in newm's translations.
 */
internal object ConfigHints {

    private val HINTS: List<Pair<Regex, String>> = listOf(
        // Kotlin (config.kts)
        Regex("(?i)unresolved reference") to "A name newm does not know: look for a typo. Every setting is in docs/en/settings.md, and Super+/ lists the actions.",
        Regex("(?i)expecting ['\"]?[})\\]]|expecting an element|expecting a top level|unexpected tokens|missing ['\"]?[})\\]]|syntax error") to "A bracket or a quote is missing or left over, on this line or one above it.",
        Regex("(?i)type mismatch|actual type|argument type|initializer type") to "A value of the wrong kind: text goes in \"quotes\", numbers and true or false without.",
        Regex("(?i)val cannot be reassigned|'val' cannot") to "This one is read-only here: is it the right setting?",
        Regex("(?i)none of the following|no value passed|too many arguments|no parameter") to "It is called with other values: docs/en/settings.md shows how.",
        Regex("(?i)cannot be compiled|compiler") to "newm could not run its Kotlin compiler: try again after a restart, and see `newm cmd log problems`.",
        // JSON
        Regex("(?i)not json|expected .*(json|at position)|unexpected character|malformed") to "It is not valid JSON: is a comma left over at the end of a list, or a quote missing?",
        // Lua
        Regex("(?i)lua|'=' expected|<eof>|unexpected symbol|near '") to "A mistake in Lua: look at the line it names, and at the line above for a comma or an `end`.",
        // The file itself
        Regex("(?i)access ?denied|permission denied") to "newm may not read this file: check its owner and rights (ls -l).",
        Regex("(?i)no ?such ?file|cannot be read|not found") to "The file is not where it is looked for: check the path. ~ works in paths.",
        // Values
        Regex("(?i)is not a colou?r|no colou?r") to "A colour is written \"#RRGGBB\" or \"#RRGGBBAA\", such as \"#5b8cc8\".",
        Regex("(?i)is not a key combination|not a key") to "A key is written like \"Super+Shift+H\". `newm cmd keys` lists those in use.",
        Regex("(?i)is not an action|neither a layout method") to "Super+/ and docs/en/settings.md list every action; a program is started with \"exec foot\".",
        Regex("(?i)not a regular expression") to "A regular expression has a mistake: look for an unclosed ( or [.",
        Regex("(?i)not a setting|no such setting|unknown setting|there is no") to "This name is not known: look for a typo in docs/en/settings.md.",
        Regex("(?i)python3") to "A config.py needs python3 installed. A config.kts needs nothing more.",
    )

    /** What to do about [problem], or null when it is none of the frequent ones. */
    fun hint(problem: String): String? = HINTS.firstOrNull { it.first.containsMatchIn(problem) }?.second

    /** Under a card made from a problem in the log: what to do, and always where more is. */
    fun cardHint(problem: String): String = (hint(problem)?.let { newm.bar.tr(it) + "\n" } ?: "") + newm.bar.tr("More: newm cmd log problems")
}
