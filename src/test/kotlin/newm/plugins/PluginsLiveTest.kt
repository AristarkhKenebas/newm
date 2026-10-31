@file:OptIn(dev.caulis.log.InternalCaulisApi::class)

package newm.plugins

import dev.caulis.plugins.PluginManifest
import newm.DesktopApp
import newm.T
import newm.withNewm
import java.lang.ref.WeakReference
import java.nio.file.Files
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** newm's plugins in a running newm: each part fills in, and empties when the plugin goes. */
class PluginsLiveTest {
    private fun jar(folder: Path, id: String, main: String) {
        val root = Path.of(java.io.File(testplugins.newm.EveryPart::class.java.protectionDomain.codeSource.location.toURI()).path)
        val temporary = Files.createTempFile(folder, ".writing", ".part")
        JarOutputStream(Files.newOutputStream(temporary)).use { out ->
            out.putNextEntry(JarEntry(PluginManifest.FILE_NAME))
            out.write("id=$id\nversion=1.0\napi=newm:0.1\nmain=$main\n".toByteArray())
            out.closeEntry()
            Files.walk(root.resolve("testplugins/newm")).use { all ->
                all.filter { it.toString().endsWith(".class") }.forEach { path ->
                    out.putNextEntry(JarEntry(root.relativize(path).toString()))
                    out.write(Files.readAllBytes(path))
                    out.closeEntry()
                }
            }
        }
        Files.move(temporary, folder.resolve("$id.jar"), java.nio.file.StandardCopyOption.ATOMIC_MOVE)
    }

    private fun settings(folder: Path) = mapOf("panels" to mapOf("top_bar" to mapOf("native" to mapOf("enabled" to true))), "plugins" to mapOf("directories" to listOf(folder.toString()), "settle_ms" to 20, "leak_check_ms" to 0, "state_file" to "$folder.state"))

    private fun T.waitForState(id: String, state: String) = eventually {
        assertTrue(Regex("(?m)^$id\\s.*\\b$state\\b").containsMatchIn(onLoop { layout.command("plugin", "list") }.orEmpty()), onLoop { layout.command("plugin", "list") }.orEmpty())
    }

    private fun registryIsEmpty() = PluginRegistry.barModules.isEmpty() && PluginRegistry.launcherProviders.isEmpty() && PluginRegistry.panels.isEmpty() &&
        PluginRegistry.keyHelp.isEmpty() && PluginRegistry.powerMenu.isEmpty() && PluginRegistry.radial.isEmpty() && PluginRegistry.themes.isEmpty() && PluginRegistry.wallpapers.isEmpty()

