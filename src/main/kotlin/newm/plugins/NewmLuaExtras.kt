package newm.plugins

import dev.caulis.lua.LuaCallback
import dev.caulis.lua.LuaPluginExtras
import dev.caulis.lua.LuaPluginTable
import dev.caulis.tiling.Direction
import dev.caulis.wm.plugins.PluginApi
import newm.DesktopApp
import newm.LauncherDetail

/**
 * newm's parts for Lua plugins: plugin.bar_module, launcher_provider, launcher_panel, power_item,
 * menu, radial_item, key_help, wallpaper, swipe. Each returns a handle (`handle.remove()`).
 */
internal object NewmLuaExtras : LuaPluginExtras {
    override fun add(table: LuaPluginTable, api: PluginApi) {
        val newm = api as? NewmPluginApi ?: return
        table.function("bar_module") { args ->
            val spec = args.getOrNull(1) as? Map<*, *> ?: throw IllegalArgumentException("plugin.bar_module(name, { text = function, icon, where, on_click })")
            table.handle(
                newm.barModule(args[0] as String, spec["where"] as? String ?: "right") {
                    (spec["text"] as? LuaCallback)?.let { fn -> text { fn(emptyList())?.toString().orEmpty() } }
                    (spec["text"] as? String)?.let { fixed -> text { fixed } }
                    (spec["every_seconds"] as? Number)?.let { everySeconds = it }
                    (spec["icon"] as? String)?.let { icon = it }
                    (spec["on_click"] as? LuaCallback)?.let { fn -> onClick { fn(emptyList()) } }
                    (spec["on_right"] as? LuaCallback)?.let { fn -> onRight { fn(emptyList()) } }
                    (spec["on_middle"] as? LuaCallback)?.let { fn -> onMiddle { fn(emptyList()) } }
                    (spec["on_scroll"] as? LuaCallback)?.let { fn -> onScroll { n -> fn(listOf(n)) } }
                },
            )
        }
        table.function("launcher_provider") { args ->
            val find = args[0] as LuaCallback
            table.handle(
                newm.launcherProvider { query ->
                    (find(listOf(query)) as? List<*>).orEmpty().filterIsInstance<Map<*, *>>().map { r ->
                        val run = r["run"] as? LuaCallback
                        LauncherResult(
                            r["title"]?.toString().orEmpty(), r["comment"]?.toString().orEmpty(), r["icon"]?.toString().orEmpty(),
                            r["kind"]?.toString() ?: "plugin", r["value"]?.toString().orEmpty(),
                        ) { run?.invoke(emptyList()) }
                    }
                },
            )
        }
        table.function("launcher_panel") { args ->
            val make = args[1] as LuaCallback
            table.handle(
                newm.launcherPanel(args[0] as String) { result: DesktopApp ->
                    // (Panels are asked on another thread; a Lua state is the compositor's thread's.)
                    val answer = java.util.concurrent.CompletableFuture<Any?>()
                    newm.post { answer.complete(runCatching { make(listOf(mapOf("title" to result.name, "value" to result.command))) }.onFailure { dev.caulis.log.Logger("plugins").warn("A Lua plugin's preview panel failed: $it") }.getOrNull()) }
                    (answer.get(PANEL_WAIT_SECONDS, java.util.concurrent.TimeUnit.SECONDS) as? Map<*, *>)?.let(::panelOf)
                },
            )
        }
        table.function("power_item") { args ->
            val run = args[1] as LuaCallback
            table.handle(newm.powerMenuItem(args[0] as String) { run(emptyList()) })
        }
        table.function("radial_item") { args ->
            val run = args[1] as LuaCallback
            table.handle(newm.radialItem(args[0] as String) { run(emptyList()) })
        }
        table.function("menu") { args ->
            val items = (args[1] as List<*>).filterIsInstance<Map<*, *>>().map { item ->
                val run = item["run"] as? LuaCallback
                PluginMenuItem(item["label"]?.toString().orEmpty()) { run?.invoke(emptyList()) }
            }
            table.handle(newm.showMenu(args[0] as String, items))
        }
        table.function("key_help") { args ->
            val keys = when (val k = args[0]) {
                is List<*> -> k.map { it.toString() }
                else -> listOf(k.toString())
            }
            table.handle(newm.keyHelp(keys, args[1] as String))
        }
        table.function("wallpaper") { args -> table.handle(newm.wallpaper(args[0] as String, args[1] as String)) }
        table.function("swipe") { args ->
            val direction = Direction.valueOf((args[1] as String).uppercase())
            val run = args[2] as LuaCallback
            table.handle(newm.swipe((args[0] as Number).toInt(), direction) { run(emptyList()) })
        }
    }

    private const val PANEL_WAIT_SECONDS = 2L

    // { title, subtitle, facts = { name = "value" }, actions = { { name, comment, run } } }
    private fun panelOf(made: Map<*, *>): LauncherDetail = LauncherDetail(
        made["title"]?.toString().orEmpty(),
        made["subtitle"]?.toString().orEmpty(),
        facts = (made["facts"] as? Map<*, *>).orEmpty().map { (k, v) -> k.toString() to v.toString() },
        actions = (made["actions"] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>().map { a ->
            val run = a["run"] as? LuaCallback
            newm.LauncherDetailAction(a["name"]?.toString().orEmpty(), a["comment"]?.toString().orEmpty()) { run?.invoke(emptyList()) }
        },
    )
}
