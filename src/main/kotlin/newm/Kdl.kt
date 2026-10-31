package newm

/**
 * A small reader of KDL (https://kdl.dev), as much as niri's config.kdl uses: nodes with
 * arguments, `key=value` properties and `{ }` children; strings, raw strings, numbers, booleans,
 * null; `//` and `/* */` comments, `/-` to leave out what follows; `;` or a line end after a node.
 * Written from the language's description. A mistake says its line.
 */
internal object Kdl {
    class Node(val name: String, val args: List<Any?>, val props: Map<String, Any?>, val children: List<Node>) {
        fun child(name: String): Node? = children.lastOrNull { it.name == name }

        fun all(name: String): List<Node> = children.filter { it.name == name }

        /** Is there a child [name], not turned off? */
        fun flag(name: String): Boolean = child(name)?.let { it.args.firstOrNull() != false } ?: false

        fun arg(): Any? = args.firstOrNull()
    }

    class Problem(message: String) : Exception(message)

    fun parse(text: String): List<Node> = Reader(text).nodes(top = true)

    private class Reader(val s: String) {
        var at = 0
        var line = 1

        fun fail(what: String): Nothing = throw Problem("line $line: $what")

        fun peek(): Char? = s.getOrNull(at)

        fun next(): Char {
            val c = s[at++]
            if (c == '\n') line++
            return c
        }

        // Spaces, comments; [lines]: line ends too. True: a line end was passed.
        fun skip(lines: Boolean): Boolean {
            var passed = false
            while (true) {
                val c = peek() ?: return passed
                when {
                    c == '\n' || c == '\r' -> {
                        if (!lines) return passed
                        next()
                        passed = true
                    }
                    c == ' ' || c == '\t' || c == '\uFEFF' -> next()
                    c == '\\' -> { // a node going on on the next line
                        next()
                        while (peek() != '\n' && peek() != null) next()
                        if (peek() != null) next()
                    }
                    s.startsWith("//", at) -> while (peek() != null && peek() != '\n') next()
                    s.startsWith("/*", at) -> blockComment()
                    else -> return passed
                }
            }
        }

        fun blockComment() {
            var depth = 0
            do {
                when {
                    s.startsWith("/*", at) -> { depth++; next(); next() }
                    s.startsWith("*/", at) -> { depth--; next(); next() }
                    peek() == null -> fail("a comment not closed")
                    else -> next()
                }
            } while (depth > 0)
        }

        fun nodes(top: Boolean): List<Node> {
            val out = ArrayList<Node>()
            while (true) {
                skip(lines = true)
                while (peek() == ';') { next(); skip(lines = true) }
                val c = peek()
                if (c == null) {
                    if (!top) fail("a { not closed")
                    return out
                }
                if (c == '}') {
                    if (top) fail("a } too many")
                    next()
                    return out
                }
                val dropped = s.startsWith("/-", at)
                if (dropped) { at += 2; skip(lines = true) }
                val node = node()
                if (!dropped) out += node
            }
        }

        fun node(): Node {
            val name = word() as? String ?: fail("a node's name")
            val args = ArrayList<Any?>()
            val props = LinkedHashMap<String, Any?>()
            var children = emptyList<Node>()
            while (true) {
                if (skip(lines = false)) break
                val c = peek() ?: break
                if (c == '\n' || c == '\r' || c == ';' || c == '}') break
                val dropped = s.startsWith("/-", at)
                if (dropped) { at += 2; skip(lines = false) }
                if (peek() == '{') {
                    next()
                    val inside = nodes(top = false)
                    if (!dropped) children = inside
                    continue
                }
                val first = word()
                if (peek() == '=' && first is String) {
                    next()
                    val v = word()
                    if (!dropped) props[first] = v
                } else if (!dropped) {
                    args += first
                }
            }
            return Node(name, args, props, children)
        }

        // A string, number, keyword or plain word.
        fun word(): Any? {
            val c = peek() ?: fail("something more")
            if (c == '"') return string()
            if (c == 'r' && (s.getOrNull(at + 1) == '"' || s.getOrNull(at + 1) == '#')) return raw()
            if (c == '(') { // a type's name: left out
                while (peek() != ')' && peek() != null) next()
                next()
                return word()
            }
            val start = at
            while (true) {
                val p = peek() ?: break
                if (p.isWhitespace() || p in "=;{}\"\\()/") break
                next()
            }
            if (start == at) fail("something unexpected: '$c'")
            val w = s.substring(start, at)
            return when (w) {
                "true", "#true" -> true
                "false", "#false" -> false
                "null", "#null" -> null
                else -> number(w) ?: w
            }
        }

        fun number(w: String): Number? {
            val plain = w.replace("_", "")
            if (!(plain.firstOrNull()?.isDigit() == true || (plain.length > 1 && plain[0] in "+-" && plain[1].isDigit()))) return null
            plain.toLongOrNull()?.let { return it }
            if (plain.startsWith("0x")) return plain.drop(2).toLongOrNull(16)
            return plain.toDoubleOrNull()
        }

        fun string(): String {
            next()
            val out = StringBuilder()
            while (true) {
                val c = peek() ?: fail("a string not closed")
                next()
                when (c) {
                    '"' -> return out.toString()
                    '\\' -> when (val e = next()) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        'r' -> out.append('\r')
                        else -> out.append(e)
                    }
                    else -> out.append(c)
                }
            }
        }

        fun raw(): String {
            next()
            var hashes = 0
            while (peek() == '#') { next(); hashes++ }
            if (peek() != '"') fail("a raw string")
            next()
            val end = "\"" + "#".repeat(hashes)
            val to = s.indexOf(end, at)
            if (to < 0) fail("a raw string not closed")
            val out = s.substring(at, to)
            repeat(out.length + end.length) { next() }
            return out
        }
    }
}
