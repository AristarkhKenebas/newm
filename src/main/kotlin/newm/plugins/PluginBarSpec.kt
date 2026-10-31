package newm.plugins

import dev.caulis.plugins.PluginGuard
import newm.BarModule
import newm.Layout

/** A bar module's settings, with everything in them that runs guarded. */
internal object PluginBarSpec {
    @Suppress("UNCHECKED_CAST")
    fun guarded(name: String, guard: PluginGuard, configure: BarModule.() -> Unit): Map<String, Any?> {
        val values = LinkedHashMap<String, Any?>()
        BarModule(values).configure()
        val where = "the bar module $name"
        val guarded = LinkedHashMap<String, Any?>()
        for ((key, value) in values) {
            guarded[key] = when (value) {
                is Function0<*> -> text(where, guard, value)
                is Function1<*, *> -> click(where, guard, value as (Layout) -> Unit)
                is Function2<*, *, *> -> wheel(where, guard, value as (Layout, Int) -> Unit)
                else -> value
            }
        }
        return guarded
    }

    private fun text(where: String, guard: PluginGuard, f: Function0<*>): () -> Any? = { guard.call(where, null) { f() } }
    private fun click(where: String, guard: PluginGuard, f: (Layout) -> Unit): (Layout) -> Unit = { l -> guard.call(where, Unit) { f(l) } }
    private fun wheel(where: String, guard: PluginGuard, f: (Layout, Int) -> Unit): (Layout, Int) -> Unit = { l, n -> guard.call(where, Unit) { f(l, n) } }
}
