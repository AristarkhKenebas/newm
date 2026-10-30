package newm

import kotlin.math.abs
import kotlin.math.round

/**
 * The launcher's graphs: a small expression language of its own. Numbers, the letters a to z as
 * variables, + - * / ^ %, brackets, "2x" and "2(x+1)" as products, and the functions below.
 * It computes numbers and nothing else: no eval, no scripting, no names of anything outside.
 * What it takes is bounded ([MAX_LENGTH] characters, [MAX_DEPTH] brackets), so working one out
 * takes at most about [MAX_LENGTH] steps and no deep stack. Pure: tested without a screen.
 */
internal sealed class GraphExpr {
    /** Its value for the variables [v] ('a' at 0 ... 'z' at 25). NaN or infinite where it has none. */
    abstract fun eval(v: DoubleArray): Double

    class Num(val value: Double) : GraphExpr() {
        override fun eval(v: DoubleArray) = value
    }

    class Var(val slot: Int) : GraphExpr() {
        override fun eval(v: DoubleArray) = v[slot]
    }

    class Neg(val a: GraphExpr) : GraphExpr() {
        override fun eval(v: DoubleArray) = -a.eval(v)
    }

    class Bin(val op: Char, val a: GraphExpr, val b: GraphExpr) : GraphExpr() {
        override fun eval(v: DoubleArray): Double {
            val x = a.eval(v)
            val y = b.eval(v)
            return when (op) {
                '+' -> x + y
                '-' -> x - y
                '*' -> x * y
                '/' -> x / y
                '%' -> x - y * kotlin.math.floor(x / y)
                else -> Math.pow(x, y)
            }
        }
    }

    class Call1(val f: (Double) -> Double, val a: GraphExpr) : GraphExpr() {
        override fun eval(v: DoubleArray) = f(a.eval(v))
    }

    class Call2(val f: (Double, Double) -> Double, val a: GraphExpr, val b: GraphExpr) : GraphExpr() {
        override fun eval(v: DoubleArray) = f(a.eval(v), b.eval(v))
    }

    companion object {
        const val MAX_LENGTH = 256
        const val MAX_DEPTH = 32
        fun slot(letter: Char): Int = letter - 'a'
    }
}

/** A mistake in an expression: [what] in English (shown through tr), near character [at]. */
internal class GraphSyntaxError(val what: String, val at: Int) : Exception(what) {
    override fun fillInStackTrace(): Throwable = this
}

/** An expression read: what it computes, the variables in it, whether letters had to be split ("ax" as a*x). */
internal class GraphParsed(val expr: GraphExpr, val variables: Set<Char>, val splitLetters: Boolean, val hasFunction: Boolean)

internal object GraphParser {

    private val FUNCTIONS1: Map<String, (Double) -> Double> = mapOf(
        "sin" to Math::sin, "cos" to Math::cos, "tan" to Math::tan, "tg" to Math::tan,
        "cot" to { x -> 1 / Math.tan(x) }, "ctg" to { x -> 1 / Math.tan(x) },
        "asin" to Math::asin, "acos" to Math::acos, "atan" to Math::atan,
        "arcsin" to Math::asin, "arccos" to Math::acos, "arctan" to Math::atan, "arctg" to Math::atan,
        "sinh" to Math::sinh, "cosh" to Math::cosh, "tanh" to Math::tanh,
        "sqrt" to Math::sqrt, "cbrt" to Math::cbrt, "abs" to Math::abs,
        "ln" to Math::log, "log" to Math::log10, "lg" to Math::log10, "log2" to { x -> Math.log(x) / Math.log(2.0) },
        "exp" to Math::exp, "floor" to Math::floor, "ceil" to Math::ceil, "round" to { x -> round(x) },
        "sign" to Math::signum, "sgn" to Math::signum,
    )
    private val FUNCTIONS2: Map<String, (Double, Double) -> Double> = mapOf(
        "min" to Math::min, "max" to Math::max, "pow" to Math::pow, "atan2" to Math::atan2,
        "mod" to { x, y -> x - y * kotlin.math.floor(x / y) },
    )
    private val CONSTANTS = mapOf("pi" to Math.PI, "tau" to 2 * Math.PI, "e" to Math.E)
    // Other ways to write the letter of an angle.
    private val THETA = setOf("theta", "phi")
    // Longest first: "sinh" before "sin".
    private val NAMES = (FUNCTIONS1.keys + FUNCTIONS2.keys).sortedByDescending { it.length }

