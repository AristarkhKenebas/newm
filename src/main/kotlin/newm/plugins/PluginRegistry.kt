package newm.plugins

import androidx.compose.runtime.mutableStateMapOf
import newm.DesktopApp
import newm.KeyHelpEntry
import newm.Layout
import newm.LauncherDetailProvider
import newm.bar.Glyph
import newm.bar.NewmTheme

/** One thing a plugin adds to a menu: its words, its picture ([Glyph]; null: none), what it does. */
class PluginMenuItem(val label: String, val icon: Glyph? = null, val action: Layout.() -> Unit)

/** A bar module of a plugin: where it goes, and its settings as `module("name") { }` has them. */
class PluginBarModule(val where: String, val spec: Map<String, Any?>)

/**
 * What plugins added to newm's own parts. Each part asks here where it lists its things, and with no
 * plugin finds empty lists: nothing is allocated and nothing runs. Everything is on the compositor's
 * thread, but the launcher's panels (see [panels]). The bar's map is Compose state: bars follow.
 */
object PluginRegistry {
    /** Bar modules by name. */
    val barModules = mutableStateMapOf<String, PluginBarModule>()

    /** What the launcher finds for a query. */
    val launcherProviders = ArrayList<(String) -> List<DesktopApp>>()

    /** The launcher's preview panels by kind of result; read from its panel's thread. */
    val panels = java.util.concurrent.ConcurrentHashMap<String, LauncherDetailProvider>()

    /** More lines in the keys' help. */
    val keyHelp = ArrayList<KeyHelpEntry>()

    /** More in the bar's power menu. */
    val powerMenu = ArrayList<PluginMenuItem>()

    /** More in the radial menu. */
    val radial = ArrayList<PluginMenuItem>()

    /** Looks by name. */
    val themes = LinkedHashMap<String, NewmTheme>()

    /** Moving wallpapers by name: their GLSL code. */
    val wallpapers = LinkedHashMap<String, String>()
}
