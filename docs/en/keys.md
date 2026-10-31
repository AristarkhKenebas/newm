# Key bindings

**English** · [Русский](../ru/keys.md)

## The first one: close a window with Super+Backspace

Put this line into `~/.config/newm/config.kts` (anywhere, or inside `keys { }`) and save:

```kotlin
bind("Super+Backspace", "close-window")
```

That is all: newm takes it on at once. Logo+/ shows it among the other keys, and
`newm cmd keys` lists every key bound now.

## Writing keys

A key is written as you would say it: modifiers, then the key, joined with `+`.

```kotlin
bind("Super+Return", "terminal")
bind("Super+Shift+Q", "close-window")
bind("Ctrl+Alt+T", "launch", "foot")
bind("Print", "screenshot")
bind("Super", "overview")              // Super tapped alone
bind("Super+A Super+B", "launch", "firefox")   // a sequence: Super+A, then Super+B
```

- **Modifiers** (any case): `Super` (also `Logo`, `Win`, `Mod`, `Meta`), `Ctrl` (also
  `Control`), `Alt`, `Shift`. Their order does not matter.
- **Keys** (any case): a letter or digit, `Return` (`Enter`), `Space`, `Tab`, `Escape`
  (`Esc`), `Backspace`, `Delete`, `Insert`, `Home`, `End`, `PageUp`, `PageDown`, `Left`,
  `Right`, `Up`, `Down`, `F1` … `F35`, `Print`, `Minus` (`-`), `Equal` (`=`), `Plus`
  (`Super++`), `Comma`, `Period`, `Slash`, `Backslash`, `Grave`, `Semicolon`, `Apostrophe`,
  `BracketLeft`, `BracketRight`, `Menu`, and the laptop's keys: `VolumeUp`, `VolumeDown`,
  `Mute`, `MicMute`, `BrightnessUp`, `BrightnessDown`, `Play`, `NextSong`, `PreviousSong`.
  Any xkb name starting with `XF86` (`XF86Calculator`) works too.
- Keys are the same whatever the keyboard layout: Super+Q is Super+Q on a Russian layout.
- The laptop's keys (`XF86...`) work on the lock screen too.

A key newm cannot read is shown on screen with its line, and what it could have meant:
`config.kts:42: "Super+Bakspace": no key is called "Bakspace" (did you mean BackSpace?)`.

newm's own way of writing keys works as before: `"L-q"` is Super+Q, `"L-S-h"` Super+Shift+H,
`"L-"` Super tapped, `"C-A-t"` Ctrl+Alt+T.

## Actions

`bind(key, action, arguments...)`; the words the keys' help (Logo+/) shows come with the
action, or are your own: `bind("Super+B", "launch", "firefox", description = "Firefox")`.

