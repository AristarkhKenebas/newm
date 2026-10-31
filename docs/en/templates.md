# Ready configurations

**English** · [Русский](../ru/templates.md)

newm writes six ready configurations next to your own, in `~/.config/newm/` (existing ones stay).
Each is a complete `config.kts` with a note on every line. To switch, keep your own and copy one:

```sh
cd ~/.config/newm
mv config.kts config.kts.bak
cp light/config.kts config.kts      # or bare/, calm/, classic/, showcase/, glacier/
```

Saved, it applies at once. Back: `mv config.kts.bak config.kts`.

## light: small and fast

A still picture, no shaders, no blur, only the quick animations, a thin strip, menus giving their
memory back after 10 seconds. Everything still works: the launcher, notifications, clipboard,
screenshots, the lock screen. For small machines and long battery life.

![light](../assets/templates/light.png)

## bare: only windows

No bar and no panels, no menus drawn ahead, no clipboard history, a small still picture. newm at its
smallest: about 200 MB idle. Notifications, the lock screen, the launcher (`Super+D`) and the keys'
help (`Super+/`) still work; each is a little slower the first time it opens (the launcher about
1 s instead of a quarter of a second).

## showcase: the dragon's eye

Everything to the max in the [Jadefire look](brand.md): the moving wallpaper, the glowing border,
springs, blur. See [the showcase](showcase.md).

![showcase](../assets/templates/showcase.png)

## glacier: blue ice

`theme = "glacier"`: glacier blue and pale ice on a deep night blue, over the bar, the menus, the
cards, the launcher and the lock screen. The wallpaper `ice-lattice` is a lattice of cut six-sided
crystals over a second, deeper one: the crystals near the pointer wake up and catch its light, a click
sends a ring of light through them, cracks of light wander along their edges. A border of flowing
ice, soft animations, terminals with what is behind them blurred, screens of four windows, and every
key ready: Super+arrows go, Super+Shift+arrows move the window, Super+Ctrl+arrows resize it,
Super+Alt+arrows go across monitors. Its light colours: `colorScheme = "light"`.

![glacier](../assets/templates/glacier.png)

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

![calm](../assets/templates/calm.png)

## classic: as a desktop always looked

One solid strip with a clock in the middle, the classic blue-grey, light or dark.

![classic](../assets/templates/classic.png)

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
