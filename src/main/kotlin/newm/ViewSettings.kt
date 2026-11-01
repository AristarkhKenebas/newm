package newm

// A window's settings, all together: read once, whichever part uses them.

internal val confViewCornerRadius = configuredValue("view.corner_radius", 12.0)
internal val confViewPadding = configuredValue("view.padding", 6.0)
// view { floatShrink }: a window made floating is at most this share of the screen (1.0: as large as it was).
internal val confFloatShrink = configuredValue("view.float_shrink", 0.8)
internal val confFullscreenPadding = configuredValue("view.fullscreen_padding", 0.0)
// Windows without the focus a little see-through (1: not at all; newm issue 139).
internal val confViewUnfocusedOpacity = configuredValue("view.unfocused_opacity", 1.0)
// Windows fade in when they open and out when they close.
internal val confFade = configuredValue("view.fade", true)
// The first window of an empty workspace takes the whole screen (false, as newm: a quarter, zoomed out).
internal val confFillFirst = configuredValue("view.fill_first", false)

// windows { childPlacement = "below" | "over" | "right" }: where a program's child window (a
// dialog, a photo viewer) opens — tiled below its parent, floating over it (newm), or right of it.
internal val confChildPlacement = configuredValue("windows.child_placement", "auto")
// windows { childBySameApp = true }: a window without a parent opened by the program whose window
// has the focus (the same connection and app id: Telegram's photo viewer) counts as its child.
// windows { focusAfterClose = "recent" | "nearest" }: the focused window closing: the window of its screen
// focused last ("recent"; none: the nearest), or the nearest window at once (as newm).
internal val confFocusAfterClose = configuredValue("windows.focus_after_close", "recent")
// windows { focusRemembers }: a key going to one of several windows that way goes to the one focused last.
internal val confFocusRemembers = configuredValue("windows.focus_remembers", true)

/**
 * windows { childPlacement } for this window: "auto" (the default) floats a real dialog (a
 * parent of its own) over its window, and puts a window of the same program with none (a photo viewer) below it.
 */
internal fun View.childPlacement(): String = when (val p = confChildPlacement()) {
    "auto" -> if (parent != null) "over" else "below"
    else -> p
}

internal val confChildBySameApp = configuredValue("windows.child_by_same_app", true)
// ... but not for these programs (their new windows are windows of their own: terminals, browsers).
internal val confChildBySameAppExcept = configuredValue("windows.child_by_same_app_except",
    listOf("foot", "footclient", "kitty", "Alacritty", "org.wezfurlong.wezterm", "com.mitchellh.ghostty", "firefox", "chromium", "google-chrome", "brave-browser"))
internal val confBorderWsSwitch = configuredValue("view.border_ws_switch", 10.0)
internal val confRulesCallback = configuredValue<(View) -> Map<String, Any?>?>("view.rules") { null }
internal val confFloatingMinSize = configuredValue("view.floating_min_size", true)
internal val confAcceptFullscreenFromViews = configuredValue("view.accept_fullscreen", true)

// Launcher and lock panels are handled in a special way - define size and corner radius here
internal val confPanelLockH = configuredValue("panels.lock.h", 0.6)
internal val confPanelLockW = configuredValue("panels.lock.w", 0.7)
internal val confPanelLockCornerRadius = configuredValue("panels.lock.corner_radius", 50.0)
internal val confPanelLauncherH = configuredValue("panels.launcher.h", 0.8)
internal val confPanelLauncherW = configuredValue("panels.launcher.w", 0.8)
internal val confPanelLauncherCornerRadius = configuredValue("panels.launcher.corner_radius", 0.0)