    /** [text] read, or a [GraphSyntaxError]. */
    fun parse(text: String): GraphParsed {
        if (text.length > GraphExpr.MAX_LENGTH) throw GraphSyntaxError("Too long", GraphExpr.MAX_LENGTH)
        val r = Reader(normalized(text))
        val e = r.expression()
        r.spaces()
        if (r.at < r.s.length) throw GraphSyntaxError(if (r.s[r.at] == ')') "A bracket too many" else "Not understood", r.at)
        return GraphParsed(e, r.variables, r.split, r.function)
    }

    private fun normalized(text: String) = text.lowercase()
        .replace("π", "pi").replace("τ", "tau")
        .replace('×', '*').replace('·', '*').replace('÷', '/').replace('−', '-')
        .replace("²", "^2").replace("³", "^3")
        .replace("θ", "t").replace("φ", "t")

    private class Reader(val s: String) {
        var at = 0
        var depth = 0
        val variables = LinkedHashSet<Char>()
        var split = false
        var function = false

        fun spaces() { while (at < s.length && s[at].isWhitespace()) at++ }

        private fun eat(c: Char): Boolean {
            spaces()
            if (at < s.length && s[at] == c) { at++; return true }
            return false
        }

        private inline fun <T> deeper(block: () -> T): T {
            if (++depth > GraphExpr.MAX_DEPTH) throw GraphSyntaxError("Too deep", at)
            try {
                return block()
            } finally {
                depth--
            }
        }

        fun expression(): GraphExpr = deeper {
            var v = term()
            while (true) {
                v = when {
                    eat('+') -> GraphExpr.Bin('+', v, term())
                    eat('-') -> GraphExpr.Bin('-', v, term())
                    else -> break
                }
            }
            v
        }

        private fun term(): GraphExpr {
            var v = unary()
            while (true) {
                spaces()
                v = when {
                    eat('*') -> GraphExpr.Bin('*', v, unary())
                    eat('/') -> GraphExpr.Bin('/', v, unary())
                    eat('%') -> GraphExpr.Bin('%', v, unary())
                    // "2x", "2(x+1)", "x(x+1)", "2 sin(x)".
                    at < s.length && startsPrimary(s[at]) -> GraphExpr.Bin('*', v, power())
                    else -> return v
                }
            }
        }

        private fun startsPrimary(c: Char) = c == '(' || c.isLetter() || c.isDigit() || c == '.'

        private fun unary(): GraphExpr = deeper {
            when {
                eat('-') -> GraphExpr.Neg(unary())
                eat('+') -> unary()
                else -> power()
            }
        }

        private fun power(): GraphExpr {
            val base = primary()
            // (Right to left, a minus allowed after it: 2^-x^2. Bounded by deeper in unary.)
            return if (eat('^')) GraphExpr.Bin('^', base, unary()) else base
        }

        private fun primary(): GraphExpr {
            spaces()
            if (at >= s.length) throw GraphSyntaxError("Something is missing at the end", at)
            val c = s[at]
            if (c == '(') {
                at++
                val v = expression()
                if (!eat(')')) throw GraphSyntaxError("A bracket is not closed", at)
                return v
            }
            if (c.isDigit() || c == '.') return number()
            if (c.isLetter()) return word()
            throw GraphSyntaxError("Not understood", at)
        }

        private fun number(): GraphExpr {
            val start = at
            while (at < s.length && (s[at].isDigit() || s[at] == '.')) at++
            if (at + 1 < s.length && s[at] == 'e' && (s[at + 1].isDigit() || s[at + 1] == '-' && at + 2 < s.length && s[at + 2].isDigit())) {
                at += 2
                while (at < s.length && s[at].isDigit()) at++
            }
            val v = s.substring(start, at).toDoubleOrNull() ?: throw GraphSyntaxError("Not a number", start)
            return GraphExpr.Num(v)
        }

        private fun word(): GraphExpr {
            val start = at
            var end = at
            while (end < s.length && s[end] in 'a'..'z') end++
            if (end == start) throw GraphSyntaxError("Not understood", at)
            // log2, atan2: the digit belongs to the name.
            if (end < s.length && s[end] == '2' && s.substring(start, end) in setOf("log", "atan")) end++
            val run = s.substring(start, end)
            CONSTANTS[run]?.let { at = end; return GraphExpr.Num(it) }
            if (run in THETA) { at = end; variables += 't'; return GraphExpr.Var(GraphExpr.slot('t')) }
            if (run in FUNCTIONS1 || run in FUNCTIONS2) { at = end; return call(run) }
            if (run.length == 1) {
                at = end
                variables += run[0]
                return GraphExpr.Var(GraphExpr.slot(run[0]))
            }
            // Several letters: a function's name at the start ("sinx"), a constant, else one letter ("ax": a*x).
            split = true
            NAMES.firstOrNull { run.startsWith(it) }?.let { name -> at = start + name.length; return call(name) }
            if (run.startsWith("pi")) { at = start + 2; return GraphExpr.Num(Math.PI) }
            at = start + 1
            variables += run[0]
            return GraphExpr.Var(GraphExpr.slot(run[0]))
        }

