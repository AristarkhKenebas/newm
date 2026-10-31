# Example plugins

One of each kind. Copy a file into `~/.config/newm/plugins/` and it runs; save it and it runs anew; delete
it and it is gone. See [docs/en/plugins.md](../../docs/en/plugins.md).

| File | Shows |
|---|---|
| `lua/bar-clock.lua` | a bar module: text, icon, clicks, wheel |
| `lua/launcher-notes.lua` | a launcher provider, and a preview panel for its results |
| `lua/menus.lua` | a power menu item, a menu of your own, a radial menu item |
| `lua/gestures-and-keys.lua` | a swipe, a key, its line in the keys' help |
| `lua/wallpaper.lua` | a moving wallpaper |
| `jar/` | a jar plugin in Kotlin: all of those, and a theme |

To build the jar: `cd jar && gradle jar`, then copy `build/libs/*.jar` to the same folder.

**A jar plugin runs with your rights and is not sandboxed.** Lua plugins are.
