package newm

import dev.caulis.core.Window
import dev.caulis.wm.Caulis

/**
 * What newm's bars, panels and services need of the window manager, and nothing more: they
 * depend on this, never on [Layout] itself (which implements it), so they can move into modules
 * of their own and be started anew without it. What config.kts gets stays [Layout].
 */
interface Shell {
    val caulis: Caulis

    // The state, to look at.
    val state: LayoutState
    val workspaces: List<Workspace>
    val layoutDown: LayoutDown
    val overlay: Overlay?
    fun activeWorkspace(): Workspace

    // The numbered walls, for the bar.
    fun wallChips(monitor: dev.caulis.core.Monitor): List<WallChip>
    fun wallMapShown(): Boolean
    fun goToWall(number: Int)
    fun stepWall(by: Int)
    fun panels(workspace: Workspace? = null): List<View>
    fun viewOf(window: Window): View?
    fun findFocusedView(): View?

    // Doing things.
    fun every(millis: Long, action: () -> Unit): AutoCloseable
    fun damage()
    fun launch(command: String)
    fun launchApp(cmd: String)
    fun exitOverlay()
    fun focusView(view: View)
    fun focusWindow(window: Window)
    fun closeFocusedView()
    fun cycleViews(steps: Int = 1, activeWorkspace: Boolean = true)
    fun toggleOverview(onlyActiveWorkspace: Boolean = false)
    fun focusScreen(by: Int = 1)
    fun enterLauncherOverlay()
    fun screenshot()
    fun toggleClipboard()
    fun toggleKeyHelp()
    fun ensureLocked(anim: Boolean = true, dim: Boolean = false)
    fun trustedUnlock()
    fun terminate()

    /** A newm cmd: what it says back (null: nothing). */
    fun command(cmd: String, arg: String? = null): String?

    // The other parts, each reached through here.
    val barModel: newm.bar.BarModel
    val panelsUi: Panels
    val panelLauncher: PanelsLauncher
    val dbusEndpoint: DBusEndpoint
    val idleInhibit: IdleInhibitState
    val focusBorders: FocusBorders
    val clipboardHistory: ClipboardHistory
    val session: SessionKeeper

    // Bars and what shows with them.
    fun barsNow(): List<Bar>
    fun topBarReach(): Int
    var wallpaperSeed: dev.caulis.render.Color?

    // Caffeine: the screen stays on.
    val caffeineUntil: Long?
    val caffeineOn: Boolean
    fun caffeine(minutes: Int?)

    // The keys' help.
    var keyHelpShown: Boolean
    val keyHelpOpened: Int
    /** A key just pressed with Super while the help is open (newm's notation): the help finds its line, then sets this to null. */
    var keyHelpPressed: String?
    fun keyHelpEntries(): List<KeyHelpEntry>
}
