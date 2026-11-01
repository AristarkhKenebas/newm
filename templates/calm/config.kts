// newm — calm: quiet colours and nothing that asks for your eyes.
//
// A still picture in soft tones, words alone in the bar, slow gentle movement, and a lock screen
// with its parts over the picture. To use it: move this file to ~/.config/newm/config.kts (keep
// your own as config.kts.bak) and save. The other ready ones: docs/en/templates.md.

background {
    path = "resource:calm.jpg"               // a soft sage, with no shapes to look at
    mode = "fit"
}

colors { source = "#6b8f71"; style = "neutral" }   // a muted sage, from which all colours are made

// Windows far apart, softly rounded; the ones without the focus a little quieter.
view {
    cornerRadius = 14.0
    padding = 14.0
    unfocusedOpacity = 0.96
}
focus {
    width = 1.0
    animateOnChange = true                   // the border glides, slowly
}

// Slow and even.
animations {
    preset = "newm"
    millis = 300
    curve = "smooth"
    animation("border", millis = 280, curve = "smooth")
    animation("popupsIn", millis = 240, style = "fade")
    animation("notificationsIn", style = "fade")
    animation("specialWorkspace", millis = 300, style = "fade")
}

// Softer shadows, rounder corners.
ui {
    cornerScale = 1.2
    shadowScale = 0.6
}

// Words alone on the picture: no islands.
panels {
    topBar {
        enabled = true
        style = "minimal"
        height = 30
        left = listOf("window")
        center = listOf("clock")
        right = listOf("volume", "battery", "notifications", "power")
    }
    lock { transparent = true; preset = "left"; blur = 12; dim = 0.3; clockSize = 88.0; clockWeight = "thin"; fieldShape = "underline" }
}

notifications { enabled = true; seconds = 5 }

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
    bind("Super+V",               "clipboard")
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
