# Changelog

All notable changes to newm on Caulis are written down here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

newm has no tagged releases yet (the Nix package calls itself 0.1.0). The sections below were
reconstructed afterwards from the Git history: they are grouped by date and by the
[Caulis](https://github.com/AristarkhKenebas/caulis) version newm moved to, not by releases.
From now on every change people would notice gets a line under [Unreleased] in the same change.

## [Unreleased]

### Added
- Programs can press keys for you through Caulis' new virtual keyboards (wtype, wvkbd, macro keys that type exact text whatever the layout). The first time a program tries, a card asks *May … press keys for you?*; keys it sends before the answer are dropped, and none reach the lock screen or newm's own keys. `permissions { rule("wvkbd", "virtual-keyboard", "allow") }` lets one through without asking.

### Fixed
- `keyboard { repeatRate, repeatDelay }` accepted values the seat refuses (up to 1000 a second, 1 to 10000 ms), which could stop newm at its start; they are now kept to 0 to 100 a second and 100 to 2000 ms.
- The launcher's counts and the exported colours (`colors.css`, `colors.json`, the terminal files) were rewritten in place, so a crash halfway left them cut short and a program watching `colors.css` could read half a file; they are now written whole.
- The Java that compiles `config.kts` had no memory limit (a quarter of the computer's) and went on after newm ended or restarted; it now has at most 1 GB and is stopped with newm.
- A flood of notifications with big pictures could fill newm's memory, every picture waiting its turn; at most 4 are made at a time, and the picture of one more is left out.
- A tray icon that sent its change signals hundreds of times a second had all its properties read again for each, its picture converted on the compositor's thread; reads of one icon now wait for each other at least 100 ms apart, and pictures are made on the icons' threads.
- A gesture started over D-Bus (`org.newm.Gestures`) whose program never ended it (it crashed, or was never meant to) kept every key for itself and redrew the screen 60 times a second for good. Such a gesture now ends after 2 seconds without an update; only the program that started it can move or end it, and values that are not finite numbers are refused.
- `newm cmd inhibit-idle` was one switch for everyone: a killed caller kept the screen from locking until newm restarted, and the first of two callers to finish let it lock under the other. Each caller now holds a lease of its own, renewed every 10 seconds and gone 30 seconds after its caller is.
- A `config.py` function that hung made every later call wait 5 seconds again, and loading it could wait 15 seconds, longer than the watchdog's 10: its Python is now stopped at the first call that does not answer (a reload starts it again), and a load waits at most 8 seconds.
- Settings first asked for on a warm-up thread could be lost from the registry, or a reload could fail halfway, as the registry was not safe between threads.
- A `config.lua` with a table that holds itself (the usual `Theme = {}; Theme.__index = Theme`) kept newm from starting at all: such a part is now left out with a warning, and a configuration that nests without end is reported like any other mistake.
- The niri import ran `spawn` arguments through the shell joined by spaces, so `spawn "sh" "-c" "grim -g \"$(slurp)\" - | wl-copy"` ran something else; each argument is now quoted as needed. `newm cmd niri-import` and `include` read only regular files up to 1 MiB (a pipe or `/dev/zero` held the compositor or ran it out of memory).
- Under `dev/newm-dev`, a newm that crashed (or was ended by the watchdog or the out-of-memory killer) while the screen was locked came back unlocked. newm now keeps a mark (`$XDG_RUNTIME_DIR/newm-locked`) while the session is locked, by its own lock screen or a locker program, and a restart after a crash with that mark locks at once; newm-dev clears it when it starts.
- Any program could rewrite newm's own permission question (a screen capture asking "allow?") with `Notify`'s `replaces_id` and choose the key its button answers with, or close it with `CloseNotification`. newm's questions are now never replaced or closed over the bus, and one that leaves the history unanswered (too many notifications, read by the focus) is answered "no" instead of waiting for good.
- `notifications.takeOver = "stale"` closed any notification daemon started before newm or showing on another display, so starting newm while GNOME, KDE or another newm still ran on another console killed that session's shell or daemon. Now only a daemon whose display no compositor listens on any more is closed (on newm's own socket name, one started before newm).

### Changed
- Runs on Caulis 0.1.13 (see [its changelog](https://github.com/AristarkhKenebas/caulis/blob/main/CHANGELOG.md#0113---2026-12-03)).
- Orrery: planets really turn on their axes, smoothly, with sharper surfaces (`shaderValues` `"spin"`; 0: still and drawn once).

### Changed
- The starting `config.kts` is shorter and better ordered (402 lines instead of 698; what people change most, the rest in the docs) and quiet: a still picture (`mode = "static"`), no moving wallpaper, no blur (`topBar { blur = false }`, no blur on terminals), menus give their memory back after 30 s. Existing configurations are not touched.

### Added
- The Orrery look (`theme = "orrery"`, the ready configuration `orrery`): a night sky different at every start, with planets, rings, moons, nebulae, twinkling stars, glowing dust, a meteor or a satellite now and then, at about 0.6% of the pixels a full-screen 30 fps shader redraws; deep indigo with muted violet, teal and warm stars, its colours in one file. A thin see-through bar (`style = "thread"`), the walls as small worlds with a moon per window (the module `orbits`), a thin soft focus border.
- `newm theme apply|status|revert`: your terminal, shell and editors in a theme's colours, opt-in, with new files of their own, one marked line in your files only where needed, a dated backup and a manifest; `revert` undoes exactly that (foot, Alacritty, Ghostty, kitty, WezTerm, fish, starship, bash, zsh, Neovim, Vim, VS Code, VSCodium, Zed, Helix, GTK, btop, bat, tmux, fuzzel, cava). See docs/en/app-themes.md.
- Themes in a folder: `~/.config/newm/themes/<name>/` with `palette.toml` (named colours and what each is for), `theme.json`, `wallpaper.glsl`, `border.glsl`; a theme from a folder can set only looks and never runs anything.
- `background { seed, movingParts, movingPartsFps, movingPartsEvery }`: another picture of the same shader at each start or always the same; small things moving over a picture kept whole.
- The notes of the starting `config.kts` in German and Spanish (machine translations, corrections welcome), following the system's language; a language more is a file more. `docs/README.md`: the languages and how to add one. `docs/de/getting-started.md`, `docs/es/getting-started.md`.
- A new README with a gallery of all sixteen ready looks, and new pictures everywhere: every older picture of the dragon's eye (banner, wallpaper previews, screenshots) is replaced by the current shader.
- Four more ready configurations: `monk` (the keyboard only), `voyage` (a laptop's battery), `vista` (a big or ultrawide monitor), `carnival` (loud colours, a live wallpaper).
- `background { keptSeconds, settleSeconds, maxKeptSize }`: what a moving wallpaper with a moving part keeps, how long and how big (600 s, 0.3 s, 2 times the monitor); fixed numbers before.

### Fixed
- A window sent to a new wall stayed at half its size in a corner: the new wall's view began zoomed out.
- `animations.keepSpeed` works in config.json and config.lua too, not only `keep_speed`.
- A key typed on the lock screen right after Enter, before the next frame, brought the password just sent back into the field, so the next Enter sent a wrong one (counted by pam_faillock). The field now starts empty for that key.
- The looks dawn, drift, plain, ribbon and harbor have all the default keys now: Alt+Tab, Super+Tab back to the window before, Super+Z, Super+S, Super+Space for the keyboard, Super+Ctrl+digit, Super+[ ].

- Going to a new wall could lose that wall's state: errors without end, no keys working.
- A change of wall counts its time from its first frame, so a late first frame no longer skips the way.

### Added
- `newm cmd log` shows the log's last lines, also with no newm running: `log 200`, `log problems`, `log follow`, `log path`. Levels change as `log input=3 bar=2`, `input=reset`, `reset`, `all=2`; `log levels` lists them. **Changed**: `newm cmd log` alone used to list the areas; that is `log levels` now. `log input 3` still works.
- `newm cmd report` writes a bug report in one file, also with no newm running: versions, the configuration's path, the last crash report, the state and the logs, with secrets, home folders, user and computer names, addresses, window titles and Wi-Fi names taken out. `with-config` adds the configuration, `-` prints it.
- Crash reports in `~/.local/state/newm/crashes` for an exception nothing caught, a failed start, a stuck newm and a crash of Java itself; the next start shows a card with the path.
- `log { }`: `level`, `areas`, `fileLimitMb`, `fileKeep`, `fileLevel`, `crashReports`, `crashReportLines`, `crashReportsKept`, `crashCard`. The log file now has a size limit and level 2 by default, so what came before a crash stays on disk.
- `compositor { stallWarnMillis }`: the loop busy for 1 s is logged as a problem, with what it was.
- A hint for the frequent mistakes in a configuration (a typo, a bracket, a value of the wrong kind, JSON, Lua, a colour, a key, a path), and under the cards of problems.

### Fixed
- Many failures that were silent are logged now, saying which window, key, overlay, monitor or file: a broken curve, a wrong time format or quiet hours, an unreadable launcher history or session file, a window that could not be placed, a failing `newm cmd`.
### Added
- The Dock, `dock { }` (config.kts, config.json, config.lua): pinned and running programs with icons at an edge of the screen, in newm's own look. A click goes to a window or starts one, icons grow under the pointer, dots say what runs, an icon bounces while its program starts, the right button lists its windows, it can hide itself. Windows tile in what is left, with screens and walls as always. Off by default; nothing runs while it is off, nothing draws while nothing changes. Needs a rebuild against the newest Caulis (`Widget.takesPointerAt`).
- Five new ready configurations, each a folder: `dawn` (a still picture), `drift` (a moving wallpaper at low cost), `plain` (no wallpaper), `ribbon` (one bar from edge to edge), `harbor` (a thin menu bar and the Dock).
- `background { color }` and `background { gradient; gradientAngle }`: no picture to read or keep. A relative `path` is read from `~/.config/newm/`, so a look with its picture is one folder.
- The bar's module `app`: the focused program's name, in bold. `tr("...")` in config.kts: a text in the system's language.

### Changed
- A moving wallpaper waits while walls change (`walls { holdWallpaper }`), so the change gets every frame.
- The `dragon-eye` wallpaper costs a fraction of what it did: what stands still is drawn once and kept, only what shows in the eye's opening is drawn anew, 10 times a second while the pointer rests and at `fps` while it moves; a blink draws the lids and the skin round them. To get there the head, the lids, the sky and the mouth's fire stand still between blinks: the iris and the slit go on breathing. `background { keepStill = false }` brings back the old way. Needs the Caulis this was built with: rebuild both. Other settings: `movingArea`, `movingQuietArea`, `restFps`, `movingBurst`, also for shaders of yours. It keeps one picture on the GPU: 9 MB at 1920x1200 with `mode = "static"`, 21 MB with `"follow"`.
- Needs the Caulis of the same round (`Curve.SETTLE`, `Curve.carried`, `WindowDirector.closing`), not yet published: rebuild with it.
- `preset = "newm"` is one family now: what moves settles softly in 300 ms (`curve = "settle"`, was a straight line; `curve = "linear"` brings it back), what comes eases out, what goes melts away in 180 ms. Walls, the launcher and special workspaces move like the rest.
- A new animation keeps the speed things had (`animations { keepSpeed }`): turning back is a curve, not a corner. Also after fingers lift. A curve that bounces now really bounces a window's place.
- The focus border glides to the next window by default (`focus { animateOnChange }`), and fades as the launcher or the clipboard comes and goes, instead of vanishing.
- A gesture during an animation, or during the last gesture's snap, is taken at once instead of waiting or being lost. Keys do not wait for a closing window or a leaving overlay either; an animation starts within the frame asked, not up to 33 ms later.
- A snap after a gesture takes 0.12 to 0.4 s, however far the throw.
- A floating window goes to the size asked, and a program's new picture on the way changes where it goes, instead of a jump at the end; any floating window follows its program's own resize.

### Added
- A closing window's last picture fades away (the animation `windowClosing`, 180 ms) instead of vanishing.
- `animations { slowdown }`: all animations this many times as long, to look at them closely.

- **New default keys and behaviour, made for daily use.** Everything is a setting, and a configuration of your own keeps what it sets; what you did not set follows the new defaults. The model: a digit chooses a wall, a wall is a canvas of screens, windows arrange themselves, Super+arrow walks, Shift carries the window, Ctrl sizes it.
  - A screen holds four windows in a grid (`screens { windowsPerScreen = 4; layout = "grid" }`; was 2, columns). To keep the old: set those two.
  - A dialog floats over its window, a viewer of the same program goes below it (`windows { childPlacement = "auto" }`; was `"below"`).
  - The digit of the wall you are on goes back to the wall before (`walls { backAndForth = true }`; was false).
  - In the shipped configurations: Super+Space is the keyboard's next layout (was the screen's next layout, which is on Super+S now); Super+Shift+Space is free; Super+T opens a terminal (`next-in-stack` has no key); Super+Tab goes back to the window before (`next-window` has no key, Super+Shift+Tab is `previous-window`). Your own config.kts is not changed: copy the lines you want from the template.
  - The bar shows the walls on its left (`topBar { left = listOf("window") }` for the old).
- A change of wall from the overview: the wall going away stays small until it is out of sight, its windows no longer grow to full size and vanish.
- `background { mode = "fit" }`, which the ready configurations use, now means what they say: the picture stands still. Before it fell back to moving and zooming with the view, big and blurred.
- A power mode the system refuses says so in a card, instead of only in the log.
- The lock screen has `preset = "spread"`: its parts over the whole screen, not in a heap.
- The keys' help (Super+/) is new, made for a hundred keys and more: groups with their counts beside the list, one
  line per thing with its keys at the right, a search that ranks what it finds and understands the other keyboard
  layout, the arrows, Tab and Enter (which does what the line says). Hold Super and press a key to see what it does:
  nothing happens, its line is found. It fits any screen and scale. `keysHelp { }` has its settings, and lines of your own.

### Added
- `recent-window` (Super+Tab, Alt+Tab): back to the window before, across screens, walls and monitors; a modifier held, each press goes further back, the order counting once it is let go.
- `maximize-window` (Super+Z, Super + wheel click): the window on its whole screen with the bar still there, its neighbours waiting behind; ends by itself when the screen's windows change and when a neighbour gets the focus (`screens { maximizeEndsOnFocus }`). Without screens it fits the view to the window.
- `even-windows` (Super+Ctrl+=): the screen's windows in even shares again. `next-keyboard-layout` (Super+Space).
- Super+arrow with no window that way takes one step onto an empty screen, and a new window opens there; left alone nothing stays of it (`screens { walkOntoEmpty, walkHint }`).
- Keys: Super+Ctrl+digit sends the window to a wall and you stay (`window-to-wall-silent`), Super+[ and ] go along the walls, with Shift the window goes too, Alt+F4 closes.
- Without a line of yours: Super + wheel goes along the screens, with Shift the window goes along, with Ctrl the view zooms, its click makes the window whole; four fingers sideways go along the walls (`gestures { wallSwipe }`).
- `screens { layoutHint }`: a screen's new layout is named for a moment. `windows { focusAfterClose = "recent" }`: closing a window gives the focus to the window of its screen you were in before (`"nearest"`: as before). `windows { focusRemembers }`: of several windows that way, a key goes to the one you were in last.
- Numbered walls: `Super+1..9,0` each go to a wall of its own (as Hyprland's workspaces), `Super+Shift+digit` sends the window there, `Super+Alt+digit` brings that wall onto this monitor. `walls { digits = "screens" }` makes a digit a screen of the wall you are on instead. Hidden walls are not placed or drawn, their programs hear they are not seen, empty ones are forgotten. The bar's `wall` module shows the numbers.
- `preset = "niri"`: scrolling columns, a stack of walls per monitor, niri's keys and animations, all adjustable; `niri { configKdl }` and `newm cmd niri-import` take the main settings of a `config.kdl`. New template `niri`.

### Changed
- **Breaking for keys:** `fit-window` moved from `Super+0` to `Super+Shift+F` in every template (a config that binds `Super+0` itself keeps working as it says; add the digit keys from the template to have walls).

### Fixed
- Monitors of different scales: the screen's rounded corners no longer close each other's pictures every scene (black or wrong squares in the corners).
- A focus border no longer shows on the monitor beside a window sliding off its own; none is left on another monitor's window when an empty one is focused.

### Added
- The mouse: every button and wheel can be bound, with any keys held: back, forward, the gesture button, the wheel's click, the side wheel left and right, any `BTN_` code. `mouse { bind("Super+WheelLeft", "previous-screen"); click(...); longPress(...); gesture("MouseTask") { left(...); right(...); click(...) } }`, or `mouse.bindings` in config.json and config.lua. Each binding says whether the program gets the press as well (`pass = true`). See the guide's page on the mouse. Needs a rebuild against the newest Caulis.
- Usual mouse bindings (`mouse { defaults = false }` turns them off): Super + side wheel goes along the screens, with Shift the window goes along, with Ctrl it gets narrower or wider; Super + the thumb buttons go along the screens too. Without Super the side wheel and the thumb buttons stay the programs'.
- A radial menu at the pointer: the action `radial-menu` on any button or key, 4 to 8 items (`radial { item("Terminal", "terminal", icon = "terminal") }`, per program with `forApp`, plugins through `RadialItems.add`). Move towards an item and let go; a quick flick does not even draw it; let go in the middle and the wheel, the arrow keys or a click choose. Off until bound; nothing of it exists until it first opens. Animations `radialIn`, `radialOut`, `radialSelect`.
- `newm cmd input watch`: says which mouse button or wheel was used and what it is called, to bind it, or to see whether a button sends anything. Typing keys are not named, nothing goes to the log, and nothing is listened to while locked.
- Plugins. A file in `~/.config/newm/plugins/` adds to the running newm: Lua files (sandboxed, reload on save) or jars in Kotlin or Java (full access; **a jar runs with your rights and is not sandboxed**). They can add bar modules, launcher results and preview panels, a line in the power menu, menus, themes, moving wallpapers, swipes, radial menu items and lines in the keys' help, on top of everything Caulis offers (window events, input, keys, actions, commands, timers, drawings, shaders, protocols). A plugin that throws is disabled with a card, one that freezes newm is reported and interrupted and stays off at the next start, a jar that does not work leaves the one before running, and unloading takes away everything it added. `newm cmd plugin list|enable|disable|reload`, the section `plugins { }` (config.kts, config.json, config.lua, config.py), a tutorial in `docs/en/plugins.md` and `docs/ru/plugins.md`, an example of each kind in `examples/plugins/`. With no plugins nothing runs but a thread waiting for the folder to change.


### Added
- The launcher finds more: conversions in place (`10 km to mi`, `5 гб в мб`, `255 to hex`), open windows, emoji (`:fire`),
  files by name anywhere in your home (`/report`) and newm's settings (`?blur`); → on a result offers what can be done with
  it. A line at the bottom says all this while nothing is typed (`launcher { hints }`). Plugins add their own searches:
  `LauncherProviders.register`.
- The bar: a small graph beside the processor and memory (`topBar { systemGraph = listOf("cpu", "memory") }`), and a focus timer
  (module `"focus"`, action `focus-timer`, `focusTimer { }`): work with do not disturb on, then a break. Plugins add
  modules with `BarModules.register` or `BarModules.text`.
- `pywm { maxRenderMillis = 8 }` (0 by default: off): frames begin that long before the next refresh, up to one refresh less delay; a frame that takes longer shows a refresh later.
- `pywm { waitForClientGpu = true }` (off by default): a program's picture its GPU still draws waits for it, the one before staying on screen; one slow program does not make all windows stutter.
- `pywm { keepPixelsSeconds = 2 }`: bars, menus and cards at rest keep their picture on the GPU only, which saves up to 33 MB for a launcher on a 4K screen. `0` keeps it also in memory, as before.
- A second look of newm's own, Glacier: `theme = "glacier"` gives glacier blue and pale ice on a deep night
  blue across the bar, menus, cards, launcher and lock screen (and in `colors { source = "glacier" }`, the
  colours menu), a focus border of flowing ice (`focus { shader = "glacier" }`), and terminal colours in
  `~/.cache/newm/themes/glacier`. A ready configuration comes with it: `glacier/config.kts`.
- A new moving wallpaper, `background { shader = "ice-lattice" }`: a lattice of cut six-sided ice crystals that
  wake up near the pointer, rings of light from clicks, cracks of light along their edges. Its settings:
  `shaderValues = mapOf("cellSize" to 1.0, "sparkle" to 1.0)`.

### Fixed
- The screenshot chooser comes in smoothly with newm's animations on (it snapped in); it is the named animation `screenshot`.
- A window that fills the screen, made floating, no longer hangs half off the screen and under the bar: it stays around where it was, at most 80% of the screen (`view { floatShrink }`).

### Changed
- A new animation no longer waits for the one running: pressing keys quickly, the view and the windows turn towards the new place at once from where they are on the screen, without a jump (`animations { retarget = false }`: as before).
- The battery is read every 30 s instead of every 2 s while UPower runs and tells of its changes (on some laptops each read wakes the embedded controller). Without UPower it is read as often as before.
- The icon themes take about 5 MB less memory: only the folders with icons are remembered, not a list of every file.
- A desktop at rest wakes less: the bars follow what they show when it changes instead of looking five times a second (still once a second for what no event tells of), and notification cards' clock runs only while there are cards.
- Every ready configuration has every arrow set: Super+arrows go, Super+Shift+arrows move the window,
  Super+Ctrl+arrows resize it (also Super+Ctrl+H/J/K/L), Super+Alt+arrows go across monitors and
  Super+Shift+Ctrl+arrows take the window along. So do newm's built-in defaults and the
  `examples/config.lua`/`config.json` (going, moving and resizing). Already copied configurations stay as they are.

## [2026-10-31, on Caulis 0.1.9]

### Added
- A stronger glow around the focused window of a special workspace, reaching nearly the screen's edge:
  `specialWorkspace { glowSize; glowIntensity; glowColor }` (`glowSize = -1`: worked out from the room to
  the edge). On in Jadefire; elsewhere it stays as `focus { glowSize }` unless set.
- A new ready configuration, `bare/config.kts`: no bar, no panels, nothing drawn ahead, for the least memory newm can take.
- Screens are a real grid: `screens { overflow = "grid" }`, the new default. A window dragged with the
  mouse or moved by keys (Super+Shift+arrows) lands on the screen above or below too, Super+arrows go
  across screens every way, and new screens grow into a near-square arrangement around the focused one
  instead of a long row. The overview, swipes, the minimap and session restore follow; session files
  saved before keep working. `overflow = "right"` or `"down"` keeps one line of screens as before.
- A window let go in the lower part of a "grid" screen goes below the others (`screens { dropBelowFrom }`,
  0.6; more than 1: never), and the layout "grid-rows", that grid filling its rows first.
- A living glow outward from the focused window's border: `focus { glowSize, glowIntensity,
  glowColor }`. Jade waves turning to amber in Jadefire, where it is on by default and barely
  reaches the neighbours; off elsewhere. Only the ring round the window is drawn anew, as often
  as the border (`focus { fps }`).
- Jadefire for terminals in `~/.cache/newm/themes/jadefire/` while the look is on: `foot.ini` (dark and light),
  `alacritty.toml` and `terminal.env` (bat, fzf, grep and named colours for your shell). One line in
  your own configuration turns each on (docs/en/brand.md); newm never changes your own files.
- Ready configurations to choose from, written next to your own: `light` (small and fast), `calm`,
  `classic`, besides the `showcase`. See docs/en/templates.md.
- `lock { transparent = true }`: only the lock screen's parts over the wallpaper, no card; from the
  moment it locks nothing of the windows, panels or programs is drawn.
- Much more of the lock screen as settings: presets (`card`, `plain`, `left`, `bottom`, `minimal`),
  fonts, sizes and weights of the clock, date and messages, align and position, the field's shape,
  width, fill, border, placeholder and mask, the avatar and name, backdrop, blur and dim.
- Super+M: the special workspace fades in and out, a little grown, the dim behind it along
  (the animation `specialWorkspace`, 220 ms; off with animations off).
- The bar's `wall` module redrawn (still optional): a bed for the wall, windows lying on it, the
  part in view framed in the accent and gliding, its width gliding too.
- `./install.sh --deps [system]` prints the exact packages per distribution (a terminal, fonts,
  portals too), and `--deps-check` says what is missing here.
- A kit of ready parts (`newm.ui.kit`) and one set of design tokens for corners, room, type sizes,
  shadows and states: the bar, its menus, quick settings, sound, Wi-Fi and Bluetooth, notifications,
  the launcher, the keys' help, the clipboard, the on-screen display and the screenshot tool are all
  drawn from them. `ui { cornerScale = 0.5 }` and the like change them everywhere at once.

### Changed
- The focus border and glow shrink with the windows when zoomed out (the overview):
  `focus { scaleWithZoom = true; minZoomScale = 0.4 }`. Set `scaleWithZoom = false` for the old look.
- The focus border now goes along with a window being moved or resized instead of disappearing. Set
  `focus { hideWhileMoving = true }` to hide it as before.
- Java's young part of the heap is at most 16 MB (was 24): ~25 MB less at the highest when many menus open in a row.
- The package holds Skia's native code only for the processor it was built on, 12 MB less on disk (`-Pnewm.allProcessors=true`: both).
- Only the launcher and a notification card are drawn ahead after the start, not all twelve menus (`warmup { menus }` chooses; all of them as before: list them): ~50 MB less at idle for good, the other menus open some 20-80 ms slower the first time.
- With nothing drawn ahead (`warmup { enabled = false }`) the start's garbage is still given back.
- A big wallpaper picture keeps only the pixels your monitors need (half again the biggest one's long side; `background { maxSide }`: another number, `-1` all of them), and is decoded without a second copy: less memory at the start and in the GPU. Read again when a bigger monitor comes.
- The showcase configuration: four windows a screen in a grid (was two in columns), and Super+arrows
  (focus) and Super+Shift+arrows (move the window) besides Super+H/J/K/L.
- The "scales" wallpaper is drawn as the dragon-eye's scales now: overlapping, of many shapes,
  each with its own glint and iridescence, on the slow swell of a body. They are smaller at the same
  `scaleSize` (about 0.6 of what they were; use `scaleSize = 1.7` for the old size). Ripples from
  clicks stay.
- A new emblem and banner: a dragon's eye in its head, with lids, a horn and scales, clear down to
  24 pixels on light and dark pages. `docs/assets/brand/logo.svg` is simple to redraw.
- The "dragon-eye" wallpaper is now a dragon's face, not an eye floating in the dark. The iris
  and the pupil stay as they were (they still follow the pointer); around them there are heavy
  scaled lids with a wet rim, a brow ridge throwing its shadow, iridescent overlapping scales
  flowing round the eye, horns, the snout and a mouth with a little fire inside. The lids breathe
  and blink, the third eyelid sliding across first. It costs about six times as much as before
  (an estimated 6 to 15 ms a frame at 1080p on an integrated Ryzen GPU, not yet measured on one);
  `background { resolution = 0.75 }` makes that a little over half (`eyeSize` and `blink` work as
  before).
- Jadefire: tighter corners, deeper shadows, edges lit from above, a thin line of fire on what is
  chosen, levels filling from jade into amber; the focus border glides by default with the theme.

### Fixed
- The focus border stays with its window during a zoom: when the focus changes while the overview or a
  camera move is under way, the border's glide is carried along with the moving window instead of
  lagging behind it, and ends on the window. Border and glow follow the window at every frame otherwise.
- The focus border between windows: it glides on from where it is shown, also when the pointer
  moves on before it arrived, and ends exactly on the window even while the window moves (it started
  over from an old place, and jumped, when the layout moved along).
- Tests: the headless compositor tests are skipped, with the reason in the report, on machines with
  a /dev/dri but no GPU a renderer can be made on (GitHub's runners), instead of each timing out.
- Detail panels in the launcher: Right on a result opens a panel beside the list instead of
  starting it (Left or Escape go back, Enter still starts it, Tab goes through the panel's
  actions). A photo shows a quick look (decoded small, away from the compositor's thread,
  let go when the panel closes), any file its facts and "open with", a program its own actions.
  `launcher { details; detailKinds; detail("kind") { ... }; previewSize; ... }`; a kind of
  result can bring a panel of its own from `config.kts`.
- A task manager: `task manager` in the launcher or the action `task-manager` (Ctrl+Shift+Escape
  in the template). Processes with processor, memory and number, sorting, search, end task with a
  question first, graphs of the processor and the memory. A floating panel of newm's, moved and
  resized by hand, pinned to stay open; it does not tile (it is no client window). Nothing of it
  exists while closed. `taskManager { }`.
  The showcase has it on Ctrl+Shift+Escape, as the usual template.
- After a photo's quick look, graphs or the task manager the memory goes back within seconds, not a minute
  or more later: `launcher { releaseSeconds }` (3; 0: as any menu). A quick look is 768 pixels at most by
  default (`previewSize`), sharp up to scale 2.
- Graphs in the launcher: `plot cos(x)`, `y = sin(a*x)`, `r = 1 + cos(t)`, `(cos(3t), sin(2t))` or
  just `cos(2x)` make it grow; expressions and sliders on the left, the graph on the right, the
  wheel or two fingers zoom, a drag moves. Its own small parser (nothing is run), bounded work,
  drawn only on change, let go on close. `launcher { graphs { } }`; the animation `launcherGrow`.

## [2026-10-30, on Caulis 0.1.8]

### Added
- Moving wallpapers drawn by the GPU: `background { shader = "dragon-eye" }` — newm's own
  "dragon-eye" (a breathing reptile iris whose slit pupil follows the pointer), "ember-sky"
  (jade and amber curtains of light, embers gathering round the pointer), "scales" (iridescent
  scales rippling from clicks), "deep-forest" (glowing spores drifting in the mist) and "molten"
  (lava-lamp blobs) — or a GLSL file of yours, read again when saved. They move and zoom with the
  view as the picture does, are drawn only while seen and only as often as `fps` says (30; 15 on
  battery: `fpsOnBattery`), stand still after `pauseAfter` seconds without input (120) and while
  the screen is dimmed, and are drawn at half the pixels each way on screens above 2560x1600
  (`resolution`). `speed`, `intensity`, `shaderValues` (each one's own settings) and `shaderColors` tune
  them.
- newm's own look, Jadefire: `theme = "jadefire"` — jade and amber on near-black green, ember
  for what is urgent. It colours the bar, the menus, the notification cards, the compositor's
  notices and the lock screen (dark and light), gives the focus border the shader "jadefire"
  (jade flowing into amber, a spark going round, an urgent window pulsing ember) and sets the
  "dragon-eye" wallpaper; whatever the configuration sets itself wins, and a picture of your own
  stays. Only its colours: `colors { source = "jadefire" }`, also in the colours menu. Its tokens
  go to ~/.cache/newm/colors.json and colors.css for other programs. `focus { shader }` takes
  newm's own border shaders by name.
- A showcase configuration, `showcase/config.kts` among the templates (written to
  ~/.config/newm/showcase/ at the first start, its notes in Russian on a Russian system): newm
  set up to the max in the Jadefire look — the dragon-eye wallpaper, the glowing border, curves
  and springs, blur, music in a special workspace, screens, a fuller bar, a start with a fade
  and a sound. docs/en/showcase.md shows it.
- `focus { fps = 30 }`: a moving focus border (a turning gradient, a shader using time) is drawn
  anew at most so many times a second (0, the default: every frame as before); half the work on
  a 60 Hz screen. The Jadefire look sets 30.
- Several monitors: Super+Alt+arrows give the focus to the monitor that way
  (`focus-monitor-left`, `-right`, `-up`, `-down`), Super+Shift+Ctrl+arrows move the focused
  window onto it (`window-to-monitor-left`, ...). The window keeps its size (on newm's wall its
  tiles, on screens a place on a screen) and lands next to the window focused there last, as
  "compact" places a new window; its dialogs go along; a fullscreen window leaves fullscreen
  first. An empty monitor can have the focus: nothing has the keys then and a new window opens
  there. Both sets are in the template config.kts and newm's built-in keys.
- The special workspace now shows on the monitor you work on (the focused window's, or the
  pointer's): before, with newm it always showed on the first monitor.
- A window dragged past a monitor's edge (Super + drag, or the move gesture of the fingers)
  lands on the other monitor's wall where it is let go, keeping its size: on screens it takes
  the screen and place there and the screen it left closes the gap (before, its screen place
  came along from the old monitor and the old screen kept its gap), on newm's wall it keeps its
  tiles (before, it was resized to cover as many pixels as before). A drag now reaches across
  the whole view and a window beyond (before, 3 tiles at most), so zoomed out a window can
  still be dragged onto another monitor. That monitor is the one worked on afterwards.
- In the overview a window can be dragged as it is, without Super, also from one monitor's
  overview into another's (`overview { drag = true }`, the default; `dragThreshold = 8.0`
  desktop units tell a drag from a click; a click still chooses the window).
- A minimap of the wall (`minimap { enabled = true }`, off by default): a small map in a corner
  of each monitor with the screens (or tiles), the windows (the focused one in the accent
  colour) and the part in view; a click on it goes there. It shows for `showFor = 2.0` seconds
  after the view or a window moved (0: always); `corner`, `width`, `margin`, `opacity`.
- The launcher forgives typos: a letter wrong, missing, extra or two swapped still finds the
  program ("fierfox" finds Firefox), and a word's first letters do too ("gte" finds GNOME Text
  Editor). Exact matches still come first. `launcher { typos = 1 }` (0: exact only; 2: two
  letters in long words). Typing on the other keyboard layout now works both ways ("ашкуащч"
  finds Firefox, "ntktuhfv" finds Телеграм), and the programs' names, kinds and keywords in your
  language (`Name[ru]`, `Keywords[ru]`) are searched as well.
- The launcher searches more than programs: newm's actions ("lock" finds Lock the screen, also
  screenshots, the overview, reloading the configuration), the files used lately by any program
  (their names only, read only once something is typed), a calculator (`2+2*3`, `(1,5+2)^2`,
  `sqrt(2)`: Enter copies the result) and commands (`> htop` runs htop). Results come under
  headings by kind. `launcher { search = listOf(...); commandPrefix = ">"; recentFiles = 200;
  openWith = "xdg-open"; perKind = 6 }`; `search = listOf("programs")` is the old behaviour.
- Pinned and recent programs in the launcher: `launcher { pinned = listOf("firefox", "foot") }`
  shows them first, under "Pinned", and `launcher { recent = 4 }` the programs started last
  under "Recent" (off by default; kept only with `remember`).
- Launcher views: `launcher { view = "grid" }` shows pages of big icons as Launchpad (the
  arrows go across and down, Page Up/Down and the wheel turn the pages), `view = "categories"`
  shows the XDG categories beside the list (← and → go through them), and `compact = true`
  makes the rows of the list smaller. `gridColumns`, `gridRows` and `categories` (the headings
  and the XDG categories under each) are settings too. The default stays the list.
- Bar looks in one setting: `topBar { style = "solid" }` (one strip along the screen's edge),
  `"floating"` (one rounded bar in the gaps), `"minimal"` (the modules alone on the wallpaper,
  with a soft shadow), `"macos"` (a thin strip, 28 high, the clock at the right end) besides
  `"islands"` (the default, unchanged) and `"classic"`. Height, margin and corners keep their
  settings; the looks along the edge only change their defaults.
- New bar modules, each shown only where you place it: `media` (what a media player plays,
  through MPRIS: the title, play/pause, the one before and the next, a thin line of where it
  is), `cpu`, `memory` and `temperature` (read only while shown, every `systemEverySeconds`;
  a click starts a system monitor), `screens` (a dot for each screen of the wall, the one in
  view lit; a click goes there) and `weather` (wttr.in; the only module that asks the
  internet, only when placed — see the privacy note in the bars guide).
- Quiet hours for notifications: `notifications { quietFrom = "22:00"; quietUntil = "07:00" }`
  turns do not disturb on by itself every day between them (off by default). Turned off at the
  bell, it stays off until they end.
- Behind the bell each program's heading says how many notifications it has, and a program
  with many shows the newest three and "N more" (a click shows the rest):
  `notifications { groupAfter = 3 }` (0: all, as before).
- Bars on several monitors: `topBar { showOn = "primary" }` keeps the bar on the primary monitor
  only (`primaryOutput`, else the first), and `perOutput = mapOf("HDMI-A-1" to mapOf("left" to
  listOf("window")))` gives a monitor its own modules. The default stays a bar on each.
- More quick settings tiles, shown only when named in `quickSettings { tiles }`: `media` (what
  plays: play/pause and the next one), `mic` (the microphone off and on), `night_light` (the
  screen warmer through Caulis' screen shader, `nightLight = 0.4`), `airplane` (rfkill's
  state; a click runs `airplaneCommand`), `record` (a screen recording with `recordCommand`
  until the second click) and `power_profile` (through the power profiles). The default
  tiles are as before.
- `bind(...)` outside `keys { }` takes `description = "..."` too, as inside it: the words the
  keys' help shows for that key.

### Changed
- The keys' help (Super+/) lists every key that does something now, in groups (Programs,
  Windows, Screens & layouts, Monitors, Special workspaces, Overview & gestures, Mouse,
  Screenshots, Clipboard, System keys, Lock & session, your own keys): the configuration's keys
  in both forms (`"L-x"("words") { }` and `bind(...)`; a key without words is listed too),
  newm's defaults, the laptop's keys and the text consoles and quit key Caulis keeps, the mouse
  (Super+drag moves, Super+right drag resizes at the nearest corner, dragging between windows),
  the touchpad's gestures, and the keys inside the launcher, the clipboard's history and the
  screenshot chooser. Keys are written as in the configuration ("Super+Backspace"), words in
  your language (English or Russian). Typing searches it (keys, words, groups), the list scrolls
  (only the rows in sight are drawn), Esc or a click outside closes it. `newm cmd keys` prints
  the same, by group.
- newm's words follow `LANGUAGE` too (as gettext: LANGUAGE, LC_ALL, LC_MESSAGES, LANG), as the
  templates' notes already did.
- All of newm's icons — bar, quick settings, notifications, launcher, lock screen, popups — are
  one set now: Google's Material Symbols Rounded (filled), Apache-2.0 (see
  resources/newm/icons/NOTICE), instead of a mix of Lucide icons, Material ones and pictures drawn
  in code (the battery, the launcher's magnifier, the lock screen's eye). Icon names in a
  configuration's tiles and modules are Material names (`flight`, `nightlight`, `speed`); the
  names newm's icons had before (`plane`, `sunset`, `gauge`, `bell`, `moon`, ...) still work.
- Behind newm's own lock screen, programs' panels (a waybar, mako's pop-ups), menus and tooltips
  and X11's unmanaged windows are hidden as the windows are: what they show (a notification, a
  window's title) may be private. To keep them drawn: `lock { showPanels = true }` (config.json:
  `"panels": { "lock": { "show_panels": true } }`).
- The clipboard's history keeps pictures up to 64 MB in all (`clipboard { picturesTotalMb }`,
  config.json `clipboard.pictures_total_mb`; it was 256 MB, fixed). A photo kept as PNG may be many
  times its JPEG: a few of them filled newm's memory (at most 384 MB for Java) and could stop it.
- `window-to-next-monitor` / `window-to-previous-monitor` keep the window's size and place it
  next to the window focused there last (before: one tile, placed as a new window), move
  floating windows too, and take a window's dialogs along. `next-monitor` /
  `previous-monitor` to an empty monitor now make that monitor the one worked on (nothing
  focused) instead of doing nothing.

### Fixed
- `misc { swallow = true }` works: a window started from a terminal (mpv from foot)
  takes the terminal's place. It looked for windows started *by* the new window and so never
  found its terminal. A terminal server's new window (another foot of the same server) is not
  swallowing the others. The key action `swallow` is described as what it does: the focused
  terminal hides behind the program started from it.
- A swallowed terminal (hidden behind the window started from it) never gets the focus:
  moving the focus towards the window, closing a neighbour, or going through the windows in turn
  went to the invisible terminal. It now moves along with that window on the free wall too, and
  comes back where the window was when it closes; closing it while hidden no longer makes the
  screens close a gap that is not there.
- `keyboard { layouts = "us,ru" }` without `options` switches layouts with Alt+Shift, as the
  documentation says (before, only layouts found on the system did; set ones had no switch key).
  Options taken out of the configuration are gone after saving it, not kept.
- config.json / config.lua: a misspelt setting in `keyboard`, `cursor` or `input`
  (`keyboard.layout` for `layouts`) is told on screen with the settings there are, as in
  `compositor`, instead of being left out without a word.
- The bar text `wifi()` (bars/classic.kts, config.json `"texts": ["wifi"]`) no longer freezes
  the desktop: the Wi-Fi's name is asked of nmcli on a thread of its own, without a new scan and
  for at most 5 s; the bar shows the name it knows meanwhile. Before, nmcli ran on the
  compositor's thread every 10 s and its scan stopped pictures and input for seconds.
- The lock screen names the keyboard layout as the bar does (`layoutNames`): with
  `layoutNames = mapOf("ru" to "ЙЦ")` the bar showed "ЙЦ" and the lock screen "RU".
- `lock { layoutOnLock = "first" }` also holds when a lock panel program or a locker
  program (`lockProgram`, swaylock) locks the screen, as the documentation says; before, only
  newm's own lock screen switched to the first layout.

### Security
- `newm cmd restart` is refused while the screen is locked. The start script starts newm again
  after a restart, and the new newm came up unlocked: any program of the session could unlock
  the screen that way, and a restart from a script (a rebuild, an update) left the computer
  open. Unlock first, then restart.
- `newm cmd open-launcher` and `newm cmd bar <popup>` (any program can send them over D-Bus)
  do nothing while the screen is locked: the launcher and the bar's popups showed over the lock
  screen (they took no input).
- A password check still running when the screen was unlocked another way (`newm cmd unlock`)
  no longer unlocks the next lock when PAM answers late: each lock takes only the answers to what
  was typed on it.
- The Wi-Fi password dialog no longer takes the keyboard from the program you are typing
  in: NetworkManager says "wrong password" seconds after Connect, and what you typed meanwhile
  (a sudo password in a terminal) went into the dialog and, with Enter, to NetworkManager as the
  network's password. It takes the keyboard only when newm's bar or popups had it, or nothing
  did; else a click on it does.
- A window is taken for a panel program's (the lock screen's or launcher's, laid out on top of
  everything) only while that program runs, and only from the very process started: a program that
  got its process number after it ended, or an X11 window naming that number, is no panel.

## [2026-10-30, on Caulis 0.1.7]

### Added
- The screenshot chooser shows the area chosen last again (as on a Mac): press Enter (or
  Capture) to take it again at once, move or resize it, or clear it with the new clear button on
  the toolbar (shown while there is an area) or Esc. It is forgotten when the monitors change.
  Settings: `screenshots { rememberSelection = true; rememberAcrossRestarts = false;
  escapeClearsSelection = true }` (config.json/Lua: `remember_selection`,
  `remember_across_restarts`, `escape_clears_selection`).
- `keyboard { shortcutsOnLatinLayout = true }` (config.json/Lua `shortcuts_on_latin_layout`):
  key bindings work on every layout by the key they have in the first Latin layout, as in GNOME
  and KDE — with "us,ru" Super+D, Super+Shift+M and Ctrl+Alt+T work on the Russian layout too,
  for newm's own keys and Caulis's alike. A binding on the layout's own symbol
  (`"L-Cyrillic_ve"`) still wins on that layout. `false`: only the symbols of the layout in use.
- `clipboard { pasteOnLatinLayout = true }` (`paste_on_latin_layout`): the clipboard history's
  paste keys (`onChoose = "paste"`) go in the first Latin layout while the Russian (or another
  non-Latin) layout is on, and the layout comes back right after.
- Super+drag a window of a shown special workspace onto the dimmed wall around it: it comes
  back onto the wall (dropped inside, it goes back to its place).
- `specialWorkspace { cornerRadius; padding }` (config.json/Lua `corner_radius`, `padding`; -1,
  the default: as `view { }`).

### Changed
- In the screenshot chooser the first Esc clears an area shown and a second Esc closes. To close
  with one Esc again (forgetting the area): `screenshots { escapeClearsSelection = false }`.
- Windows in a special workspace look like the wall's: rounded corners (`view { cornerRadius }`),
  room around each (`view { padding }`, twice it between two), the focus border of `focus { }`,
  and the blur and opacity of `view { rules }`. They are tiled inside `gap`, centred, as big as
  `size` says.

### Fixed
- Pasting from the clipboard history (`onChoose = "paste"`) works on the Russian layout in
  Alacritty too (it matches Ctrl+Shift+V in the layout in use only), and on Dvorak/AZERTY the
  paste key is the key that types V, not the key where a US keyboard has it.
- Super+M (`special-workspace`) in the overview showed nothing (the overview hid it again at
  once): the overview now ends and the special workspace shows. Moving a window in (not
  silently) from the overview does the same.
- `from-special-workspace` did nothing when the window behind had the focus (focus follows the
  mouse took it as the pointer crossed the dimmed wall) or with the special workspace hidden: it
  now moves the focused window out, else the one focused last in the special workspace; it
  comes back onto the wall as a new window, next to the window focused before, focused.
- A stall right after login while the mouse moved ("The main loop is stuck ... quickCursor"):
  movements waiting are merged into one (Caulis).

## [2026-10-30, on Caulis 0.1.6]

### Changed
- New windows open where the wall stays compact (`windows { newPlacement = "compact" }`, the new
  default, with screens and on the free wall alike): next to the focused window, in the free
  place that keeps the windows close together and near a square, with the smallest move of the
  view. Nothing moves aside unless no place next to the focused window is free (then as few
  windows as can be). The wall no longer grows into a long row, and opening a window next to the
  bottom-left one of four no longer leaves a hole above it. On screens a full screen sends the
  new window to a neighbouring screen with room before a new screen is put in. To get the old
  behaviour back: `windows { newPlacement = "right-of-focused" }` (config.json:
  `"windows": { "new_placement": "right-of-focused" }`).
- A child window (`childPlacement = "below"` or `"right"`) takes free room below (right of) its
  window without moving anything; only when that is taken do the windows there move aside. On
  screens, a child of a window on a full screen goes to the next screen if that has room.
- Closing a window on screens (`screens { pullBack }`) now closes the gap compactly: a
  neighbouring screen whose windows all fit into the room left moves in, and nothing else moves
  (before, every following screen gave a window to the one before it). The old way:
  `screens { pullBackMode = "shift" }`.
- The menus are drawn ahead after the start on a thread of their own (`warmup { ownThread }`,
  on): newm no longer stops for ~0.1-0.4 s at a time during the first seconds after login (the
  pointer stood still meanwhile). Drawing ahead no longer scans for Wi-Fi networks, asks
  Bluetooth or the sound server, reads power profiles or runs your quick tiles' commands at
  every login. `ownThread = false` draws them on newm's own thread as before.
- The bars are made once at the start (they were made two or three times: once more when the
  first monitor was announced and again when the wallpaper had been read), and their first
  scene is composed and drawn on a thread of its own before newm shows: newm's own thread only
  puts its pixels on screen (~20 ms instead of ~0.25-0.4 s with the pointer standing still).
- A notification's card is drawn ahead too: the first card no longer stops newm for ~0.4 s.
- Less memory: Java's heap grows only once collecting takes a third of the time
  (`-XX:GCTimeRatio=2`): the start's garbage made it 130-200 MB for a few seconds, the highest
  newm used all day; now ~30-60 MB. Memory freed by the C library is given back every 2
  minutes (`compositor { trimMemoryEveryMinutes }`, was 10), and big blocks go back the moment
  they are freed (`compositor { mallocMapAboveKb }`, 256: the pictures drawn each frame had
  kept 30-60 MB in glibc's pools). Only the EGL driver for your GPU
  is loaded (with NVIDIA's and Mesa's both installed, the other one took ~20-35 MB).
- The windows kept for the next login (or by `restart keep`) are read from disk on a thread of
  their own.
- Built on Caulis's new input thread (`compositor { inputThread }`, on): keyboards, mice and
  touchpads are read on a thread of their own and the cursor keeps moving while newm is busy.

### Added
- `windows { newPlacement = "compact" }` and `screens { pullBackMode }` (`"compact"`, `"shift"`;
  config.json/config.lua: `pull_back_mode`).
- `rule(specialWorkspace = "music")` in `view { rules { } }` (config.json/config.lua rules:
  `"special_workspace": "music"`): the window opens hidden in that special workspace, as
  `windowRule { appId("spotify"); specialWorkspace = "music" }` does. Either way it opens straight
  in there, never on the wall first. The guide shows Spotify in "music" with
  Super+M / Super+Shift+M.
- `compositor { mallocMapAboveKb }` (`malloc_map_above_kb`).
- `compositor { inputThread; glVendorByDriver; keepHiddenMenusSeconds }` (also in config.json and
  config.lua as `input_thread`, `gl_vendor_by_driver`, `keep_hidden_menus_seconds`): input on a
  thread of its own; only the EGL driver for the GPU in use is loaded (~35 MB less where NVIDIA's
  and Mesa's are both installed); a menu, the launcher or the cards not shown for 60 s give their
  memory back.
- `warmup { ownThread }`.

### Fixed
- Without a sound server the log said "The volume cannot be read" again and again (every few
  seconds): the tools' own timestamps made each failure look new. The same failure is now said
  once (then only at level 3), and asked again less and less often as before.

## [2026-10-29, on Caulis 0.1.5]

### Added
- Everything Hyprland's configuration has, or a note why not: docs/en/hyprland.md maps every
  Hyprland setting, keyword and dispatcher to newm.
- `env("XCURSOR_SIZE", "24")`: environment for the programs newm starts and the session's services.
- `permissions { rule("/usr/bin/grim", "screencopy", "allow") }`: which programs may take
  pictures of the screen, see the window list, read the clipboard, show panels, lock, arrange
  monitors; "ask" shows a card (Allow / Allow until newm quits / Deny).
- `misc { }`: window swallowing (a window started from a terminal takes its place), focus on
  activation, waking the screens on input, VRR on every monitor, middle-click paste, the
  background colour.
- `windowRule { }` and `layerRule { }`: Caulis' rules for how windows and panels behave (keep
  the screen awake, ignore maximize requests, hidden from screen sharing, blur behind a launcher).
- `input { pointerSpeed; accelProfile; leftHanded; scrollFactor; scrollMethod; touchpad { };
  device("name") { } }` and `keyboard { repeatRate; repeatDelay }`.
- config.json and config.lua: `variables = { menu = "wofi" }` and `"$menu"` in any text or key.
- Videos keep the screen on however the player asks: newm offers `org.freedesktop.ScreenSaver`
  and `org.freedesktop.PowerManagement.Inhibit` on the session bus (Firefox, Chromium, Telegram;
  a program that quits lets go), follows media players that play while a window of theirs shows
  (MPRIS; music players left out), and logind's idle inhibitors (`systemd-inhibit --what=idle`).
  `energy { inhibitFrom; mprisIgnore; logindCheckSeconds }` choose. The bar shows what keeps the
  screen on (a cup by the battery, its hint, the Caffeine tile: "Firefox: video-playing").
- The lock screen shows the keyboard layout ("EN", "RU": a click switches), "Caps Lock is on",
  PAM's own words, the wrong passwords since locking and how many more pam_faillock allows, and a
  countdown while pam_faillock has the account locked (no password is taken then: one would only
  make the lock longer). An eye shows the password while held. New `lock { }` settings:
  `layoutOnLock` ("keep" or "first"), `revealButton`, `onScreenKeyboard` (a small keyboard
  following the layout, off by default), `faillock`, `faillockConf`.

### Fixed
- The screen locked while a video played: a player that began keeping the screen on after newm
  had started counting idle time (a video started a second after the click) was not heard, and
  browsers' D-Bus requests were not answered at all.
- When caffeine or `newm cmd inhibit-idle` ended, the screen dimmed, locked or suspended at once
  for the time that had passed meanwhile; the idle time now counts from the end.
- Enter on the lock screen while a password was being checked threw away what had been typed;
  it stays now, to be checked with the next Enter.

### Changed
- The starting config.kts is laid out as Hyprland's: your programs (`val terminal`,
  `fileManager`, `browser`, `menu`, used by the keys), monitors, environment, autostart, look,
  input, gestures, layout, window rules, workspaces, permissions, misc, and the keys last.

## [2026-10-29, on Caulis 0.1.4]

### Changed
- Built on Caulis 0.1.4, fetched from Maven Central or Caulis' own Maven repository on GitHub
  Pages; the Nix dependency list covers both.
- Programs are started through Caulis, so starting programs keeps working after the system
  updated Java while newm runs.
- The sound control never disappears from the bar; the quick settings and notification buttons
  are always in the bar.

## [2026-10-29, on Caulis 0.1.3]

**Changed defaults:** window placement is newm's original again. If you liked the newer behaviour,
set it back in `config.kts` (`fillFirst`, `resizePushes`, `crispResize`, `fitDrawnSize`, and
`windows { newPlacement, childPlacement }`; see "Your configuration"). The starting `config.kts`
now turns newm's animations on (`animations { preset = "newm" }`); an existing config keeps
what it says.

### Added
- newm as greetd's login screen: its own lock screen asks for the user and password (docs and a
  NixOS option; works with any greeter user).
- Key bindings written as you say them (`"Super+Shift+Q"`, `"Ctrl+Alt+T"`, any case), actions by
  name (`bind("Super+B", "launch", "firefox")`, `unbind(...)`), ready-made sets, and
  `newm cmd keys` to list the keys bound now. newm's old way (`"L-q"`, `"L-S-h"`) still works.
- `windows { newPlacement, childPlacement, returnFocusToParent }`: dialogs and other child windows
  open below their parent by default, and closing one gives the focus back to its window.
- A full starting configuration, translated (English and Russian).
- A CC0 wallpaper and new screenshots.

### Changed
- newm starts inside `dbus-run-session` when there is no session bus.
- The screenshot tool starts on choosing an area.
- Less memory and CPU while idle (from Caulis 0.1.3, which also fixes terminals that could not start).
- The JDK AOT cache is used only for the compositor itself.
- Nix: newm is built with its own pinned Gradle (`nixpkgs-gradle`; never make it follow your
  nixpkgs); dependencies are updated with `nix run .#update-deps`; libstdc++ is in the wrapper.

## [2026-10-27, on Caulis 0.1.2]

**Changed defaults:** animations are off by default; `animations { preset = "newm" }` brings
newm's look back, or turn on each animation by name as in Hyprland.

### Added
- A real lock screen on Caulis' internal lock, with PAM working through NSS.
- A notification server of newm's own.
- Configurable animations with a `newm` preset.
- Autostart, a smooth startup (with a JDK AOT cache) and an optional startup sound.
- A special workspace, border gradients and shaders.
- Session restore (`restart keep`) without saving secrets.
- The overview follows the pointer; floating windows keep their size; a `log` command.
- A Nix package with a dependency list for offline builds and `flake.lock`.

### Fixed
- Review fixes: the lock screen covers menus, the unlock command is off, configuration loading,
  clipboard size limits, greetd, the bar and the layout.

### Security
- The lock screen can no longer be bypassed by menus over it or by an unlock command.
- The clipboard history has size limits.

## [2026-10-26, on Caulis 0.1.1] - the Kotlin port

newm rewritten in Kotlin on Caulis, one to one in how it behaves. The Python code is kept in
`legacy/` for reference.

### Added
- The port itself: the endless wall of tiles, views, layout, overview, gestures (three fingers to
  move, four to zoom), widgets, D-Bus endpoint and `newm cmd`, authentication via PAM.
- The old newm's `config.py` still works, reloaded on save, with mistakes shown on screen.
- `config.kts` as the main configuration, with a starting config that looks like newm's
  screenshot; also JSON and Lua.
- A new bar of islands: wall map, window, clock with calendar, tray with menus, Wi-Fi, Bluetooth,
  sound (with device picker), battery, power, keyboard layout, and Android-style quick settings.
- Built in: lock screen, launcher, screenshots, clipboard history (Super+V), the keys' help
  (Super+/), caffeine, power modes, hibernate.
- Window handling: resizing pushes neighbours, scratchpads, side-by-side, a finer grid for
  smaller windows, crisp resizing, programs with a smallest size drawn in their tile's shape,
  Super + left/right drag moves and resizes, `restart keep` reopens windows in their places.
- SVG and static wallpapers, soft shadows, light or dark colour scheme kept across starts.
- A Russian translation of newm and its documentation (`docs/en`, `docs/ru`).
- `install.sh`, a start script that finds a new enough Java, a development session
  (`dev/newm-dev`), the `displays` and `full-redraw` commands.
- Fixes for several issues left open in the original newm, and adopted unmerged upstream pull
  requests (`cycle_views`, `move_prev_view`/`goto_view`).

### Changed
- Frames are drawn only when something moves; animations run in the compositor.

## Before the Kotlin port (Python newm)

newm was created by Jonas Bucher ([jbuchermn/newm](https://github.com/jbuchermn/newm)) in Python
on pywm and wlroots, with contributions from Atharv Gupte, Crag, Beni Cherniavsky-Paskin and
others. Its history (2018 to 2023) is kept in this repository. A few milestones:

- **2018:** started as pywm (a wlroots compositor in C) with a Python window manager: XWayland,
  widgets, HiDPI, the first touchpad gestures.
- **2021, v0.1:** panels, configuration in `config.py`, a lock screen with PAM, blur;
  pywm moved into its own repository; packaged for the AUR.
- **December 2021, v0.2:** pywm's workspaces, monitor configuration, virtual outputs.
- **May 2022, v0.3:** focus borders, a D-Bus endpoint for commands and authentication, touchpad
  gestures behind a gesture provider, `newm.helper` for backlight and similar, window swallowing,
  a display-manager session entry.
- **October 2022:** the last code changes; the original project is no longer maintained.

[Unreleased]: https://github.com/AristarkhKenebas/newm/compare/c734841...HEAD
[2026-10-29, on Caulis 0.1.4]: https://github.com/AristarkhKenebas/newm/compare/3c83df5...c734841
[2026-10-29, on Caulis 0.1.3]: https://github.com/AristarkhKenebas/newm/compare/26682c1...3c83df5
[2026-10-27, on Caulis 0.1.2]: https://github.com/AristarkhKenebas/newm/compare/7e247e1...26682c1
[2026-10-26, on Caulis 0.1.1]: https://github.com/AristarkhKenebas/newm/compare/d120fcc...7e247e1
