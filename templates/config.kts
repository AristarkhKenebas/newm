// newm — your configuration (~/.config/newm/config.kts).
//
// newm made this file the first time it started. Change anything and save: newm takes it on
// at once, no need to log out. A mistake shows up on screen with its line, and the settings
// before stay until it is fixed. Lines starting with // are notes or settings turned off:
// remove the // in front of a setting to use it.
//
// newm in short: a digit chooses a wall, a wall is a big canvas of screens, windows arrange
// themselves on a screen, four to a screen, and Super with an arrow walks over the canvas as over a
// map: with Shift the window comes along, with Ctrl it changes size. Super alone shows everything,
// Super+/ shows every key.
//
// As it comes it is quiet: a still picture, no moving wallpaper, no blur, nothing drawn while you do nothing.
// This file has what people change most; the rest has its defaults.
// The guide: https://github.com/AristarkhKenebas/newm/blob/master/docs/en/README.md
// Every setting: https://github.com/AristarkhKenebas/newm/blob/master/docs/en/settings.md
// Ready looks to copy over this file (a folder each, next to it): docs/en/templates.md

// --- Your programs --------------------------------------------------------------------------
// By a name of your own: the keys at the end start them. Any Kotlin works in this file.

val terminal = defaultTerminal()             // $TERMINAL, else the first installed: alacritty, foot, kitty, ...; or "foot"
val fileManager = "nautilus"                 // Super+E
val browser = "firefox"                      // Super+B
// val menu = "fuzzel"                       // a launcher of your own for Super+D ("wofi --show drun"); without: newm's own

// --- Monitors -------------------------------------------------------------------------------
// Unset: each monitor at its best mode, side by side. A monitor of its own (connectors: `newm cmd debug`):
// output("eDP-1") { scale = 1.25 }
// output("HDMI-A-1") { width = 2560; height = 1440; refreshHz = 144.0; x = 1920; y = 0 }

// --- Keyboard, touchpad, mouse --------------------------------------------------------------

keyboard {
    // Unset: the system's layouts (Super+Space or Alt+Shift switch them). Your own:
    // layouts = "us,ru"
    // options = "grp:alt_shift_toggle"     // Alt+Shift switches; "grp:caps_toggle": Caps Lock
    // repeatRate = 25; repeatDelay = 600   // held keys: how fast they repeat, and after how long (ms)
}

input {
    tapToClick = true
    naturalScroll = false
    focusFollowsMouse = true                // the window under the mouse gets the keyboard (false: a click)
    // pointerSpeed = 0.0                   // -1.0 to 1.0 (Hyprland's sensitivity)
    // touchpad { disableWhileTyping = true; clickFinger = false; scrollFactor = 1.0 }
}

mouse {
    superMove = "button"                    // Super + left drag moves a window, Super + right drag resizes it
    // Super + the wheel goes along the screens, with Shift the window comes along, with Ctrl the view comes nearer.
    // bind("Super+WheelClick", "overview") // any button or wheel, with any keys: docs/en/mouse.md
}

// Three fingers move over the wall, four zoom (up and down) and go along the walls (sideways), five open the launcher.
gestures {
    hints = true                            // what a gesture does, shown at the bottom while it runs
}

// --- Look -----------------------------------------------------------------------------------

background {
    path = "resource:wallpaper.jpg"         // newm's own; or "~/Pictures/wallpaper.jpg" (an SVG stays sharp)
    mode = "static"                         // it stands still; "follow": moves and zooms with the view
    // color = "#2e3440"                    // one colour instead of a picture: no file at all
    // shader = "dragon-eye"                // a moving wallpaper (uses the GPU): "dragon-eye", "ember-sky", "scales", "deep-forest", "molten"
}

// theme = "jadefire"                       // newm's own look: colours, focus border and a moving wallpaper at once
cornerRadius = 24                           // the screen's own corners rounded (0: square)
// colorScheme = "auto"                     // "auto" (the quick settings' choice), "dark" or "light"
// language = "auto"                        // newm's menus: "auto" (the system's), "en" or "ru"