        private fun call(name: String): GraphExpr {
            function = true
            spaces()
            FUNCTIONS2[name]?.let { f ->
                if (!eat('(')) throw GraphSyntaxError("A bracket is missing after %s", at)
                val a = expression()
                if (!eat(',')) throw GraphSyntaxError("%s takes two values", at)
                val b = expression()
                if (!eat(')')) throw GraphSyntaxError("A bracket is not closed", at)
                return GraphExpr.Call2(f, a, b)
            }
            val f = FUNCTIONS1.getValue(name)
            if (eat('(')) {
                val a = expression()
                if (!eat(')')) throw GraphSyntaxError("A bracket is not closed", at)
                return GraphExpr.Call1(f, a)
            }
            // "sin x", "sin 2x": what follows, up to the next + or -.
            return deeper { GraphExpr.Call1(f, productChain()) }
        }

        private fun productChain(): GraphExpr {
            var v = power()
            while (true) {
                spaces()
                if (at < s.length && startsPrimary(s[at])) v = GraphExpr.Bin('*', v, power()) else return v
            }
        }
    }
}

/** How a curve is drawn: y of x, a point moving with t, or the radius by the angle. */
internal enum class GraphMode { FUNCTION, PARAMETRIC, POLAR }

/** One curve: as typed, how it is drawn, and what it computes ([first]: y, r or the x of (x, y); [second]: that y). */
internal class GraphCurve(val source: String, val mode: GraphMode, val first: GraphExpr, val second: GraphExpr?, val variables: Set<Char>)

/** One part of a query: a curve, or what is wrong with it. */
internal class GraphItem(val source: String, val curve: GraphCurve?, val error: String?)

/** What was typed in the launcher, read as graphs. */
internal class GraphQuery(val items: List<GraphItem>, val explicit: Boolean) {
    val curves: List<GraphCurve> get() = items.mapNotNull { it.curve }
    /** The variables with sliders: every letter used, less what the curves run over. */
    val variables: List<Char> get() = curves.flatMap { c ->
        val runner = if (c.mode == GraphMode.FUNCTION) 'x' else 't'
        c.variables.filter { it != runner }
    }.distinct().sorted()
}

internal object GraphQueries {

    private val FUNCTION_HEAD = Regex("""^[a-z]\s*\(\s*x\s*\)\s*=""")
    private val POLAR_HEAD = Regex("""^r\s*(\(\s*(t|θ|φ|theta|phi)\s*\))?\s*=""")
    private val Y_HEAD = Regex("""^y\s*=""")
    private val PARAMETRIC_EQUATIONS = Regex("""^x\s*=(.*),\s*y\s*=(.*)$""")

    /** [text] read as one curve (see [read]). [what] is the kind for text without a head of its own. */
    fun curve(text: String, what: GraphMode = GraphMode.FUNCTION): GraphItem {
        val t = text.trim()
        val low = t.lowercase()
        return try {
            when {
                Y_HEAD.containsMatchIn(low) -> function(t, t.substringAfter('='))
                FUNCTION_HEAD.containsMatchIn(low) -> function(t, t.substringAfter('='))
                POLAR_HEAD.containsMatchIn(low) -> polar(t, t.substringAfter('='))
                PARAMETRIC_EQUATIONS.matches(low) -> PARAMETRIC_EQUATIONS.matchEntire(low)!!.let { parametric(t, it.groupValues[1], it.groupValues[2]) }
                pairOf(t) != null -> pairOf(t)!!.let { (a, b) -> parametric(t, a, b) }
                what == GraphMode.POLAR -> polar(t, t)
                else -> function(t, t)
            }
        } catch (e: GraphSyntaxError) {
            GraphItem(t, null, e.what)
        }
    }

    private fun function(source: String, body: String): GraphItem {
        val p = GraphParser.parse(body)
        return GraphItem(source, GraphCurve(source, GraphMode.FUNCTION, p.expr, null, p.variables), null)
    }

    private fun polar(source: String, body: String): GraphItem {
        val p = GraphParser.parse(body)
        return GraphItem(source, GraphCurve(source, GraphMode.POLAR, p.expr, null, p.variables), null)
    }