    @Test
    fun `a jar plugin fills every part, and they empty when it goes`() {
        val folder = Files.createTempDirectory("newm-plugins")
        jar(folder, "every-part", "testplugins.newm.EveryPart")
        try {
            withNewm(settings(folder)) { t ->
                t.waitForState("every-part", "enabled")
                t.onLoop {
                    assertTrue("every-part" in t.layout.barsNow().first().modules)
                    assertTrue("every-part" in t.layout.barsNow().first().right)
                    assertEquals(listOf("Jar result"), pluginLauncherResults("jar").map(DesktopApp::name))
                    assertTrue(t.layout.keyHelpEntries().any { it.what == "Jar help" })
                    assertEquals("said hi", t.layout.command("every-part", "hi"))
                    assertTrue(newm.LauncherDetails.available("jar-kind"))
                    assertEquals(1, PluginRegistry.radial.size)
                    assertEquals(1, PluginRegistry.powerMenu.size)
                }
                t.eventually { assertEquals("from a jar", t.onLoop { t.layout.barModel.moduleTexts["every-part"] }) }
                t.onLoop { t.layout.command("plugin", "disable every-part") }
                t.onLoop {
                    assertTrue(registryIsEmpty())
                    assertFalse("every-part" in t.layout.barsNow().first().right)
                    assertEquals("Unknown command every-part", t.layout.command("every-part", "hi"))
                }
            }
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    @Test
    fun `a Lua plugin reaches newm's parts`() {
        val folder = Files.createTempDirectory("newm-plugins")
        Files.writeString(
            folder.resolve("every-lua.lua"),
            """
            -- api: newm:0.1
            plugin.bar_module("lua-module", { text = function() return "from lua" end, icon = "schedule", on_click = function() end })
            plugin.launcher_provider(function(q) return { { title = "Lua: " .. q, kind = "lua-kind" } } end)
            plugin.launcher_panel("lua-kind", function(r) return { title = r.title, facts = { a = "b" } } end)
            plugin.power_item("Lua power", function() end)
            plugin.radial_item("Lua radial", function() end)
            plugin.key_help("Super+F6", "Lua help")
            plugin.swipe(5, "up", function() end)
            plugin.wallpaper("lua-wall", "vec4 wallpaper(vec2 at) { return vec4(0.0, 0.0, 0.0, 1.0); }")
            """.trimIndent(),
        )
        try {
            withNewm(settings(folder)) { t ->
                t.waitForState("every-lua", "enabled")
                t.onLoop {
                    assertEquals(listOf("Lua: x"), pluginLauncherResults("x").map(DesktopApp::name))
                    assertTrue(t.layout.keyHelpEntries().any { it.what == "Lua help" })
                }
                t.eventually { assertEquals("from lua", t.onLoop { t.layout.barModel.moduleTexts["lua-module"] }) }
                t.onLoop { t.layout.command("plugin", "disable every-lua") }
                t.onLoop { assertTrue(registryIsEmpty()) }
            }
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    @Test
    fun `a bar text that throws disables the plugin, the bar goes on`() {
        val folder = Files.createTempDirectory("newm-plugins")
        jar(folder, "broken-bar", "testplugins.newm.BrokenBar")
        try {
            withNewm(settings(folder)) { t ->
                t.waitForState("broken-bar", "failed")
                t.onLoop { assertTrue(registryIsEmpty()) }
                t.onLoop { assertTrue(t.caulis.desktop.notices.any { "bar text broke" in it.text }) }
                t.open("still-working")
            }
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    @Test
    fun `the Lua examples all start`() {
        val folder = Files.createTempDirectory("newm-plugins")
        val examples = Path.of("examples/plugins/lua")
        val names = Files.list(examples).use { all -> all.map { it.fileName.toString() }.toList() }
        for (name in names) Files.copy(examples.resolve(name), folder.resolve(name))
        try {
            withNewm(settings(folder)) { t ->
                t.eventually {
                    val list = t.onLoop { t.layout.command("plugin", "list") }.orEmpty()
                    assertEquals(names.size, Regex("(?m)\\benabled\\b").findAll(list).count(), list)
                }
                t.onLoop { assertTrue(PluginRegistry.powerMenu.isNotEmpty() && PluginRegistry.wallpapers.isNotEmpty() && PluginRegistry.radial.isNotEmpty()) }
                t.eventually { assertTrue(t.onLoop { t.layout.barModel.moduleTexts["bar-clock"] }.orEmpty().contains(":")) }
            }
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    @Test
    fun `not while the screen is locked`() {
        val folder = Files.createTempDirectory("newm-plugins")
        try {
            withNewm(settings(folder)) { t ->
                t.onLoop { t.layout.ensureLocked() }
                t.eventually { assertEquals("The screen is locked", t.onLoop { t.layout.command("plugin", "list") }) }
            }
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    @Test
    fun `loading and unloading again and again leaves no class loader behind`() {
        val folder = Files.createTempDirectory("newm-plugins")
        jar(folder, "every-part", "testplugins.newm.EveryPart")
        try {
            withNewm(settings(folder)) { t ->
                t.waitForState("every-part", "enabled")
                val manager = { dev.caulis.wm.plugins.PluginProbe.classLoader(t.caulis, "every-part") }
                val loaders = ArrayList<WeakReference<ClassLoader>>()
                repeat(8) {
                    t.eventually { assertEquals("from a jar", t.onLoop { t.layout.barModel.moduleTexts["every-part"] }) }
                    t.onLoop { loaders += WeakReference(manager()!!) }
                    t.onLoop { t.layout.barModel.moduleTexts.remove("every-part"); t.layout.command("plugin", "disable every-part") }
                    Thread.sleep(50)
                    t.onLoop { t.layout.command("plugin", "enable every-part") }
                }
                t.onLoop { t.layout.barModel.moduleTexts.remove("every-part"); t.layout.command("plugin", "disable every-part") }
                var left = -1
                for (attempt in 1..40) {
                    System.gc()
                    left = loaders.count { it.get() != null }
                    if (left == 0) break
                    t.onLoop { t.layout.damage() }
                    Thread.sleep(150)
                }
                assertEquals(0, left, "class loaders still in memory")
            }
        } finally {
            folder.toFile().deleteRecursively()
        }
    }
}
