// newm — drift: slow molten shapes behind your windows, at a price a laptop does not notice.
//
// A moving wallpaper, drawn few times a second and at half the pixels; it stands still after a
// minute without input, under a fullscreen window, and on battery it is slower still.
// To use it: move this file to ~/.config/newm/config.kts (keep your own as config.kts.bak) and save.
// The other ready ones: docs/en/templates.md.

background {
    shader = "molten"                        // any of newm's: "dragon-eye", "ember-sky", "scales", "deep-forest", "ice-lattice"
    fps = 20                                 // frames a second, while it is seen
    fpsOnBattery = 10                        // fewer on battery
    pauseAfter = 60                          // it stands still after a minute without input
    resolution = 0.5                         // half the pixels each way: a quarter of the work
    speed = 0.6                              // slow
    shaderColors = listOf("#6a5acd", "#2ec4b6", "#ff7e6b", "#0d1021")   // its colours
}

view {
    cornerRadius = 14.0
    padding = 8.0
}
focus {
    width = 2.0
    animateOnChange = true
}

animations {
    preset = "newm"
    millis = 240
    curve = "smooth"
}

panels {
    topBar {
        enabled = true
        style = "floating"                   // one rounded bar in the gaps
        left = listOf("menu", "wall", "window")
        center = listOf("clock")
        right = listOf("tray", "layout", "bluetooth", "network", "volume", "battery", "notifications", "power")
    }
    lock { transparent = true; preset = "plain"; dim = 0.3; clockWeight = "light" }
}

// Less kept in memory: nothing drawn ahead (a menu's first opening takes a moment longer), menus not shown give theirs back.
warmup {
    enabled = false
    compose = false
}
compositor {
    keepHiddenMenusSeconds = 10
    trimMemoryEveryMinutes = 1
}

// Screens of a few windows each, side by side on the wall; Super+S changes how they lie.
screens {
    windowsPerScreen = 4
    layout = "columns"                       // "grid", "rows", "master", "dwindle", "monocle"
    cycle = listOf("columns", "grid", "master", "monocle")
}

input {
    tapToClick = true
    naturalScroll = true
    focusFollowsMouse = true
}

// The programs you use (the keys below start them).
val terminal = defaultTerminal()             // $TERMINAL, else the first installed
val fileManager = "nautilus"                 // Super+E
val browser = "firefox"                      // Super+B