    private fun parametric(source: String, a: String, b: String): GraphItem {
        val x = GraphParser.parse(a)
        val y = GraphParser.parse(b)
        return GraphItem(source, GraphCurve(source, GraphMode.PARAMETRIC, x.expr, y.expr, x.variables + y.variables), null)
    }

    // "(a, b)": the two parts when the outer brackets hold one comma at their level.
    private fun pairOf(t: String): Pair<String, String>? {
        if (!t.startsWith("(") || !t.endsWith(")")) return null
        var depth = 0
        var comma = -1
        for (i in t.indices) when (t[i]) {
            '(' -> depth++
            ')' -> { depth--; if (depth == 0 && i != t.length - 1) return null }
            ',' -> if (depth == 1) { if (comma >= 0) return null; comma = i }
        }
        return if (comma < 0) null else t.substring(1, comma) to t.substring(comma + 1, t.length - 1)
    }

    /**
     * What was typed as graphs, or null when it is none. With a word of [prefixes] ("plot cos(x)")
     * or a head ("y = sin(a*x)", "f(x) = x^2", "r = 1 + cos(t)") it is meant to be one (and may
     * be mistaken while being typed). Bare, only when it could hardly be anything else ([bare]
     * on): it uses x, has a function, a bracket or an operator, all parts read, and no word was
     * split in letters — "cos(2x)", "x^2+1" are graphs, "xterm", "x11-apps", "gcc-12" are not.
     * Parts are split by ";", at most [most].
     */
    fun read(text: String, prefixes: List<String>, bare: Boolean, most: Int, forced: Boolean = false): GraphQuery? {
        val t = text.trim()
        if (t.isEmpty() || t.length > GraphExpr.MAX_LENGTH * 2) return null
        val (body, prefixed) = withoutPrefix(t, prefixes)
        var explicit = prefixed || forced
        val parts = body.split(';').map { it.trim() }.filter { it.isNotEmpty() }.take(most.coerceAtLeast(1))
        if (parts.isEmpty()) return null
        val first = parts.first().lowercase()
        explicit = explicit || Y_HEAD.containsMatchIn(first) || FUNCTION_HEAD.containsMatchIn(first) || POLAR_HEAD.containsMatchIn(first)
        val items = parts.map { curve(it) }
        if (explicit) return GraphQuery(items, true)
        if (!bare || items.any { it.curve == null } || !parts.all(::bareLooksLikeGraph)) return null
        return GraphQuery(items, false)
    }

    private fun withoutPrefix(t: String, prefixes: List<String>): Pair<String, Boolean> {
        val low = t.lowercase()
        for (p in prefixes) if (p.isNotEmpty() && low.startsWith("${p.lowercase()} ")) return t.substring(p.length + 1).trim() to true
        return t to false
    }

    /** [text] with its part [index] taken out (the word before them stays while a part does; none left: ""). */
    fun withoutPart(text: String, prefixes: List<String>, index: Int): String {
        val t = text.trim()
        val (body, prefixed) = withoutPrefix(t, prefixes)
        val parts = body.split(';').map { it.trim() }.filter { it.isNotEmpty() }
        val rest = parts.filterIndexed { i, _ -> i != index }
        if (rest.isEmpty()) return ""
        val head = if (prefixed) t.substring(0, t.length - body.length).trimEnd() + " " else ""
        return head + rest.joinToString("; ")
    }

    private fun bareLooksLikeGraph(part: String): Boolean {
        // (Parametric pairs "(cos(t), sin(t))" run over t, the others over x.)
        if (pairOf(part) != null) return true
        val parsed = runCatching { GraphParser.parse(part) }.getOrNull() ?: return false
        if (parsed.splitLetters || 'x' !in parsed.variables || 'y' in parsed.variables) return false
        return parsed.hasFunction || part.any { it in "+-*/^()²³" }
    }
}

/** A value on an axis in few characters: "0", "0.5", "-2", "1000", "1e6". */
internal fun graphLabel(v: Double): String {
    if (v == 0.0 || abs(v) < 1e-12) return "0"
    if (abs(v) >= 1e6 || abs(v) < 1e-3) return String.format(java.util.Locale.ROOT, "%.3g", v).replace(Regex("""\.?0+e"""), "e").replace("e+0", "e").replace("e+", "e").replace("e-0", "e-")
    val s = java.math.BigDecimal(v).round(java.math.MathContext(6)).stripTrailingZeros().toPlainString()
    return s
}
