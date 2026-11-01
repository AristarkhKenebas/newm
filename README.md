<div align="center">

<img src="docs/assets/brand/banner.png" alt="newm — your windows on a big canvas, one digit away" width="100%">

# <img src="docs/assets/brand/logo.svg" alt="" height="40" align="center"> newm

**Your windows arrange themselves. You just walk around.**

**English** · [Русский](README.ru.md) · [Deutsch](docs/de/getting-started.md) · [Español](docs/es/getting-started.md)

[![License: MIT](https://img.shields.io/badge/license-MIT-3ddc97.svg?labelColor=111a15)](LICENSE)
[![Wayland compositor](https://img.shields.io/badge/Wayland-compositor-13995f.svg?labelColor=111a15)](https://wayland.freedesktop.org/)
[![On Caulis](https://img.shields.io/badge/on-Caulis%20%C2%B7%20Kotlin%2FJVM-f2b33d.svg?labelColor=111a15)](https://github.com/AristarkhKenebas/caulis)
[![Look: Jadefire](https://img.shields.io/badge/look-Jadefire-e8552d.svg?labelColor=111a15)](docs/en/brand.md)

</div>

Most window managers make you a tile-puzzle champion. newm is a Wayland compositor that does the puzzle for you:

- **A digit picks a wall.** Work on 1, mail on 2, that one game on 7.
- **A wall is a big canvas of screens.** Open windows and they settle in by themselves: one whole, then halves, then quarters. The fifth starts a new screen right next door.
- **Super + arrow walks the canvas like a map.** Add Shift and the window comes along, add Ctrl and it changes size. Tap Super alone and you see everything at once.

That is the whole model. It fits in a tweet, and you will have it in your fingers by lunch.

<p align="center"><img src="docs/assets/shots/default.jpg" alt="newm as it comes: a still picture, three terminals on a screen, the bar's islands at the top"><br>
<sub><b>As it comes.</b> A still picture, no blur, nothing drawn while you do nothing. Your laptop's fan will forget it is there.</sub></p>

## Install in three lines

```sh
git clone https://github.com/AristarkhKenebas/newm
cd newm
./install.sh
```

Then log in on a text console and type `newm`, or choose it on your login screen. Needs Java 27 and a few libraries: [every distribution's exact commands](docs/en/install.md). On NixOS it is a flake: [NixOS](docs/en/install/nixos.md).

Lost? **Super+/** shows every key, and you can search it. **Super+T** is a terminal, **Super+D** finds anything.

## A look around

<p align="center"><img src="docs/assets/shots/jadefire.jpg" alt="The Jadefire look: a dragon's eye as a moving wallpaper, a flowing focus border"><br>
<sub><b>Jadefire</b> (<code>showcase/</code>): newm's own look. The dragon's slit pupil follows your pointer, and it blinks. Only the eye is redrawn, the rest of the picture is kept.</sub></p>

<p align="center"><img src="docs/assets/wallpapers/dragon-eye.webp" alt="The dragon's eye moving: the pupil follows the pointer" width="560"><br>
<sub><b>Not a photo, not a video.</b> Every scale, lid and fleck of the iris is a real GLSL shader, about 450 lines, computed by your GPU at the size of your screen. It is mathematics all the way down: no picture files behind it. <a href="src/main/resources/newm/wallpapers/dragon-eye.glsl">Read it</a>, or write your own wallpaper in one file.</sub></p>

<table>
<tr><td width="50%" align="center"><img src="docs/assets/templates/glacier.jpg" alt="glacier"><br><sub><b>glacier</b>: a lattice of ice crystals that wake near the pointer</sub></td>
<td width="50%" align="center"><img src="docs/assets/templates/harbor.jpg" alt="harbor"><br><sub><b>harbor</b>: a menu bar and a Dock, for those who like one</sub></td></tr>
<tr><td align="center"><img src="docs/assets/templates/plain.jpg" alt="plain"><br><sub><b>plain</b>: no picture at all, just colours running together</sub></td>
<td align="center"><img src="docs/assets/templates/ribbon.jpg" alt="ribbon"><br><sub><b>ribbon</b>: one bar from edge to edge</sub></td></tr>
<tr><td align="center"><img src="docs/assets/shots/launcher.jpg" alt="The launcher"><br><sub><b>The launcher</b> (Super+D): programs, files, sums, graphs, emoji, even newm's own settings. Typos forgiven</sub></td>
<td align="center"><img src="docs/assets/shots/keys.jpg" alt="The keys' help"><br><sub><b>The keys' help</b> (Super+/): searchable, with every key you have bound</sub></td></tr>
<tr><td align="center"><img src="docs/assets/shots/overview.jpg" alt="The overview"><br><sub><b>The overview</b> (tap Super): everything at once, point and you are there</sub></td>
<td align="center"><img src="docs/assets/shots/lock.jpg" alt="Four lock screens"><br><sub><b>The lock screen</b>: yours to arrange. It tells you about Caps Lock and the layout, too</sub></td></tr>
</table>

### Every ready look

Seventeen, each one file with a note on every line, all with the same keys. Copy one over your `config.kts`, save, done: no logging out.

<table>
<tr><td width="33%" align="center"><a href="docs/en/templates.md"><img src="docs/assets/templates/dawn.jpg" alt="dawn"></a><br><sub><b>dawn</b>: ridges at first light, a still picture</sub></td><td width="33%" align="center"><a href="docs/en/templates.md"><img src="docs/assets/templates/drift.jpg" alt="drift"></a><br><sub><b>drift</b>: a moving wallpaper that stays cheap</sub></td><td width="33%" align="center"><a href="docs/en/templates.md"><img src="docs/assets/templates/calm.jpg" alt="calm"></a><br><sub><b>calm</b>: quiet colours, slow movement</sub></td></tr>
<tr><td width="33%" align="center"><a href="docs/en/templates.md"><img src="docs/assets/templates/classic.jpg" alt="classic"></a><br><sub><b>classic</b>: as a desktop always looked</sub></td><td width="33%" align="center"><a href="docs/en/templates.md"><img src="docs/assets/templates/light.jpg" alt="light"></a><br><sub><b>light</b>: small machines, long battery</sub></td><td width="33%" align="center"><a href="docs/en/templates.md"><img src="docs/assets/templates/bare.jpg" alt="bare"></a><br><sub><b>bare</b>: no bar, only windows</sub></td></tr>
<tr><td width="33%" align="center"><a href="docs/en/templates.md"><img src="docs/assets/templates/niri.jpg" alt="niri"></a><br><sub><b>niri</b>: scrolling columns and niri's keys</sub></td><td width="33%" align="center"><a href="docs/en/templates.md"><img src="docs/assets/templates/monk.jpg" alt="monk"></a><br><sub><b>monk</b>: the keyboard only</sub></td><td width="33%" align="center"><a href="docs/en/templates.md"><img src="docs/assets/templates/voyage.jpg" alt="voyage"></a><br><sub><b>voyage</b>: squeezes the battery</sub></td></tr>
<tr><td width="33%" align="center"><a href="docs/en/templates.md"><img src="docs/assets/templates/vista.jpg" alt="vista"></a><br><sub><b>vista</b>: big and ultrawide monitors</sub></td><td width="33%" align="center"><a href="docs/en/templates.md"><img src="docs/assets/templates/carnival.jpg" alt="carnival"></a><br><sub><b>carnival</b>: loud colours, a live wallpaper</sub></td></tr>
<tr><td width="33%" align="center"><a href="docs/en/templates.md"><img src="docs/assets/templates/orrery.jpg" alt="orrery"></a><br><sub><b>orrery</b>: a night sky, different each time</sub></td></tr>
</table>

```sh
cd ~/.config/newm && mv config.kts config.kts.bak && cp carnival/config.kts config.kts
```

## What makes it different

- **Windows place themselves, predictably.** No dwindling into slivers, no mental binary tree. Four to a screen, then the next screen.
- **Save and it is on.** Change `config.kts`, save, see it. A mistake shows up on screen with its line, and your desktop keeps working.
- **Written for humans.** The starting config has a note on every line, in your language: English, Russian, German or Spanish (and [adding one](docs/README.md) is one file).
- **Everything built in, nothing mandatory**: a bar with Wi-Fi, Bluetooth, sound and quick settings, notifications, launcher, lock screen, clipboard history, screenshots, a task manager, a Dock. Prefer waybar, mako and fuzzel? They work.
- **Touchpads first.** Three fingers to move, four to zoom and change walls, five for the launcher, all following your fingers.
- **Quiet by default.** Moving wallpapers and blur are one line away, not on your battery bill.
- **Bring your habits.** `preset = "niri"` gives scrolling columns and niri's keys. Hyprland's animations, curves, rules and permissions [have the same names](docs/en/hyprland.md). JSON, Lua and old newm's `config.py` are read too.
- **Plugins**: [Lua](docs/en/plugins.md) (simple, sandboxed) or a jar (the full API, reloaded while running).
- **The boring parts too**: X11 programs through Xwayland, screen sharing through the portals, a flake and a NixOS module, `newm cmd report` for a bug report without your private data.

## Install on your system

| System | Page |
|---|---|
| NixOS | [NixOS](docs/en/install/nixos.md) |
| Arch, EndeavourOS, Manjaro, CachyOS | [Arch](docs/en/install/arch.md) |
| Debian 13+, Ubuntu 24.04+, Mint, Pop!_OS | [Debian and Ubuntu](docs/en/install/debian-ubuntu.md) |
| Fedora, Nobara | [Fedora](docs/en/install/fedora.md) |
| openSUSE Tumbleweed | [openSUSE](docs/en/install/opensuse.md) |
| Void Linux | [Void](docs/en/install/void.md) |
| Gentoo | [Gentoo](docs/en/install/gentoo.md) |
| Alpine (musl, untested) | [Alpine](docs/en/install/alpine.md) |
| Something else | [Other systems](docs/en/install/other.md) |

## Documentation

In [other languages](docs/README.md): [Русский](docs/ru/README.md), [Deutsch](docs/de/getting-started.md), [Español](docs/es/getting-started.md).

- [Install](docs/en/install.md): what newm needs, and every system
- [Everyday use](docs/en/using.md): keys, gestures, the overview, screenshots, the clipboard
- [Your configuration](docs/en/configuration.md)
- [Every setting](docs/en/settings.md), and `newm cmd`
- [When something goes wrong](docs/en/troubleshooting.md)
- [All of the documentation](docs/en/README.md)
- [What changed](CHANGELOG.md)

Found a problem? Please [open an issue](https://github.com/AristarkhKenebas/newm/issues)
([what to put in it](docs/en/testing.md#reporting-a-problem)).

## Credits

newm was written in Python by Jonas Bucher ([jbuchermn/newm](https://github.com/jbuchermn/newm)),
on pywm and wlroots, and is no longer maintained there. This newm carries it on: ported to
Kotlin, one to one in how it behaves, and built on the
[Caulis](https://github.com/AristarkhKenebas/caulis) compositor library. The original Python
code is kept in [`legacy/`](legacy) for reference.

## License

MIT, as the original newm. See [LICENSE](LICENSE).
