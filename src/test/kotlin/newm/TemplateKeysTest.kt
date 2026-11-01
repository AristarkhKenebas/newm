package newm

import kotlin.test.Test
import kotlin.test.assertTrue

/** Every ready configuration has the arrows: going, moving, resizing, and across monitors. */
class TemplateKeysTest {
    private val templates = listOf("config.kts", "bare/config.kts", "calm/config.kts", "classic/config.kts", "light/config.kts", "showcase/config.kts", "glacier/config.kts", "dawn/config.kts", "drift/config.kts", "plain/config.kts", "ribbon/config.kts", "harbor/config.kts")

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
}
