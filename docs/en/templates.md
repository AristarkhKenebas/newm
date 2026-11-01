# Ready configurations

**English** · [Русский](../ru/templates.md)

newm writes these ready configurations next to your own, in `~/.config/newm/` (existing ones stay).
Each is a complete `config.kts` with a note on every line. To switch, keep your own and copy one:

```sh
cd ~/.config/newm
mv config.kts config.kts.bak
cp light/config.kts config.kts      # or bare/, calm/, classic/, showcase/, glacier/, dawn/, drift/, plain/, ribbon/, harbor/, monk/, voyage/, vista/, carnival/, orrery/
```

Saved, it applies at once. Back: `mv config.kts.bak config.kts`.

## light: small and fast

A still picture, no shaders, no blur, only the quick animations, a thin strip, menus giving their
memory back after 10 seconds. Everything still works: the launcher, notifications, clipboard,
screenshots, the lock screen. For small machines and long battery life.

![light](../assets/templates/light.jpg)

## bare: only windows

No bar and no panels, no menus drawn ahead, no clipboard history, a small still picture. newm at its
smallest: about 200 MB idle. Notifications, the lock screen, the launcher (`Super+D`) and the keys'
help (`Super+/`) still work; each is a little slower the first time it opens (the launcher about
1 s instead of a quarter of a second).

![bare](../assets/templates/bare.jpg)

## showcase: the dragon's eye

Everything to the max in the [Jadefire look](brand.md): the moving wallpaper, the glowing border,
springs, blur. See [the showcase](showcase.md).

![showcase](../assets/templates/showcase.jpg)

## glacier: blue ice

`theme = "glacier"`: glacier blue and pale ice on a deep night blue, over the bar, the menus, the
cards, the launcher and the lock screen. The wallpaper `ice-lattice` is a lattice of cut six-sided
crystals over a second, deeper one: the crystals near the pointer wake up and catch its light, a click
sends a ring of light through them, cracks of light wander along their edges. A border of flowing
ice, soft animations, terminals with what is behind them blurred, screens of four windows, and every
key ready: Super+arrows go, Super+Shift+arrows move the window, Super+Ctrl+arrows resize it,
Super+Alt+arrows go across monitors. Its light colours: `colorScheme = "light"`.

![glacier](../assets/templates/glacier.jpg)

The wallpaper costs what the others do: drawn 30 times a second only while it is seen (15 on battery),
standing still after two minutes without input and under a fullscreen window. `shaderValues` has
`cellSize` (how big the crystals are, 1.0) and `sparkle` (the glints, 1.0; 0: none); `shaderColors`
changes its four colours (blue, pale ice, frost, the deep).

