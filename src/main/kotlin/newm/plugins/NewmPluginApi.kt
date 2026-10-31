package newm.plugins

import dev.caulis.plugins.Plugin
import dev.caulis.plugins.PluginHandle
import dev.caulis.tiling.Direction
import dev.caulis.wm.Caulis
import dev.caulis.wm.plugins.PluginApi
import newm.BarModule
import newm.DesktopApp
import newm.KeyHelpEntry
import newm.KeyHelpGroup
import newm.Layout
import newm.LauncherDetail
import newm.LauncherDetailProvider
import newm.bar.Glyph
import newm.bar.NewmTheme

/** A jar plugin of newm: `api = newm:0.1` in its manifest. */
interface NewmPlugin : Plugin<NewmPluginApi>

/** One thing a plugin's launcher provider found. */
class LauncherResult @JvmOverloads constructor(
    val title: String,
    val comment: String = "",
    /** A picture: an icon of the theme, or a file. */
    val icon: String = "",
    /**
     * Its kind: the heading it stands under, and which panel it has ([NewmPluginApi.launcherPanel]). A
     * name of your own.
     */
    val kind: String = "plugin",
    /** What identifies it to you (the panel gets it back as [DesktopApp.command]). */
    val value: String = "",
    val action: Layout.() -> Unit,
)

/**
 * What a jar plugin of newm gets: everything of Caulis ([PluginApi]) and newm's own parts. All of it
 * is taken away when the plugin is disabled, and all of its code is guarded. [layout] is the whole of
 * newm, as config.kts has it.
 */
class NewmPluginApi(handle: PluginHandle, caulis: () -> Caulis, val layout: Layout) : PluginApi(handle, caulis) {

    private fun <K, V> into(map: MutableMap<K, V>, key: K, value: V, what: String): AutoCloseable {
        require(key !in map) { "$what \"$key\" is taken" }
        map[key] = value
        return scope.tracked(AutoCloseable { map.remove(key) }, what)
    }

    private fun <T> into(list: MutableList<T>, item: T, what: String): AutoCloseable {
        list += item
        return scope.tracked(AutoCloseable { list.remove(item) }, what)
    }

    /**
     * A module in the bars: its text (asked every few seconds), icon and clicks, as `module("name") { }`
     * of config.kts. [where] is "left", "center" or "right" (the configuration can also name it there).
     * For something else than a chip: [addWidget], with caulis-compose.
     */
    @JvmOverloads
    fun barModule(name: String, where: String = "right", configure: BarModule.() -> Unit): AutoCloseable {
        require(where in setOf("left", "center", "right")) { "a bar module goes left, center or right, not $where" }
        val spec = PluginBarSpec.guarded(name, guard, configure)
        return into(PluginRegistry.barModules, name, PluginBarModule(where, spec), "bar module")
    }

    /** More results in the launcher: [find] gets what was typed, on each key: keep it quick. */
    fun launcherProvider(find: (query: String) -> List<LauncherResult>): AutoCloseable {
        val provider: (String) -> List<DesktopApp> = { query ->
            guard.call("the launcher's provider", emptyList()) {
                find(query).map { r ->
                    DesktopApp(
                        r.title, r.comment, r.value, "", r.icon, "plugin:${handle.manifest.id}:${r.kind}:${r.title}",
                        run = { l -> guard.call("a launcher result", Unit) { r.action(l) } }, kind = r.kind,
                    )
                }
            }
        }
        return into(PluginRegistry.launcherProviders, provider, "launcher provider")
    }

    /** The preview panel of the launcher's results of [kind]. Asked away from the compositor's thread, so it may read files. Null: no panel for this one. */
    fun launcherPanel(kind: String, panel: (DesktopApp) -> LauncherDetail?): AutoCloseable =
        into(PluginRegistry.panels, kind, LauncherDetailProvider { r -> guard.call("the launcher's panel", null) { panel(r) } }, "launcher panel")

    private fun item(label: String, icon: Glyph?, action: Layout.() -> Unit) =
        PluginMenuItem(label, icon) { guard.call("the menu item $label", Unit) { action() } }

    /** A line in the bar's power menu. */
    @JvmOverloads
    fun powerMenuItem(label: String, icon: Glyph? = null, action: Layout.() -> Unit): AutoCloseable =
        into(PluginRegistry.powerMenu, item(label, icon, action), "menu item")

    /** Shows a menu of your own at the pointer now; a press outside or Escape closes it. Close the result to take it away. */
    fun showMenu(title: String, items: List<PluginMenuItem>): AutoCloseable {
        val guarded = items.map { item(it.label, it.icon, it.action) }
        return scope.tracked(PluginMenu.show(layout, title, guarded), "menu")
    }

    /** A sector of the radial menu. */
    @JvmOverloads
    fun radialItem(label: String, icon: Glyph? = null, action: Layout.() -> Unit): AutoCloseable =
        into(PluginRegistry.radial, item(label, icon, action), "radial item")

    /** A line in the keys' help (Super+/). */
    fun keyHelp(keys: List<String>, what: String): AutoCloseable =
        into(PluginRegistry.keyHelp, KeyHelpEntry(KeyHelpGroup.PLUGINS, keys, what), "key help")

    /** A look, `theme = "name"` and `newm cmd colors name`. Named by the configuration: it is taken on at once. */
    fun theme(theme: NewmTheme): AutoCloseable {
        val closing = into(PluginRegistry.themes, theme.name, theme, "theme")
        if (newm.Config.lookup("theme") == theme.name) {
            post { layout.updateConfig() }
            // (Being in use when it goes: newm's look again, not one nobody can name any more.)
            scope.onClose { if (newm.Config.lookup("theme") == theme.name) post2 { layout.updateConfig() } }
        }
        return closing
    }

    /**
     * A moving wallpaper: GLSL with `vec4 wallpaper(vec2 at)`, as Caulis's wallpaper shaders. `background { shader = "name" }`
     * names it. Named by the configuration: it is shown at once; when the plugin goes, the configuration's other picture.
     */
    fun wallpaper(name: String, glsl: String): AutoCloseable {
        val closing = into(PluginRegistry.wallpapers, name, glsl, "wallpaper")
        val inUse = { newm.ShaderWallpapers.configured() == name }
        if (inUse()) post { layout.updateConfig() }
        scope.onClose { if (inUse()) post2 { layout.updateConfig() } }
        return closing
    }

    // (From the scope's end: this plugin's guard is off by then, and the wallpaper's going is not its code.)
    private fun post2(action: () -> Unit) = caulis.post { action() }

    /** A swipe on the touchpad with [fingers] in [direction] (once, at the end of it). */
    fun swipe(fingers: Int, direction: Direction, action: () -> Unit): AutoCloseable =
        PluginGestures.swipe(this, fingers, direction, action)
}
