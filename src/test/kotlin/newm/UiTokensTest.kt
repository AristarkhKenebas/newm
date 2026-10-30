package newm

import newm.bar.NewmThemes
import newm.ui.kit.UiTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The design tokens: ui { } changes them everywhere, mistakes keep the look's. */
class UiTokensTest {
    @Test
    fun `the corner scale changes every radius, the look's tokens stay under it`() {
        val t = UiTokens.JADEFIRE.with(mapOf("corner_scale" to 2.0))
        assertEquals(UiTokens.JADEFIRE.radiusMd * 2, t.radiusMd)
        assertEquals(UiTokens.JADEFIRE.radiusXl * 2, t.radiusXl)
        assertEquals(UiTokens.JADEFIRE.bodySize, t.bodySize)
    }

    @Test
    fun `a mistake is told and changes nothing`() {
        val problems = ArrayList<String>()
        val t = UiTokens.DEFAULT.with(mapOf("radius_md" to "big", "fill" to 7), problems::add)
        assertEquals(UiTokens.DEFAULT, t)
        assertEquals(2, problems.size)
    }

    @Test
    fun `Jadefire has its own tokens, the classic look the usual ones`() {
        assertEquals(UiTokens.JADEFIRE, NewmThemes.JADEFIRE.ui)
        assertTrue(UiTokens.JADEFIRE.marker && !UiTokens.DEFAULT.marker)
    }

    @Test
    fun `the launcher's panels, graphs and the task manager take corners and type sizes from the tokens`() {
        val fixed = Regex("""RoundedCornerShape\(\d|\b\d+(\.\d+)?\.sp\b""")
        for (name in listOf("LauncherDetailPanel", "LauncherGraphs", "TaskManager")) {
            val code = java.io.File("src/main/kotlin/newm/$name.kt").readText()
            assertEquals(emptyList(), fixed.findAll(code).map { it.value }.toList(), "$name.kt")
            assertTrue("ui()" in code, "$name.kt uses the tokens")
        }
    }
}
