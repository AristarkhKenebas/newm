package newm

/**
 * newm's actions by name, for a key in one line: `bind("Super+Backspace", "close-window")`,
 * `bind("Super+Return", "launch", "foot")` — and the same names in config.json and config.lua
 * (`"Super+Backspace": "close-window"`, `"Super+Return": "launch foot"`). Each with its words
 * for the keys' help (Logo+/). Names not here are newm's layout methods ("move -1 0") and
 * Caulis's actions ("volume +5") as before.
 */
object KeyActions {

    /** One action: its [name], what it takes ([args], in words), what it does ([description]) and how. */
    class Action(val name: String, val args: String, val description: String, val run: Layout.(List<String>) -> Unit)

    private fun int(args: List<String>, i: Int, default: Int): Int = args.getOrNull(i)?.toIntOrNull() ?: default

    // "-10%", "+10%", "0.1": a part of the room.
    private fun percent(args: List<String>): Double = args.firstOrNull()?.trim()?.let { t -> if (t.endsWith("%")) t.dropLast(1).toDoubleOrNull()?.div(100) else t.toDoubleOrNull() } ?: 0.0

    /** Every action, in the order the guide lists them. */
    val ALL: List<Action> = listOf(
        Action("close-window", "", "Close the window") { closeFocusedView() },
        Action("terminal", "", "Open a terminal") { launch(defaultTerminal()) },
        Action("launch", "command", "Start a program") { a -> if (a.isNotEmpty()) launch(a.joinToString(" ")) },
        Action("launcher", "", "Find and start a program") { enterLauncherOverlay() },
        Action("focus-left", "", "Window to the left") { move(-1, 0) },
        Action("focus-right", "", "Window to the right") { move(1, 0) },
        Action("focus-up", "", "Window above") { move(0, -1) },
        Action("focus-down", "", "Window below") { move(0, 1) },
        Action("next-window", "", "Next window") { cycleViews(1) },
        Action("previous-window", "", "Previous window") { cycleViews(-1) },
        Action("recent-window", "", "Back to the window before, wherever it is") { focusHistory.step() },
        Action("go-to-window", "number", "Window number n") { a -> gotoView(int(a, 0, 1) - 1) },
        Action("next-in-stack", "", "Next window of a stack") { moveInStack(1) },
        Action("overview", "", "All windows") { toggleOverview() },
        Action("zoom-out", "", "Zoom out (see more)") { basicScale(1) },
        Action("zoom-in", "", "Zoom in (see fewer)") { basicScale(-1) },
        Action("fit-window", "", "Fit the window to the screen") { fitFocusedView() },
        Action("maximize-window", "", "The window on its whole screen, and back") { toggleMaximize() },
        Action("side-by-side", "", "Two windows side by side, and back") { sideBySide() },
        Action("move-window-left", "", "Move the window left") { moveFocusedView(-1, 0) },
        Action("move-window-right", "", "Move the window right") { moveFocusedView(1, 0) },
        Action("move-window-up", "", "Move the window up") { moveFocusedView(0, -1) },
        Action("move-window-down", "", "Move the window down") { moveFocusedView(0, 1) },
        Action("next-screen", "", "Next screen") { focusScreen(1) },
        Action("previous-screen", "", "Previous screen") { focusScreen(-1) },
        Action("window-to-next-screen", "", "Move the window onto the next screen") { moveFocusedViewToScreen(1) },
        Action("window-to-previous-screen", "", "Move the window onto the previous screen") { moveFocusedViewToScreen(-1) },
        Action("swap-on-screen", "", "Swap the window with the next one on its screen") { swapOnScreen(1) },
        Action("promote-to-master", "", "Make the window the screen's master") { promoteToMaster() },
        Action("next-layout", "[name]", "Next layout of the screen") { a -> nextScreenLayout(a.firstOrNull()) },
        Action("window-narrower", "", "Window narrower") { resizeFocusedView(-1, 0) },
        Action("window-wider", "", "Window wider") { resizeFocusedView(1, 0) },
        Action("window-shorter", "", "Window shorter") { resizeFocusedView(0, -1) },
        Action("window-taller", "", "Window taller") { resizeFocusedView(0, 1) },
        Action("even-windows", "", "The screen's windows in even shares") { evenWindows() },
        Action("fullscreen", "", "Fullscreen, and back") { toggleFullscreen() },
        Action("float", "", "Float, and back") { toggleFocusedViewFloating() },
        Action("swallow", "", "Hide the focused terminal behind the program started from it") { swallowFocusedView() },
        Action("next-monitor", "", "Next monitor") { moveWorkspace(1) },
        Action("previous-monitor", "", "Previous monitor") { moveWorkspace(-1) },
        Action("window-to-next-monitor", "", "Window onto the next monitor") { changeFocusedViewWorkspace(1) },
        Action("window-to-previous-monitor", "", "Window onto the previous monitor") { changeFocusedViewWorkspace(-1) },
        Action("focus-monitor-left", "", "Monitor to the left") { focusMonitor(-1, 0) },
        Action("focus-monitor-right", "", "Monitor to the right") { focusMonitor(1, 0) },
        Action("focus-monitor-up", "", "Monitor above") { focusMonitor(0, -1) },
        Action("focus-monitor-down", "", "Monitor below") { focusMonitor(0, 1) },
        Action("window-to-monitor-left", "", "Window onto the monitor to the left") { moveFocusedViewToMonitor(-1, 0) },
        Action("window-to-monitor-right", "", "Window onto the monitor to the right") { moveFocusedViewToMonitor(1, 0) },
        Action("window-to-monitor-up", "", "Window onto the monitor above") { moveFocusedViewToMonitor(0, -1) },
        Action("window-to-monitor-down", "", "Window onto the monitor below") { moveFocusedViewToMonitor(0, 1) },
        Action("go-to-digit", "number", "Wall number n (or screen, as walls { digits } says)") { a -> walls.digit(int(a, 0, 1)) },
        Action("window-to-digit", "number", "Window onto wall number n (or screen, as walls { digits } says)") { a -> walls.windowToDigit(int(a, 0, 1)) },
        Action("go-to-wall", "number", "Wall number n") { a -> walls.goTo(int(a, 0, 1)) },
        Action("window-to-wall", "number", "Window onto wall number n, the wall along") { a -> walls.windowTo(int(a, 0, 1), follow = true) },
        Action("window-to-wall-silent", "number", "Window onto wall number n, staying here") { a -> walls.windowTo(int(a, 0, 1), follow = false) },
        Action("wall-here", "number", "Wall number n onto this monitor") { a -> walls.pullHere(int(a, 0, 1)) },
        Action("next-wall", "", "Next wall") { walls.step(1) },
        Action("previous-wall", "", "Previous wall") { walls.step(-1) },
        Action("go-to-screen", "number", "Screen number n of this wall") { a -> walls.goToScreen(int(a, 0, 1)) },
        Action("window-to-screen", "number", "Window onto screen number n of this wall") { a -> walls.windowToScreen(int(a, 0, 1)) },
        Action("focus-column-left", "", "Column to the left") { focusColumn(-1) },
        Action("focus-column-right", "", "Column to the right") { focusColumn(1) },
        Action("focus-column-first", "", "First column") { focusEdgeColumn(false) },
        Action("focus-column-last", "", "Last column") { focusEdgeColumn(true) },
        Action("focus-window-up", "", "Window above in the column") { focusInColumn(-1) },
        Action("focus-window-down", "", "Window below in the column") { focusInColumn(1) },
        Action("move-column-left", "", "Move the column left") { moveColumn(-1) },
        Action("move-column-right", "", "Move the column right") { moveColumn(1) },
        Action("move-column-to-first", "", "Move the column to the start") { moveColumnToEdge(false) },
        Action("move-column-to-last", "", "Move the column to the end") { moveColumnToEdge(true) },
        Action("move-window-in-column-up", "", "Move the window up in its column") { moveWindowInColumn(-1) },
        Action("move-window-in-column-down", "", "Move the window down in its column") { moveWindowInColumn(1) },
        Action("consume-into-column", "", "The next column's window into this column") { consumeIntoColumn() },
        Action("expel-from-column", "", "The column's last window into a column of its own") { expelFromColumn() },
        Action("consume-or-expel-left", "", "The window into the column to the left, or out of its column") { consumeOrExpel(-1) },
        Action("consume-or-expel-right", "", "The window into the column to the right, or out of its column") { consumeOrExpel(1) },
        Action("next-column-width", "", "Next width of the column") { nextColumnWidth(1) },
        Action("previous-column-width", "", "Previous width of the column") { nextColumnWidth(-1) },
        Action("next-window-height", "", "Next height of the window") { nextWindowHeight() },
        Action("reset-window-height", "", "The window's usual height") { resetWindowHeight() },
        Action("column-width", "-10%", "Change the column's width") { a -> changeColumnWidth(percent(a)) },
        Action("window-height", "-10%", "Change the window's height") { a -> changeWindowHeight(percent(a)) },
        Action("maximize-column", "", "The column on the whole width, and back") { maximizeColumn() },
        Action("expand-column", "", "The column takes the free room") { expandColumn() },
        Action("center-column", "", "The column in the middle") { centerColumn() },
        Action("center-visible-columns", "", "The columns in view in the middle") { centerVisibleColumns() },
        Action("column-to-wall-down", "", "The window onto the wall below") { walls.windowStep(1) },
        Action("column-to-wall-up", "", "The window onto the wall above") { walls.windowStep(-1) },
        Action("move-wall-down", "", "This wall further down") { walls.moveInStack(1) },
        Action("move-wall-up", "", "This wall further up") { walls.moveInStack(-1) },
        Action("special-workspace", "[name]", "Special workspace, and back") { a -> toggleSpecialWorkspace(a.firstOrNull() ?: "special") },
        Action("to-special-workspace", "[name]", "Window into the special workspace") { a -> moveToSpecialWorkspace(a.firstOrNull() ?: "special") },
        Action("from-special-workspace", "", "Window back onto the wall") { moveOutOfSpecialWorkspace() },
        Action("clipboard", "", "Clipboard history") { toggleClipboard() },
        Action("screenshot", "", "Screenshot: choose") { screenshot() },
        Action("screenshot-screen", "", "Screenshot of the screen") { screenshotScreen() },
        Action("screenshot-window", "", "Screenshot of the window") { screenshotWindow() },
        Action("next-keyboard-layout", "", "Next keyboard layout") { caulis.switchKeyboardLayout(caulis.keyboardLayoutNow + 1) },
        Action("key-help", "", "These keys") { toggleKeyHelp() },
        Action("radial-menu", "", "The radial menu, at the pointer") { mouse.radialMenu().toggle(mouse.pressing) },
        Action("lock", "", "Lock the screen") { ensureLocked(dim = true) },
        Action("reload", "", "Reload this configuration") { updateConfig() },
        Action("task-manager", "", "Task manager") { taskManager.toggle() },
        Action("focus-timer", "", "Focus timer: start or stop") { barModel.focusTimer.toggle() },
        Action("logout", "", "Log out") { terminate() },
        Action("caulis", "action", "An action of Caulis (volume +5, brightness -5, mic-mute)") { a -> caulis.run(a.joinToString(" ")) },
    )

    private val BY_NAME = ALL.associateBy { it.name }

    /** The action called [name] (case, "_" and "-" do not matter: closeWindow, close_window), or null. */
    fun byName(name: String): Action? = BY_NAME[name.trim().replace(Regex("([a-z0-9])([A-Z])"), "$1-$2").lowercase().replace('_', '-')]

    /** Every name, for a mistake's words. */
    fun names(): String = ALL.joinToString(", ") { it.name }
}
