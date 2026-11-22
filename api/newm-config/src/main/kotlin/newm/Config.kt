package newm

import dev.caulis.log.Logger

/**
 * newm's config.py: settings by dotted path ("view.corner_radius"), each read through a
 * [configuredValue] that falls back to its default and follows a reload. Where the user's
 * configuration comes from (config.kts) is [loadConfig]'s caller's business: a nested map of
 * the same names as newm's config.py.
 */
object Config {
    private val log = Logger("config")

    // What the configuration says (nested maps by path part).
    @Volatile
    private var provider: Map<String, Any?> = emptyMap()

    private val lock = Any()

    // Every value asked for, by path: reloads update them.
    private val consumers = LinkedHashMap<String, ConfiguredValue<*>>()

    /** Takes [settings] (nested maps, newm's names; a look's settings already under them, see loadConfig) as the configuration; every value follows. */
    fun take(settings: Map<String, Any?>) {
        val count = synchronized(lock) {
            provider = settings
            for ((path, value) in consumers) value.update(lookup(path))
            consumers.size
        }
        log.info { "Config loaded ($count values in use)" }
    }

    /** Every value in use, its setting and default (newm's print_config). */
    fun printConfig(): String = synchronized(lock) { consumers.values.toList() }.joinToString("\n") { it.toString() }

    fun lookup(path: String): Any? {
        var at: Any? = provider
        for (part in path.split('.')) {
            at = (at as? Map<*, *>)?.get(part) ?: return null
        }
        return at
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> value(path: String, default: T): () -> T = synchronized(lock) {
        (consumers[path] ?: ConfiguredValue(path, lookup(path), default).also { consumers[path] = it }) as () -> T
    }
}

/** One setting: its value, or its default when not set (or set to null). */
class ConfiguredValue<T>(private val name: String, value: Any?, private val default: T) : () -> T {
    @Volatile
    private var current: T = default

    init {
        update(value)
    }

    @Suppress("UNCHECKED_CAST")
    fun update(value: Any?) {
        if (value == null) {
            current = default
            return
        }
        val coerced = coerce(value, default)
        // A value of another kind than the default (a word where a number goes, ...): the default, and a warning.
        if (!fits(coerced, default)) {
            log.warn("$name: ${coerced::class.simpleName} given where ${default!!::class.simpleName} is wanted, the default ($default) is used")
            current = default
            return
        }
        current = coerced as T
    }

    override fun invoke(): T = current

    override fun toString() = "%-60s %-40s %s".format(name, current, if (current != default) "(default: $default)" else "")

    private companion object {
        private val log = Logger("config")

        // Whether [value] is of the default's kind (no default, or a function: anything goes).
        fun fits(value: Any, default: Any?): Boolean = when (default) {
            is Number -> value is Number
            is String -> value is String
            is Boolean -> value is Boolean
            is List<*> -> value is List<*>
            is Map<*, *> -> value is Map<*, *>
            else -> true
        }

        // Numbers as the default has them (Python mixes 1 and 1.0 freely).
        fun coerce(value: Any, default: Any?): Any = when {
            value is Number && default is Double -> value.toDouble()
            value is Number && default is Float -> value.toFloat()
            value is Number && default is Int -> value.toInt()
            value is Number && default is Long -> value.toLong()
            // A list of numbers as the default's numbers are ([1, 5, 15] for [1.0, 5.0, 15.0]).
            value is List<*> && default is List<*> && default.firstOrNull() is Number ->
                value.map { item -> if (item is Number) coerce(item, default.first()) else item }
            else -> value
        }
    }
}

/** newm's configured_value. */
fun <T> configuredValue(path: String, default: T): () -> T = Config.value(path, default)
