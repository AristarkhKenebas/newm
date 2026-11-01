package newm

// Layout's part: frames held on for long, and what `debug` says of the layout.

import dev.caulis.log.Logger

private val log = Logger("layout")

// Frames held on for long (an enter without its exit somewhere): every monitor is drawn
// every refresh then. Said once, with who holds them.
internal fun Layout.watchHeldFrames() {
    if (constantDamage <= 0) {
        if (framesHeldTold) log.info { "Frames are no longer held on" }
        framesHeldSince = null
        framesHeldTold = false
        return
    }
    val since = framesHeldSince ?: now().also { framesHeldSince = it }
    if (!framesHeldTold && now() - since > FRAMES_HELD_WARN_SECONDS) {
        framesHeldTold = true
        val who = listOfNotNull(
            overlay?.let { "overlay ${it::class.simpleName}" },
            "queue".takeIf { queue.ticking },
            "${frameActions.size} frame actions".takeIf { frameActions.isNotEmpty() },
            views.values.filter { it.holdsFrames }.takeIf { it.isNotEmpty() }?.joinToString(prefix = "views ") { it.handle.toString() },
        )
        log.warn("Frames held on for over $FRAMES_HELD_WARN_SECONDS s (count $constantDamage): ${who.joinToString().ifEmpty { "nobody known" }}")
    }
}

fun Layout.debugStr(): String = buildString {
    append("$this\n  $state\n\n")
    for (w in workspaces) append("$w\n      ${state.workspaceState(w)}\n")
    for ((i, v) in views) {
        val found = state.findViewOrNull(v)
        append("%2d: %s on workspace %d\n      %s\n".format(i, v, found?.third ?: -1, found?.first))
        // The size it was asked for and the one it drew (they differ: it is fitted or shrunk).
        append("      asked ${requestedSize[v.window]?.let { "${it.first}x${it.second}" } ?: "-"}, drawn ${Up(v.window, false).size.let { "${it.first}x${it.second}" }}\n")
    }
}