Terminals get the colours by one line of their own configuration (newm never changes a terminal's files):
`include=~/.cache/newm/themes/glacier/foot.ini` in `foot.ini`, or
`import = ["~/.cache/newm/themes/glacier/alacritty.toml"]` under `[general]` in `alacritty.toml`;
`source ~/.cache/newm/themes/glacier/terminal.env` gives bat, fzf and grep the same colours. Those
files are written while the look is in use.

## calm: quiet

A muted sage, words alone in the bar, slow even movement, a lock screen with its parts at the left
over the blurred picture.

![calm](../assets/templates/calm.jpg)

## classic: as a desktop always looked

One solid strip with a clock in the middle, the classic blue-grey, light or dark.

![classic](../assets/templates/classic.jpg)

## dawn: a still picture

Ridges at first light, an original picture in the template's own folder. Nothing moves, nothing draws
while you do nothing. Islands over the picture, colours made from it. About 398 MB in use (at most 432), measured on software rendering.

![dawn](../assets/templates/dawn.jpg)

## drift: a moving wallpaper that stays cheap

Slow molten shapes in `background { shader = "molten" }`: 20 frames a second (10 on battery), half
the pixels each way, standing still after a minute without input and under a fullscreen window. One
rounded bar in the gaps. Any other shader goes on that line; a heavier one costs more. About 421 MB in use (at most 452), measured on software rendering.

![drift](../assets/templates/drift.jpg)

## plain: no wallpaper

`background { gradient = listOf(...) }`: a quiet gradient and words on it, no shadows, no blur, short
animations. One colour instead: `color = "#2e3440"`. About 366 MB in use (at most 413), measured on software rendering.

![plain](../assets/templates/plain.jpg)

## ribbon: one bar from edge to edge

The one-piece opposite of the islands: `style = "solid"`, walls and the window at the left, the clock
in the middle, the processor with a small graph and the computer's state at the right, windows
close together below it. About 399 MB in use (at most 439), measured on software rendering.

![ribbon](../assets/templates/ribbon.jpg)

## harbor: a menu bar and a Dock

A thin bar at the top: the name of the program you are in, then Programs, Windows, Keys; the state of
the computer at the right. A [Dock](settings.md#dock-) at the bottom: pinned and running programs, a
click goes to a window or starts one, icons grow under the pointer, a dot says what runs, an icon
bounces while its program starts, the right button lists its windows. Windows tile in what is left,
on screens and walls as always. `autoHide = true` gives the room back. About 370 MB in use (at most 417), measured on software rendering.

![harbor](../assets/templates/harbor.jpg)

The folders of `dawn` and `harbor` hold their own pictures: `path = "dawn/wallpaper.jpg"` is read
from `~/.config/newm/`, so a whole look is one folder.

## monk: the keyboard only

One flat colour, square corners, no animations, a thin solid strip, columns. The pointer hides after 2 seconds and never moves the focus. For people who rarely touch the mouse.

![monk](../assets/templates/monk.jpg)

## voyage: a long way from the socket

A laptop battery saver: one dark colour, no animations, no glow, no blur, nothing drawn ahead, menus give back their memory after 5 seconds, the screen dims after a minute, goes dark after two, and sleeps after seven. Two windows to a screen.

![voyage](../assets/templates/voyage.jpg)

## vista: a big or ultrawide monitor

Five windows in columns on a screen, more air between them, larger type in the bar and the menus, a launcher and a lock screen that stay small in the middle instead of stretching across the width.

![vista](../assets/templates/vista.jpg)

## carnival: loud and alive

The moving wallpaper `molten` in pink, turquoise and yellow, a gradient border, windows that overshoot a little. Held cheap (half the pixels, 20 frames a second, 8 on battery, still after a minute), but it does use the GPU.

![carnival](../assets/templates/carnival.jpg)

## orrery: a night sky, never the same twice

`theme = "orrery"`: planets, some with rings and moons, nebulae, stars at three depths, glowing dust, a
meteor or a satellite now and then, all chosen anew at each start (`background { seed = 1234 }`: always the
same). Calm deep indigo with muted violet, teal and warm stars, one file of colours
([themes/orrery/palette.toml](app-themes.md#a-theme-of-your-own)). The bar is a thin see-through line
(`style = "thread"`), its walls small worlds with a moon per window (the module `orbits`).

It is the cheapest moving wallpaper newm has: the sky is drawn once and kept, and only small things are drawn
anew, each over its own few pixels: about 0.6% of what a full-screen shader at 30 frames a second redraws.
It stands still under windows that cover it, after two minutes without input, and goes slower on battery.
`shaderValues` has `planets`, `moons`, `twinkles`, `clouds`, `meteorEvery`, `satelliteEvery`, `spin` (planets turning on their axes, 0: still), `drift` (moons),
`nebula`, `stars`. Your terminal, shell and editors in the same colours: [`newm theme apply`](app-themes.md),
never by itself, all of it goes back.

![orrery](../assets/templates/orrery.jpg)

## The keys of all of them

Each has these (Super+/ shows every key), and any line can be changed in its `keys { }`:

| Keys | What they do |
|---|---|
| Super+arrows, Super+H/J/K/L | go to the window that way, and on across the screens |
| Super+Shift+arrows, Super+Shift+H/J/K/L | move the window that way |
| Super+Ctrl+arrows, Super+Ctrl+H/J/K/L | the window narrower, wider, shorter, taller |
| Super+Alt+arrows | go to the monitor that way |
| Super+Shift+Ctrl+arrows | take the window to the monitor that way (it keeps its size) |

## niri: for people coming from niri

`preset = "niri"`: scrolling columns, a stack of walls per monitor, niri's keys and animations; everything adjustable, and your `config.kdl` taken with `niri { configKdl = "..." }` (docs/en/settings.md).

![niri](../assets/templates/niri.jpg)
