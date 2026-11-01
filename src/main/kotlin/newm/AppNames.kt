package newm

import androidx.compose.runtime.mutableStateMapOf
import dev.caulis.log.Logger

private val log = Logger("dock")

/**
 * A program's name and command by its app id, from the .desktop files: for the Dock and the
 * bar's module "app". The files are read once, on a thread of their own, the first time anyone
 * asks, and again for a program not known yet (at most once a minute); of them only the names
 * and commands are kept.
 */
internal object AppNames {
    private class Known(val name: String, val command: String)

    private var known: Map<String, Known> = emptyMap()
    private var readAt = 0L
    private var reading = false
    private val waiting = ArrayList<() -> Unit>()

    // The names found, as Compose sees them: what shows them is drawn anew when one comes.
    private val names = mutableStateMapOf<String, String>()

    private fun read(wm: Shell, then: () -> Unit) {
        waiting += then
        if (reading) return
        reading = true
        readAt = System.currentTimeMillis()
        Thread({
            val found = HashMap<String, Known>()
            for (app in DesktopApp.installed()) {
                if (app.kind != "app") continue
                val k = Known(app.name, app.command)
                found[app.id.lowercase()] = k
                found.putIfAbsent(app.id.lowercase().substringAfterLast('.'), k)
            }
            wm.caulis.post {
                known = found
                reading = false
                val all = waiting.toList()
                waiting.clear()
                all.forEach { it() }
            }
        }, "newm-app-names").apply { isDaemon = true }.start()
    }

    private fun lookUp(appId: String): Known? = appId.lowercase().let { known[it] ?: known[it.substringAfterLast('.')] }

    /** Finds the name of [appId], if it is not known yet. */
    fun ask(appId: String, wm: Shell) {
        if (appId.isEmpty() || appId in names) return
        val k = lookUp(appId)
        if (k != null) {
            names[appId] = k.name
            return
        }
        if (reading || System.currentTimeMillis() - readAt > REREAD_MILLIS) read(wm) {
            lookUp(appId)?.let { names[appId] = it.name } ?: log.trace { "No .desktop file says the name of $appId" }
        }
    }

    /** Its name, or (not found) its app id made presentable: "org.gnome.Nautilus" is "Nautilus". */
    fun nameOf(appId: String): String = names[appId] ?: appId.substringAfterLast('.').replaceFirstChar { it.uppercase() }

    /** What starts [appId]: [written], else what its .desktop file says, else its name as a command. */
    fun commandOf(written: String?, appId: String, wm: Shell, run: (String) -> Unit) {
        if (!written.isNullOrBlank()) return run(written)
        lookUp(appId)?.let { return run(it.command) }
        read(wm) { run(lookUp(appId)?.command ?: appId) }
    }

    private const val REREAD_MILLIS = 60_000L
}
