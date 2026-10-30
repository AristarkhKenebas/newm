package newm

import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The launcher's graphs: what its expressions read and compute, and how much work a curve can be. */
class GraphExprTest {

    private fun at(text: String, vararg vars: Pair<Char, Double>): Double {
        val v = DoubleArray(26)
        vars.forEach { (c, x) -> v[c - 'a'] = x }
        return GraphParser.parse(text).expr.eval(v)
    }

    private fun near(want: Double, got: Double) = assertTrue(abs(want - got) < 1e-9, "$want != $got")

    @Test
    fun `sums keep their order`() {
        near(7.0, at("1+2*3"))
        near(9.0, at("(1+2)*3"))
        near(512.0, at("2^3^2"))
        near(-4.0, at("-2^2"))
        near(0.5, at("2^-1"))
        near(1.0, at("7 % 3"))
        near(2.0, at("-7 % 3"))
        near(4.0, at("x²", 'x' to 2.0))
    }

    @Test
    fun `products without a sign`() {
        near(6.0, at("2x", 'x' to 3.0))
        near(8.0, at("2(x+1)", 'x' to 3.0))
        near(12.0, at("x(x+1)", 'x' to 3.0))
        near(6.0, at("ax", 'a' to 2.0, 'x' to 3.0))
        near(2 * Math.sin(1.0), at("2 sin(x)", 'x' to 1.0))
        near(2 * PI, at("2pi"))
        near(2000.0, at("2e3"))
    }

    @Test
    fun `functions and constants`() {
        near(1.0, at("cos(0)"))
        near(Math.sin(2.0), at("sin x", 'x' to 2.0))
        near(Math.sin(2.0) + 1, at("sin x + 1", 'x' to 2.0))
        near(Math.sin(6.0), at("sin 2x", 'x' to 3.0))
        near(Math.sin(3.0), at("sinx", 'x' to 3.0))
        near(3.0, at("max(1, 3)"))
        near(3.0, at("log2(8)"))
        near(PI, at("π"))
        near(Math.tan(1.0), at("tg(1)"))
    }

    @Test
    fun `mistakes are said, not thrown about`() {
        for (bad in listOf("", "1+", "(1", "1)", "*2", "max(1)", "max 1", "2..3", "$", "os.exit()", "x = 2")) {
            assertFailsWith<GraphSyntaxError>(bad) { GraphParser.parse(bad) }
        }
        // Nothing but numbers: no way to anything outside.
        assertFailsWith<GraphSyntaxError> { GraphParser.parse("exec(\"rm\")") }
        assertFailsWith<GraphSyntaxError> { GraphParser.parse("java.lang.Runtime") }
    }

    @Test
    fun `length and depth are bounded`() {
        assertFailsWith<GraphSyntaxError> { GraphParser.parse("1+".repeat(200) + "1") }
        assertFailsWith<GraphSyntaxError> { GraphParser.parse("(".repeat(100) + "1" + ")".repeat(100)) }
        assertFailsWith<GraphSyntaxError> { GraphParser.parse("-".repeat(200) + "1") }
        assertFailsWith<GraphSyntaxError> { GraphParser.parse("sin ".repeat(60) + "x") }
        assertFailsWith<GraphSyntaxError> { GraphParser.parse("2^".repeat(100) + "2") }
        // The longest there can be still works, and on an ordinary stack.
        near(127.0, at(List(127) { "1" }.joinToString("+")))
    }

    @Test
    fun `no value is NaN, no failure`() {
        assertTrue(at("1/0").isInfinite())
        assertTrue(at("sqrt(-1)").isNaN())
        assertTrue(at("ln(0)").isInfinite())
    }

    @Test
    fun `curves of each kind`() {
        assertEquals(GraphMode.FUNCTION, GraphQueries.curve("y = sin(a*x)").curve?.mode)
        assertEquals(setOf('a', 'x'), GraphQueries.curve("y = sin(a*x)").curve?.variables)
        assertEquals(GraphMode.FUNCTION, GraphQueries.curve("f(x) = x^2").curve?.mode)
        assertEquals(GraphMode.POLAR, GraphQueries.curve("r = 1 + cos(t)").curve?.mode)
        assertEquals(GraphMode.POLAR, GraphQueries.curve("r(θ) = 2θ").curve?.mode)
        assertEquals(GraphMode.PARAMETRIC, GraphQueries.curve("(cos(t), sin(2t))").curve?.mode)
        assertEquals(GraphMode.PARAMETRIC, GraphQueries.curve("x = cos(t), y = sin(t)").curve?.mode)
        assertNull(GraphQueries.curve("y = sin(").curve)
        assertNotNull(GraphQueries.curve("y = sin(").error)
    }

    private fun read(text: String) = GraphQueries.read(text, listOf("plot", "graph"), bare = true, most = 8)

    @Test
    fun `what is a graph in the search`() {
        for (yes in listOf("plot cos(x)", "graph x", "y = sin(a*x)", "cos(2x)", "x^2+1", "sin x", "f(x) = x", "r = 2", "(cos(t), sin(t))", "2x+1", "plot sin(x); cos(x)")) {
            assertNotNull(read(yes), yes)
        }
        for (no in listOf("", "firefox", "xterm", "x11-apps", "gcc-12", "2+2", "sqrt(16)", "x", "cos", "ax+1", "xterm-256", "x-y", "plot", "lock the screen", "yes", "exit")) {
            assertNull(read(no), no)
        }
        assertNull(GraphQueries.read("cos(2x)", listOf("plot"), bare = false, most = 8))
        assertNotNull(GraphQueries.read("plot cos(2x)", listOf("plot"), bare = false, most = 8))
        // Meant as a graph, being typed: an item with its mistake.
        val typing = assertNotNull(read("plot cos("))
        assertTrue(typing.explicit)
        assertNull(typing.items.single().curve)
    }

