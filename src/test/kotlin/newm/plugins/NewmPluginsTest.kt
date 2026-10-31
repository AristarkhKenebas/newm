package newm.plugins

import dev.caulis.tiling.Direction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** newm's parts asking what plugins added, without a compositor. */
class NewmPluginsTest {
    @Test
    fun `settings of plugins go back to their defaults when taken out`() {
        val caulis = dev.caulis.wm.Caulis()
        applyPluginSettings(caulis, mapOf("disabled" to listOf("a"), "hang_report_ms" to 5, "settings" to mapOf("a" to mapOf("k" to "v")), "allow" to mapOf("a" to listOf("exec"))))
        assertEquals(setOf("a"), caulis.plugins.disabled)
        assertEquals(5, caulis.plugins.hangReportMillis)
        assertEquals("v", caulis.plugins.settings["a"]?.get("k"))
        assertEquals(setOf("exec"), caulis.plugins.allow["a"])
        applyPluginSettings(caulis, null)
        assertEquals(emptySet(), caulis.plugins.disabled)
        assertEquals(2000, caulis.plugins.hangReportMillis)
        assertTrue(caulis.plugins.settings.isEmpty() && caulis.plugins.allow.isEmpty())
    }

    @Test
    fun `a setting that is not one is told`() {
        val problems = ArrayList<String>()
        pluginSettingsOf(mapOf("disbled" to listOf("a")), "config.json", problems)
        assertTrue(problems.single().contains("plugins.disbled"), "$problems")
    }

    @Test
    fun `with no plugin nothing is asked and what the configuration has is the same map`() {
        val configured = mapOf("a" to 1)
        assertTrue(withPluginModules(configured) === configured)
        assertTrue(pluginLauncherResults("anything").isEmpty())
    }

    @Test
    fun `a swipe is told apart by its way`() {
        assertEquals(Direction.UP, PluginGestures.directionOf(3.0, -100.0))
        assertEquals(Direction.RIGHT, PluginGestures.directionOf(100.0, 10.0))
        assertNull(PluginGestures.directionOf(3.0, 4.0))
        assertFalse(PluginGestures.directionOf(-100.0, 0.0) == Direction.RIGHT)
    }
}
