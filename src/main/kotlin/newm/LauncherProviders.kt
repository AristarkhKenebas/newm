package newm

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import dev.caulis.log.Logger

private val log = Logger("launcher")

/** What a provider is asked: what was typed (its prefix taken off) and the desktop; [cancelled]: a slow one stops when this says so. */
class LauncherAsk internal constructor(val text: String, val wm: Shell, val cancelled: () -> Boolean = { false })

/**
 * Something the launcher finds things in: gives results for what was typed. A result is a
 * [DesktopApp] with its own `kind` (the provider's name, as a rule), `name`, `comment` and `run`.
 * Fast ones are asked on the compositor's thread at each key, so they keep nothing but what they
 * need; a slow one (`slow = true`) on a thread of its own, a moment after the typing stops.
 */
fun interface LauncherProvider {
    fun results(ask: LauncherAsk): List<DesktopApp>
}

/** A plain list of what the launcher searches besides programs: newm's own and those of plugins. */
object LauncherProviders {
    /**
     * One provider: its [name] (for launcher { searchOff }), the [heading] its results stand under,
     * its [prefix] (a function: settings can change it; empty or null: asked at every search,
     * else only after that prefix, and then alone), [detail] (what Right shows on its results).
     */
    class Registered internal constructor(
        val name: String, val heading: String, val prefix: () -> String?, val slow: Boolean,
        val detail: ((DesktopApp) -> LauncherDetail?)?, val released: (() -> Unit)?, val provider: LauncherProvider,
    )

    private val all = LinkedHashMap<String, Registered>()

    /** Adds a provider (a name used again replaces it); what comes back takes it away again. [released]: the launcher closed, let go of what was read. */
    @Synchronized
    fun register(
        name: String, heading: String = name, prefix: () -> String? = { null }, slow: Boolean = false,
        detail: ((DesktopApp) -> LauncherDetail?)? = null, released: (() -> Unit)? = null, provider: LauncherProvider,
    ): AutoCloseable {
        val r = Registered(name, heading, prefix, slow, detail, released, provider)
        all[name] = r
        log.info { "Launcher: provider $name added" }
        return AutoCloseable { synchronized(this) { if (all[name] === r) all.remove(name) } }
    }

    @Synchronized
    internal fun list(): List<Registered> = all.values.toList()

    /** The heading of a result of [kind], when a provider of that name has one. */
    internal fun headingOf(kind: String): String? = synchronized(this) { all[kind]?.heading }

    /** The panel maker of results of [kind]. */
    internal fun detailOf(kind: String): ((DesktopApp) -> LauncherDetail?)? = synchronized(this) { all[kind]?.detail }

    /** The launcher has closed: what providers read goes. */
    internal fun release() = list().forEach { p -> p.released?.let { r -> runCatching(r).onFailure { log.warn("Launcher: provider ${p.name}: $it") } } }

    /**
     * Who answers [query] among [providers] (names in [off] left out): the one whose prefix it
     * starts with, with the prefix taken off; else all without a prefix.
     */
    internal fun chosen(providers: List<Registered>, query: String, off: Set<String>): List<Pair<Registered, String>> {
        val on = providers.filter { it.name !in off }
        val q = query.trim()
        on.firstOrNull { p -> p.prefix().let { !it.isNullOrEmpty() && q.startsWith(it) } }?.let { p ->
            return listOf(p to q.removePrefix(p.prefix().orEmpty()).trim())
        }
        return on.filter { it.prefix().isNullOrEmpty() }.map { it to q }
    }

    /** What [p] says, a failure told in the log and costing nothing else. */
    internal fun ask(p: Registered, ask: LauncherAsk): List<DesktopApp> =
        runCatching { p.provider.results(ask) }.onFailure { log.warn("Launcher: provider ${p.name} failed: $it") }.getOrDefault(emptyList())
}

/**
 * What the slow providers found for [query] (asked on a thread of their own a moment after the
 * typing stops; a key typed meanwhile stops them). Empty while nothing typed: costs nothing then.
 */
@androidx.compose.runtime.Composable
internal fun rememberSlowResults(wm: Shell, query: String, sources: Set<String>): List<DesktopApp> {
    var found by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(emptyList<DesktopApp>()) }
    androidx.compose.runtime.LaunchedEffect(query) {
        LauncherBuiltins.ensure()
        val asked = if (query.isBlank()) emptyList() else LauncherProviders.chosen(LauncherProviders.list(), query, providersOff(sources)).filter { it.first.slow }
        if (asked.isEmpty()) {
            if (found.isNotEmpty()) found = emptyList()
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(confSlowAfter())
        val job = kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]
        val results = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            asked.flatMap { (p, text) -> LauncherProviders.ask(p, LauncherAsk(text, wm, cancelled = { job?.isActive != true })) }
        }
        found = results
    }
    return found
}

private val confSlowAfter = configuredValue("panels.launcher.slow_after_ms", 150L)

/** With nothing typed: what the search can do, in a few words. */
@androidx.compose.runtime.Composable
internal fun LauncherHints(sources: Set<String>, colors: newm.bar.BarColors, text: androidx.compose.ui.text.TextStyle) {
    val off = providersOff(sources)
    val hints = buildList {
        if ("calculator" in sources) add("2+2")
        if ("units" !in off) add("10 km to mi")
        if ("emoji" !in off) add(confEmojiPrefix() + newm.bar.tr("emoji"))
        if ("find" !in off) add(confFindPrefix() + newm.bar.tr("files by name"))
        if ("settings" !in off) add(confSettingsPrefix() + newm.bar.tr("settings"))
        if ("command" in sources && confCommandPrefix().isNotEmpty()) add(confCommandPrefix() + " " + newm.bar.tr("run a command"))
    }
    if (hints.isEmpty()) return
    androidx.compose.foundation.text.BasicText(
        hints.joinToString("   ·   "), style = text.copy(color = colors.dim, fontSize = newm.ui.kit.ui().caption), maxLines = 1,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        modifier = androidx.compose.ui.Modifier.padding(start = 10.dp, top = 6.dp),
    )
}
