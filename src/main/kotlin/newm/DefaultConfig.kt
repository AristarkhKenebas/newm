package newm

import dev.caulis.log.Logger

private val log = Logger("config")

/**
 * What newm does without a configuration of its own and without its shipped config.kts (a
 * build without the templates, or one that failed to compile): newm's own lock screen,
 * launcher, bar, volume and brightness slider (no wob, pactl or newm-panel-basic needed) and
 * the keys of the starting config.kts, each with its words for the keys' help.
 */
fun defaultConfig(layout: Layout): Map<String, Any?> {
    log.warn("No configuration and no shipped config.kts: newm's built-in defaults")
    val keys: List<Triple<String, String, Layout.() -> Unit>> = listOf(
        Triple("L-Return", "Open a terminal") { caulis.launch(defaultTerminal()) },
        Triple("L-t", "Open a terminal") { caulis.launch(defaultTerminal()) },
        Triple("L-d", "Find and start a program") { enterLauncherOverlay() },

        Triple("L-h", "Window to the left") { move(-1, 0) },
        Triple("L-j", "Window below") { move(0, 1) },
        Triple("L-k", "Window above") { move(0, -1) },
        Triple("L-l", "Window to the right") { move(1, 0) },
        Triple("L-Left", "Window to the left") { move(-1, 0) },
        Triple("L-Down", "Window below") { move(0, 1) },
        Triple("L-Up", "Window above") { move(0, -1) },
        Triple("L-Right", "Window to the right") { move(1, 0) },
        Triple("L-Tab", "Back to the window before, wherever it is") { focusHistory.step() },
        Triple("A-Tab", "Back to the window before, wherever it is") { focusHistory.step() },
        Triple("L-S-Tab", "Previous window") { cycleViews(-1) },

        Triple("L-", "All windows (tap Super alone)") { toggleOverview() },
        Triple("L-u", "Zoom out") { basicScale(1) },
        Triple("L-n", "Zoom in") { basicScale(-1) },
        Triple("L-minus", "Zoom out (see more)") { basicScale(1) },
        Triple("L-equal", "Zoom in (see fewer)") { basicScale(-1) },
        Triple("L-s", "Next layout of the screen") { nextScreenLayout() },
        Triple("L-z", "The window on its whole screen, and back") { toggleMaximize() },

        Triple("L-S-h", "Move the window left") { moveFocusedView(-1, 0) },
        Triple("L-S-j", "Move the window down") { moveFocusedView(0, 1) },
        Triple("L-S-k", "Move the window up") { moveFocusedView(0, -1) },
        Triple("L-S-l", "Move the window right") { moveFocusedView(1, 0) },
        Triple("L-S-Left", "Move the window left") { moveFocusedView(-1, 0) },
        Triple("L-S-Down", "Move the window down") { moveFocusedView(0, 1) },
        Triple("L-S-Up", "Move the window up") { moveFocusedView(0, -1) },
        Triple("L-S-Right", "Move the window right") { moveFocusedView(1, 0) },

        Triple("L-space", "Next keyboard layout") { caulis.switchKeyboardLayout(caulis.keyboardLayoutNow + 1) },
        Triple("L-C-Return", "Make the window the screen's master") { promoteToMaster() },
        Triple("L-Next", "Next screen") { focusScreen(1) },
        Triple("L-Prior", "Previous screen") { focusScreen(-1) },
        Triple("L-S-Next", "Move the window onto the next screen") { moveFocusedViewToScreen(1) },
        Triple("L-S-Prior", "Move the window onto the previous screen") { moveFocusedViewToScreen(-1) },

        Triple("L-A-Left", "Monitor to the left") { focusMonitor(-1, 0) },
        Triple("L-A-Right", "Monitor to the right") { focusMonitor(1, 0) },
        Triple("L-A-Up", "Monitor above") { focusMonitor(0, -1) },
        Triple("L-A-Down", "Monitor below") { focusMonitor(0, 1) },
        *(1..10).flatMap { n ->
            val digit = n % 10
            listOf<Triple<String, String, Layout.() -> Unit>>(
                Triple("L-$digit", "Wall number $n") { walls.digit(n) },
                Triple("L-S-$digit", "Window onto wall number $n") { walls.windowToDigit(n) },
                Triple("L-C-$digit", "Window onto wall number $n, staying here") { walls.windowTo(n, follow = false) },
                Triple("L-A-$digit", "Wall number $n onto this monitor") { walls.pullHere(n) },
            )
        }.toTypedArray(),

        Triple("L-bracketleft", "Previous wall") { walls.step(-1) },
        Triple("L-bracketright", "Next wall") { walls.step(1) },
        Triple("L-S-bracketleft", "The window onto the wall above") { walls.windowStep(-1) },
        Triple("L-S-bracketright", "The window onto the wall below") { walls.windowStep(1) },

        Triple("L-S-C-Left", "Window onto the monitor to the left") { moveFocusedViewToMonitor(-1, 0) },
        Triple("L-S-C-Right", "Window onto the monitor to the right") { moveFocusedViewToMonitor(1, 0) },
        Triple("L-S-C-Up", "Window onto the monitor above") { moveFocusedViewToMonitor(0, -1) },
        Triple("L-S-C-Down", "Window onto the monitor below") { moveFocusedViewToMonitor(0, 1) },

        Triple("L-C-h", "Window narrower") { resizeFocusedView(-1, 0) },
        Triple("L-C-l", "Window wider") { resizeFocusedView(1, 0) },
        Triple("L-C-k", "Window shorter") { resizeFocusedView(0, -1) },
        Triple("L-C-j", "Window taller") { resizeFocusedView(0, 1) },
        Triple("L-C-Left", "Window narrower") { resizeFocusedView(-1, 0) },
        Triple("L-C-Right", "Window wider") { resizeFocusedView(1, 0) },
        Triple("L-C-Up", "Window shorter") { resizeFocusedView(0, -1) },
        Triple("L-C-Down", "Window taller") { resizeFocusedView(0, 1) },

        Triple("L-C-equal", "The screen's windows in even shares") { evenWindows() },

        Triple("L-q", "Close the window") { closeFocusedView() },
        Triple("A-F4", "Close the window") { closeFocusedView() },
        Triple("L-f", "Fullscreen, and back") { toggleFullscreen() },
        Triple("L-v", "Clipboard history") { toggleClipboard() },
        Triple("L-S-v", "Float, and back") { toggleFocusedViewFloating() },

        Triple("L-slash", "These keys") { toggleKeyHelp() },
        Triple("L-p", "Lock the screen") { ensureLocked(dim = true) },
        Triple("L-C", "Reload this configuration") { updateConfig() },
        Triple("L-S-Escape", "Log out") { terminate() },

        // newm's own slider shows the volume and the brightness (Caulis' actions).
        Triple("XF86MonBrightnessUp", "Brighter") { caulis.run("brightness +5") },
        Triple("XF86MonBrightnessDown", "Darker") { caulis.run("brightness -5") },
        Triple("XF86AudioRaiseVolume", "Louder") { caulis.run("volume +5") },
        Triple("XF86AudioLowerVolume", "Quieter") { caulis.run("volume -5") },
        Triple("XF86AudioMute", "Sound off, and on") { caulis.run("volume mute") },
        Triple("XF86AudioMicMute", "Microphone off, and on") { caulis.run("mic-mute") },

        Triple("Print", "Screenshot: choose") { screenshot() },
        Triple("L-S-s", "Screenshot: choose a part") { screenshot() },
    )
    val keyBindings: (Layout) -> List<Pair<String, () -> Unit>> = { l -> keys.map { (combo, _, action) -> combo to { l.action() } } }

    return mapOf(
        "background" to mapOf("path" to "resource:wallpaper.jpg", "anim" to true),
        "key_bindings" to keyBindings,
        "key_help" to keys.map { (combo, words, _) -> combo to words },
        // (Each key's named action, where its words are one's: its group in the keys' help.)
        "key_actions" to keys.mapNotNull { (combo, words, _) -> KeyActions.ALL.firstOrNull { it.description == words }?.let { combo to it.name } }.toMap(),
        // newm's own lock screen and launcher (no panels.lock.cmd / panels.launcher.cmd), and its bar.
        "panels" to mapOf("top_bar" to mapOf("native" to mapOf("enabled" to true))),
    )
}
