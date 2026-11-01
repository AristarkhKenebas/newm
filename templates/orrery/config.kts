// newm — orrery: a night sky that is never the same twice. Planets, moons, nebulae, stars.
//
// Dim and calm, deep indigo with muted violet, teal and warm stars. Its colours are in one file,
// themes/orrery/palette.toml. The sky is drawn once at each start, then only small things are
// drawn anew: twinkling stars, a moon, now and then a meteor. It costs next to nothing.
// To use it: move this file to ~/.config/newm/config.kts (keep your own as config.kts.bak) and save.
// Your programs in the same colours, if you want: newm theme apply (newm theme revert undoes it).
// The other ready ones: docs/en/templates.md.

theme = "orrery"                             // colours, border, wallpaper, menus: all from themes/orrery
colorScheme = "dark"                         // this look is made for the dark

background {
    // seed = 1234                           // always the same sky; unset: another at each start
    fpsOnBattery = 8                         // on battery, at most so many frames a second
    pauseAfter = 120                         // still after two minutes without input
    // What the sky has; all of it optional:
    shaderValues = mapOf(
        "planets" to 3.0,                    // how many planets
        "moons" to 3.0,                      // how many moons go round them
        "twinkles" to 48.0,                  // how many stars twinkle
        "clouds" to 2.0,                     // how many clouds of glowing dust breathe
        "meteorEvery" to 45.0,               // a meteor about so often, in seconds (0: none)
        "satelliteEvery" to 240.0,           // a satellite about so often, in seconds (0: none)
        "spin" to 1.0,                       // how fast planets turn on their axes (0: they stand still, and cost nothing)
        "drift" to 1.0,                      // how fast moons go round (0: still)
        "nebula" to 1.0,                     // how much cloud
        "stars" to 1.0,                      // how many stars
    )
    intensity = 0.95                         // how bright all of it is
}

view {
    cornerRadius = 12.0
    padding = 8.0
    fade = true
}

animations {
    preset = "newm"
    millis = 300
    curve("drift", 0.22, 0.8, 0.2, 1.0)      // quick, then settling slowly
    curve = "drift"
    animation("popupsIn", millis = 220, style = "popin 96%")
    animation("popupsOut", millis = 150, style = "fade")
}

reveal {
    enabled = true
    fadeMillis = 900
}

panels {
    // A thin line of a bar, see-through; the walls are small worlds, a moon for each window.
    topBar {
        enabled = true
        style = "thread"
        blur = false                         // no blur: the sky shows through, and it costs nothing
        height = 26
        fontSize = 12
        left = listOf("menu", "orbits", "window")
        center = listOf("clock")
        right = listOf("tray", "layout", "bluetooth", "network", "volume", "battery", "notifications", "power")
        clock = "HH:mm"
        date = "EEE d MMM"
        showPercent = true
    }
    // The lock screen: see-through, its parts over the whole screen.
    lock {
        transparent = true
        preset = "spread"
        align = "left"
        dim = 0.18                           // the sky a little darker, for the words
        clock = "HH:mm"
        date = "EEEE, d MMMM"
        clockSize = 96.0
        clockWeight = "thin"
        dateSize = 20.0
        fieldShape = "pill"
        placeholder = "Password"
    }
    launcher {
        w = 0.56; h = 0.6
        cornerRadius = 22.0
        frequent = 8
    }
}

notifications {
    enabled = true
    seconds = 6
    corner = "top_right"
}

osd {
    position = "bottom"
}

// cursor { theme = "Bibata-Modern-Ice"; size = 24; hideAfter = 5 }

screens {
    windowsPerScreen = 4                     // screens of four windows
    layout = "grid"                          // "columns", "rows", "master", "dwindle", "monocle"
    cycle = listOf("grid", "columns", "master", "monocle")
}

input {
    tapToClick = true
    focusFollowsMouse = true
}

energy {
    idleTimes = listOf(180, 420, 900)        // seconds without input: dim, lock, suspend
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
