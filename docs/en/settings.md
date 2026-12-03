# Every setting

**English** · [Русский](../ru/settings.md)

The `config.kts` newm writes lists the common settings with a note on each. This page is the
whole reference. A setting you leave out has the default shown here; the starting
`config.kts` sets some of them differently (it is the one you have, so read it there).

In Lua and JSON the names are the same, in snake_case (`cornerRadius` → `corner_radius`,
`topBar` → `top_bar`; one exception: `numLock` is `numlock`). `newm cmd config` prints every
setting in use.

## Top level

| Setting | Default | What |
|---|---|---|
| `animTime` | `0.3` | how long moving and zooming take, seconds (the animations' global time; they run only when on) |
| `blendTime` | `1.0` | fading in at the start and out at the end, seconds (the animations `startup`, `quit`) |
| `animations { }` | off | every animation, Hyprland-like: `preset = "newm"` (newm's usual look), `enabled`, `millis`, `curve`, `curve(name, …)`, `spring(name, …)`, `animation(name, enabled, millis, curve, style, speed)`, `on(name)`, `off(name)` — see [Animations](animations.md) |
| `theme` | unset | a look of newm's own, all at once: `"jadefire"` — jade and amber on near-black green, ember for what is urgent: the colours of the bar, menus, cards and lock screen, the focus border's shader `"jadefire"` and the wallpaper `"dragon-eye"`; what you set yourself wins (a picture of your own keeps its place). See [the Jadefire look](brand.md), or `"glacier"` — glacier blue and pale ice on a deep night blue. |
| `cornerRadius` | `18` | the screen's own corners rounded, pixels (0: square) |
| `lockOnWakeup` | `true` | lock before the computer sleeps (sleep waits for the lock screen, see `lock { sleepWait }`) and when it wakes up |
| `colorScheme` | `"auto"` | `"dark"`, `"light"`, or `"auto"`: the quick settings' last choice (dark until one) |
| `language` | `"auto"` | newm's menus: `"auto"` (the system's), `"en"`, `"ru"` |
| `enableUnlockCommand` | `false` | `newm cmd unlock` unlocks without the password: only on a computer for testing |
| `greeterUser` | `"greeter"` | the user greetd runs its greeter as (newm as a login screen, see [newm as the login screen](greeter.md)); started by greetd, newm knows it is the greeter by greetd's socket whatever the user is called |
| `greeterCommand` | this newm | what greetd starts once the greeter let a user in; its words are split at spaces (no quotes: a path with spaces needs a script of its own) |
| `timeFormat` | `"HH:mm"` | how a time of day is written (java.time: `"h:mm a"`): the notifications' history, the lock screen, the clipboard |
| `terminal` | `$TERMINAL`, else the first installed (alacritty, foot, kitty, ...) | the terminal newm opens: the `"terminal"` action, `defaultTerminal()`, programs that run in one (Terminal=true); `"foot"`, `"kitty -1"` |

## background { }

| Setting | Default | What |
|---|---|---|
| `path` | `"resource:wallpaper.jpg"` | the picture (`"~/Pictures/wall.jpg"`; an SVG stays sharp; a relative path is from `~/.config/newm/`); `""` for none |
| `color` | `""` | one colour instead of a picture (`"#2e3440"`): no file at all |
| `gradient`, `gradientAngle` | none, `160` | colours running into each other instead of a picture (`listOf("#1f2430", "#39435a")`), which way in degrees (0 up, 90 right, 180 down). Wins over `path` and `color`; `shader` wins over it |
| `mode` | `"follow"` | `"follow"`: moves and zooms with the view; `"static"`: stands still |
| `anim` | `true` | `false` is the same as `mode = "static"` |
| `timeScale` | `0.15` | how quickly it follows, seconds (the animation `backgroundMove`) |
| `maxSide` | `0` | how many pixels of the picture are kept along its long side: `0` half again the biggest monitor's (sharp as it moves and zooms; read again when a bigger monitor comes), a number at most that, `-1` all of it |
| `shader` | `""` | a moving wallpaper drawn by the GPU instead of the picture: newm's own `"dragon-eye"`, `"ember-sky"`, `"scales"`, `"deep-forest"`, `"molten"`, `"ice-lattice"`, or a GLSL file of yours (`vec4 wallpaper(vec2 at)`, read again when saved); it moves with the view and answers the pointer and clicks |
| `fps`, `fpsOnBattery` | `30`, `15` | how often it is drawn anew a second, and on battery (`0`: as `fps`); only while it is seen |
| `pauseAfter` | `120` | it stands still after so many seconds without input (`0`: never), and while the screen is dimmed |
| `resolution` | `0` | how sharp: `1.0` every pixel, `0.5` half each way (a quarter of the GPU's work); `0`: 1.0 up to 2560x1600, 0.5 above |
| `keepStill` | `true` | what stands still is drawn once and kept, only the part that moves is drawn anew (for shaders with a moving part: dragon-eye, or yours with `movingArea`). It keeps one picture on the GPU, 4 bytes a pixel: 9 MB at 1920x1200 with `mode = "static"`, 21 MB with `"follow"`. `false`: every pixel for every frame |
| `movingArea` | the shader's | the part that moves: `listOf(x, y, width, height)`, 0..1 of the picture. dragon-eye's comes from `eyeSize`; a file of yours has none until you say. Your shader must stand still outside it: multiply what moves by `movingFade(at, width)`, or the edge shows |
| `restFps` | `10` | with a moving part, while the pointer rests: frames a second (`0`: as `fps`) |
| `movingBurst` | the shader's | full pace for a moment: `listOf(every, seconds)` of its time (dragon-eye: its blinks) |
| `movingQuietArea` | the shader's | all that moves outside bursts, inside `movingArea`: `listOf(x, y, width, height)` (dragon-eye: the eye's opening) |
| `seed` | `"random"` | another picture of the same shader (`float seed` in its code, 0..1; `orrery` chooses all it shows from it): `"random"`, another each time newm starts (saving the configuration keeps it), or a number, always the same. Each monitor has its own |
| `movingParts` | the shader's | small things moving over a picture drawn once and kept, the shader running only over their own pixels: `"orbits"` (`orrery` has it by itself), `"none"`, or places that stay, `listOf(listOf(x, y, width, height), ...)`, 0..1; your shader draws each alone, `movingPart` its number, `movingData.x` its time. See Caulis's guide |
| `movingPartsFps` | `12` | with moving parts: frames a second (`fps` does not count for them; on battery at most `fpsOnBattery`) |
| `movingPartsEvery` | `1` | with places that stay: one part in so many changes per frame |
| `keptSeconds`, `settleSeconds`, `maxKeptSize` | `600`, `0.3`, `2.0` | with a moving part: how long what is kept stays while nothing draws it (at least 1 s; drawing it again costs one full frame), how long a new size stands still before it is drawn again, and its most, times the monitor's pixels each way (4 bytes a pixel; further in it is stretched) |
| `speed`, `intensity` | `1.0`, `1.0` | its pace and its strength |
| `shaderValues` | the shader's | its own settings by name: dragon-eye `eyeSize` (0.38), `blink` (1); ember-sky `embers` (1); scales `scaleSize` (1); deep-forest `spores` (1); molten `blobs` (7); ice-lattice `cellSize` (1), `sparkle` (1) |
| `shaderColors` | the shader's | its colours: jade, amber, ember, the dark (`listOf("#3ddc97", "#f2b33d", "#e8552d", "#060908")`) |

## warmup { }

The start's work done ahead, and the memory given back after it. (Turn them off only to see
what they change: each costs a little at the start and saves a stutter later.)