// The colours of the bar, the menus and the focus border are made from the wallpaper, as phones do.
// colors { source = "#5b8cc8" }            // keep them fixed: "wallpaper", "nord", "jadefire" or a colour

view {
    cornerRadius = 14.0                     // windows' corners
    padding = 8.0                           // the gap around each window
    // unfocusedOpacity = 0.92              // windows without the focus a little see-through (1.0: not)
    // Rules for some windows, decided when they open (their app id: `newm cmd debug` lists them).
    rules { view ->
        when (view.appId) {
            "pavucontrol", "mpv", "imv", "org.gnome.Calculator" -> rule(float = true)
            // "foot" -> rule(blur = Blur(radius = 6, passes = 4))   // what is behind it blurred (uses the GPU; set the terminal's own opacity too)
            else -> null
        }
    }
}

// The line around the focused window.
focus {
    enabled = true
    color = "auto"                          // "auto": the colours' accent; or "#RRGGBB" / "#RRGGBBAA" (see-through)
    distance = 4.0                          // how far outside the window
    width = 2.0
    // glowSize = 16.0                      // a living glow outward from the border, pixels (0: none; it draws all the time)
}

// --- Animations -----------------------------------------------------------------------------
// Windows glide to their places, the view glides when it moves. Each can be changed by name,
// as in Hyprland: docs/en/animations.md has all the names and curves.
animations {
    preset = "newm"                         // newm's usual animations; "none": all off
    // millis = 300                         // how long those without their own take
    // curve = "settle"                     // "linear", "ease-out", "smooth", "overshoot" (a little past and back)
    // curve("snappy", 0.05, 0.9, 0.1, 1.05)   // a curve of your own, used below by its name
    // spring("bouncy", stiffness = 300.0, damping = 14.0)
    // animation("windows", millis = 250, curve = "snappy")   // all window animations
    // on("windowsIn")                      // a window appearing: it takes its place, the others make room
    // animation("popupsIn", style = "popin 90%")   // a look: "fade", "popin 90%", "slide up 20", "slide down 8"
}

// --- Windows, screens, walls ----------------------------------------------------------------

windows {
    newPlacement = "compact"                // next to yours, the wall kept compact, nothing moves; "right-of-focused", "end", "original" (newm's)
    childPlacement = "auto"                 // a dialog floats over its window, a photo viewer goes below it; or "below", "right", "over"
    returnFocusToParent = true              // closing it gives the focus back to its window
}

// A screen holds a few windows, the next one opens on a new screen.
screens {
    windowsPerScreen = 4                    // how many windows share a screen
    layout = "grid"                         // whole, halves, quarters; or "columns", "rows", "master" (as i3), "dwindle", "monocle"
    // cycle = listOf("grid", "columns", "rows", "master", "monocle")   // what Super+S goes through
    // walkOntoEmpty = true                 // Super+arrow with no window that way: one step onto an empty screen, a new window opens there
    // enabled = false                      // newm's free wall of tiles instead
}

// Resizing with the mouse.
resize {
    quarters = true                         // the quarter grabbed decides the corner, as Hyprland
    onBorder = true                         // the room beside a window, dragged, resizes it
}

// Numbered walls, as Hyprland's workspaces (Super+digit). All of it can stay as it is:
// walls {
//     digits = "walls"                     // "screens": a digit is a screen of the wall you are on
//     backAndForth = true                  // the digit of this wall: back to the wall before
//     style = "slide"                      // "slide-vertical", "fade", "slide-fade", "none"
// }

// The overview (Super alone): every window at once.
overview {
    input = false                           // true: the windows take clicks there
    choose = true                           // a click chooses a window and ends the overview
    followPointer = true                    // the window under the pointer is the chosen one
    drag = true                             // a window dragged moves, onto another monitor too
}

