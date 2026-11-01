package newm

// Settings the layout's tests share.

// (Tests of a placement before "compact" became the default: they keep checking that one.)
internal val RIGHT_OF_FOCUSED = mapOf("windows" to mapOf("new_placement" to "right-of-focused"))

internal fun screens(vararg extra: Pair<String, Any?>, windows: Map<String, Any?> = emptyMap()): Map<String, Any?> =
        mapOf("screens" to mapOf("enabled" to true, "overflow" to "right", "windows_per_screen" to 2, "layout" to "columns", *extra), "windows" to windows) // (one line of screens here; the grid: ScreensGridTest)

internal fun bar(): Map<String, Any?> = mapOf("panels" to mapOf("top_bar" to mapOf("native" to mapOf("enabled" to true))))