| Setting | Default | What |
|---|---|---|
| `enabled` | `true` | newm's menus drawn once, off screen, a moment after the start: their first opening is quick |
| `menus` | `listOf("card", "launcher")` | which are drawn ahead: `"card"`, `"quick"`, `"volume"`, `"network"`, `"bluetooth"`, `"battery"`, `"power"`, `"calendar"`, `"colors"`, `"launcher"`, `"keys"`, `"clipboard"`. All of them keep ~50 MB more for good; the ones left out open some 20-80 ms slower the first time |
| `restMillis` | `800` | each menu is drawn ahead only once the pointer rested this long (ms): the start's other work goes first |
| `ownThread` | `true` | the menus (and the bars, before newm shows) are drawn ahead on a thread of their own, never holding the compositor (nothing they do when opened — a Wi-Fi scan, Bluetooth, sound, commands — happens then); `false`: on the compositor's thread, one a frame, as before (each holds the pointer ~0.1–0.3 s) |
| `compose` | `true` | Compose (the bar, the menus) made ready on a thread of its own while newm starts (else the bar's first frame holds the compositor ~0.7 s) |
| `collect` | `true` | after drawing ahead, Java's heap made small again: one full collection (10-50 ms, while the pointer rests) |

## view { }

| Setting | Default | What |
|---|---|---|
| `cornerRadius` | `12.0` | windows' corners, pixels |
| `padding` | `6.0` | the gap around each window, pixels |
| `fullscreenPadding` | `0.0` | the gap around a fullscreen window |
| `sendFullscreen` | `true` | programs are told when they are fullscreen |
| `acceptFullscreen` | `true` | programs may ask to be fullscreen (a video's button) |
| `floatingMinSize` | `true` | a floating window whose program asks for no size opens at its smallest |
| `borderWsSwitch` | `10.0` | how far past a monitor's edge a window is dragged before it moves to the next |
| `fillFirst` | `false` | the first window fills the screen (`false`: a quarter, zoomed out, as newm) |
| `fade` | `true` | windows fade in and out |
| `unfocusedOpacity` | `1.0` | how opaque windows without the focus are |
| `floatShrink` | `0.8` | a window made floating is at most this share of the screen, so it stays in sight (1.0: as large as it was) |
| `resizePushes` | `false` | a window made bigger by keys pushes its neighbours aside (`false`: goes over them, as newm) |
| `crispResize` | `false` | a window being resized by keys is drawn at its own size, not stretched (`false`: stretched, as newm) |
| `fitDrawnSize` | `false` | a program that drew another size than asked is drawn in its own shape inside its place (`false`: stretched to it, as newm) |
| `stickyFullscreen` | `false` | a fullscreen window stays fullscreen when the view moves or zooms away from it |
| `rules { view -> ... }` | | rules for some windows: `rule(float, floatSize, floatPos, opacity, blur, focus, specialWorkspace)`, see [Your configuration](configuration.md#some-windows-float-some-get-blur) |

## windows { }

Where new windows and a program's child windows open (see [Everyday use](using.md#where-windows-open)).

| Setting | Default | What |
|---|---|---|
| `newPlacement` | `"compact"` | a new window: `"compact"` (the free place next to yours that keeps the windows close together and near a square, with the smallest move of the view; nothing moves aside unless no place next to yours is free, then as few windows as can be — on screens: your screen, else a neighbouring screen with room, else a new screen right after yours), `"right-of-focused"` (right of yours, the windows right of it move on), `"beside-focused"` (the first free tile right of yours, nothing moves), `"end"` (right of all windows), `"original"` (newm's: the first free tile in view, row by row) |
| `childPlacement` | `"auto"` | a child window: `"auto"` (a real dialog, with a parent of its own, floats over it; a window of the same program without one, a photo viewer, goes as `"below"`), `"below"` its parent (into free room there, else what is below moves down), `"right"` of it (likewise), `"over"` it floating (as newm) |
| `focusAfterClose` | `"recent"` | the focused window closing: `"recent"` (the window of its screen focused last; none: the nearest) or `"nearest"` (as newm) |
| `focusRemembers` | `true` | a key going to one of several windows that way goes to the one focused last |
| `returnFocusToParent` | `true` | a child window closing gives the focus back to its parent (or to the window focused when it came); `false`: the nearest window, as newm |
| `childBySameApp` | `true` | a window without a parent, opened by the program of the focused window (the same connection and app id, as Telegram's photo viewer), counts as its child |
| `childBySameAppExcept` | terminals, browsers | app ids whose new windows are never children that way (`["foot", "kitty", "firefox", ...]`) |

## screens { }

The wall in whole screens: a screen is exactly the monitor's room left by the bars; it holds
up to `windowsPerScreen` windows, tiled by its layout, and the next window opens on a screen near the
focused one; the screens lie in rows and columns (`overflow`). Moving between windows of one screen leaves the view where it is; to a window of
another screen the view moves by exactly one screen. Super+arrows and Super+Shift+arrows
go and move every way; a window dragged with the mouse lands on the screen under its middle, above
and below too. Swipes snap to whole screens that exist; zooming out and the overview show them as they lie.

| Setting | Default | What |
|---|---|---|
| `enabled` | `true` | screens; `false`: newm's free wall of tiles (the original's behaviour) |
| `windowsPerScreen` | `4` | how many windows share a screen: one whole, halves, a half and two quarters, quarters; the next opens a new screen |
| `layout` | `"grid"` | `"grid"` (halves, then quarters), `"columns"` (side by side), `"rows"`, `"dwindle"`, `"spiral"`, `"master"` (one big window and strips, as i3/xmonad), `"centered-master"`, `"monocle"` (one window a screen, as the original), or one of `customLayout(...)` |
| `masterRatio` | `0.6` | the master's share (`"master"`, `"centered-master"`) |
| `masterSide` | `"left"` | `"left"`, `"right"`, `"top"`, `"bottom"` |
| `gaps` | `0` | more room between and around the windows, pixels (`view { padding }` is there anyway) |
| `overflow` | `"grid"` | how the screens lie: `"grid"` (rows and columns: new ones next to the focused screen where the whole stays nearest a square, windows dragged or moved onto any side) or one line, `"right"` or `"down"` |
| `dropBelowFrom` | `0.6` | on a `"grid"` screen, a window let go with its middle this far down the screen (0.5 to 1; more than 1: never) goes below the others: the layout becomes `"grid-rows"` until one window is left |
| `pullBack` | `true` | a window closing closes the gap it leaves, as `pullBackMode` says; `false`: the screens stay as they are |
| `pullBackMode` | `"compact"` | `"compact"`: a neighbouring screen whose windows all fit into the room left moves in (one screen fewer), nothing else moves; `"shift"`: the windows of every following screen move up one place until its screen is full again |
| `windowsUnderBar` | `false` | `true`: windows go on under the bars (newm's wall: the window above showed through the bar) |
| `cycle` | grid, columns, rows, master, monocle | the layouts `next-layout` (Super+S) goes through |
| `walkOntoEmpty` | `true` | Super+arrow with no window that way takes one step onto the empty place there, nothing focused; a new window makes its screen there, left alone nothing stays of it. Only from a screen with windows, so never further out |
| `walkHint` | `true` | a short line says the view stands on an empty place |
| `layoutHint` | `true` | a screen's new layout is named for a moment |
| `maximizeEndsOnFocus` | `true` | a neighbour on its screen getting the focus sends a window made whole (`maximize-window`, Super+Z) back to its part. A change of the screen's windows or layout always does |
| `customLayout(name, layout)` | — | a layout of your own: any `dev.caulis.tiling.Layout` (`MasterStack(ratio = 0.7)`, your own) |

A new window goes onto the focused screen, right after the focused window; if that screen is
full, onto a neighbouring screen with room (the next, then the one before), else onto a new
screen right after it (`windows { newPlacement }`: `"right-of-focused"` and `"beside-focused"`
right after the focused window on its screen, a new screen near it when that one is full;
`"end"` the last screen, `"original"` the first with room). A child window goes right after its
window; a full screen sends it to the next screen if that has room, else to a new one. Each screen can have a layout of
its own while newm runs (Super+S).

## resize { }

Resizing windows on screens: a window grows only within its screen, its neighbours there
making way; for more room zoom out first (it still stays within its screen). In the
overview nothing is resized. A screen keeps its sizes until its windows or layout change.

| Setting | Default | What |
|---|---|---|
| `quarters` | `true` | the quarter grabbed (Super + right drag) decides the corner that moves, as Hyprland; `false`: the bottom right one |
| `onBorder` | `true` | the room right beside a window, dragged without Super, resizes it |
| `borderGrabSize` | `10` | how far from a window its border can be grabbed, pixels |
| `borderButton` | `"left"` | the button that drags a border |
| `mouseButton` | unset | the button that resizes with Super held (unset: `mouse { resizeButton }`) |
| `clampToScreen` | `true` | nothing grows past its screen's edges |
| `keepAspect` | `false` | a corner dragged keeps the window's shape |
| `minSize` | `0.1` | the smallest a window gets, as a part of its screen |
| `keyStep` | `0.1` | how far Super+Ctrl+arrows move an edge, as a part of its screen |

## focus { }

| Setting | Default | What |
|---|---|---|
| `enabled` | `true` | a line around the focused window |
| `color` | `"auto"` | `"auto"` (the colours' accent), `"#RRGGBB"` or `"#RRGGBBAA"` |
| `distance` | `4.0` | how far outside the window, pixels |
| `width` | `2.0` | its width, pixels |
| `animTime` | `0.3` | how long its own glide takes (the animation `border`) |
| `animateOnChange` | `true` | the line glides to the next window |
| `urgentColor` | `""` | the border of a window wanting attention while it has not the focus (focusing it takes the wish away), as Hyprland's; `""`: none |
| `fps` | `0` | a moving border (a turning gradient, a shader using `time`) drawn anew at most this often a second; `0`: every frame of the screen (`30`: half the work at 60 Hz) |
| `shader` | `""` | a GLSL file of your own, `vec4 paint(vec2 at)`, read again when saved (see below); or newm's own `"jadefire"`: jade flowing into amber, a spark going round, an urgent window pulsing ember; or `"glacier"`: blue flowing into pale ice, a glint going round. |
| `animate` | `true` | `false`: a shader's own time (and a turning gradient) stands still |
| `glowSize` | `0.0` | a living glow outward from the border: how far it reaches, pixels; `0`: none (Jadefire: `16`). It barely reaches the neighbours when it is about `view { padding }` twice, less `distance`. Only the ring round the window is drawn anew, as often as the border (`fps`); with `animate = false` it stands still |
| `glowIntensity` | `0.8` | how strong the glow is, `0`..`2` |
| `glowColor` | `"auto"` | its colour: `"auto"` (the colours' accent; a look's waves turn to its highlight, amber in Jadefire) or `"#RRGGBB"` |
| `scaleWithZoom` | `true` | the border's distance and width and the glow's reach shrink with the windows when zoomed out (the overview); the border stays at least 1 pixel wide |
| `minZoomScale` | `0.4` | the smallest share of them that is left, `0`..`1` |
| `hideWhileMoving` | `false` | no border while a window is moved or resized; `false`: it goes along |

`color` and `urgentColor` take Hyprland's way of writing border colours too: a gradient
`"rgba(33ccffee) rgba(00ff99ee) 45deg"`, `"rgb(ff5555)"`, `"0xffaabbcc"`.

A border shader gets what Caulis gives every border shader: `at` (0..1 in the box), `time`,
`size`, `pixel`, `progress` (0..1 along the border, clockwise from the top left), `borderWidth`,
`cornerRadius`, `focused`, `urgent`, `colors[0]` (= `color`), `colors[1]` (= `urgentColor`).
A mistake in it is shown in a notice with its line, and the border is drawn in `color`
meanwhile. Three to start from:

```glsl
// A rainbow turning around the window
vec4 paint(vec2 at) {
    float hue = fract(progress + time * 0.2);
    return vec4(clamp(abs(mod(hue * 6.0 + vec3(0.0, 4.0, 2.0), 6.0) - 3.0) - 1.0, 0.0, 1.0), 1.0);
}
```

```glsl
// A pulsing glow in the configured colour (red while urgent)
vec4 paint(vec2 at) {
    vec3 base = urgent > 0.5 ? vec3(1.0, 0.3, 0.3) : colors[0].rgb;
    return vec4(base * (0.55 + 0.45 * sin(time * 3.0)), 1.0);
}
```

```glsl
// Marching ants
vec4 paint(vec2 at) {
    float dash = step(0.5, fract((progress * 2.0 * (size.x + size.y) - time * 40.0) / 16.0));
    return mix(vec4(0.1, 0.1, 0.1, 1.0), vec4(1.0, 0.85, 0.2, 1.0), dash);
}
```

## specialWorkspace { }

Hyprland's special workspaces: a layer of windows above the wall, on the focused monitor at
the screen's own place (the wall's camera does not move it), with a small tiling layout of
its own; everything behind it dimmed (and blurred). Keys: `toggleSpecialWorkspace("name")`
(`"special"` without a name), `moveToSpecialWorkspace("name", silent = false)`,
`moveOutOfSpecialWorkspace()`; in config.json/Lua the actions `special-workspace toggle [name]`,
`move-to-special [name] [silent]`, `move-out-of-special`, `move-to-workspace special:name`;
from a terminal `newm cmd special [name]`. A window moved in leaves the wall; moved out, it
comes back onto the wall as a new window (placed as a new window is: next to the window focused
before), focused. `from-special-workspace` moves the focused window out — or, with the special
workspace hidden, the window focused last in it. Super+drag a window of a shown special
workspace onto the dimmed wall around it: it comes out there too (dropped inside, it goes back
to its place). The overview shows the wall only: a shown special workspace hides when it
opens, and showing one from the overview (Super+M) ends the overview. The lock hides it too.

Its windows look like the wall's: rounded corners (`view { cornerRadius }`), room around each
(`view { padding }`: twice it between two windows), the focus border of `focus { }`, and the
blur and opacity of `view { rules }`. They are tiled like Hyprland's (dwindle) inside `gap`,
centred, as big as `size` says — a screen of its own, not part of the wall's screens. While it
is shown (and `clickOutsideHides`), the pointer passing over the dimmed wall does not take the
focus away from it.

| Setting | Default | What |
|---|---|---|
| `dim` | `0.4` | how much darker the wall behind it is |
| `blurRadius` | `0` | the wall behind it blurred this far (0: not) |
| `blurPasses` | `2` | how smooth the blur is |
| `gap` | `40` | room between it and the screen's edges, pixels |
| `size` | `1.0` | how much of the screen it takes (0.2 to 1) |
| `animation` | `"scratchpads"` | the animation its windows come and go with (off unless animations are on) |
| `hideWhenEmpty` | `true` | it hides when its last window closes or leaves |
| `newWindowsJoin` | `true` | windows opening while it is shown go into it |
| `clickOutsideHides` | `true` | a click on the dimmed wall hides it |
| `hideInOverview` | `true` | the overview hides it |
| `cornerRadius` | `-1` | how round its windows' corners are, pixels (-1: as `view { cornerRadius }`) |
| `padding` | `-1` | room around each of its windows, pixels (-1: as `view { padding }`) |
| `glowSize` | `0.0` | the glow around its focused window, how far it reaches, pixels; `0`: as `focus { glowSize }`; `-1`: nearly to the screen's edge, worked out from the room there (Jadefire). It fades with its coming and going, hides on lock, and only its ring is drawn anew, as often as the border (`focus { fps }`) |
| `glowIntensity` | `1.0` | how strong that glow is, `0`..`2` (Jadefire: `1.4`) |
| `glowColor` | `"auto"` | its colour: `"auto"` (the colours' accent; a look's waves turn to its highlight) or `"#RRGGBB"` |

### A program that always opens there: Spotify in "music"

A rule sends a program into a special workspace when it opens: it never shows on the wall,
waits there hidden, and a key shows it. Spotify, with Super+M to show or hide it and
Super+Shift+M to put the focused window there:

```kotlin
// Spotify opens hidden in the special workspace "music" (its app id is "spotify" on Wayland
// and, as X11's class "Spotify" made lower case, under XWayland: case does not matter here).
windowRule { appId("spotify"); specialWorkspace = "music" }

keys {
    bind("Super+M", "special-workspace", "music")           // show "music", and hide it again
    bind("Super+Shift+M", "to-special-workspace", "music")  // the focused window into "music"
    bind("Super+Ctrl+M", "from-special-workspace")          // the focused window back onto the wall
}
```

Or with newm's own rules, next to the others in `view { rules { } }`:
`"spotify", "Spotify" -> rule(specialWorkspace = "music")`. In config.json:
`"rules": [ { "app_id_matches": "(?i)^spotify$", "special_workspace": "music" } ]`.
`goToWorkspace = true` in the `windowRule` shows the special workspace as the program opens.

## colors { }

| Setting | Default | What |
|---|---|---|
| `source` | the colours menu's choice, else `"wallpaper"` | `"wallpaper"`, `"nord"` (the classic colours), `"jadefire"`, `"glacier"` (newm's own looks) or `"#5b8cc8"` |
| `style` | `"tonal"` | `"tonal"`, `"vibrant"`, `"expressive"`, `"neutral"`, `"monochrome"` |

## panels { }

### topBar { }, bottomBar { }: newm's own bars

| Setting | Default | What |
|---|---|---|
| `enabled` | `false` (the starting `config.kts` turns the top one on) | the bar at all |
| `style` | `"islands"` | the bar's look, one setting: `"islands"` (newm's: three see-through islands), `"solid"` (one strip along the screen's edge, no gaps, no corners), `"floating"` (one rounded bar in the gaps), `"minimal"` (the modules alone on the wallpaper, with a soft shadow, nothing blurred), `"macos"` (a thin strip as macOS's, 28 high, the clock at the right end unless you write `center`), `"thread"` (the thinnest: 26 high, see-through, its line fading out to both ends), or `"classic"` (the old newm's strip of texts). The modules are the same in each |
| `height` | `32` (`"macos"`: `28`, `"thread"`: `26`) | an island's (the bar's) height |
| `margin` | `6` (`"solid"`, `"macos"`, `"thread"`: `0`) | the gap to the screen's edges |
| `cornerRadius` | `12` (`"solid"`, `"macos"`, `"thread"`: `0`) | the islands' (the bar's) corners |
| `theme` | `"auto"` | `"auto"` (light or dark as everything), `"light"`, `"dark"` |
| `font`, `fontSize` | the system's sans-serif, `13` | the text |
| `left`, `center`, `right` | `["window"]`, `["clock"]`, `["tray", "layout", "bluetooth", "network", "volume", "battery", "notifications", "power"]` | the modules of each island (see [Bars](bars.md)) |
| `clock`, `date` | `"HH:mm"`, `"EEE d MMM"` | java.time patterns; `date = ""` for none |
| `islandColor`, `textColor`, `accentColor` | from the colours | your own colours |
| `iconSize` | `16` | the icons' size |
| `showPercent` | `true` | the volume's and the battery's percent |
| `showPassive` | `false` | tray icons that say they are idle |
| `titleWidth` | `360` | the window title's widest |
| `trayHide` | `["nm-applet", "blueman"]` | tray icons left out, by name or title |
| `menuButton` | `true` | the launcher's button first on the left (only when `left` is newm's own list) |
| `quickButton` | `true` | the quick settings' button before the power button (also in a `right` of your own, unless you place `quick` yourself) |
| `notificationsButton` | `true` | the notifications' bell before the quick settings' button (also in a `right` of your own, unless you place `notifications` yourself) |
| `layoutNames` | `{}` | the keyboard layouts' labels: `mapOf("us" to "EN")` (others: `us` EN, else the code's first two letters) |
| `outputs` | `[]` | the monitors with the bar (`["eDP-1"]`); empty: all |
| `showOn`, `primaryOutput` | `"all"`, `""` | on several monitors: the bar on each (`"all"`), or on the primary one only (`"primary"`: `primaryOutput`, else the first monitor) |
| `perOutput` | `{}` | a monitor's own modules: `mapOf("HDMI-A-1" to mapOf("left" to listOf("window"), "right" to listOf("clock")))`; a list not given is the bar's |
| `mediaWidth` | `220` | the module `media`: the title at its widest |
| `systemEverySeconds` | `2` | the modules `cpu`, `memory`, `temperature`: how often they are read (only while shown) |
| `systemGraph` | none | a small graph beside the number of these modules: `listOf("cpu", "memory")`. None: the readings are not kept at all |
| `systemGraphLength`, `systemGraphWidth` | `30`, `44` | of how many readings, how wide |
| `memoryAs` | `"percent"` | the module `memory`: `"percent"` or `"used"` (GB) |
| `temperatureSensor`, `temperatureWarning` | `""`, `80` | the module `temperature`: its sensor (`""`: the first known) and from how many °C it is a warning |
| `systemMonitor` | `"auto"` | what a click on `cpu`, `memory` or `temperature` starts (`"auto"`: btop in the terminal, else GNOME's system monitor, else htop; `""`: nothing) |
| `weatherPlace`, `weatherEveryMinutes`, `weatherUrl` | `""`, `30`, `"https://wttr.in/%s?format=%c+%t"` | the module `weather` (asks the internet, only when placed; see [Bars](bars.md)) |
| `clockHint` | `"EEEE, d MMMM yyyy"` | the clock's hint; `""` for none |
| `hintDelayMs` | `800` | how long the pointer stays before a hint shows |
| `module("name") { }` | | a module of your own: `text { }` or `command("...")`, `everySeconds` (5), `timeoutSeconds` (5), `icon`, `onClick { }`, `onMiddle { }`, `onRight { }`, `onScroll { dy -> }` (see [Bars](bars.md#modules-of-your-own)) |
| `on("module") { }` | | what `click`, `middle`, `right`, `scrollUp`, `scrollDown` do on a module (each an action or `null`; `off()`: nothing) |
| `wheel { }` | the focus moves that way | the wheel over the empty space and the clock: `up { }`, `down { }`, `left { }`, `right { }`; `off()` |
| `blur` | `true` | what is behind it is blurred |
| `texts { listOf(...) }` | | the texts of the module `"texts"` |
| `background`, `foreground` | `"#000000B3"`, `"#FFFFFF"` | the classic look's colours |

The module `app`: the focused program's name, in bold (`text { tr("Programs") }` in a module of your own says its words in the system's language). A plugin or module adds a bar module with `BarModules.register("name") { Chip... }` (Compose) or `BarModules.text("name", everySeconds = 5, onClick = null) { "words" }` (no Compose): placed by name like any other, run only while a bar shows it.

### bar { }: a bar program of your own

| Setting | Default | What |
|---|---|---|
| `cmd` | | the program (`"waybar"`): started, started again if it ends, room made for it |
| `cwd` | | the folder it starts in |
| `visibleNormal` | `true` | shown normally |
| `visibleFullscreen` | `false` | shown above fullscreen windows |

`topBarProgram { }` and `bottomBarProgram { }` take the same settings, for a bar program of
the old newm's kind (`newm-panel-basic bar`): its room is made at the top, or at the bottom.
`visibleNormal` and `visibleFullscreen` there win over those of `bar { }`. In Lua and JSON they
are `panels.top_bar.cmd`, `panels.top_bar.visible_normal`, ... next to newm's own bar's
settings.

### lock { }, launcher { }

Both can also be written at the top level: `lock { }` is `panels { lock { } }`, `launcher { }`
is `panels { launcher { } }`.

| Setting | Default | What |
|---|---|---|
| `w`, `h` | lock `0.7`, `0.6`; launcher `0.8`, `0.8` | the lock screen's size, as parts of the screen; for the launcher, a launcher program's (`cmd`) only |
| `cornerRadius` | lock `50.0`; launcher `0.0` | the lock screen's corners; for the launcher, a launcher program's |
| `program` (lock) | | a screen locker instead of newm's own: `"swaylock -f"`, `"gtklock"`, `"hyprlock"` |
| `cmd` | | a panel program instead of newm's own (the old newm's panels) |
| `cwd` | | the folder that program starts in |

newm's own lock screen:

| Setting | Default | What |
|---|---|---|
| `background`, `text`, `accent` | the bar's colours, light or dark as everything | `"#RRGGBB"` or `"#RRGGBBAA"` |
| `clock` | the top-level `timeFormat` (`"HH:mm"`) | java.time pattern; `""` for none |
| `date` | `"EEEE, d MMMM"` | java.time pattern; `""` for none |
| `showOnLock` | `listOf("clock", "battery")` | what the lock screen shows besides the password; the bar, popups, tray and notifications never show over it, and only the lock screen takes input |
| `pamService` | `"login"` | the PAM service the password is checked with (`/etc/pam.d/<name>`) |
| `checkTimeout` | `60` | seconds a password check may take before the lock screen asks again. With pam_fprintd before pam_unix in the PAM service, PAM waits for a finger first (30 s): keep this longer |
| `sleepWait` | `3` | seconds sleep waits for the lock screen (or `program`) to show before it goes on anyway (0..30) |
| `layoutOnLock` | `"keep"` | the keyboard layout when the screen locks: `"keep"` (the one in use) or `"first"` (the first of `keyboard { layouts }`, back to the one before after unlocking). Either way the lock screen shows it ("EN", "RU": a click switches) and the layout keys work there; after a wrong password typed in another layout than the first it says so |
| `showPanels` | `false` | programs' panels (a waybar, mako's pop-ups), menus and X11's unmanaged windows behind newm's own lock screen. Off (the default) they are hidden as the windows are — what they show may be private; `lock { showPanels = true }` (config.json `"panels": { "lock": { "show_panels": true } }`) keeps them drawn. newm's own bar and notification cards never show over the lock screen either way |
| `revealButton` | `true` | an eye beside the password shows it while held |
| `onScreenKeyboard` | `false` | a small keyboard on the lock screen (letters and digits of the layout in use, Shift, Backspace, the layout, Enter): touch screens, a broken keyboard |
| `faillock` | `true` | pam_faillock's state is read: after too many wrong passwords the lock screen counts down until the account unlocks and takes no password meanwhile (one would only make the lock longer). It also shows the wrong passwords since locking, how many more lock the account, and Caps Lock |
| `faillockConf` | `"/etc/security/faillock.conf"` | where pam_faillock's settings are (`deny`, `unlock_time`, `fail_interval`, `dir`) |