// A layer above the wall with windows of its own, shown with Super+grave.
specialWorkspace {
    dim = 0.4                               // the wall behind darker
    gap = 40                                // room to the screen's edges
}

// --- The bar and the menus ------------------------------------------------------------------

panels {
    // newm's own bar: see-through islands floating at the top edge (docs/en/bars.md).
    topBar {
        enabled = true
        height = 32                         // an island's height
        margin = 6                          // the gap to the screen's edges
        cornerRadius = 12
        theme = "auto"                      // "auto" (follows light or dark), "light", "dark"
        fontSize = 13
        blur = false                        // true: what is behind it blurred (uses the GPU)
        left = listOf("wall", "window")     // "wall": the walls' numbers and a small map of yours; also "media", "cpu", "memory", "temperature", "weather"
        center = listOf("clock")
        right = listOf("tray", "layout", "bluetooth", "network", "volume", "battery", "notifications", "power")
        clock = "HH:mm"                     // java.time patterns: "h:mm a", "HH:mm:ss"
        date = "EEE d MMM"                  // "" for none
        // style = "solid"                  // the look: "islands", "solid", "floating", "minimal", "macos", "classic"
    }
    // Or a bar program of your own (turn topBar off then; a waybar in newm's look is in bars/waybar of this folder):
    // bar { cmd = "waybar"; visibleNormal = true; visibleFullscreen = false }

    lock {
        w = 0.6; h = 0.6                    // its size: parts of the screen
        cornerRadius = 32.0
        // transparent = true               // only its parts over the wallpaper, nothing of the windows
        // preset = "left"                  // card, plain, left, bottom, minimal
        // showAvatar = true                // ~/.face or avatar = "..."
    }
    launcher {
        w = 0.7; h = 0.7
        cornerRadius = 24.0
        // pinned = listOf("firefox", "foot")   // always first
        // view = "grid"                    // "list" (newm's), "grid" (pages of icons) or "categories"
    }
}

// Notifications of programs: cards at the top right, a history behind the bar's bell.
notifications {
    enabled = true                          // false: leave them to mako or dunst
    seconds = 6                             // how long a card stays
    // quietFrom = "22:00"; quietUntil = "07:00"   // do not disturb by itself every night
}

// What shows on the screen by itself.
osd {
    connections = "cards"                   // Wi-Fi, a cable or Bluetooth coming or going: "cards", "text" or "off"
}

// The clipboard's history (Super+V).
clipboard {
    enabled = true
    size = 50                               // how many are kept (pinned ones on top of these)
    // ignore = listOf("org.keepassxc.KeePassXC")   // programs whose copies are never kept
}

// Screenshots (Super+Shift+S or Print: choose; Super+Print: the screen; Alt+Print: the window).
screenshots {
    start = "region"                        // the chooser starts choosing a part; W chooses a window
    // folder = "~/Pictures/Screenshots"
}

// The Dock: pinned and running programs at an edge of the screen. Off here; the ready harbor/ uses it.
// dock {
//     enabled = true
//     pinned = listOf("foot", "firefox")
//     autoHide = false                     // true: out of sight until the pointer reaches the edge
// }

// --- Rest and memory ------------------------------------------------------------------------

energy {
    idleTimes = listOf(120, 300, 600)       // seconds without input: dim, lock, suspend
    screensOffAfter = 330                   // and the screens go dark (0: never)
}

// Less memory held: menus not shown give theirs back sooner, the next opening is a moment slower.
compositor {
    keepHiddenMenusSeconds = 30
    trimMemoryEveryMinutes = 1
}

// --- The start ------------------------------------------------------------------------------
// Programs started with the session, once. `newm cmd autostart` lists them.
autostart {
    // app("telegram-desktop", "-startintray") { delay = 3.seconds }
    // shell("sleep 1; notify-send 'Hello'")                  // a piece of shell
    // desktopEntries = true                                  // also the programs of ~/.config/autostart
}

