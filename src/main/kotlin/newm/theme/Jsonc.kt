package newm.theme

/**
 * JSON with comments (VS Code's and Zed's settings), changed as text: every comment, every space, the
 * order of the keys stay. Only what is asked is touched.
 */
internal object Jsonc {
    /** Where a value is in the text: [start] until [end]. */
    class Span(val start: Int, val end: Int)

    // Skips spaces and comments from [i]: where something else starts.
    private fun skip(text: String, from: Int): Int {
        var i = from
        while (i < text.length) {
            val c = text[i]
            when {
                c.isWhitespace() -> i++
                c == '/' && i + 1 < text.length && text[i + 1] == '/' -> i = text.indexOf('\n', i).let { if (it < 0) text.length else it + 1 }
                c == '/' && i + 1 < text.length && text[i + 1] == '*' -> i = text.indexOf("*/", i + 2).let { if (it < 0) text.length else it + 2 }
                else -> return i
            }
        }
        return i
    }

    private fun stringEnd(text: String, from: Int): Int {
        var i = from + 1
        while (i < text.length) {
            when (text[i]) {
                '\\' -> i += 2
                '"' -> return i + 1
                else -> i++
            }
        }
        throw IllegalArgumentException("a string never ends")
    }

    // The end of the value starting at [from].
    private fun valueEnd(text: String, from: Int): Int {
        if (from >= text.length) throw IllegalArgumentException("a value is missing")
        return when (text[from]) {
            '"' -> stringEnd(text, from)
            '{', '[' -> {
                var depth = 0
                var i = from
                while (i < text.length) {
                    i = skip(text, i)
                    if (i >= text.length) break
                    when (text[i]) {
                        '"' -> {
                            i = stringEnd(text, i)
                            continue
                        }
                        '{', '[' -> depth++
                        '}', ']' -> if (--depth == 0) return i + 1
                    }
                    i++
                }
                throw IllegalArgumentException("a { or [ never ends")
            }
            else -> {
                var i = from
                while (i < text.length && text[i] !in ",}] \t\r\n/") i++
                i
            }
        }
    }

    /** Where the top level's [key]'s value is, or null. */
    fun find(text: String, key: String): Span? {
        var i = skip(text, 0)
        require(i < text.length && text[i] == '{') { "not an object" }
        i = skip(text, i + 1)
        while (i < text.length && text[i] != '}') {
            require(text[i] == '"') { "a key was expected at $i" }
            val end = stringEnd(text, i)
            val name = text.substring(i + 1, end - 1)
            i = skip(text, end)
            require(i < text.length && text[i] == ':') { "a : was expected at $i" }
            i = skip(text, i + 1)
            val valueStop = valueEnd(text, i)
            if (name == key) return Span(i, valueStop)
            i = skip(text, valueStop)
            if (i < text.length && text[i] == ',') i = skip(text, i + 1)
        }
        return null
    }

    /** The whole line a new key takes, and where it goes (right after the opening brace). */
    fun insertion(text: String, key: String, value: String): Pair<Int, String> {
        val open = skip(text, 0)
        require(open < text.length && text[open] == '{') { "not an object" }
        val next = skip(text, open + 1)
        require(next < text.length) { "an object never ends" }
        val comma = if (text[next] == '}') "" else ","
        val indent = Regex("""\n([ \t]+)"""").find(text, open)?.groupValues?.get(1) ?: "    "
        return open + 1 to "\n$indent\"$key\": $value$comma"
    }
}