    @Test
    fun `several curves, their variables, at most so many`() {
        val q = assertNotNull(read("plot sin(a*x); cos(x)+b; (t, c*t); r = d*t"))
        assertEquals(4, q.curves.size)
        assertEquals(listOf('a', 'b', 'c', 'd'), q.variables)
        assertEquals(2, GraphQueries.read("plot x; x; x; x", listOf("plot"), true, 2)?.curves?.size)
        assertEquals(emptyList(), assertNotNull(read("cos(x)")).variables)
    }

    private val view = GraphView(0.0, 0.0, 50.0)
    private val vars = DoubleArray(26)

    @Test
    fun `a curve's samples are bounded by columns, whatever it is`() {
        val cases = listOf("sin(1000x)", "tan(x)", "1/x", "sqrt(x)", "floor(x)", "x^1000", "ln(x)")
        for (c in cases) {
            val e = GraphParser.parse(c).expr
            for ((w, per) in listOf(100 to 1, 800 to 2, 800 to 8, 100_000 to 100)) {
                val line = GraphSampling.function(e, vars, view, w, 600, per)
                val most = (minOf(w, GraphSampling.MAX_COLUMNS) * minOf(per, GraphSampling.MAX_PER_COLUMN) + 2) * 4
                assertTrue(line.count <= most, "$c: ${line.count} > $most")
                assertTrue(line.count <= line.points.size)
            }
        }
    }

    @Test
    fun `a point moving is bounded too`() {
        val x = GraphParser.parse("cos(t)").expr
        val y = GraphParser.parse("sin(t)").expr
        val line = GraphSampling.parametric(x, y, vars, view, 800, 600, 0.0, 2 * PI, 10_000_000)
        assertTrue(line.count <= (GraphSampling.MAX_COLUMNS * GraphSampling.MAX_PER_COLUMN + 2) * 4)
        val small = GraphSampling.polar(GraphParser.parse("1").expr, vars, view, 800, 600, 0.0, 2 * PI, 100)
        assertEquals(200, small.count)
        // A circle of radius 1 at 50 pixels the unit, round the middle.
        assertEquals(450f, small.points[0], 0.01f)
        assertEquals(300f, small.points[1], 0.01f)
    }

    private fun breaks(line: GraphSampling.Line) = (0 until line.count step 2).count { line.points[it].isNaN() }

    @Test
    fun `asymptotes break the line, steep lines do not`() {
        val tan = GraphSampling.function(GraphParser.parse("tan(x)").expr, vars, view, 800, 600, 2)
        assertTrue(breaks(tan) >= 3, "tan: ${breaks(tan)}")
        // Steep, leaving the picture: no break but at the far ends where nothing is drawn.
        val steep = GraphSampling.function(GraphParser.parse("20x").expr, vars, view, 800, 600, 2)
        assertTrue(breaks(steep) <= 2, "20x: ${breaks(steep)}")
        assertEquals(0, breaks(GraphSampling.function(GraphParser.parse("x").expr, vars, view, 800, 600, 2)))
        val root = GraphSampling.function(GraphParser.parse("sqrt(x)").expr, vars, view, 800, 600, 2)
        assertEquals(0, breaks(root))
        assertTrue(root.points[0] >= 399f)
    }

    @Test
    fun `the view moves and zooms about the pointer, within limits`() {
        val v = GraphView(0.0, 0.0, 100.0)
        val p = v.panned(100.0, 0.0)
        assertEquals(-1.0, p.cx, 1e-9)
        val z = v.zoomed(2.0, 700.0, 100.0, 800, 600)
        near(v.xOf(700.0, 800), z.xOf(700.0, 800))
        near(v.yOf(100.0, 600), z.yOf(100.0, 600))
        var far = v
        repeat(1000) { far = far.zoomed(2.0, 0.0, 0.0, 800, 600) }
        assertEquals(GraphView.MAX_SCALE, far.pxPerUnit)
        repeat(1000) { far = far.zoomed(0.5, 0.0, 0.0, 800, 600) }
        assertEquals(GraphView.MIN_SCALE, far.pxPerUnit)
        assertTrue(abs(far.cx) <= GraphView.FARTHEST)
    }

    @Test
    fun `grid lines stand at nice steps and are few`() {
        near(1.0, GraphSampling.step(100.0, 60.0))
        near(2.0, GraphSampling.step(40.0, 60.0))
        near(5.0, GraphSampling.step(15.0, 60.0))
        near(0.1, GraphSampling.step(1000.0, 60.0))
        assertEquals(listOf(-2.0, -1.0, 0.0, 1.0, 2.0), GraphSampling.ticks(-2.5, 2.5, 1.0).toList())
        assertEquals(0, GraphSampling.ticks(0.0, 1e9, 1.0).size)
        assertEquals(0, GraphSampling.ticks(0.0, 1.0, 0.0).size)
        assertEquals("0.5", graphLabel(0.5))
        assertEquals("-2", graphLabel(-2.0))
        assertEquals("1000", graphLabel(1000.0))
        assertFalse(graphLabel(1e7).contains('.') && graphLabel(1e7).length > 8)
    }
}
