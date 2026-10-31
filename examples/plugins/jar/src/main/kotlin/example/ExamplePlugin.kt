package example

import androidx.compose.ui.graphics.Color
import dev.caulis.plugins.PluginContext
import dev.caulis.tiling.Direction
import newm.LauncherDetail
import newm.bar.BarColors
import newm.bar.Glyph
import newm.bar.NewmTheme
import newm.plugins.LauncherResult
import newm.plugins.NewmPlugin
import newm.plugins.NewmPluginApi
import newm.plugins.PluginMenuItem

/**
 * One of everything newm offers. All of it goes when the plugin does. What it throws disables it,
 * with a notice; newm goes on. It runs with your rights: this is a program.
 */
class ExamplePlugin : NewmPlugin {
    override fun enable(context: PluginContext<NewmPluginApi>) {
        val api = context.api

        api.barModule("example", where = "right") {
            text { "${api.layout.workspaces.size} walls" }
            icon = "grid_view"
            onClick { toggleOverview() }
        }

        api.launcherProvider { query ->
            if ("example".startsWith(query.lowercase())) {
                listOf(LauncherResult("Example result", "from a plugin", kind = "example", value = "42") { api.notify("Chosen") })
            } else {
                emptyList()
            }
        }
        api.launcherPanel("example") { result -> LauncherDetail(result.name, "A panel of a plugin", facts = listOf("Value" to result.command)) }

        api.powerMenuItem("Example", Glyph.MOON) { api.notify("From the power menu") }
        api.radialItem("Example") { api.notify("From the ring") }
        api.bind("Super+F7") {
            api.showMenu("Example", listOf(PluginMenuItem("Overview") { toggleOverview() }, PluginMenuItem("Lock") { ensureLocked() }))
        }
        api.keyHelp(listOf("Super+F7"), "A menu of the example plugin")
        api.swipe(5, Direction.UP) { api.notify("Five fingers up") }
        api.wallpaper("example-plain", "vec4 wallpaper(vec2 at) { return vec4(0.05, 0.08, 0.12 + 0.05 * sin(time * speed), 1.0); }")

        val dark = BarColors(
            island = Color(0xD9101020), text = Color(0xFFEEEEF8), dim = Color(0xFFAAAAC0), accent = Color(0xFFB48EFF),
            hover = Color(0x1EEEEEF8), edge = Color(0x42B48EFF), warning = Color(0xFFF0C674), danger = Color(0xFFF2777A),
        )
        api.theme(NewmTheme("example-violet", dark, dark, mapOf("accent" to "#b48eff"), mapOf("accent" to "#b48eff"), emptyMap()))

        api.command("example") { arguments -> "you said: $arguments" }
    }
}
