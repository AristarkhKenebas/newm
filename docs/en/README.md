# newm documentation

**English** · [Русский](../ru/README.md) · [Deutsch](../de/getting-started.md) · [Español](../es/getting-started.md) · [how to add a language](../README.md)

newm is a Wayland compositor for laptops and touchpads. A digit chooses a wall, a wall is a big
canvas of screens, windows arrange themselves on a screen, and Super with an arrow walks over the
canvas as over a map. Three fingers move over it, four zoom.

Start here:

1. [Install](install.md): what newm needs, a page for each distribution (NixOS, Arch,
   Debian and Ubuntu, Fedora, openSUSE, Void, Gentoo, Alpine, others), and how to start newm
   from a text console or your login screen.
2. [Everyday use](using.md): the keys and gestures, the overview, the bar, screenshots, the
   clipboard's history, the lock screen.
3. [Your configuration](configuration.md): change how newm looks and works. Saving the file
   applies it at once.

Then, when you need them:

- [Coming from Hyprland](hyprland.md): every Hyprland setting and what it is in newm.
- [The mouse](mouse.md): every button and wheel with any keys, gestures with a held button, the radial menu, `newm cmd input watch`.
- [Key bindings](keys.md): keys written as you say them ("Super+Backspace"), every action by name, ready-made sets.
- [Plugins](plugins.md): add to newm with a file: bar modules, launcher results, themes, gestures; in Lua or Kotlin.
- [Every setting](settings.md): all sections and settings with their defaults, everything a
  key can do, and `newm cmd`.
- [The start](startup.md): programs started with the session, the smooth start and its sound.
- [newm as the login screen](greeter.md): greetd with newm's own lock screen asking for the user and password.
- [Ready configurations](templates.md): seventeen looks to copy, from a keyboard-only one to a battery saver, and how to switch.
- [The showcase](showcase.md): a configuration with everything set up to the max, ready to copy.
- [Your programs in newm's colours](app-themes.md): `newm theme` for terminals, shells, editors; opt-in, and it goes back.
- [The Jadefire look](brand.md): newm's own colours, focus border and moving wallpapers, at once with `theme = "jadefire"`.
- [Animations](animations.md): newm's look, on in the starting configuration; off with one line, or each one by name as in Hyprland.
- [Bars](bars.md): newm's own bar and its popups, waybar and other bars, or no bar at all.
- [Lua, JSON, Nix and the old config.py](other-formats.md): the configuration in another language.
- [When something goes wrong](troubleshooting.md).
- [Testing newm](testing.md): a checklist for trying newm, and how to report a problem.
- [Working on newm](development.md): building it, and working on newm from inside newm.
- [What changed](../../CHANGELOG.md): the changelog.
