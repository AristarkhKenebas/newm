// newm — glacier: old blue ice, cut crystals that wake up under your pointer, and every key ready.
//
// A moving wallpaper of six-sided crystals, glacier blue and pale ice on a deep night blue over the
// bar, the menus, the cards, the launcher and the lock screen; a border of flowing ice; soft springs.
// To use it: move this file to ~/.config/newm/config.kts (keep your own as config.kts.bak) and save.
// The other ready ones: docs/en/templates.md. Every setting: docs/en/settings.md.

// --- Your programs --------------------------------------------------------------------------

val terminal = defaultTerminal()             // $TERMINAL, else the first installed: alacritty, foot, kitty, ...
val fileManager = "nautilus"
val browser = "firefox"

// --- The look: Glacier ----------------------------------------------------------------------
// It sets the colours, the design tokens, the focus border's shader and the wallpaper; what is
// set here wins. Your terminal can have its colours too: ~/.cache/newm/themes/glacier (see the docs).
theme = "glacier"
colorScheme = "dark"                         // made for the dark; "light" has colours of its own, "auto" follows the quick settings
cornerRadius = 16                            // the screen's own corners rounded

background {
    shader = "ice-lattice"                   // the crystals; or a picture: path = "~/wall.jpg"
    mode = "follow"                          // it moves and zooms with the view, as a picture does
    fps = 30                                 // frames a second while it is seen (never under a fullscreen window)
    fpsOnBattery = 15                        // fewer on battery
    pauseAfter = 120                         // it stands still after two minutes without input
    // resolution = 0.5                      // half the pixels each way: a quarter of the GPU's work (4K: by itself)
    speed = 1.0                              // its pace
    intensity = 1.0                          // how strongly it shines
    shaderValues = mapOf("cellSize" to 1.0, "sparkle" to 1.0)   // how big the crystals are; the glints (0: none)
    // shaderColors = listOf("#5277c3", "#7ebae4", "#deeefb", "#060b18")   // blue, pale ice, frost, the deep
}

// Windows: room between them, round corners, clear ice around the one you work in.
view {
    cornerRadius = 14.0
    padding = 9.0
    unfocusedOpacity = 0.95                  // windows without the focus a touch see-through
    fade = true                              // windows fade in and out
}

// The border: blue flowing into pale ice, a glint going round; an urgent window pulses coral.
focus {
    enabled = true
    distance = 4.0                           // how far outside the window
    width = 2.5
    animateOnChange = true                   // the border glides to the next window
    fps = 30                                 // its flow drawn 30 times a second
    glowSize = 14.0                          // a soft cold glow outward from the border, pixels (0: none)
    glowIntensity = 0.9                      // how strong, 0..2
}

// --- Animations: soft, nothing in the way -----------------------------------------------------
animations {
    preset = "newm"                          // newm's usual set, all on
    millis = 280                             // the global time
    curve("ice", 0.16, 1.0, 0.3, 1.0)        // a Bézier curve of its own: quick, then settling for long
    spring("thaw", stiffness = 240.0, damping = 22.0)   // a spring with hardly a bounce
    curve = "ice"                            // the global curve
    animation("windows", millis = 320, curve = "thaw")   // windows glide into their places
    animation("windowsOut", millis = 180, curve = "ease-in-out")
    animation("walls", millis = 300, curve = "settle")     // a change of wall: even all the way
    animation("camera", millis = 340, curve = "ice")     // the view going over the wall
    animation("overview", millis = 360, curve = "thaw")
    animation("border", millis = 220, curve = "ice")     // the focus border's glide
    animation("popupsIn", millis = 220, style = "popin 95%")
    animation("popupsOut", millis = 140, style = "fade")
    animation("notificationsIn", style = "slide down 10")
    animation("launcher", millis = 260, curve = "thaw")
    animation("backgroundIn", millis = 800)  // the wallpaper fading in the first time
}

