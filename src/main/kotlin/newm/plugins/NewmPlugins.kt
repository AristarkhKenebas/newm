package newm.plugins

import dev.caulis.lua.LuaPluginFormat
import dev.caulis.wm.Caulis
import newm.DesktopApp
import newm.Layout
import java.nio.file.Path

// How newm sets up plugins, and what its parts ask.

/** newm's version of its plugin API: `api = newm:0.1`. */
const val NEWM_API_MAJOR = 0
const val NEWM_API_MINOR = 1

/** Plugins get newm's API; its Lua plugins get newm's parts too; plugin jars share what newm is built on. */
internal fun setUpPlugins(caulis: Caulis, layout: () -> Layout) {
    caulis.plugins {
        api("newm", NEWM_API_MAJOR, NEWM_API_MINOR) { handle, now -> NewmPluginApi(handle, now, layout()) }
        sharePackages("newm.", "androidx.", "org.jetbrains.skia.", "org.jetbrains.skiko.", "org.jetbrains.compose.", "org.luaj.")
        format(LuaPluginFormat(NewmLuaExtras))
    }
}

/** The modules of the configuration with those of plugins (theirs do not replace the configuration's). */
internal fun withPluginModules(configured: Map<String, Any?>): Map<String, Any?> {
    val added = PluginRegistry.barModules
    if (added.isEmpty()) return configured
    return added.mapValues { it.value.spec } + configured
}

/** What plugins find for [query] (nothing asked when nothing was typed, or with no plugin). */
internal fun pluginLauncherResults(query: String): List<DesktopApp> {
    if (PluginRegistry.launcherProviders.isEmpty() || query.isBlank()) return emptyList()
    return PluginRegistry.launcherProviders.toList().flatMap { it(query) }
}

/** The settings of plugins { }, each back at its default when the configuration no longer says it. */
@Suppress("UNCHECKED_CAST")
internal fun applyPluginSettings(caulis: Caulis, given: Map<String, Any?>?) {
    val usual = dev.caulis.wm.plugins.Plugins()
    val p = given.orEmpty()
    caulis.plugins {
        enabled = p["enabled"] as? Boolean ?: usual.enabled
        directories = (p["directories"] as? List<String>)?.map { Path.of(it.replaceFirst("~", System.getProperty("user.home"))) } ?: usual.directories
        disabled = (p["disabled"] as? List<String>)?.toSet() ?: usual.disabled
        watch = p["watch"] as? Boolean ?: usual.watch
        settleMillis = (p["settle_ms"] as? Number)?.toLong() ?: usual.settleMillis
        failuresBeforeDisable = (p["failures_before_disable"] as? Number)?.toInt() ?: usual.failuresBeforeDisable
        hangReportMillis = (p["hang_report_ms"] as? Number)?.toLong() ?: usual.hangReportMillis
        hangInterruptMillis = (p["hang_interrupt_ms"] as? Number)?.toLong() ?: usual.hangInterruptMillis
        hangQuarantineMillis = (p["hang_quarantine_ms"] as? Number)?.toLong() ?: usual.hangQuarantineMillis
        disableAfterHang = p["disable_after_hang"] as? Boolean ?: usual.disableAfterHang
        leakCheckMillis = (p["leak_check_ms"] as? Number)?.toLong() ?: usual.leakCheckMillis
        maxLeakedGenerations = (p["max_leaked_generations"] as? Number)?.toInt() ?: usual.maxLeakedGenerations
        allowUnsafePermissions = p["allow_unsafe_permissions"] as? Boolean ?: usual.allowUnsafePermissions
        stateFile = (p["state_file"] as? String)?.let { Path.of(it.replaceFirst("~", System.getProperty("user.home"))) }
        settings.clear()
        (p["settings"] as? Map<String, Map<String, Any?>>)?.let { settings.putAll(it) }
        allow.clear()
        (p["allow"] as? Map<String, List<String>>)?.forEach { (id, rights) -> allow[id] = rights.toSet() }
    }
}

private val KNOWN = listOf(
    "enabled", "directories", "disabled", "watch", "settle_ms", "failures_before_disable", "hang_report_ms", "hang_interrupt_ms", "hang_quarantine_ms",
    "disable_after_hang", "leak_check_ms", "max_leaked_generations", "allow_unsafe_permissions", "state_file", "settings", "allow",
)

/** config.json's and config.lua's "plugins": as it is, what is no setting told. */
internal fun pluginSettingsOf(value: Any?, name: String, problems: MutableList<String>): Map<*, *> {
    val map = value as? Map<*, *>
    if (map == null) {
        problems += "$name: plugins: a section is wanted"
        return emptyMap<String, Any?>()
    }
    for (key in map.keys.map { it.toString() }.filter { it !in KNOWN }) problems += "$name: plugins.$key: there is no such setting (there are: ${KNOWN.joinToString()})"
    return map
}