| Action | Takes | What it does |
|---|---|---|
| `close-window` |  | Close the window |
| `terminal` |  | Open a terminal |
| `launch` | `command` | Start a program |
| `launcher` |  | Find and start a program |
| `focus-left` |  | Window to the left |
| `focus-right` |  | Window to the right |
| `focus-up` |  | Window above |
| `focus-down` |  | Window below |
| `next-window` |  | Next window |
| `previous-window` |  | Previous window |
| `go-to-window` | `number` | Window number n |
| `next-in-stack` |  | Next window of a stack |
| `overview` |  | All windows |
| `zoom-out` |  | Zoom out (see more) |
| `zoom-in` |  | Zoom in (see fewer) |
| `go-to-digit` | `number` | Wall number n (or screen, as walls { digits } says) |
| `window-to-digit` | `number` | Window onto wall number n (or screen) |
| `go-to-wall` | `number` | Wall number n |
| `window-to-wall` | `number` | Window onto wall number n, the wall along |
| `window-to-wall-silent` | `number` | Window onto wall number n, staying here |
| `wall-here` | `number` | Wall number n onto this monitor |
| `next-wall` |  | Next wall |
| `previous-wall` |  | Previous wall |
| `go-to-screen` | `number` | Screen number n of this wall |
| `window-to-screen` | `number` | Window onto screen number n of this wall |
| `focus-column-left` |  | Column to the left |
| `focus-column-right` |  | Column to the right |
| `focus-column-first` |  | First column |
| `focus-column-last` |  | Last column |
| `focus-window-up` |  | Window above in the column |
| `focus-window-down` |  | Window below in the column |
| `move-column-left` |  | Move the column left |
| `move-column-right` |  | Move the column right |
| `move-column-to-first` |  | Move the column to the start |
| `move-column-to-last` |  | Move the column to the end |
| `move-window-in-column-up` |  | Move the window up in its column |
| `move-window-in-column-down` |  | Move the window down in its column |
| `consume-into-column` |  | The next column's window into this column |
| `expel-from-column` |  | The column's last window into a column of its own |
| `consume-or-expel-left` |  | The window into the column to the left, or out of its column |
| `consume-or-expel-right` |  | The window into the column to the right, or out of its column |
| `next-column-width` |  | Next width of the column |
| `previous-column-width` |  | Previous width of the column |
| `next-window-height` |  | Next height of the window |
| `reset-window-height` |  | The window's usual height |
| `column-width` | `-10%` | Change the column's width |
| `window-height` | `-10%` | Change the window's height |
| `maximize-column` |  | The column on the whole width, and back |
| `expand-column` |  | The column takes the free room |
| `center-column` |  | The column in the middle |
| `center-visible-columns` |  | The columns in view in the middle |
| `column-to-wall-down` |  | The window onto the wall below |
| `column-to-wall-up` |  | The window onto the wall above |
| `move-wall-down` |  | This wall further down |
| `move-wall-up` |  | This wall further up |
| `fit-window` |  | Fit the window to the screen |
| `side-by-side` |  | Two windows side by side, and back |
| `move-window-left` |  | Move the window left |
| `move-window-right` |  | Move the window right |
| `move-window-up` |  | Move the window up |
| `move-window-down` |  | Move the window down |
| `next-screen` |  | Next screen |
| `previous-screen` |  | Previous screen |
| `window-to-next-screen` |  | Move the window onto the next screen |
| `window-to-previous-screen` |  | Move the window onto the previous screen |
| `swap-on-screen` |  | Swap the window with the next one on its screen |
| `promote-to-master` |  | Make the window the screen's master |
| `next-layout` | `[name]` | Next layout of the screen |
| `window-narrower` |  | Window narrower |
| `window-wider` |  | Window wider |
| `window-shorter` |  | Window shorter |
| `window-taller` |  | Window taller |
| `fullscreen` |  | Fullscreen, and back |
| `float` |  | Float, and back |
| `swallow` |  | Hide the focused terminal behind the program started from it |
| `next-monitor` |  | Next monitor |
| `previous-monitor` |  | Previous monitor |
| `window-to-next-monitor` |  | Window onto the next monitor |
| `window-to-previous-monitor` |  | Window onto the previous monitor |
| `focus-monitor-left` |  | Monitor to the left |
| `focus-monitor-right` |  | Monitor to the right |
| `focus-monitor-up` |  | Monitor above |
| `focus-monitor-down` |  | Monitor below |
| `window-to-monitor-left` |  | Window onto the monitor to the left (it keeps its size) |
| `window-to-monitor-right` |  | Window onto the monitor to the right |
| `window-to-monitor-up` |  | Window onto the monitor above |
| `window-to-monitor-down` |  | Window onto the monitor below |
| `special-workspace` | `[name]` | Special workspace, and back |
| `to-special-workspace` | `[name]` | Window into the special workspace |
| `from-special-workspace` |  | Window back onto the wall |
| `clipboard` |  | Clipboard history |
| `screenshot` |  | Screenshot: choose |
| `screenshot-screen` |  | Screenshot of the screen |
| `screenshot-window` |  | Screenshot of the window |
| `key-help` |  | These keys |
| `radial-menu` |  | The radial menu, at the pointer ([the mouse's page](mouse.md)) |
| `lock` |  | Lock the screen |
| `task-manager` |  | Task manager |
| `focus-timer` |  | Focus timer: start or stop |
| `reload` |  | Reload this configuration |
| `logout` |  | Log out |
| `caulis` | `action` | An action of Caulis (volume +5, brightness -5, mic-mute) |

`unbind("Super+S")` takes a key away (one of the template's you do not want); binding a key
again replaces what it did.

The screens' keys of the template (screens { }): Super+Space `next-layout`, Super+Shift+Space
`swap-on-screen`, Super+Ctrl+Return `promote-to-master`, Super+PageDown / Super+PageUp
`next-screen` / `previous-screen`, Super+Shift+PageDown / Super+Shift+PageUp
`window-to-next-screen` / `window-to-previous-screen`. On screens Super+Shift+arrows swap the
window with its neighbour on the screen (at the screen's edge: onto the next screen), and
Super+Ctrl+arrows resize it within its screen.

Several monitors (each has a wall of its own): Super+Alt+arrows `focus-monitor-left` ...
(the monitor that way gets the focus: the window focused there last; an empty one: nothing
has the keys, a new window opens there), Super+Shift+Ctrl+arrows `window-to-monitor-left` ...
(the window goes onto the monitor that way and keeps its size: on newm's wall its tiles, on
screens a place on a screen next to the window focused there last; a fullscreen window leaves
fullscreen first; its dialogs go along). With one monitor they do nothing.

Special workspaces by name — a music player kept in "music", shown and hidden with Super+M:

```kotlin
windowRule { appId("spotify"); specialWorkspace = "music" }   // Spotify always opens there, hidden
bind("Super+M", "special-workspace", "music")                 // show "music", and hide it again
bind("Super+Shift+M", "to-special-workspace", "music")        // the focused window into "music"
bind("Super+Ctrl+M", "from-special-workspace")                // the focused window back onto the wall
```

(More in [Every setting](settings.md#specialworkspace-).)

## With code of your own

Anything newm can do, as before — the key, its words for the help, and Kotlin inside `{ }`:

```kotlin
keys {
    "Super+Shift+Return"("A terminal in my projects") { launch("foot -D ~/projects") }
    "Super+Z" { basicScale(1); toggleOverview() }
}
```

Every function there: [Every setting](settings.md#everything-a-key-can-do).

## Ready-made sets

The starting `config.kts` has newm's keys, one per line, and a Hyprland-like set below them
(Super+C or Super+Backspace close, Super+R the launcher, Super+1 … Super+9 the windows in
turn): remove the `//` in front of the lines you want.

## config.json and config.lua

The same keys and action names, the action and its arguments in one text; `false` takes a
key away:

```json
"keys": {
  "Super+Backspace": "close-window",
  "Super+Return": "launch foot",
  "Super+1": "go-to-window 1",
  "XF86AudioMute": "volume mute",
  "Super+S": false
}
```

```lua
keys = {
  ["Super+Backspace"] = "close-window",
  ["Super+Return"] = "launch foot",
}
```

Besides these names, newm's layout methods (`"move -1 0"`, `"toggle_overview"`) and Caulis's
actions (`"volume +5"`, `"brightness -5"`) work as before.