keys {
    // Programs
    bind("Super+Return",          "launch", terminal, description = "Open a terminal")
    bind("Super+T",               "launch", terminal, description = "Open a terminal")
    bind("Super+D",               "launcher")                  // find and start a program
    bind("Ctrl+Shift+Escape",     "task-manager")              // processes, end task; also "task manager" in the launcher
    // bind("Super+D",            "launch", menu)              // your own launcher instead
    bind("Super+E",               "launch", fileManager, description = "Files")
    bind("Super+B",               "launch", browser, description = "Web browser")

    // Going around: the window beside
    bind("Super+H",               "focus-left")
    bind("Super+J",               "focus-down")
    bind("Super+K",               "focus-up")
    bind("Super+L",               "focus-right")
    bind("Super+Left",            "focus-left")
    bind("Super+Down",            "focus-down")
    bind("Super+Up",              "focus-up")
    bind("Super+Right",           "focus-right")
    bind("Super+Tab",             "recent-window")             // back to the window before, wherever it is
    bind("Alt+Tab",               "recent-window")
    bind("Super+Shift+Tab",       "previous-window")

    // Seeing more or less of the wall
    bind("Super",                 "overview")                  // Super tapped alone: all windows
    bind("Super+Minus",           "zoom-out")                  // see more
    bind("Super+Equal",           "zoom-in")                   // see fewer
    bind("Super+U",               "zoom-out")
    bind("Super+N",               "zoom-in")
    bind("Super+Shift+F",         "fit-window")                // the window fills the screen

    // Moving a window on the wall
    bind("Super+Shift+H",         "move-window-left")
    bind("Super+Shift+J",         "move-window-down")
    bind("Super+Shift+K",         "move-window-up")
    bind("Super+Shift+L",         "move-window-right")
    bind("Super+Shift+Left",      "move-window-left")
    bind("Super+Shift+Down",      "move-window-down")
    bind("Super+Shift+Up",        "move-window-up")
    bind("Super+Shift+Right",     "move-window-right")

    // Screens: a few windows each
    bind("Super+S",               "next-layout")               // the screen's next layout
    bind("Super+Space",           "next-keyboard-layout")      // the keyboard's next layout (with grp:win_space_toggle above: unbind this)
    bind("Super+Ctrl+Return",     "promote-to-master")         // the window becomes the screen's master
    bind("Super+PageDown",        "next-screen")
    bind("Super+PageUp",          "previous-screen")
    bind("Super+Shift+PageDown",  "window-to-next-screen")
    bind("Super+Shift+PageUp",    "window-to-previous-screen")

    // Its size (on screens: within its screen; else in tiles, one tile: a screen at zoom 1)
    bind("Super+Ctrl+H",          "window-narrower")
    bind("Super+Ctrl+L",          "window-wider")
    bind("Super+Ctrl+K",          "window-shorter")
    bind("Super+Ctrl+J",          "window-taller")
    bind("Super+Ctrl+Left",       "window-narrower")
    bind("Super+Ctrl+Right",      "window-wider")
    bind("Super+Ctrl+Up",         "window-shorter")
    bind("Super+Ctrl+Down",       "window-taller")
    bind("Super+Ctrl+Equal",      "even-windows")              // the screen's windows in even shares again

    // Windows
    bind("Super+Q",               "close-window")
    bind("Alt+F4",                "close-window")
    // bind("Super+Backspace",    "close-window")              // close with Super+Backspace too
    bind("Super+F",               "fullscreen")
    bind("Super+Z",               "maximize-window")           // the window on its whole screen, the bar still there, and back
    bind("Super+V",               "clipboard")                 // the clipboard's history
    bind("Super+Shift+V",         "float")                     // the window floats, and back
    // bind("Super+W",            "swallow")                   // the terminal hides behind what it started

    // Monitors: each has a wall of its own
    bind("Super+Alt+Left",        "focus-monitor-left")
    bind("Super+Alt+Right",       "focus-monitor-right")
    bind("Super+Alt+Up",          "focus-monitor-up")
    bind("Super+Alt+Down",        "focus-monitor-down")
    bind("Super+Shift+Ctrl+Left", "window-to-monitor-left")    // it keeps its size
    bind("Super+Shift+Ctrl+Right", "window-to-monitor-right")
    bind("Super+Shift+Ctrl+Up",   "window-to-monitor-up")
    bind("Super+Shift+Ctrl+Down", "window-to-monitor-down")
    // Walls: a separate wall per digit, as Hyprland's workspaces; Super+0 is wall 10 (walls { digits = "screens" } above: a screen of this wall)
    for (n in 1..10) {
        val digit = n % 10
        bind("Super+$digit",       "go-to-digit", "$n")
        bind("Super+Shift+$digit", "window-to-digit", "$n")    // the window goes there
        bind("Super+Ctrl+$digit",  "window-to-wall-silent", "$n")  // the window goes there, you stay
        bind("Super+Alt+$digit",   "wall-here", "$n")          // that wall onto this monitor
    }
    bind("Super+BracketLeft",     "previous-wall")
    bind("Super+BracketRight",    "next-wall")
    bind("Super+Shift+BracketLeft", "column-to-wall-up")
    bind("Super+Shift+BracketRight", "column-to-wall-down")
    // bind("Super+Period",       "next-monitor")
    // bind("Super+Shift+Period", "window-to-next-monitor")

    // Special workspaces: a layer above the wall (see specialWorkspace above)
    bind("Super+Grave",           "special-workspace")
    bind("Super+Shift+Grave",     "to-special-workspace")
    bind("Super+Ctrl+Grave",      "from-special-workspace")
    // bind("Super+M",            "special-workspace", "music")
    // bind("Super+Shift+M",      "to-special-workspace", "music")

    // The session
    bind("Super+Slash",           "key-help")                  // these keys
    bind("Super+P",               "lock")
    bind("Super+Shift+C",         "reload")                    // load this file again
    bind("Super+Shift+Escape",    "logout")

    // The laptop's keys (they work on the lock screen too)
    bind("BrightnessUp",          "caulis", "brightness +5", description = "Brighter")
    bind("BrightnessDown",        "caulis", "brightness -5", description = "Darker")
    bind("VolumeUp",              "caulis", "volume +5", description = "Louder")
    bind("VolumeDown",            "caulis", "volume -5", description = "Quieter")
    bind("Mute",                  "caulis", "volume mute", description = "Sound off, and on")
    bind("MicMute",               "caulis", "mic-mute", description = "Microphone off, and on")

    // Screenshots, as Windows has them
    bind("Super+Shift+S",         "screenshot")                // choose a part, a window or the screen
    bind("Print",                 "screenshot")
    bind("Super+Print",           "screenshot-screen")
    bind("Alt+Print",             "screenshot-window")

    // A Hyprland-like set, ready to use: remove the // in front of the lines you want.
    // bind("Super+C",            "close-window")
    // bind("Super+Backspace",    "close-window")
    // bind("Super+R",            "launcher")
    // bind("Super+M",            "logout")
    // unbind("Super+S")                                       // a key of newm's taken away

    // Or with code of your own inside { }:
    // "Super+Shift+Return"("A terminal in my projects") { launch("foot -D ~/projects") }
}