newm's own launcher:

| Setting | Default | What |
|---|---|---|
| `width`, `height` | `720`, `560` (smaller on a small screen) | its size, pixels |
| `top` | `0.16` | where its top is, as a part of the screen's height |
| `frequent` | `6` | how many of the programs you start most come first (0: none) |
| `remember` | `true` | which programs you start is kept (`~/.local/state/newm/launcher.json`); `false`: nothing written |
| `hide` | `[]` | programs left out, by name or .desktop id: `listOf("htop", "org.gnome.Extensions")` |
| `runTyped` | `false` | Enter with nothing found runs what you typed as a command |
| `typos` | `1` | how many letters of a word you type may be wrong (changed, missing, extra, two swapped) and it still finds: `"fierfox"` finds Firefox. `2`: two in words of 8 letters or more; `0`: only exact. Words under 4 letters always match exactly. Typed on the other keyboard layout works either way (`"ашкуащч"` finds firefox), and the programs' names and keywords in your language (`Name[ru]`) are searched too |
| `search` | `listOf("programs", "actions", "files", "calculator", "command")` | what the search finds: programs (and your entries); newm's actions (`"lock"` finds "Lock the screen", also Screenshot, Reload, Overview…); the files used lately by any program (`~/.local/share/recently-used.xbel`, only their names, only once something is typed); a sum (`2+2*3`, `(1,5+2)^2`, `sqrt(2)`: Enter copies the result); a command after `commandPrefix` (`> htop` runs it) |
| `commandPrefix` | `">"` | what starts a command in the search; `""`: none |
| `recentFiles` | `200` | how many of the files used lately are searched; `0`: none |
| `openWith` | `"xdg-open"` | the program a file found opens with |
| `perKind` | `6` | at most this many actions, and files, are shown |
| `pinned` | `[]` | programs always first when nothing is typed, in this order, by .desktop id or name: `listOf("firefox", "org.gnome.Nautilus", "foot")` |
| `view` | `"list"` | how the programs are shown: `"list"` (newm's), `"grid"` (pages of big icons as Launchpad; the arrows go across and down, Page Up/Down and the wheel turn the pages, dots below), `"categories"` (the XDG categories beside the list; ← and → go through them while nothing is typed). Typing searches everything in each view. The grid and the categories are bigger by default (1040 × 720 and 900 × 600 at most) |
| `compact` | `false` | smaller rows in the list and the categories, without the comment |
| `gridColumns`, `gridRows` | `6`, `4` | the grid's programs across and down on a page |
| `categories` | newm's nine | the categories' headings and the XDG categories under each, in order: `mapOf("Internet" to listOf("Network", "WebBrowser"), "Games" to listOf("Game"))`; a program in none is under "Other" |
| `searchOff` | none | searches turned off by name: `"units"`, `"windows"`, `"emoji"`, `"find"`, `"settings"`, or a plugin's |
| `hints` | `true` | with nothing typed, a line at the bottom says what the search can do |
| `emojiPrefix` | `":"` | `:fire` searches emoji (English and Russian words); Enter copies; read only when asked, let go when the launcher closes |
| `emojiFile` | `""` | a file of more emoji, a line each: the emoji, then its words |
| `emojiPaste` | `false` | Enter also pastes the emoji into the window |
| `findPrefix` | `"/"` | `/report` searches files by name, nearest folders first, on a thread of its own a moment after the typing stops; only names are read, hidden folders never entered |
| `findRoots` | `listOf("~")` | where it looks |
| `findSkip` | `listOf("node_modules", "build", "target", "__pycache__", "venv")` | folders it does not enter |
| `findMost` | `40000` | how many names it looks at, at most |
| `findFound` | `200` | how many files one search finds at most |
| `emojiMost` | `60` | how many emoji one search shows at most |
| `settingsMost` | `30` | how many settings one search shows at most |
| `slowAfterMillis` | `150` | milliseconds typed text rests before the slow searches start |
| `settingsPrefix` | `"?"` | `?blur` searches these settings (this page, in your language); Enter copies a line for the configuration; Right offers to open it |
| `recent` | `0` | how many of the programs you started last come next (after the pinned ones); `0`: none. Kept in `~/.local/state/newm/launcher-recent.json` only with `remember` |
| `details` | `true` | → on a result opens its detail panel beside the list instead of starting it (← or Escape go back, Enter still starts it, Tab goes through the panel's actions; the panel follows ↑ and ↓). A photo: a quick look and its facts; other files: size, date, type, "open with", the folder, copy the path; a program: its own actions (New Window, ...), categories, command. With a caret inside what you typed → moves the caret as always. In the grid and the categories Ctrl+→ opens it |
| `detailKinds` | `listOf("app", "file")` | which kinds of result have newm's panel |
| `detail("file") { result -> LauncherDetail(...) }` | | a panel of your own for a kind of result (`"app"`, `"file"`, `"action"`, `"entry"`, ...), tried before newm's; `null` falls back to it. Plain data: `title`, `subtitle`, `picture`, `facts`, `actions`. Called away from the compositor's thread, so it may read files. Only in `config.kts` |
| `openWithMost` | `6` | how many programs "open with" lists at most |
| `photoTypes` | `listOf("jpg", "jpeg", "png", "webp", "gif", "bmp")` | the file endings shown with a picture |
| `releaseSeconds` | `3` | after a picture or graphs were shown, the launcher's scene goes this many seconds after it closed and the memory is given back (the next opening is a little slower; 0: as any menu, `keepHiddenMenusSeconds`) |
| `previewSize` | `768` | the quick look's long side in pixels (64..4096, sharp up to scale 2): about 4 bytes a pixel, only while it shows. JPEG and PNG are decoded skipping pixels, so even a huge photo costs no more |
| `previewMaxMegabytes` | `256` | a picture file bigger than this gets no quick look |
| `previewMaxPixels` | `40000000` | pictures that are not JPEG or PNG are decoded whole for a moment: not above this |
| `detailWidth` | `0.56` | the panel's width, a part of the launcher's (0.3..0.75) |
| `entries { "Lock"("Lock the screen") { ensureLocked() } }` | | entries of your own, with what they do |
| `keys { "C-Return" { runTyped() } }` | | keys of your own in it: `next()`, `previous()`, `first()`, `last()`, `start()`, `runTyped()`, `close()`, `details()`, `back()` |

**More in the search.** Besides programs: `10 km to mi`, `72 f in c`, `5 гб в мб`, `1.5h to min`, `255 to hex` work conversions out in place (no network, so no currencies; a unit alone goes to its usual counterpart); open windows are found by title; → on a result opens what can be done with it: every other unit of a conversion, other forms of a sum, a window's actions (go, fullscreen, float, close), a file's and a program's. A plugin adds a search with `LauncherProviders.register("name", "Heading", prefix = { "!" }, slow = false, detail = null) { ask -> listOf(DesktopApp(...)) }`.

**Graphs in the launcher.** `plot cos(x)`, `y = sin(a*x)`, `r = 1 + cos(t)`, `(cos(3t), sin(2t))` or just `cos(2x)`: the launcher grows (the animation `launcherGrow`; off: at once), the expressions and a slider for each variable on the left, the graph on the right. The wheel or two fingers zoom, a drag moves; `;` or Enter starts another curve; Escape goes back to the list. Three kinds: y(x), parametric (t) and polar (r by t or θ). Numbers, letters, `+ - * / ^ %`, `2x`, `sin cos tan asin acos atan sinh cosh tanh sqrt cbrt abs ln log log2 exp floor ceil round sign min max pow mod atan2`, `pi`, `tau`, `e`: its own small parser, nothing is ever run (256 characters, 32 levels at most). It is drawn only when something changes, its work bounded by the settings below, and all let go when the launcher closes. The launcher's scene is the grown size from the start (about 4 MB more; `enabled = false`: not).

`launcher { graphs { } }`:

| Setting | Default | What |
|---|---|---|
| `enabled` | `true` | graphs at all |
| `prefixes` | `listOf("plot", "graph", "график")` | words that start a graph |
| `bare` | `true` | a bare expression opens one too (`cos(2x)`, `x^2+1`; never `xterm`, `gcc-12`, `2+2`) |
| `openDelay` | `250` | how long after the last key it grows, ms |
| `width`, `height` | `1180`, `760` | the size it grows to, pixels (at most 90 % of the screen) |
| `samplesPerColumn` | `2` | samples of y(x) for each pixel column (1..8) |
| `points` | `4096` | points of a parametric or polar curve (at most 32768) |
| `maxCurves` | `8` | curves at most (1..16) |
| `range` | `10.0` | how far the x axis goes each way at first |
| `sliderMin`, `sliderMax` | `-10.0`, `10.0` | the sliders' ends; a variable starts at 1 |
| `zoomSpeed` | `0.18` | how much a wheel notch zooms |
| `tMin`, `tMax` | `0`, `2π` | what t and the polar angle run over |
| `gridSpacing` | `70` | the grid's lines at least this many pixels apart |
| `colors` | newm's accent and five more | the curves' colours, `"#RRGGBB"` |

The launcher's keys without `keys { }`: ↓, Tab, Ctrl+N and Ctrl+J choose the next program;
↑, Shift+Tab, Ctrl+P and Ctrl+K the one before; → its details, ← back; Enter starts it; Escape closes.

## focusTimer { }

The module `"focus"` (place it in a bar), the action `focus-timer`, `newm cmd focus-timer [minutes | stop]`: time to work with do not disturb on, then a break, a notice at each end. A click on the module starts or stops it, the wheel sets the minutes. While it does not run, nothing runs; running, the module wakes only when its words change. In `config.json` and `config.lua`: `focus_timer`.

| Setting | Default | Meaning |
|---|---|---|
| `minutes`, `breakMinutes` | `25`, `5` | work and the break after it (`0`: no break) |
| `quiet` | `true` | do not disturb while working; as it was again after |
| `wheelStep` | `5` | minutes a notch of the wheel changes |
| `onStart { }`, `onEnd { }` | | what runs when work starts, and when its time is up |

## keysHelp { }

The keys' help (Logo+/): the groups beside the list, a search, and every key that does something now, the mouse's and the touchpad's too. Type to search (keys, words, groups; on the other keyboard layout too), or hold Super and press a key to see what it does: nothing happens, the help finds its line, or says nothing does it. ↑ ↓ PageUp PageDown Home End choose a line, Tab and Shift+Tab (← → with nothing typed) go through the groups, Enter does what the line says, Escape clears the search and then closes. It lays itself out for its size: on a narrow screen no side list, then each line's keys under its words. Nothing of it is composed while it is closed. In `config.json` and `config.lua`: `keys_help` with these names in snake_case (`lines = [ { section, what, keys } ]`).

| Setting | Default | Meaning |
|---|---|---|
| `width`, `height` | `900`, `820` | its size at most, desktop units |
| `margin` | `24` | never closer to the screen's edges than this (less on a tiny screen) |
| `sideListFrom` | `620` | from this width on the groups stand beside the list |
| `stackBelow` | `440` | with a list narrower than this, a line's keys stand under its words |
| `pressToFind` | `true` | a key with Super finds its line; `false`: it closes the help |
| `enterRuns` | `false` | Enter (or the small arrow on the chosen line) does what the line says; lines of the mouse, of menus and of Caulis's own keys only tell |
| `neverRun` | `listOf("logout")` | actions Enter never does, by name |
| `hide` | none | groups left out, by name (`"launcher"`, `"chooser"`, `"clipboard_history"`, `"mouse"`, ...) or title |
| `releaseSeconds` | `5` | seconds after closing until its scene goes and its memory is given back (`0`: as any menu, `keepHiddenMenusSeconds`) |
| `line("tmux", "New tab", "Ctrl+B C")` | | a line of your own, under a group of that name |

A plugin or module adds lines with `KeyHelpRegistry.add("name") { listOf(KeyHelpLine("Group", listOf("Ctrl+B C"), "New tab")) }`: asked each time the help opens, never otherwise.

## keyboard { }

| Setting | Default | What |
|---|---|---|
| `layouts` | the system's (see [Your configuration](configuration.md#keyboard-layouts)) | `"us"`, `"us,ru"` |
| `variants` | | one per layout: `",phonetic"` |
| `options` | `"grp:alt_shift_toggle"` when there are several layouts | xkb options: `"grp:caps_toggle,caps:escape"` |
| `model` | `"pc105"` | the keyboard's model |
| `numLock` | `false` | Num Lock on from the start |
| `bindingModifiers` | `"xkb"` | modifiers in key bindings as the layout and its options say (`caps:super`), or `"physical"`: the printed keys |
| `shortcutsOnLatinLayout` | `true` | key bindings work on every layout by the key they have in the first Latin layout (with `"us,ru"`, Super+D on the Russian layout too, as in GNOME and KDE); a binding on the layout's own symbol (`"L-Cyrillic_ve"`) still wins there. `false`: the layout in use's symbols only |
| `repeatRate` | `25` | held keys repeat this many times a second (0: never) |
| `repeatDelay` | `600` | after being held this long, milliseconds |

## compositor { }

| Setting | Default | What |
|---|---|---|
| `quitWhileLocked` | `false` | Ctrl+Alt+BackSpace quits on a locked screen too (it would get round the lock) |
| `lockFailure` | `"own-lock"` | a lock that does not show: Caulis's own plain lock screen until a locker unlocks (Enter starts the locker again), or `"notice"`: only said |
| `lockShowMillis` | `3000` | how long a lock may take to show before it counts as failed |
| `stopProgramsOnQuit` | `true` | programs started inside are asked to end when newm quits |
| `processStart` | `"native"` | how programs are started: `"native"` (posix_spawn — keeps working after the system updated Java while newm runs) or `"java"` (Java's own way, natively after it failed) |
| `javaUpdatedNotice` | `"Java was updated: restart newm when convenient (newm cmd restart keep)"` | said once when Java was updated under the running newm (`""`: only logged) |
| `configCompilerJvmOptions` | `"-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss4m -Djava.awt.headless=true"` | the Java options of the short-lived Java that compiles config.kts (the Kotlin compiler never runs inside newm); for the next compilation — a start's first takes the environment's `NEWM_CONFIG_COMPILER_OPTS` |
| `configCompilerTimeoutSeconds` | `180` | at most this long for compiling config.kts, then it is stopped and said (a start's first: `NEWM_CONFIG_COMPILER_TIMEOUT`) |
| `stallReportMillis` | `50` | newm's loop busy this long (ms) with one thing is logged with what it was (`CAULIS_LOG=native=2`); `0`: not watched |
| `stallWarnMillis` | `1000` | busy this long (ms) is logged as a problem at level 1, with what it was; `0`: never |
| `trimMemory` | `true` | memory the C library freed (Skia, the GPU driver, fonts) given back after the start and now and then |
| `trimMemoryEveryMinutes` | `2` | how often after the start; `0`: only after the start |
| `mallocPools` | `2` | at most this many of glibc's malloc pools for newm itself (programs keep glibc's own); `0`: glibc's own; only at the start |
| `quickCursor` | `true` | the cursor (on the monitor's cursor plane) moves the moment the pointer does, not with the next frame |
| `widgetThreads` | `2` | threads the bar and the menus are drawn into pixels on (they are composed on newm's own); `0`: all on newm's own |
| `mallocMapAboveKb` | `256` | memory blocks this big (kB) or bigger go back to the system the moment they are freed — glibc otherwise kept the pictures drawn each frame, 30-60 MB more within minutes; `0`: glibc's own; only at the start |
| `inputThread` | `true` | keyboards, mice and touchpads are read on a thread of their own (on screens; not nested or headless): while newm is busy for a moment no input is held back, and the cursor keeps moving (moved from that thread); `false`: on newm's own |
| `glVendorByDriver` | `true` | only the EGL driver made for the GPU in use is loaded (NVIDIA's for nvidia-drm, Mesa's for the others), not every one installed — ~35 MB less where both are; only at the start |
| `keepHiddenMenusSeconds` | `60` | a menu, the launcher, the clipboard list or the cards not shown for this long give their memory back (made anew when they show, as the first time); `0`: kept |
| `keepPixelsSeconds` | `2` | bars, menus and cards not drawn for this long keep their picture on the GPU only, not also in memory (width x height x 4 bytes: 33 MB for a launcher on 4K); `0`: also in memory |
| `waitForClientGpu` | `false` | a program's picture its GPU still draws waits for it, the one before stays on screen: one slow program does not make all windows miss a refresh (Linux 6.0; only GPU buffers) |
| `maxRenderMillis` | `0` | frames are begun this long before the screen's next refresh: up to one refresh less delay, but a frame taking longer shows a refresh later; `0`: as soon as the last was shown |

## cursor { }

| Setting | Default | What |
|---|---|---|
| `theme` | Caulis's own | an installed cursor theme: `"Adwaita"`, `"Bibata-Modern-Ice"` |
| `size` | the theme's | its size: `24`, `32` |
| `hideAfter` | `0` | hide it after this many seconds without moving (0: never) |

## input { }

| Setting | Default | What |
|---|---|---|
| `tapToClick` | the touchpad's own (the starting `config.kts`: `true`) | a tap on the touchpad clicks |
| `naturalScroll` | the device's own (the starting `config.kts`: `false`) | scrolling moves the content, as on phones |
| `focusFollowsMouse` | `true` | the window under the pointer gets the keys (`false`: a click) |
| `xwayland` | `true` | X11 programs |
| `titleBars` | `false` | programs draw their own title bars |
| `pointerSpeed` | `0.0` | every mouse and touchpad: -1.0 (slow) to 1.0 (fast) — Hyprland's `sensitivity` |
| `accelProfile` | the device's | `"adaptive"` (faster when moved fast) or `"flat"` |
| `leftHanded` | `false` | buttons swapped |
| `scrollFactor` | `1.0` | scrolling this many times faster |
| `scrollMethod` | the device's | `"two-finger"`, `"edge"`, `"button"` (moving with `scrollButton` held), `"none"` |
| `scrollButton` | | the button for `"button"`: a Linux code, `274` the middle one |
| `middleButtonEmulation` | the device's | left and right together are the middle button |
| `touchpad { }` | | touchpads only: `naturalScroll`, `scrollFactor`, `pointerSpeed`, `disableWhileTyping`, `tapAndDrag`, `dragLock`, `clickFinger` (two fingers: right, three: middle), `tapButtons` (`"lrm"` or `"lmr"`), `offWithMouse` |
| `device("name") { }` | | one device by its name (`*` matches anything: `"Logitech*"`): `enabled` (false: not used — a keyboard you do not trust), `pointerSpeed`, `accelProfile`, `naturalScroll`, `leftHanded`, `scrollFactor`, `middleButtonEmulation`, `tapToClick`, `disableWhileTyping` |

## output("name") { }

One block per monitor, by its connector (`"eDP-1"`, `"HDMI-A-1"`; `newm cmd debug` lists them).

| Setting | What |
|---|---|
| `scale` | `1.25`, `2.0` |
| `width`, `height`, `refreshHz` | the mode: `2560`, `1440`, `144.0` |
| `x`, `y` | where it is, in pixels |
| `transform` | turned: 0 normal, 1 by 90°, 2 by 180°, 3 by 270° (4 to 7: mirrored) |
| `anim` | `false`: its wallpaper stands still |

## minimap { }

A small map of the wall in a corner of each monitor: the screens (or tiles), the windows (the
focused one in the accent colour) and the part in view outlined. A click on it goes there (on
screens: that screen; else the window clicked, or the view centred there). Off by default.

| Setting | Default | What |
|---|---|---|
| `enabled` | `false` | shown |
| `corner` | `"bottom-right"` | `"top-left"`, `"top-right"`, `"bottom-left"`, `"bottom-right"` |
| `width` | `240.0` | how wide at most (desktop units); its height follows the wall's shape (at most half the monitor) |
| `margin` | `16.0` | how far from the monitor's edges, within the room the bars leave |
| `showFor` | `2.0` | seconds it shows after the view or a window moved; `0`: always |
| `opacity` | `0.85` | how strong its background is (0..1) |

## overview { }

| Setting | Default | What |
|---|---|---|
| `input` | `false` | the windows take clicks in the overview (`true`: as the old newm) |
| `choose` | `true` | a click chooses a window and ends the overview |
| `followPointer` | `true` | the window under the pointer is the chosen one (its border; what Logo + drag moves) |
| `drag` | `true` | a window pressed on and dragged moves, onto another monitor's overview too (no Logo needed); a click still chooses |
| `dragThreshold` | `8.0` | how far (desktop units) the pointer goes with the button held before it is a drag |

## mouse { }

| Setting | Default | What |
|---|---|---|
| `superMove` | `"button"` | Logo + left drag moves a window, Logo + right drag resizes; `"motion"`: Logo and the mouse alone move it |
| `moveButton` | `"left"` | the button that moves: `"left"`, `"right"`, `"middle"`, `"side"`, `"extra"`, or `"none"` |
| `resizeButton` | `"right"` | the button that resizes (or `"none"`) |
| `barWheelLines` | `1.0` | lines of the wheel (a touchpad's small moves added up) that make one step on the bar |
| `defaults` | `true` | newm's usual mouse bindings: Super with the side wheel or the thumb buttons |

`bind`, `on`, `click`, `longPress`, `release`, `gesture`, `unbind` (`bindings` in config.json and config.lua), and `radial { }`: [the mouse's page](mouse.md).

## screenshots { }

| Setting | Default | What |
|---|---|---|
| `enabled` | `true` | `false`: the keys do nothing |
| `folder` | `"~/Pictures/Screenshots"` | where they are saved |
| `save`, `copy` | `true`, `true` | saved as a file, put on the clipboard |
| `pointer` | `false` | the pointer in the picture |
| `toast` | `true` | a short message when one is taken |
| `start` | `"region"` | the chooser starts with `"region"`, `"window"` or `"screen"` |
| `rememberKind` | `false` | `true`: it starts with the kind used last instead (a window after a window) |
| `clickPicksWindow` | `false` | `true`: a click (not a drag) while choosing an area takes the window under the pointer; else a window is chosen with W or its button |
| `rememberSelection` | `true` | the area chosen last is there again when the chooser opens: Enter takes it at once; the toolbar's clear button or Esc clears it; dropped when the monitors change. `false`: none each time |
| `rememberAcrossRestarts` | `false` | `true`: that area is kept across restarts too (in `~/.local/state/newm/screenshot-selection`) |
| `escapeClearsSelection` | `true` | the first Esc clears an area shown, a second closes; `false`: Esc closes at once and forgets the area (the close button and a right click close and keep it) |
| `delay` | `0` | seconds to wait |
| `selection` | `"adjust"` | an area: `"adjust"` (moved and resized after) or `"new"` (each drag a new one) |
| `overviewStart` | `"windows"` | in the overview: `"windows"` (several, whole), `"region"`, `"window"`, `"screen"`, `""` (the last used) |
| `sharpWindows` | `true` | an area of the overview is put together from the windows at their own size |
| `sharpBackground` | `"wallpaper"` | behind them: `"wallpaper"`, `"none"`, `"#RRGGBB"`, `"theme"` |
| `fileName` | `"Screenshot from {date} {time}"` | with `{date}`, `{time}`, `{kind}` |
| `format`, `quality` | `"png"`, `92` | or `"jpg"` and its quality |
| `then` | | a command run with each file, `{file}` being it |

## taskManager { }

newm's task manager: `task manager` in the launcher, Ctrl+Shift+Escape in the template (the action `task-manager`). Processes with their processor share, memory and number; click a heading to sort, type to search, ↑ ↓ choose, Delete or the button ends the task after asking (not newm itself, what it runs inside, or another user's). Graphs of the processor and the memory on top.

It is a panel of newm's, not a client window: it floats above the windows, moved by its top and resized by its corner, and stays where it is on the screen as the view moves; it does not tile. The pin keeps it open while you work elsewhere (a click on a window then takes the keys from it; a click on it gives them back); unpinned, a click beside it closes it. A real window would be a program of its own, a second JVM of ~150 MB, for a table. Nothing of it exists while closed: /proc is read only while it is open, away from the compositor's thread.

| Setting | Default | What |
|---|---|---|
| `enabled` | `true` | it can be opened at all |
| `width`, `height` | `860`, `600` | its size at first, pixels |
| `maxWidth`, `maxHeight` | `1280`, `900` | as far as its corner drags it (what its picture holds in memory while open) |
| `refresh` | `2.0` | seconds between looks (0.25..60) |
| `history` | `60` | how many looks the graphs show (2..600) |
| `perCore` | `false` | one core counts as 100 % (`false`: all together are 100 %, as Windows) |
| `maxProcesses` | `4000` | processes read at most |
| `sort` | `"cpu"` | the column sorted by at first: `"cpu"`, `"memory"`, `"name"`, `"pid"` |
| `pinned` | `false` | pinned when it opens |
| `confirm` | `true` | ask before ending a process |

## dock { }

The Dock: pinned and running programs with icons at an edge of the screen. Windows tile in what it leaves free. Off, nothing of it exists; on, it does work only when something changes (a window comes or goes, the focus moves, the pointer is on it). The template `harbor` uses it. In `config.json` and `config.lua`: `dock = { ... }` with the same names in snake_case.

| Setting | Default | What |
|---|---|---|
| `enabled` | `false` | the Dock at all |
| `position` | `"bottom"` | which edge: `"bottom"`, `"left"`, `"right"` |
| `iconSize` | `48` | the icons' size (smaller by itself when they do not fit) |
| `magnification`, `magnifyRange` | `1.5`, `2.5` | how much bigger the icon under the pointer gets (`1.0`: not at all), over how many icons each way it fades |
| `spacing`, `padding`, `margin`, `cornerRadius` | `6`, `7`, `6`, `18` | between the icons, around them, to the screen's edge; its corners |
| `pinned` | `[]` | the programs always shown, by app id or .desktop name: `listOf("foot", "firefox")`. `pin("nvim", name = "Notes", icon = "edit", command = "foot nvim")` with words of your own; `item("Walls", icon = "grid_view") { toggleOverview() }` for something to do (in data: `{ name, icon, action }`) |
| `showRunning` | `true` | programs running that are not pinned come after those |
| `scope` | `"all"` | which windows count: `"all"` of every wall, `"wall"` of the walls on a monitor now |
| `indicator` | `"dot"` | how a running program shows: `"dot"`, `"dots"` (one per window, up to three), `"line"`, `"none"`; the focused one's in the accent colour |
| `bounce`, `bounceSeconds`, `bounceHeight` | `true`, `5`, `14` | an icon bounces while its program starts, until its window comes or for so long, so high (the animation `dockBounce`) |
| `autoHide`, `hideDelayMs`, `edge` | `false`, `500`, `2` | out of sight until the pointer reaches the screen's edge, windows using the whole screen; how long it stays after the pointer left; how thick that edge is |
| `keepRoom` | `true` | windows keep out of its room (`false`: it floats above them) |
| `outputs`, `showOn`, `primaryOutput` | `[]`, `"all"`, `""` | which monitors, as a bar's |
| `labels` | `true` | a program's name over its icon under the pointer |
| `theme`, `shelfColor`, `textColor`, `accentColor` | `"auto"`, from the colours | its colours (`"#RRGGBBAA"`) |
| `click`, `middleClick`, `rightClick` | `"focus-or-launch"`, `"new-window"`, `"menu"` | what the buttons do on an icon: `"focus-or-launch"` (its window, the next one of its windows, or it starts), `"new-window"`, `"close"`, `"menu"` (only the right button: its windows, a new one, closing), `"none"` |

Animations: `dockIn`, `dockOut`, `dockMagnify`, `dockBounce`. A plugin adds an icon with `DockItems.add(DockItem("Name", "icon") { ... })`. A fullscreen window hides it on its monitor, the lock screen everywhere.

## clipboard { }

| Setting | Default | What |
|---|---|---|
| `enabled` | `true` | the history at all |
| `size` | `50` | how many things are kept (pinned ones on top of these) |
| `pictures`, `files` | `true`, `true` | pictures and copied files kept too |
| `keepPins` | `true` | pinned texts kept after a restart |
| `ignore` | `["keepassxc", "bitwarden", "1password"]` | programs whose copies are never kept |
| `maxPictureMb`, `maxText` | `16`, `200000` | the biggest picture, the longest text |
| `picturesTotalMb` | `64` | all pictures kept, in all (megabytes, in newm's memory; at most 256): the oldest unpinned ones go first |
| `clearAtOnce` | `true` | "Clear" clears at once; `false`: it asks first ("Really clear?"), and a second click or Enter clears |
| `onChoose` | `"copy"` | choosing an entry: `"copy"` puts it on the clipboard; `"paste"` also pastes it into the window you were in (Ctrl+V sent to it) |
| `pasteKey`, `terminalPasteKey` | `"C-v"`, `"C-S-v"` | the keys `"paste"` sends, to a terminal the second (`"S-Insert"` works too) |
| `pasteOnLatinLayout` | `true` | the paste keys go in the first Latin layout while a layout of another script is on (Alacritty pastes on the Russian layout too); the layout comes back right after |
| `width`, `height` | `980`, `620` (smaller on a small screen) | the window's size, pixels |
| `top` | `0.13` | where its top is, as a part of the screen's height |
| `pinKey` | `"C-p"` | the key that pins the chosen entry |

## notifications { }

| Setting | Default | What |
|---|---|---|
| `enabled` | `true` | newm shows notifications (org.freedesktop.Notifications); `false` leaves them to another daemon |
| `seconds` | `6` | how long a card stays when the program does not say (critical ones stay until closed) |
| `doNotDisturb` | `false` | no cards, the history only (the bell's switch changes it while newm runs) |
| `quietFrom`, `quietUntil` | `""`, `""` | quiet hours: do not disturb by itself every day between them (`"22:00"`, `"07:00"`: past midnight). Turned off at the bell, it stays off until they end |
| `groupAfter` | `3` | behind the bell a program's notifications are shown up to so many, the rest behind "N more" (a click shows them); `0`: all. Each program's heading says how many it has |
| `readAfterFocusSeconds` | `3` | a program's window focused this long: its notifications are read, out of the history |
| `keepHours`, `keep` | `24`, `100` | the history keeps them this many hours, and this many at most |
| `remember` | `true` | the history kept across restarts (`~/.local/state/newm/notifications.json`, yours alone) |
| `corner` | `"top_right"` | where the cards are: `"top_left"`, `"top"`, `"bottom_right"`, `"bottom_left"`, `"bottom"` (the compositor's notices too) |
| `width`, `gap`, `maxCards` | `380`, `10`, `3` | the cards' width, the gap between them and to the edge, the most at once |
| `monitor` | `"focused"` | the cards' monitor: `"focused"`, `"pointer"`, `"first"`, or a name |
| `criticalSeconds` | `0` | how long a critical one's card stays (0: until closed) |
| `showInFullscreen` | `false` | cards over a fullscreen window too |
| `rule { n -> }` | | a rule (several: each in turn): `mute()` (the history only), `hide()` (not kept), `urgency(0..2)`, `seconds(n)`; in JSON a table (see [Notifications](configuration.md#notifications)) |
| `onNotification { n -> }` | | told of each notification (`n.app`, `n.summary`, `n.body`, `n.urgency`) |
| `takeOver` | `"stale"` | another daemon (mako, dunst) holding the notifications: `"stale"` closes one left from another session, whose display no compositor serves any more (one on newm's own socket only when it started before newm), `"always"` closes any, `"never"` leaves it (newm's own stay off until it quits). Only when newm runs on the screen as the session's compositor: nested or headless (tests) it never closes another daemon |

## sound { }, osd { }

| Setting | Default | What |
|---|---|---|
| `sound { maxVolume }` | `150` | the volume slider's top, percent |
| `sound { wheelStep }` | `2` | percent a notch of the wheel over the bar's volume |
| `sound { setVolume, getVolume }` | wpctl, else pactl | your own commands (`{percent}`) |
| `sound { followVolume, volumeEverySeconds }` | `true`, `10` | the bar's volume follows the sound server's news of changes (`pactl subscribe`) instead of asking every few seconds; how often it asks (six times rarer while following) |
| `osd { connections }` | `"cards"` | Wi-Fi, a cable or Bluetooth came or went: `"cards"`, `"text"`, `"off"` |
| `osd { seconds, position, distance }` | `1.3`, `"bottom"`, `130` | how long the volume's or brightness' level shows; where (`"top"`, `"center"`), how far from that edge |
| `osd { toastSeconds, cardSeconds }` | `1.6`, `2.8` | how long a short message and a connection's card show |
| `osd { inFullscreen }` | `false` | connections shown over a fullscreen window too |
| `osd { onConnection { e -> } }` | | told of each connection (`e.kind`, `e.connected`, `e.name`) |

## The bar's popups: power { }, brightness { }, battery { }, calendar { }, quickSettings { }, caffeine { }, network { }

| Setting | Default | What |
|---|---|---|
| `power { entries }` | `["lock", "suspend", "hibernate", "logout", "reboot", "poweroff"]` | the power menu's entries, in order |
| `power { confirm }` | `["logout", "reboot", "poweroff"]` | those that ask once more |
| `power { lock, suspend, hibernate, logout, reboot, poweroff }` | newm's; `energy { suspendCommand }`; systemctl (loginctl without it) | a command each; or `onLock { }`, `onSuspend { }`, ... an action |
| `brightness { wheelStep, minimum }` | `5`, `1` | percent a notch of the wheel over the quick settings' button; the lowest the bar sets |
| `brightness { device }` | the first | a name in `/sys/class/backlight` |
| `brightness { set, get }` | brightnessctl; `/sys/class/backlight` | your own commands (`{percent}`, `{device}`) |
| `battery { low, critical }` | `20`, `10` | the warning and danger colours below these |
| `battery { onCritical { } }` | | runs once each time it falls to `critical`, not charging |
| `calendar { weekend }` | `["SATURDAY", "SUNDAY"]` | the days drawn faint |
| `calendar { firstDay }` | the language's | the week's first day (`"MONDAY"`) |
| `calendar { weekNumbers }` | `false` | the weeks' numbers |
| `quickSettings { tiles }` | `["wifi", "bluetooth", "caffeine", "dark", "screenshot", "clipboard", "colors", "keys", "dnd", "power_saver"]` | the tiles, in order; also `"media"`, `"mic"`, `"night_light"`, `"airplane"`, `"record"`, `"power_profile"` (see [Bars](bars.md)) |
| `quickSettings { nightLight }` | `0.4` | the night light's warmth (0..1) |
| `quickSettings { airplaneCommand }` | `"rfkill toggle all"` | what the airplane tile runs (`""`: it only shows the state) |
| `quickSettings { recordCommand }` | wf-recorder into `~/Videos` | what the record tile runs until the second click |
| `quickSettings { tile("name", icon, label, wide) { onClick { }; isOn { } } }` | | a tile of your own (`isOn("command")`: on when it succeeds) |
| `caffeine { choices }` | `[30, 60, 120, 0]` | the caffeine tile's times, minutes (0: until turned off) |
| `network { wifiName }` | nmcli, else iwgetid | a command saying the Wi-Fi's name |
| `network { wifiNameEverySeconds }` | `15` | how often the Wi-Fi's name is asked (the air is never scanned for it) |
| `network { scanOnOpen }` | `true` | opening the Wi-Fi popup looks for networks (false: only its refresh button) |
| `tray { maxItemsPerProgram }` | `8` | how many tray icons one program may show |
| `tray { maxIconSize }` | `1024` | the biggest picture (pixels each way) taken from a tray program |

## energy { }

| Setting | Default | What |
|---|---|---|
| `idleTimes` | `[120, 300, 600]` | seconds without input until: "idle" (told to `onIdle`), lock, suspend |
| `dimAfter` | `idleTimes[0]` | seconds until "idle" is told to `onIdle` (to dim); `0`: never |
| `lockAfter` | `idleTimes[1]` | seconds until the screen locks; `0`: never |
| `suspendAfter` | `idleTimes[2]` | seconds until the computer is suspended; `0`: never |
| `after(900) { launch("playerctl pause") }` | | something of your own after so many seconds (once, until you are back) |
| `screensOffAfter` | `0` | seconds until the screens go dark (0: never) |
| `suspendCommand` | `"systemctl suspend"` | how to suspend |
| `onIdle { what -> }` | | told `"idle"`, `"idle-lock"`, `"idle-presuspend"`, `"idle-suspend"`, `"active"`, `"sleep"`, `"wakeup"` |
| `inhibitFrom` | `listOf("wayland", "dbus", "logind", "mpris")` | what keeps the computer awake: programs' idle-inhibit; D-Bus `org.freedesktop.ScreenSaver` / `PowerManagement.Inhibit` (browsers playing a video); logind's idle inhibitors; a media player playing (MPRIS) while a window of its own shows. The bar says what holds now |
| `mprisIgnore` | music players: `spotify`, `rhythmbox`, `lollypop`, `amberol`, `elisa`, `strawberry`, `audacious`, ... | players whose playing keeps nothing awake (bus name or name, any case) |
| `logindCheckSeconds` | `10` | how often logind is asked for its idle inhibitors |

## gestures { }

| Setting | Default | What |
|---|---|---|
| `bind(GestureAction.SWIPE, null, "swipe-3")` | three fingers | move over the wall |
| `bind(GestureAction.SWIPE_TO_ZOOM, null, "swipe-4")` | four fingers | zoom |
| `bind(GestureAction.MOVE_RESIZE, "L", "move-1", "swipe-2")` | Logo + drag / two fingers | move, resize |
| `bind(GestureAction.LAUNCHER, null, "swipe-5")` | five fingers | the launcher |
| `wallSwipe` | `"swipe-4"` | the fingers that go along the walls when moved sideways (`"swipe-3"`, `"swipe-5"`; `""`: none). Up and down stay the zoom; a gesture of your own for that way goes first |
| `lpInertia` | `0.8` | smoother (and slower) with more, 0..1 (the animation `gestureSmoothing`: off, the fingers are followed exactly) |
| `lpFreq` | `60.0` | how often a gesture is looked at, per second |
| `enabled` | `true` | touchpad gestures at all |
| `dbusEnabled` | `true` | gestures sent by another program over D-Bus |
| `scalePx` | `800.0` | finger movement, in pixels, that makes one screen |
| `on("swipe-4", "down") { toggleOverview() }` | | a gesture of your own, see below |

`on(kind, direction, description, modifier) { action }` runs the action once the fingers have
gone far enough that way: `kind` is `"swipe-3"`, `"swipe-4"` or `"swipe-5"`; `direction` is
`"up"`, `"down"`, `"left"`, `"right"`, or `null` for any way; `modifier` is a key held with it
(`"L"`: Logo), which `"move-1"` and `"swipe-2"` need (alone they are the mouse and two-finger
scrolling). The ways you bind are yours; the other ways of that gesture keep what `bind` gives
them: with `on("swipe-4", "down") { toggleOverview() }`, four fingers up still zoom.
`description` is said in the keys' help (Logo+/).

```kotlin
gestures {
    on("swipe-4", "down", "All windows") { toggleOverview() }
    on("swipe-3", "up", "Launcher", modifier = "L") { enterLauncherOverlay() }
}
```

The keys' help and the hints shown while a gesture runs say the gestures as they are bound
(`bind`, `on`, `mouse { }`).

`tuning { swipe { }, swipeZoom { }, move { }, resize { }, moveResize { }, grid { }, interpolation { } }`
holds the finer feel of the gestures (`gestureFactor`, `gridM`, `gridOvr`, `lockDist`, `hyst`,
`minDist`, `timeScale`, `sizeAdjustment`), as the old newm had them. `grid { debug = true }`
writes each step of the snapping to the log.

## session { }

The windows open again after `newm cmd restart keep`, and, if you want, after you log in —
once newm is shown, after the programs of `autostart`, one after another.

| Setting | Default | What |
|---|---|---|
| `restoreAtLogin` | `false` | the windows of your last session open again when you log in (kept every minute and when you log out, so also after the computer was turned off) |
| `maxAgeMinutes` | `10` | windows kept by `restart keep` longer ago than this are not opened again (0: no limit) |
| `maxWindows` | `20` | at most this many programs are started; a notice says how many were left, and the launcher offers them ("Reopen ... windows", or `newm cmd restore-rest`) |
| `exclude` | `[]` | programs never opened again, by app id or program name: `listOf("steam", "org.telegram.desktop")` |
| `staggerMs` | `300` | the programs start one after another, this many milliseconds apart (0: all at once) |
| `arguments` | `"options"` | what of a program's command line is kept: `"options"` (no files, addresses or what looks like a password), `"all"`, `"none"`; a terminal always comes back alone, in its folder |
| `interpreters` | `python`, `java`, `node`, `perl`, `ruby`, `bash`, `sh`, `dash`, `zsh`, `fish`, `lua`, `luajit`, `bun`, `deno`, `php`, `electron`, `wine`, `wine64`, `mono`, `dotnet` | programs that run another one: with `"options"` their program is kept too (`python3 app.py`, `electron /usr/lib/obsidian/app.asar`, `wine game.exe`); version digits at the end of a name do not count (`python3.12`, `electron43`) |
| `keepValues` | `-P`, `-profile`, `--profile`, `--profile-directory`, `--user-data-dir`, `-workdir`, `--class`, `--name`, `--app-id`, `-cp`, `-classpath`, `--class-path`, `--module-path` | options whose value, written after them, is kept with them (`firefox -P work`, `code --user-data-dir /x`); other values written apart are taken for files and left out |
| `secretWords` | `pass`, `password`, `passwd`, `passphrase`, `pwd`, `pw`, `token`, `secret`, `key`, `apikey`, `auth`, `authorization`, `cookie`, `cookies`, `cred`, `creds`, `credential`, `credentials`, `otp`, `pin` | an option is left out, with its value, when a word of its name is one of these (`--api-key`), or its name holds one of five letters or more (`--accesstoken`). Also left out always: an address with a user and password (`http://bob:pw@proxy`), any address in an option (`--app=https://…`), a value that looks like a token (a long word of letters and digits) |
| `secretShortOptions` | `-p` | options with their value right after them (`-phunter2`, as mysql takes it): left out — but not a word of letters and dashes (`-private-window`) |

## autostart { }

Programs started with the session, one after another, once newm is shown — once per session:
saving the configuration starts only the entries you added (and stops restarting the ones you
took out; they keep running). See [The start](startup.md).

| Setting | Default | What |
|---|---|---|
| `stagger` | `400.milliseconds` | the time between two programs starting (`stagger_ms` in Lua and JSON) |
| `afterReveal` | `true` | start them once newm has faded in (false: right away, while dark) |
| `desktopEntries` | `false` | also the `.desktop` files of `~/.config/autostart` and `/etc/xdg/autostart` (Hidden, OnlyShowIn/NotShowIn with `newm`, TryExec are honoured) |
| `afterTimeoutMillis` | `10000` | how long an entry waits for those it starts `after` |
| `app("prog", "arg") { }` | | a program and its arguments (no shell) |
| `script("~/start.sh") { }` | | an executable file |
| `shell("sleep 1; notify-send hi") { }` | | a piece of shell |

Inside an entry's braces: `delay = 2.seconds`, `ifNotRunning = true` (not started when a
program of its name runs already), `restart = OnCrash(maxTimes = 3, within = 1.minutes)` (or
`Always(...)`, `Never`), `after("waybar")`, `env("X", "y")`, `dir = "~"`, `name = "..."`.
In Lua and JSON: `{ "app": ["nm-applet", "--indicator"], "delay_ms": 2000, "if_not_running": true,
"restart": "on_crash", "after": ["waybar"], "env": { "X": "y" }, "dir": "~" }`, or `"shell"`,
`"script"` (with `"arguments"`) instead of `"app"`.

## reveal { }

The start: the screen stays black until newm is ready (its first frames drawn, the bars drawn
once), then newm fades in. The fade has its own setting: `animations { enabled = false }` does not
change it (`reveal { fadeMillis = 0 }` shows newm at once).

| Setting | Default | What |
|---|---|---|
| `enabled` | `true` | false: newm shows as soon as it draws |
| `fadeMillis` | `600` | how long the fade takes (`fade_ms`) |
| `maxWaitMillis` | `4000` | the longest the screen stays dark (`max_wait_ms`) |
| `color` | `"#000000"` | the colour until then |

## startupSound { }

A sound when newm starts, made by newm itself (no recording), or a file of yours. `newm cmd
play-startup-sound` (or `play-startup-sound glass`) plays it now, to try.

| Setting | Default | What |
|---|---|---|
| `enabled` | `true` (`false` on the login screen, newm as greetd's greeter) | play it |
| `preset` | `"airy"` | `"airy"`, `"classic"`, `"glass"` or `"soft"` |
| `file` | none | a sound file of yours instead (`"~/sounds/hello.ogg"`: ogg, wav, flac — what the player plays) |
| `volume` | `0.8` | 0 to 1 |
| `delayMillis` | `0` | wait this long more (`delay_ms`) |
| `at` | `"reveal"` | `"reveal"` (as newm fades in) or `"start"` (right away) |
| `player` | pw-play, paplay, aplay | your player's words: `listOf("mpv", "--no-video", "{file}")` (`{volume}`, `{percent}` too) |

## env("NAME", "value")

An environment variable for every program newm starts from then on, also handed to the
session's services at the start (portals, programs systemd starts) — Hyprland's `env`:
`env("XCURSOR_SIZE", "24")`, `env("QT_QPA_PLATFORMTHEME", "qt6ct")`. Programs already running
keep theirs; a variable taken out of the file is gone for the next ones. Lua and JSON:
`env = { XCURSOR_SIZE = "24" }`.

## permissions { }

Which programs may use what sees or steers more than their own windows — Hyprland's
permissions. Nothing said (the default): every program may, as before.

| Call | What |
|---|---|
| `rule(program, feature, mode)` | programs whose path (`"/usr/bin/grim"`) or name (`"grim"`) matches `program` (a regular expression) get `mode` — `"allow"`, `"ask"` or `"deny"` — for `feature`; the first rule that matches decides |
| `default(feature, mode)` | what programs no rule is about get (Hyprland's `enforce_permissions`: `default("screencopy", "ask")`) |

The features: `screencopy` (pictures and recordings of the screen or a window: grim,
wf-recorder, the screen-sharing portal), `window-list` (docks and taskbars), `clipboard`
(clipboard managers reading what others copy), `panels` (bars, wallpapers, launchers,
notification programs), `lock` (screen lockers), `monitors` (arranging monitors, switching
them off: kanshi, wlr-randr), `gamma` (night light: wlsunset, gammastep), `virtual-keyboard`
(pressing keys for you: on-screen keyboards, wtype, macro keys that type text).

`"ask"` is for `screencopy` and `virtual-keyboard`: the program's pictures wait while a card
asks — *Allow* (while that program runs), *Allow until newm quits*, *Deny* (closing the card is
no); keys it presses before the answer are dropped. `virtual-keyboard` is asked about unless a
rule or default says otherwise, even with no rules at all. The other features are decided as a
program connects, so they are `"allow"` or `"deny"`. The
rules count for programs that connect after a change. Lua and JSON:
`permissions = { rules = { { program = "/usr/bin/grim", feature = "screencopy", mode = "allow" } }, defaults = { screencopy = "ask" } }`.

## misc { }

Hyprland's `misc` settings newm has.

| Setting | Default | What |
|---|---|---|
| `swallow` | `false` | window swallowing: a window started from a terminal (a video player, an image viewer) takes the terminal's place, and the terminal comes back when it closes (Hyprland's `enable_swallow`; the key action `swallow` does the same by hand, on the focused terminal) |
| `swallowApps` | common terminals (foot, alacritty, kitty, wezterm, ghostty, konsole, GNOME's, xterm, ...) | the terminals that swallow: a regular expression for their app id (`swallow_regex`) |
| `swallowExceptTitles` | `""` | a terminal whose title matches this does not swallow (`swallow_exception_regex`): `"wev|vim"` |
| `focusOnActivate` | `true` | a window asking for the focus with a good reason (a link opened in a browser) gets it; `false`: only marked (`focus_on_activate`) |
| `wakeOnInput` | `true` | a key, a click or the mouse moving switches dark screens on again (`key_press_enables_dpms`, `mouse_move_enables_dpms`) |
| `vrr` | `false` | variable refresh rate (FreeSync, Adaptive-Sync) on every monitor that has it (`vrr`) |
| `middleClickPaste` | `true` | what is selected is pasted with the middle button (`middle_click_paste`); taken on at the next start |
| `backgroundColor` | dark grey | the colour under everything where no wallpaper is (`background_color`) |

## log { }

The log and the crash reports; see [When something goes wrong](troubleshooting.md).

| Setting | Default | What |
|---|---|---|
| `level` | `1` | how much is said: 0 nearly nothing, 1 problems, 2 what happens, 3 every step (`CAULIS_LOG` wins) |
| `areas` | none | some areas in more detail: `mapOf("input" to 3)`; `newm cmd log levels` lists them |
| `fileLimitMb` | `16` | the file moves aside at this size; `0`: no limit |
| `fileKeep` | `2` | how many files moved aside stay until the next start |
| `fileLevel` | `2` | the file has at least this level, 0 to 2, whatever the console has |
| `crashReports` | `true` | a report in `~/.local/state/newm/crashes` when something stops newm |
| `crashReportLines` | `200` | how many lines of the log a report takes along, 0 to 1000 |
| `crashReportsKept` | `10` | how many reports stay |
| `crashCard` | `true` | a card at the next start tells of the report |

In Lua and JSON: `log = { file_limit_mb, file_keep, file_level, crash_reports, crash_report_lines, crash_reports_kept, crash_card, level, areas }`.

## windowRule { }, layerRule { }

Caulis' rules, for what newm's `view { rules }` does not have (Hyprland's window rules on how
a window behaves). Where windows go stays newm's: `view { rules }`.

```kotlin
windowRule { appId("mpv"); keepAwake = true }                         // idle_inhibit
windowRule { appId(Regex(".*")); ignore(WindowRequest.MAXIMIZE) }   // suppress_event maximize
windowRule { title("Firefox — Sharing Indicator"); hiddenFromCapture = true }   // no_screen_share
windowRule { appId("steam"); takesFocus = false }                     // no_initial_focus
windowRule { appId("org.gnome.Calculator"); minSize(300, 400) }       // min_size
layerRule { namespace("fuzzel"); blur = true; dimAround = 0.4f }     // layerrule blur, dim_around
```

Which windows: `appId(...)`, `title(...)` (a text or a `Regex`), `program(...)`,
`initialAppId`, `initialTitle`, `isXwayland()`, `isFloating()`, `isFullscreen()`, `unless { }`,
`anyOf { }`, `where { window -> ... }`. What they do: `keepAwake`, `ignore(WindowRequest.FULLSCREEN,
MAXIMIZE, MINIMIZE, ACTIVATE, RESTORE)`, `hiddenFromCapture`, `takesFocus`, `minSize`, `maxSize`,
`tags(...)`. Panels: `namespace(...)`, `layer(...)`; `blur`, `cornerRadius`, `shadow`,
`opacity`, `dimAround`, `hiddenFromCapture`. config.kts only for now.

## Events

| Call | When |
|---|---|
| `onStartup { }` | once newm has started: start programs here |
| `onReconfigure { }` | after the configuration was loaded again |
| `everyFrame { }` | about 30 times a second (keep it short) |
| `launch("command")` | starts a program, anywhere in the configuration |

## Everything a key can do

Inside `keys { }`:

| Call | What it does |
|---|---|
| `launch("command")` | start a program |
| `move(di, dj)` | focus the window beside (`-1, 0` left, `0, 1` down) |
| `moveFocusedView(di, dj)` | move the focused window by tiles |
| `resizeFocusedView(di, dj)` | make it wider or taller by tiles (negative: smaller) |
| `basicScale(ds)` | zoom: `1` out, `-1` in |
| `basicMove(di, dj)` | move the view over the wall |
| `fitFocusedView()` | zoom so the window fills the screen |
| `sideBySide()` | the window and its neighbour side by side, and back |
| `toggleOverview(onlyActiveWorkspace = false)` | the overview |
| `toggleFullscreen()` | fullscreen, and back |
| `toggleFocusedViewFloating()` | float, and back |
| `moveInStack(1)` | the next window of a stack |
| `cycleViews(1)`, `cycleViews(-1)`, `gotoView(index)` | windows in turn, or by number |
| `moveWorkspace(1)`, `changeFocusedViewWorkspace(1)` | the next monitor's wall; send the window there |
| `swallowFocusedView()` | the window takes the place of the one it was started from |
| `closeFocusedView()` | close the window |
| `enterLauncherOverlay()` | the launcher |
| `toggleKeyHelp()` | the keys' help |
| `toggleClipboard()` | the clipboard's history |
| `screenshot()`, `screenshotScreen()`, `screenshotWindow()` | the chooser; the screen; the window |
| `restoreRest()` | the windows left out when the session came back (more than `session { maxWindows }`) |
| `scratchpad("name")` | show or hide a scratchpad |
| `ensureLocked(dim = true)` | lock |
| `updateConfig()` | load the configuration again |
| `terminate()` | log out |
| `command("name", "argument")` | one of `newm cmd`'s commands: `command("bar", "power")` |
| `caulis.run("volume +5")` | an action of Caulis: `"volume -5"`, `"volume mute"`, `"mic-mute"`, `"brightness +5"`, `"keyboard-layout next"` |

In Lua and JSON an action is a text. `"terminal"` opens the terminal newm found. Otherwise it
is the call's name in snake_case and its arguments: `"move -1 0"`,
`"toggle_overview only_active_workspace=true"`, `"launch firefox"`, `"screenshot"`,
`"toggle_clipboard"`. Caulis's actions are written as they are: `"volume +5"`,
`"brightness -5"`, `"mic-mute"`.

## newm cmd

From a terminal, a script or a bar inside newm (it talks to the running newm over the
session bus):

```sh
newm cmd debug                  # the layout: every window with its app id and place, the monitors
newm cmd config                 # every setting in use
newm cmd keys                   # every key bound now, as "Super+Shift+H  Move the window left"
newm cmd update-config          # load the configuration again
newm cmd lock                   # lock the screen
newm cmd open-launcher          # the launcher (close-launcher closes it)
newm cmd launcher firefox       # start a program as the launcher does
newm cmd inhibit-idle           # no locking or sleeping while it runs (Ctrl+C ends it)
newm cmd caffeine [30|on|off]   # the screen stays on: for minutes, until off, or off now
newm cmd clean                  # tidy up the wall
newm cmd bar power              # a popup of the bar: calendar, volume, network, bluetooth,
                                #   battery, power, quick, colors, tray 0, close
newm cmd colors [nord|wallpaper|#5b8cc8]   # the colours in use, or new ones
newm cmd displays extend        # a second monitor: extend, mirror, laptop, other
newm cmd scratchpad drop        # show or hide a scratchpad
newm cmd special music          # show or hide a special workspace ("special" without a name)
newm cmd restart                # end newm so that it starts again (not while locked)
newm cmd restart keep           # the same, and your windows open again after it
newm cmd restore-rest           # the windows left out then (more than session { maxWindows })
newm cmd autostart              # the programs of autostart { } and how each is
newm cmd play-startup-sound     # the startup sound now (or a preset: play-startup-sound glass)
newm cmd log [200]              # the log's last lines, also with no newm running
newm cmd log problems           # only errors and warnings; "log follow": lines as they come
newm cmd log levels             # the areas and their levels
newm cmd log input=3 bar=2      # areas in detail (0..3), now; "input=reset", "reset": back; "all=2": all
newm cmd report                 # a bug report in one file, with what is private taken out (see troubleshooting)
newm cmd full-redraw on         # every frame drawn whole (for flicker); off: back
newm cmd unlock                 # unlock without the password: off unless enableUnlockCommand = true
```

`newm cmd unlock` is off by default: any program you run could otherwise unlock the screen
without your password. Turn it on (`enableUnlockCommand = true`, `enable_unlock_command` in
Lua and JSON) only on a computer for testing; otherwise it answers "Disabled".

Other commands of `newm`: `newm help`, `newm --version`, `newm install-session`.

## ui { }: the design tokens

One set of tokens draws the bar, menus, quick settings, sound, Wi-Fi and Bluetooth, notifications, the launcher, the lock screen, the keys' help, the clipboard, the on-screen display and the screenshot tool. A look (`theme`) brings its own; these change single ones, everywhere at once.

| Setting | Usual | What |
|---|---|---|
| `cornerScale`, `fontScale`, `spaceScale`, `shadowScale` | `1.0` | all corners, text, room, shadows at once |
| `radiusXs` … `radiusXl` | `6, 9, 14, 18, 22` (Jadefire `5, 8, 12, 16, 20`) | corners, from a key's cap to a dialog |
| `captionSize`, `labelSize`, `bodySize`, `titleSize`, `headlineSize` | `11, 12, 13, 15, 18` | type sizes |
| `fill`, `fillHover`, `selected` | `0.07, 0.13, 0.16` | faint fills and the tint of what is chosen |
| `surfaceOpacity` | `0.97` | how opaque menus and cards are |
| `marker`, `gradientLevels`, `litEdges` | `false` (Jadefire `true`) | a thin line on what is chosen, levels filling into the highlight, edges lit from above |

## The lock screen, all of it: lock { }

Everything below sits in `panels { lock { ... } }` (JSON and Lua: the same names in snake_case).

| Setting | Usual | What |
|---|---|---|
| `transparent` | `false` | only its parts over the wallpaper, no card. From the moment it locks **nothing of the windows, panels or programs is drawn**, a wallpaper program's picture neither (then the colour) |
| `preset` | `"card"` | `"card"`, `"plain"` (no card, in the middle), `"left"`, `"bottom"`, `"minimal"` (clock and field alone), `"spread"` (over the whole screen: the time at a corner, the password low in the middle, the battery at the other corner) |
| `spreadMargin` | `72` | how far `"spread"` keeps its parts from the edges (`align = "right"`: the time at the right, the battery at the left) |
| `backdrop` | `"auto"` | `"auto"`, `"wallpaper"`, `"color"`: the latter two hide the desktop as `transparent` does |
| `backdropColor`, `blur`, `dim` | bar's, `0`, `0` | the colour, how far the wallpaper is blurred, how much darker (0..1) |
| `align`, `position` | by the preset | `left center right`; `top center bottom` |
| `font`, `clockFont`, `dateFont`, `messageFont` | system's | fonts |
| `clockSize`, `dateSize`, `messageSize` | `72`, `18`, `14` | sizes |
| `clockWeight`, `dateWeight`, `messageWeight` | `light`, `normal`, `normal` | `thin light normal medium semibold bold` |
| `clock`, `date` | `timeFormat`, `"EEEE, d MMMM"` | patterns (java.time); `""` hides |
| `fieldShape` | `"rounded"` | `rounded pill square underline` |
| `fieldWidth`, `fieldFill`, `fieldBorder`, `fieldBorderWidth` | `320`, -, accent, `0` | the password field |
| `placeholder` | `""` | words in it while empty |
| `mask` | `"dots"` | `dots stars none` (nothing shows as you type) |
| `showUser`, `displayName` | `true`, login name | the name above the field |
| `showAvatar`, `avatar` | `false`, `~/.face` | a round picture |
| `background`, `text`, `accent` | the bar's | colours |

```kotlin
// Glass: the eye behind, big thin clock, a pill.
panels { lock { transparent = true; dim = 0.25; clockSize = 96.0; clockWeight = "thin"; fieldShape = "pill"; placeholder = "Password" } }
// A quiet corner: at the left over a blurred wallpaper.
panels { lock { preset = "left"; backdrop = "wallpaper"; blur = 12; dim = 0.4; fieldShape = "underline"; mask = "stars" } }
// Plain and dark, nothing of the picture.
panels { lock { preset = "minimal"; backdrop = "color"; backdropColor = "#0b110e" } }
```

## Walls (Super+digit)

Each digit is a wall of its own, as Hyprland's workspaces: `Super+1`..`Super+9`, `Super+0` (wall 10). `Super+Shift+digit` sends the focused window there and goes along; `Super+Alt+digit` brings that wall onto this monitor. A wall left empty is forgotten; hidden walls are not drawn, and their programs are told nobody sees them (`xdg_toplevel.suspended`).

`fit-window` moved from `Super+0` to `Super+Shift+F`.

```kotlin
walls {
    digits = "walls"                // "screens": a digit is a screen of the wall you are on
    onOtherMonitor = "focus-monitor" // a wall another monitor has: "bring-here", "swap"
    backAndForth = true             // the digit of this wall: back to the one before
    followWindow = true             // Super+Shift+digit goes along
    forgetEmpty = true
    keep = listOf(1, 2)             // never forgotten
    style = "slide"                 // "slide-vertical", "fade", "slide-fade", "none"
    gap = 0                         // pixels between sliding walls
    slideFade = 0.0                 // how strong at the far end of a fade
    suspendAfter = 1.0              // seconds until programs on a hidden wall hear it; below 0: never
    onMonitorGone = "keep-wall"     // or "merge"
    hideSpecial = false             // a change of wall hides the special workspace
    order = "numbers"               // "stack": niri's list per monitor
    emptyBelow = true               // a stack keeps an empty wall below
    barShows = "both"               // the bar's "wall" module: "numbers", "map"
    warpPointer = false             // the pointer to the middle of the wall changed to
    holdWallpaper = true            // a moving wallpaper waits while walls change: smoother
}
animations { animation("walls", millis = 250) } // how long a change takes
```

Actions: `go-to-digit n`, `window-to-digit n`, `go-to-wall n`, `window-to-wall n`, `window-to-wall-silent n`, `wall-here n`, `next-wall`, `previous-wall`, `go-to-screen n`, `window-to-screen n`.

## preset = "niri"

`preset = "niri"` gives scrolling columns (`columns { }`), a stack of walls per monitor with an empty one below, niri's default keys and animations. It is a default below your configuration: everything you set goes over it, your keys too. `niri { configKdl = "~/.config/niri/config.kdl" }` takes the main settings of a niri configuration (layout, binds, animations, input, output, spawn-at-startup, environment); `newm cmd niri-import [file]` shows what is taken and what is left out. Custom shaders cannot be taken. Not there yet: tabbed columns, the screenshot UI of niri, touchpad gestures with niri's numbers, recent-windows switcher, window rules from the file.

`columns { }`, the scrolling columns of this preset:

| Setting | Default | What |
|---|---|---|
| `defaultWidth` | `0.5` | a new column's width: a part of the room; more than 1: pixels |
| `presetWidths`, `presetHeights` | | the widths `next-column-width` and the heights `next-window-height` go through |
| `centerFocused` | `"never"` | `"never"` (the view moves as little as it can), `"always"`, `"on-overflow"` |
| `alwaysCenterSingle` | `false` | a column alone on its wall stands in the middle |

## plugins

Where plugins are, which stay off, what each is told: see [Plugins](plugins.md).
