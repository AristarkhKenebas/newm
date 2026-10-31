package testplugins.newm

import dev.caulis.plugins.PluginContext
import dev.caulis.tiling.Direction
import newm.LauncherDetail
import newm.plugins.LauncherResult
import newm.plugins.NewmPlugin
import newm.plugins.NewmPluginApi
import newm.plugins.PluginMenuItem

/** Uses every part newm offers. */
class EveryPart : NewmPlugin {
    override fun enable(context: PluginContext<NewmPluginApi>) {
        val api = context.api
        api.barModule("every-part") { text { "from a jar" }; onClick { } }
        api.launcherProvider { query -> if (query == "jar") listOf(LauncherResult("Jar result", kind = "jar-kind") { }) else emptyList() }
        api.launcherPanel("jar-kind") { r -> LauncherDetail(r.name) }
        api.powerMenuItem("Jar power") { }
        api.radialItem("Jar radial") { }
        api.keyHelp(listOf("Super+F7"), "Jar help")
        api.swipe(5, Direction.UP) { }
        api.wallpaper("jar-wall", "vec4 wallpaper(vec2 at) { return vec4(0.0, 0.0, 0.0, 1.0); }")
        api.command("every-part") { "said $it" }
        api.bind("Super+F7") { api.showMenu("Jar menu", listOf(PluginMenuItem("One") { })) }
    }
}

/** Throws from the bar's text. */
class BrokenBar : NewmPlugin {
    override fun enable(context: PluginContext<NewmPluginApi>) {
        context.api.barModule("broken-bar") { text { error("bar text broke") } }
    }
}