// Starting: the deep blue until newm is ready, then a slow fade.
reveal {
    enabled = true
    fadeMillis = 800
    color = "#060b18"
}

// --- The bar ----------------------------------------------------------------------------------
panels {
    topBar {
        enabled = true
        height = 34
        margin = 8
        cornerRadius = 15
        fontSize = 13
        blur = true                          // what is behind the islands blurred
        left = listOf("menu", "wall", "window")   // the launcher's button, a small map of your wall, the window
        center = listOf("clock")
        right = listOf("tray", "layout", "bluetooth", "network", "volume", "battery", "notifications", "power")
        clock = "HH:mm"
        date = "EEE d MMM"
        showPercent = true
    }

    // The lock screen: Glacier's colours (set by the look), a big clock.
    lock {
        w = 0.62; h = 0.62
        cornerRadius = 32.0
        clock = "HH:mm"
        date = "EEEE, d MMMM"
    }

    // The launcher (Super+D): your programs, those you start most first.
    launcher {
        w = 0.62; h = 0.66
        cornerRadius = 26.0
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

clipboard { enabled = true; size = 80 }

// --- Layout: screens of four windows --------------------------------------------------------------
windows {
    newPlacement = "compact"
    childPlacement = "auto"
}
screens {
    windowsPerScreen = 4
    layout = "grid"                          // "columns", "rows", "master", "dwindle", "monocle"
    cycle = listOf("grid", "columns", "master", "monocle")   // what Super+S goes through
    masterRatio = 0.6
}

specialWorkspace {
    dim = 0.45                               // the wall behind darker
    blurRadius = 8                           // and blurred
    gap = 48
    size = 0.92
}

// Floating tools; see-through terminals with what is behind them blurred.
view {
    rules { view ->
        when (view.appId) {
            "pavucontrol", "mpv", "imv", "org.gnome.Calculator" -> rule(float = true)
            "Alacritty", "foot", "kitty", "org.wezfurlong.wezterm" -> rule(blur = Blur(radius = 8, passes = 3))
            else -> null
        }
    }
}

// --- Input ------------------------------------------------------------------------------------
input {
    tapToClick = true
    naturalScroll = true
    focusFollowsMouse = true
}
mouse {
    superMove = "button"                     // Logo + left drag moves a window, Logo + right drag resizes it
}
gestures {
    hints = true                             // what a gesture does, shown at the bottom while it runs
}

energy {
    idleTimes = listOf(180, 420, 900)        // seconds without input: dim, lock, suspend
    screensOffAfter = 450
}

// --- Keys: Super+/ shows them all -------------------------------------------------------------
keys {
    bind("Super+Return",          "launch", terminal, description = "Open a terminal")
    bind("Super+T",               "launch", terminal, description = "Open a terminal")
    bind("Super+D",               "launcher")
    bind("Super+E",               "launch", fileManager, description = "Files")
    bind("Super+B",               "launch", browser, description = "Web browser")

    // Going around: the arrows or H, J, K, L
    bind("Super+Left",            "focus-left")
    bind("Super+Down",            "focus-down")
    bind("Super+Up",              "focus-up")
    bind("Super+Right",           "focus-right")
    bind("Super+H",               "focus-left")
    bind("Super+J",               "focus-down")
    bind("Super+K",               "focus-up")
    bind("Super+L",               "focus-right")

    // Moving the window: with Shift
    bind("Super+Shift+Left",      "move-window-left")
    bind("Super+Shift+Down",      "move-window-down")
    bind("Super+Shift+Up",        "move-window-up")
    bind("Super+Shift+Right",     "move-window-right")
    bind("Super+Shift+H",         "move-window-left")
    bind("Super+Shift+J",         "move-window-down")
    bind("Super+Shift+K",         "move-window-up")
    bind("Super+Shift+L",         "move-window-right")

    // Its size: with Ctrl
    bind("Super+Ctrl+Left",       "window-narrower")
    bind("Super+Ctrl+Right",      "window-wider")
    bind("Super+Ctrl+Up",         "window-shorter")
    bind("Super+Ctrl+Down",       "window-taller")
    bind("Super+Ctrl+Equal",      "even-windows")
    bind("Super+Ctrl+H",          "window-narrower")
    bind("Super+Ctrl+L",          "window-wider")
    bind("Super+Ctrl+K",          "window-shorter")
    bind("Super+Ctrl+J",          "window-taller")

    // Monitors: Alt to go, Shift+Ctrl to take the window along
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
        bind("Super+Ctrl+$digit",  "window-to-wall-silent", "$n")
        bind("Super+Alt+$digit",   "wall-here", "$n")          // that wall onto this monitor
    }
    bind("Super+BracketLeft",     "previous-wall")
    bind("Super+BracketRight",    "next-wall")
    bind("Super+Shift+BracketLeft", "column-to-wall-up")
    bind("Super+Shift+BracketRight", "column-to-wall-down")

    // Seeing more or less of the wall
    bind("Super+Tab",             "recent-window")
    bind("Alt+Tab",               "recent-window")
    bind("Super+Shift+Tab",       "previous-window")
    bind("Super",                 "overview")                  // Super tapped alone: all windows
    bind("Super+Minus",           "zoom-out")                  // see more
    bind("Super+Equal",           "zoom-in")                   // see fewer
    bind("Super+U",               "zoom-out")
    bind("Super+N",               "zoom-in")
    bind("Super+Shift+F",         "fit-window")                // the window fills the screen

    // Screens: four windows each
    bind("Super+Ctrl+Return",     "promote-to-master")         // the window becomes the screen's master
    bind("Super+PageDown",        "next-screen")
    bind("Super+PageUp",          "previous-screen")
    bind("Super+Shift+PageDown",  "window-to-next-screen")
    bind("Super+Shift+PageUp",    "window-to-previous-screen")

    // Windows
    bind("Super+Q",               "close-window")
    bind("Alt+F4",                "close-window")
    bind("Super+F",               "fullscreen")
    bind("Super+Z",               "maximize-window")
    bind("Super+S",               "next-layout")
    bind("Super+Space",           "next-keyboard-layout")
    bind("Super+V",               "clipboard")                 // the clipboard's history
    bind("Super+Shift+V",         "float")                     // the window floats, and back

    // A layer above the wall, for what you want at hand
    bind("Super+Grave",           "special-workspace")
    bind("Super+Shift+Grave",     "to-special-workspace")
    bind("Super+Ctrl+Grave",      "from-special-workspace")
    bind("Super+M",               "special-workspace")
    bind("Super+Shift+M",         "to-special-workspace")

    // The session
    bind("Super+Slash",           "key-help")                  // these keys
    bind("Super+P",               "lock")
    bind("Super+Shift+C",         "reload")                    // load this file again
    bind("Super+Shift+Escape",    "logout")
    bind("Ctrl+Shift+Escape",     "task-manager")              // processes, end task

    // The laptop's keys (they work on the lock screen too)
    bind("BrightnessUp",          "caulis", "brightness +5", description = "Brighter")
    bind("BrightnessDown",        "caulis", "brightness -5", description = "Darker")
    bind("VolumeUp",              "caulis", "volume +5", description = "Louder")
    bind("VolumeDown",            "caulis", "volume -5", description = "Quieter")
    bind("Mute",                  "caulis", "volume mute", description = "Sound off, and on")
    bind("MicMute",               "caulis", "mic-mute", description = "Microphone off, and on")

    // Screenshots
    bind("Super+Shift+S",         "screenshot")                // choose a part, a window or the screen
    bind("Print",                 "screenshot")
    bind("Super+Print",           "screenshot-screen")
    bind("Alt+Print",             "screenshot-window")
}