// A sound as newm fades in: "airy", "classic", "glass", "soft", or a file of yours.
startupSound {
    enabled = true                                            // false: silent
    preset = "airy"
    volume = 0.8
}

// Dark until newm is ready, then it fades in.
reveal {
    enabled = true
}

// Plugins: files in ~/.config/newm/plugins. A jar plugin runs with your rights: only what you trust.
// plugins { disabled = listOf("noisy") }

// --- Keybindings ----------------------------------------------------------------------------
// A key in one line: bind("Super+Backspace", "close-window"). Keys are written as you say them: Super, Ctrl, Alt, Shift and a key;
// "Super" alone is Super tapped. Every action's name: docs/en/keys.md; `newm cmd keys` lists
// the keys bound now, Super+/ shows them, unbind("Super+Q") takes one away.

keys {
    // Programs
    bind("Super+Return",          "launch", terminal, description = "Open a terminal")
    bind("Super+T",               "launch", terminal, description = "Open a terminal")
    bind("Super+D",               "launcher")                  // find and start a program
    bind("Ctrl+Shift+Escape",     "task-manager")              // processes, end task; also "task manager" in the launcher
    // bind("Super+D",            "launch", menu)              // your own launcher instead
    bind("Super+E",               "launch", fileManager, description = "Files")
    bind("Super+B",               "launch", browser, description = "Web browser")

    // Going around: the window beside; past the last window, an empty screen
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
    bind("Super+Shift+F",         "fit-window")                // the view exactly on the window's screen

    // Moving a window on the wall
    bind("Super+Shift+H",         "move-window-left")
    bind("Super+Shift+J",         "move-window-down")
    bind("Super+Shift+K",         "move-window-up")
    bind("Super+Shift+L",         "move-window-right")
    bind("Super+Shift+Left",      "move-window-left")
    bind("Super+Shift+Down",      "move-window-down")
    bind("Super+Shift+Up",        "move-window-up")
    bind("Super+Shift+Right",     "move-window-right")

    // Screens: up to four windows each
    // bind("Super+Shift+Space",  "swap-on-screen")            // the window changes places with the next one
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
    bind("Super+S",               "next-layout")               // the screen's next layout
    bind("Super+Space",           "next-keyboard-layout")      // the keyboard's next layout (with grp:win_space_toggle above: unbind this)
    bind("Super+V",               "clipboard")                 // the clipboard's history
    bind("Super+Shift+V",         "float")                     // the window floats, and back
    // bind("Super+W",            "swallow")                   // the terminal hides behind what it started
    // bind("Super+Alt+T",        "next-in-stack")             // windows on the same tiles (the free wall)

    // Monitors: each has a wall of its own
    bind("Super+Alt+Left",        "focus-monitor-left")
    bind("Super+Alt+Right",       "focus-monitor-right")
    bind("Super+Alt+Up",          "focus-monitor-up")
    bind("Super+Alt+Down",        "focus-monitor-down")
    bind("Super+Shift+Ctrl+Left", "window-to-monitor-left")    // it keeps its size
    bind("Super+Shift+Ctrl+Right", "window-to-monitor-right")
    bind("Super+Shift+Ctrl+Up",   "window-to-monitor-up")
    bind("Super+Shift+Ctrl+Down", "window-to-monitor-down")
    // Walls: a separate wall per digit; Super+0 is wall 10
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

    // The layer above the wall (specialWorkspace above)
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

    // Keys you may like too: remove the // in front of the lines you want.
    // bind("Super+C",            "close-window")
    // bind("Super+Backspace",    "close-window")
    // bind("Super+R",            "launcher")
    // bind("Super+M",            "logout")
    // unbind("Super+S")                                       // a key of newm's taken away

    // Or with code of your own inside { }:
    // "Super+Shift+Return"("A terminal in my projects") { launch("foot -D ~/projects") }
}
