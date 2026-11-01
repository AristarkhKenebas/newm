package newm

import kotlin.test.Test
import kotlin.test.assertTrue

/** Every ready configuration has the arrows: going, moving, resizing, and across monitors. */
class TemplateKeysTest {
    private val templates = listOf("config.kts", "orrery/config.kts", "bare/config.kts", "calm/config.kts", "classic/config.kts", "light/config.kts", "showcase/config.kts", "glacier/config.kts", "dawn/config.kts", "drift/config.kts", "plain/config.kts", "ribbon/config.kts", "harbor/config.kts", "monk/config.kts", "voyage/config.kts", "vista/config.kts", "carnival/config.kts")

    private fun text(name: String) = TemplateKeysTest::class.java.getResourceAsStream("/newm/templates/$name")!!.use { String(it.readAllBytes()) }

    // A bind of [keys] to [action] in [text], not a line turned off with //.
    private fun has(text: String, keys: String, action: String) =
        Regex("""(?m)^\s*bind\("${Regex.escape(keys)}",\s+"$action"\)""").containsMatchIn(text)

    @Test
    fun `each has every arrow set`() {
        val sets = listOf(
            "Super+" to mapOf("Left" to "focus-left", "Down" to "focus-down", "Up" to "focus-up", "Right" to "focus-right"),
            "Super+Shift+" to mapOf("Left" to "move-window-left", "Down" to "move-window-down", "Up" to "move-window-up", "Right" to "move-window-right"),
            "Super+Ctrl+" to mapOf("Left" to "window-narrower", "Right" to "window-wider", "Up" to "window-shorter", "Down" to "window-taller"),
            "Super+Alt+" to mapOf("Left" to "focus-monitor-left", "Right" to "focus-monitor-right", "Up" to "focus-monitor-up", "Down" to "focus-monitor-down"),
            "Super+Shift+Ctrl+" to mapOf("Left" to "window-to-monitor-left", "Right" to "window-to-monitor-right", "Up" to "window-to-monitor-up", "Down" to "window-to-monitor-down"),
        )
        for (template in templates) {
            val source = text(template)
            for ((prefix, keys) in sets) for ((key, action) in keys) {
                assertTrue(has(source, prefix + key, action), "$template: $prefix$key should be $action")
            }
        }
    }

    @Test
    fun `each has the digits - walls, and the keys that were on them moved`() {
        for (template in templates) {
            val source = text(template)
            for (line in listOf("for (n in 1..10) {", """bind("Super+${'$'}digit",""", """bind("Super+Shift+${'$'}digit",""", """bind("Super+Alt+${'$'}digit",""")) {
                assertTrue(source.lines().any { !it.trim().startsWith("//") && line in it }, "$template: $line")
            }
            assertTrue(Regex("""(?m)^\s*bind\("Super\+0"""").find(source) == null, "$template: Super+0 is wall 10 now")
            assertTrue(has(source, "Super+Shift+F", "fit-window") || "fit-window" !in source, "$template: fit-window on Super+Shift+F")
        }
    }

    @Test
    fun `each has the letters to resize with too`() {
        val letters = mapOf("H" to "window-narrower", "L" to "window-wider", "K" to "window-shorter", "J" to "window-taller")
        for (template in templates) {
            val source = text(template)
            for ((key, action) in letters) assertTrue(has(source, "Super+Ctrl+$key", action), "$template: Super+Ctrl+$key should be $action")
        }
    }

    @Test
    fun `each has the new keys - back, whole, layout and the free Super+Space`() {
        val wanted = listOf(
            "Super+Tab" to "recent-window", "Alt+Tab" to "recent-window", "Super+Shift+Tab" to "previous-window",
            "Super+Z" to "maximize-window", "Super+S" to "next-layout", "Super+Space" to "next-keyboard-layout", "Alt+F4" to "close-window",
            "Super+Ctrl+Equal" to "even-windows", "Super+BracketLeft" to "previous-wall", "Super+BracketRight" to "next-wall",
            "Super+Shift+BracketLeft" to "column-to-wall-up", "Super+Shift+BracketRight" to "column-to-wall-down",
        )
        for (template in templates) {
            val source = text(template)
            for ((keys, action) in wanted) assertTrue(has(source, keys, action), "$template: $keys should be $action")
            assertTrue(Regex("""(?m)^\s*bind\("Super\+T",\s+"launch", terminal""").containsMatchIn(source), "$template: Super+T opens a terminal")
            assertTrue("""bind("Super+Ctrl+${'$'}digit",  "window-to-wall-silent"""".let { it in source }, "$template: Super+Ctrl+digit sends the window, you stay")
            assertTrue(Regex("""(?m)^\s*bind\("Super\+Shift\+Space"""").find(source) == null, "$template: Super+Shift+Space stays free")
        }
    }

    @Test
    fun `no key is bound twice in one template`() {
        for (template in templates) {
            val keys = Regex("""(?m)^\s*bind\("([^"]+)"""").findAll(text(template)).map { it.groupValues[1] }.toList()
            assertTrue(keys.size == keys.toSet().size, "$template: ${keys.groupBy { it }.filter { it.value.size > 1 }.keys}")
        }
    }

    @Test
    fun `the built-in keys are the template's`() {
        val config = Config.let { defaultConfig(Layout(dev.caulis.wm.Caulis().apply { useConfigFile = false })) }
        @Suppress("UNCHECKED_CAST")
        val help = (config["key_help"] as List<Pair<String, String>>).map { it.first }.toSet()
        for (combo in listOf("L-Tab", "A-Tab", "L-z", "L-s", "L-space", "A-F4", "L-C-equal", "L-bracketleft", "L-t", "L-C-1")) assertTrue(combo in help, combo)
    }
}
