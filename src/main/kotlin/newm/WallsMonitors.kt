package newm

// Walls' part: monitors coming and going.

import dev.caulis.log.Logger

private val log = Logger("walls")

/**
 * The monitors changed: [before] were the walls shown, [wm.workspaces] the new ones (their
 * handles matched where a monitor stayed). A wall that lost its monitor lies hidden on another,
 * remembering it (walls { onMonitorGone = "merge" }: its windows join the first monitor's); a
 * wall whose monitor came back shows there again. Nothing is on its way any more.
 */
internal fun Walls.monitorsChanged(before: List<Workspace>) {
    slides.clear()
    val keep = confOnMonitorGone() != "merge"
    val now = wm.workspaces
    val first = now.firstOrNull { it.outputs.any { o -> o != null } } ?: return
    if (keep) for (wall in before) {
        if (now.any { it.handle == wall.handle }) continue
        if (isEmpty(wall) && wall.wallNumber !in confKeep()) continue
        hidden[wall.handle] = wall
        log.info { "Wall ${wall.wallNumber}: its monitor ${wall.home} is gone, hidden on ${first.home ?: first.outputs.firstOrNull()?.name}" }
    }
    // Each monitor: a number of its own; one coming back shows its wall.
    for (w in now) {
        w.home = w.home ?: monitorOf(w)?.name
        if (w.wallNumber == 0) w.wallNumber = -1
    }
    for (w in now) {
        if (w.wallNumber > 0) continue
        val back = hidden.values.firstOrNull { it.home != null && it.home == monitorOf(w)?.name && now.none { n -> n.handle == it.handle } }
        if (back != null) {
            log.info { "Monitor ${back.home} is back: wall ${back.wallNumber} shows there again" }
            hidden.remove(back.handle)
            w.handle = back.handle
            w.wallNumber = back.wallNumber
            w.focusViewHint = back.focusViewHint
        } else {
            w.wallNumber = 0
            w.wallNumber = freeNumberBesides(now)
        }
    }
    // The hidden ones on the monitors there are now, at their sizes.
    for (wall in hidden.values) {
        val on = now.firstOrNull { monitorOf(it)?.name == wall.home } ?: first
        wall.takeGeometry(on.geometry())
    }
    version++
}

private fun Walls.freeNumberBesides(walls: List<Workspace>): Int {
    val used = (walls + hidden.values).map { it.wallNumber }.toSet()
    var n = 1
    while (n in used) n++
    return n
}
