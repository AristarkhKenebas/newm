package newm

import newm.bar.tr

// The keys' help, without a screen: how it finds, how its rows and groups go, how big it may be.

/** The title of the group [this] line stands under: one of newm's, or the section a plugin or the configuration named. */
internal val KeyHelpEntry.sectionTitle: String get() = section ?: group.title

/** One row of the help's list: a group's title, or a line ([index]: its place among the lines, which the keys go through). */
internal sealed interface KeyHelpRow {
    data class Title(val section: String) : KeyHelpRow
    data class Line(val entry: KeyHelpEntry, val index: Int) : KeyHelpRow
}

/** A group in the help's side list: its [title], how many lines ([count]), its first line and row; [inside]: keys of a menu, not of the desktop. */
internal data class KeyHelpSectionInfo(val title: String, val count: Int, val firstLine: Int, val firstRow: Int, val inside: Boolean)

/** The rows of [entries]: each group's title before its lines (a group stays together, in the order the lines come). */
internal fun keyHelpRows(entries: List<KeyHelpEntry>): List<KeyHelpRow> {
    val rows = ArrayList<KeyHelpRow>(entries.size + 16)
    var at = 0
    for ((title, lines) in entries.groupBy { it.sectionTitle }) {
        rows += KeyHelpRow.Title(title)
        for (line in lines) rows += KeyHelpRow.Line(line, at++)
    }
    return rows
}

/** The groups among [rows], for the side list. */
internal fun keyHelpSections(rows: List<KeyHelpRow>): List<KeyHelpSectionInfo> {
    val out = ArrayList<KeyHelpSectionInfo>()
    rows.forEachIndexed { i, row ->
        if (row !is KeyHelpRow.Title) return@forEachIndexed
        val lines = rows.subList(i + 1, rows.size).takeWhile { it is KeyHelpRow.Line }.filterIsInstance<KeyHelpRow.Line>()
        val first = lines.firstOrNull() ?: return@forEachIndexed
        out += KeyHelpSectionInfo(row.section, lines.size, first.index, i, first.entry.group.inside && first.entry.section == null)
    }
    return out
}

/** The first line of the group after ([by] 1) or before ([by] -1) the one line [selected] is in; round and round. */
internal fun keyHelpNextSection(sections: List<KeyHelpSectionInfo>, selected: Int, by: Int): Int {
    if (sections.isEmpty()) return 0
    val at = sections.indexOfLast { it.firstLine <= selected }.coerceAtLeast(0)
    return sections[Math.floorMod(at + by, sections.size)].firstLine
}

/**
 * How well [query] finds [entry] (smaller: better), or null: not at all. Each word must be in its
 * keys, its words (English or the user's) or its group's title, as typed or on the other
 * keyboard layout, a letter wrong in a long word. A key named exactly comes first.
 */
internal fun keyHelpRank(entry: KeyHelpEntry, query: String): Int? {
    val words = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    var total = 0
    for (word in words) total += keyHelpWordRank(entry, word) ?: return null
    return total
}

private fun keyHelpWordRank(entry: KeyHelpEntry, word: String): Int? {
    var best: Int? = null
    fun better(rank: Int) { if (best.let { it == null || rank < it }) best = rank }
    val typed = word.lowercase()
    for (v in LauncherSearch.variants(word)) {
        // The other layout's guess a little after what was typed as it is.
        val far = if (v == typed) 0 else LauncherSearch.LAYOUT_PENALTY
        for (key in entry.keys) for (shown in listOf(key, keyHelpKeyText(key))) {
            val k = shown.lowercase()
            when {
                k == v -> better(far)
                k.split('+', ' ').any { it == v } -> better(2 + far)
                k.startsWith(v) -> better(4 + far)
                v.length > 1 && v in k -> better(30 + far)
            }
        }
    }
    val what = tr(entry.what)
    val title = entry.sectionTitle
    // (A letter wrong only in a word of five or more: "move" is no "more".)
    LauncherSearch.score(what, entry.what + " " + tr(title) + " " + title, "", word, if (word.length >= 5) 1 else 0)?.let { s ->
        // (One letter: only where a word starts; else nearly every line has it.)
        if (word.length > 1 || s <= 15) better(10 + s)
    }
    return best
}

/** Whether [query] finds [entry]. */
internal fun keyHelpMatches(entry: KeyHelpEntry, query: String): Boolean = keyHelpRank(entry, query) != null

/** What [query] finds of [entries]: the best group first and the best line first in it; nothing typed: all as they are. */
internal fun keyHelpSearch(entries: List<KeyHelpEntry>, query: String): List<KeyHelpEntry> {
    if (query.isBlank()) return entries
    val ranked = entries.mapNotNull { e -> keyHelpRank(e, query)?.let { e to it } }
    return ranked.groupBy { it.first.sectionTitle }.values
        .sortedBy { lines -> lines.minOf { it.second } }
        .flatMap { lines -> lines.sortedBy { it.second }.map { it.first } }
}

/** The help's size in a monitor's [areaW] x [areaH] (desktop units): as [wantW] x [wantH], but [margin] from its edges, less on a tiny screen. */
internal fun keyHelpSize(areaW: Int, areaH: Int, wantW: Int, wantH: Int, margin: Int): Pair<Int, Int> {
    fun fit(area: Int, want: Int): Int {
        val room = (area - 2 * margin.coerceAtLeast(0)).coerceAtLeast(area * 9 / 10)
        return want.coerceAtLeast(120).coerceAtMost(room).coerceAtLeast(1)
    }
    return fit(areaW, wantW) to fit(areaH, wantH)
}

/** How the help lays itself out in [width] x [height] dp: the groups beside the list, a line's keys under its words, the line of hints at the bottom. */
internal data class KeyHelpShape(val sideList: Boolean, val stacked: Boolean, val hints: Boolean)

internal fun keyHelpShape(width: Int, height: Int, sideListFrom: Int, stackBelow: Int): KeyHelpShape {
    val side = width >= sideListFrom
    return KeyHelpShape(side, width - (if (side) KEY_HELP_SIDE_WIDTH else 0) < stackBelow, height >= 360)
}

/** The side list's width, dp. */
internal const val KEY_HELP_SIDE_WIDTH = 196

/** What a key pressed with [modifiers] (Mod's bits) is in newm's notation ("L-S-h"), or null for a modifier alone. */
internal fun keyHelpComboOf(keysym: String, modifiers: Int): String? {
    if (keysym.isEmpty() || keysym.substringBefore('_') in setOf("Shift", "Control", "Alt", "Super", "Meta", "Hyper", "ISO", "Logo", "Caps", "Num")) return null
    val mods = buildString {
        if (modifiers and Mod.LOGO != 0) append("L-")
        if (modifiers and Mod.CTRL != 0) append("C-")
        if (modifiers and Mod.ALT != 0) append("A-")
        if (modifiers and Mod.SHIFT != 0) append("S-")
    }
    return mods + if (keysym.length == 1) keysym.lowercase() else keysym
}

/** A combination's words as its cap says them, shorter: the arrows as arrows, "Esc", "Enter". The words themselves stay for searching. */
internal fun keyHelpCapText(key: String): String {
    val text = keyHelpKeyText(key)
    if (text != key) return text
    return key.split('+').joinToString("+") { CAP_WORDS[it] ?: it }
}

private val CAP_WORDS = mapOf("Left" to "←", "Right" to "→", "Up" to "↑", "Down" to "↓", "Escape" to "Esc", "Return" to "Enter", "Prior" to "PgUp", "Next" to "PgDn", "PageUp" to "PgUp", "PageDown" to "PgDn")
