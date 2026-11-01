// newm — the bare one: only windows on the wall, as little memory as newm can take.
//
// No bar, no panels, no menus drawn ahead, no clipboard history; a small still picture. Notifications,
// the lock screen, the launcher and the keys' help still work, each a moment slower the first
// time. To use it: move this file to ~/.config/newm/config.kts (keep your own as config.kts.bak)
// and save. The other ready ones: docs/en/templates.md.

// A still picture: drawn once, no work per frame.
background {
    path = "resource:wallpaper-small.jpg"    // a small copy: fewer pixels in memory
    mode = "static"                          // not moving with the view
}

// Nothing drawn ahead, Compose not loaded until something of it first shows.
warmup {
    enabled = false
    compose = false
}

colors { source = "wallpaper"; style = "neutral" }   // colours from the picture

// Plain windows: no see-through, no blur, a thin border that does not move by itself.
view {
    cornerRadius = 0.0
    padding = 4.0
}
focus {
    width = 2.0
    animateOnChange = false                  // the border is there at once
}

// Only the view gliding; nothing else moves.
animations {
    preset = "newm"
    millis = 120
    curve = "ease-out"
    animation("windows", enabled = false)
    animation("overview", millis = 160)
    animation("notifications", enabled = false)
    animation("specialWorkspace", enabled = false)
    animation("backgroundIn", enabled = false)
}

panels {
    topBar { enabled = false }               // no bar: Super+D finds programs, Super+Slash shows the keys
    lock { preset = "minimal"; backdrop = "color"; backdropColor = "#101418" }   // no picture on the lock
}

// Less kept in memory: menus not shown give theirs back after 10 seconds, and often.
compositor {
    keepHiddenMenusSeconds = 10
    trimMemoryEveryMinutes = 1
}
clipboard { enabled = false }                // no history kept

input {
    tapToClick = true
    naturalScroll = true
    focusFollowsMouse = true
}

val terminal = defaultTerminal()

keys {
    bind("Super+Return",          "launch", terminal, description = "Open a terminal")
    bind("Super+T",               "launch", terminal, description = "Open a terminal")
    bind("Super+D",               "launcher")
    bind("Super+H",               "focus-left")
    bind("Super+J",               "focus-down")
    bind("Super+K",               "focus-up")
    bind("Super+L",               "focus-right")
    bind("Super+Left",            "focus-left")
    bind("Super+Down",            "focus-down")
    bind("Super+Up",              "focus-up")
    bind("Super+Right",           "focus-right")
    bind("Super+Shift+H",         "move-window-left")
    bind("Super+Shift+J",         "move-window-down")
    bind("Super+Shift+K",         "move-window-up")
    bind("Super+Shift+L",         "move-window-right")
    bind("Super+Shift+Left",      "move-window-left")
    bind("Super+Shift+Down",      "move-window-down")
    bind("Super+Shift+Up",        "move-window-up")
    bind("Super+Shift+Right",     "move-window-right")
    bind("Super+Ctrl+H",          "window-narrower")
    bind("Super+Ctrl+L",          "window-wider")
    bind("Super+Ctrl+K",          "window-shorter")
    bind("Super+Ctrl+J",          "window-taller")
    bind("Super+Ctrl+Left",       "window-narrower")
    bind("Super+Ctrl+Right",      "window-wider")
    bind("Super+Ctrl+Up",         "window-shorter")
    bind("Super+Ctrl+Down",       "window-taller")
    bind("Super+Ctrl+Equal",      "even-windows")
    bind("Super+Alt+Left",        "focus-monitor-left")
    bind("Super+Alt+Right",       "focus-monitor-right")
    bind("Super+Alt+Up",          "focus-monitor-up")
    bind("Super+Alt+Down",        "focus-monitor-down")
    bind("Super+Shift+Ctrl+Left", "window-to-monitor-left")
    bind("Super+Shift+Ctrl+Right", "window-to-monitor-right")
    bind("Super+Shift+Ctrl+Up",   "window-to-monitor-up")
    bind("Super+Shift+Ctrl+Down", "window-to-monitor-down")
    // Walls: a separate wall per digit, as Hyprland's workspaces; Super+0 is wall 10 (walls { digits = "screens" } above: a screen of this wall)
    for (n in 1..10) {
        val digit = n % 10
        bind("Super+$digit",       "go-to-digit", "$n")
        bind("Super+Shift+$digit", "window-to-digit", "$n")    // the window goes there
        bind("Super+Ctrl+$digit",  "window-to-wall-silent", "$n")
        bind("Super+Alt+$digit",   "wall-here", "$n")          // that wall onto this monitor
    }
    bind("Super+BracketLeft",     "previous-wall")
    bind("Super+BracketRight",    "next-wall")
    bind("Super+Shift+BracketLeft", "column-to-wall-up")
    bind("Super+Shift+BracketRight", "column-to-wall-down")
    bind("Super+Tab",             "recent-window")
    bind("Alt+Tab",               "recent-window")
    bind("Super+Shift+Tab",       "previous-window")
    bind("Super",                 "overview")
    bind("Super+Q",               "close-window")
    bind("Alt+F4",                "close-window")
    bind("Super+F",               "fullscreen")
    bind("Super+Z",               "maximize-window")
    bind("Super+S",               "next-layout")
    bind("Super+Space",           "next-keyboard-layout")
    bind("Super+M",               "special-workspace")
    bind("Super+Shift+M",         "to-special-workspace")
    bind("Super+Slash",           "key-help")
    bind("Super+P",               "lock")
    bind("Super+Shift+S",         "screenshot")
    bind("Print",                 "screenshot")
    bind("Super+Shift+C",         "reload")
    bind("Super+Shift+Escape",    "logout")
    bind("BrightnessUp",          "caulis", "brightness +5", description = "Brighter")
    bind("BrightnessDown",        "caulis", "brightness -5", description = "Darker")
    bind("VolumeUp",              "caulis", "volume +5", description = "Louder")
    bind("VolumeDown",            "caulis", "volume -5", description = "Quieter")
    bind("Mute",                  "caulis", "volume mute", description = "Sound off, and on")
}
