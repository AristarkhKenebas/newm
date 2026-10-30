# Ready configurations

**English** · [Русский](../ru/templates.md)

newm writes five ready configurations next to your own, in `~/.config/newm/` (existing ones stay).
Each is a complete `config.kts` with a note on every line. To switch, keep your own and copy one:

```sh
cd ~/.config/newm
mv config.kts config.kts.bak
cp light/config.kts config.kts      # or bare/, calm/, classic/, showcase/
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

## calm: quiet

A muted sage, words alone in the bar, slow even movement, a lock screen with its parts at the left
over the blurred picture.

![calm](../assets/templates/calm.png)

## classic: as a desktop always looked

One solid strip with a clock in the middle, the classic blue-grey, light or dark.

![classic](../assets/templates/classic.png)
