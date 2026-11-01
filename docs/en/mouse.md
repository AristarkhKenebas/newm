# The mouse

**English** · [Русский](../ru/mouse.md)

Every button and wheel can do something, alone or with keys held: back and forward, a gesture
button, the wheel's click, a side wheel, any button at all.

## Which button is which

```
newm cmd input watch
```

Press a button or turn a wheel and it says what newm sees: `MouseSide (BTN_SIDE, 275): pressed,
not bound here`. Ctrl+C ends it. Nothing appears? Then that button sends nothing newm can hear;
see [below](#a-button-that-sends-nothing). Typing keys are never named, only that one was
pressed, nothing of this goes to the log, and nothing is listened to while the screen is locked.

## Names

| Name | Also | What it usually is |
|---|---|---|
| `MouseLeft`, `MouseRight` | `BTN_LEFT`, `BTN_RIGHT` | the main buttons |
| `WheelClick` | `MouseMiddle`, `BTN_MIDDLE` | pressing the wheel |
| `ThumbBack` | `MouseSide`, `BTN_SIDE`, `Button8` | the back button of most mice |
| `ThumbForward` | `MouseExtra`, `BTN_EXTRA`, `Button9` | the forward button of most mice |
| `MouseForward`, `MouseBack`, `MouseTask` | `BTN_FORWARD`, `BTN_BACK`, `BTN_TASK` | further buttons, each mouse its own |
| `WheelUp`, `WheelDown` | | the wheel |
| `WheelLeft`, `WheelRight` | | a side wheel, or tilting the wheel |
| `mouse:275`, `mouse:0x113` | | any button by its code |

With keys: `Super+ThumbBack`, `Ctrl+Alt+MouseTask`. They must match exactly: `Super+Shift+...` is not
`Super+...`. Most mice's back button is `BTN_SIDE`, not `BTN_BACK`; `input watch` tells.

## Bindings

```kotlin
mouse {
    bind("Super+WheelClick", "overview")                       // any action of the keys' page
    bind("ThumbBack", "launch", "foot", pass = true)           // the program gets the press as well
    bind("Super+WheelDown", "zoom-out", cooldownMillis = 150)  // at most every 150 ms
    on("Alt+MouseTask", "Say hello") { launch("notify-send hello") }   // code of your own
    click("MouseTask", "overview")                             // pressed and let go, no movement
    longPress("MouseTask", "launcher", millis = 500)           // held half a second
    release("MouseForward", "key-help")                        // when let go
    gesture("Super+MouseTask") {                               // held and moved
        left("previous-screen"); right("next-screen"); up("overview"); down("key-help")
        click("radial-menu")                                   // not moved
        threshold = 40.0                                       // how far before a way counts
        repeatEvery = 0.0                                      // again every so many units (0: once)
        freezePointer = true                                   // the pointer stays where it is
    }
    unbind("Super+ThumbBack")                                  // a usual one you do not want
    defaults = false                                           // none of the usual ones
}
```

**Consumed or passed on.** By default a bound press belongs to newm and the program under the
pointer never hears of it, nor of its release. With `pass = true` the action runs and the program
gets the press and the release as well. What is not bound goes to the program as always.

A binding wins over `moveButton` and `resizeButton`, and over the bar. Behind the lock screen there
are no mouse bindings, in an overlay (a window being moved, the launcher) neither.

The usual ones, without any line of yours:

| Combination | What |
|---|---|
| Super + `WheelUp` / `WheelDown` | previous and next screen (150 ms apart) |
| Super+Shift + `WheelUp` / `WheelDown` | the window onto the previous or next screen |
| Super+Ctrl + `WheelUp` / `WheelDown` | the view nearer and further |
| Super + `WheelClick` | the window on its whole screen, and back |
| Super + `WheelLeft` / `WheelRight` | previous and next screen (150 ms apart: a free-spinning wheel does not race) |
| Super+Shift + `WheelLeft` / `WheelRight` | the window onto the previous or next screen |
| Super+Ctrl + `WheelLeft` / `WheelRight` | the window narrower or wider |
| Super + `ThumbBack` / `ThumbForward` | previous and next wall |

Alone, the wheels scroll in the program and the thumb buttons go back and forward in it.

In config.json and config.lua the same under `mouse.bindings`: an action alone, or a table.

```json
{ "mouse": { "defaults": true, "bindings": {
    "Super+WheelClick": "overview",
    "ThumbBack": { "press": "launch foot", "pass": true },
    "Super+MouseTask": { "left": "previous-screen", "right": "next-screen", "click": "overview", "threshold": 40 },
    "MouseTask": { "click": "overview", "long_press": "launcher", "long_press_ms": 500 },
    "Super+ThumbForward": false
} } }
```

The table's words: `press` (or `action`), `release`, `click`, `long_press`, `left`, `right`, `up`,
`down`; `pass`, `cooldown_ms`, `long_press_ms`, `threshold`, `repeat_every`, `freeze_pointer`,
`while_locked`, `description`. In config.lua the action may be a function.

## The radial menu

A circle of 4 to 8 items that opens at the pointer. Move towards an item and let go.

```kotlin
mouse { bind("MouseTask", "radial-menu") }   // any button; off until you bind it

radial {
    item("Terminal", "terminal", icon = "terminal")          // the first on top, then clockwise
    item("Screenshot", "screenshot", icon = "camera")
    item("Notes", icon = "file") { launch("gnote") }         // code of your own
    forApp("firefox") {                                      // other items over this program
        item("New tab", "launch", "firefox --new-tab about:blank")
    }
    radius = 130.0                                           // the circle's size
    deadZone = 24.0                                          // the middle, where nothing is chosen
    showDelayMillis = 90                                     // a quick flick chooses without drawing it
    stayOpen = true                                          // let go in the middle: stays open
    keepSeconds = 60                                         // its memory is let go after so long closed
}
```

- **The way chooses, not the place:** the pointer stands still while it is open, so the same flick
  always does the same thing, near a screen's edge too (the circle moves inside the monitor).
- **Letting go** of the button acts on what is chosen. Let go in the middle: it stays open, and the
  wheel or the arrow keys go through the items; a click or Return acts; a right click or Escape closes.
- **From a key** (`keys { bind("Super+grave", "radial-menu") }`) it opens at once and stays open until a click.
- **Items:** with none of yours, eight usual ones. `icon` is one of newm's pictures in small letters:
  `terminal`, `camera`, `search`, `grid`, `clipboard`, `close`, `monitor`, `pin`, ...
- **Plugins** add items with `RadialItems.add(RadialItem("Words", Glyph.PLAY) { ... })`, and close what it returns when they go.
- **Its look** comes from the theme and the design tokens, its motion from the animations
  `radialIn`, `radialOut` and `radialSelect`. It never opens over the lock screen.
- Closed, nothing of it is drawn; not used, nothing of it is even made.

In config.json and config.lua:

```json
{ "mouse": { "bindings": { "MouseTask": "radial-menu" } },
  "radial": { "radius": 130, "items": [ { "label": "Terminal", "action": "terminal", "icon": "terminal" } ],
              "apps": { "firefox": [ { "label": "New tab", "action": "launch firefox --new-tab about:blank" } ] } } }
```

## A button that sends nothing

Some mouse buttons reach no program unless the mouse's own software asks for them. That may be so
for the **haptic button of the Logitech MX Master 4**: it was not known at the time of writing what
it sends on Linux, and the kernel's HID++ driver for this mouse works only over Bluetooth, not
through a Bolt receiver. newm has no HID++ driver of its own.

1. Run `newm cmd input watch` and press the button. If a line appears, bind that name.
2. If not, let [Solaar](https://pwr-solaar.github.io/Solaar/) turn it into a key: in its rule editor
   make a rule that matches the button and sends a key no keyboard has, such as `F20`. Solaar
   calls each button by its own name; a recent version is needed for this mouse.
3. `input watch` now says `the key F20: pressed`. Bind it: `keys { bind("F20", "radial-menu") }`.

This way has not been tried on the mouse itself.
