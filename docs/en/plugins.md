# Plugins

**English** · [Русский](../ru/plugins.md)

A plugin adds to the running newm: a module in the bar, results in the launcher, a theme, a key, a
gesture. Drop a file into `~/.config/newm/plugins/` and it runs; replace it and it reloads; delete it and
it is gone, with everything it added. Your windows stay.

| | Lua | Jar (Kotlin, Java) |
|---|---|---|
| To write | one file | a small project |
| Can reach | the table `plugin` | everything: every hook, all of newm and Caulis |
| Safety | **sandboxed** | **not sandboxed** |
| Reload | on save | when the jar is replaced |

> **A jar plugin runs with your rights and is not sandboxed.** It can read your files, what you type and
> what is on the screen, like any program you start. Installing one is running a program: install only
> what you trust. newm keeps a *broken* plugin from taking the desktop down; it does nothing against a
> *malicious* one.
>
> A Lua plugin has no files, no programs (unless you allow them), no Java, and cannot listen to your keys.

## Commands

```
newm cmd plugin list
newm cmd plugin disable <id>     # stays off, also after a restart
newm cmd plugin enable <id>
newm cmd plugin reload [id]
newm cmd <name> ...              # a command a plugin offers
```

None of them answer while the screen is locked, and nothing starts or stops by itself then.
For a key: `"L-F8": "plugin reload"`. A key may name what a plugin offers before it has started:
`plugin run <action>`, `plugin cmd <name>`.

## Settings

```kotlin
plugins {
    disabled = listOf("noisy")
    settings("bar-clock", "format" to "HH:mm")
    allow("my-launcher", "exec")          // this Lua plugin may start programs
}
```

The same in `config.json` and `config.lua`: `"plugins": { "disabled": ["noisy"], "settings": { "bar-clock": { "format": "HH:mm" } }, "allow": { "my-launcher": ["exec"] } }`.

| config.kts | config.json, config.lua, config.py | Default | What |
|---|---|---|---|
| `enabled` | `enabled` | `true` | false: no plugin runs, no folder is followed (restart) |
| `directories` | `directories` | `~/.config/newm/plugins` | where plugins are (restart) |
| `disabled` | `disabled` | none | ids that stay off |
| `watch` | `watch` | `true` | follows the folders: hot reload (restart) |
| `settleMillis` | `settle_ms` | 300 | a changed file must be quiet this long before it is read |
| `failuresBeforeDisable` | `failures_before_disable` | 1 | failures before a plugin is disabled |
| `hangReportMillis` | `hang_report_ms` | 2000 | a call longer than this is logged with its stack; 0: never (restart) |
| `hangInterruptMillis` | `hang_interrupt_ms` | 5000 | a call this long has its thread interrupted; 0: never (restart) |
| `hangQuarantineMillis` | `hang_quarantine_ms` | 10000 | a call this long leaves the plugin off at the next start; 0: never (restart) |
| `disableAfterHang` | `disable_after_hang` | `true` | a plugin that held up the desktop is disabled once its call returns |
| `leakCheckMillis` | `leak_check_ms` | 30000 | after an unload: when to look whether its classes left memory; 0: never |
| `maxLeakedGenerations` | `max_leaked_generations` | 8 | with this many left in memory, hot reloads wait for a restart |
| `allowUnsafePermissions` | `allow_unsafe_permissions` | `false` | run also files others can write to |
| `stateFile` | `state_file` | `~/.local/state/newm/plugins.properties` | where what `plugin disable` and a hang said is kept |
| `settings(id, ...)` | `settings` | none | what each plugin is told |
| `allow(id, ...)` | `allow` | none | what a Lua plugin may do beyond its sandbox: `exec` starts programs |

The log: `newm cmd log plugins 3`, and `newm cmd log plugin-<id> 3` for one plugin.

## Tutorial: your first plugin, in Lua

Save this as `~/.config/newm/plugins/bar-clock.lua`:

```lua
-- id: bar-clock
-- version: 1.0
-- api: newm:0.1
plugin.bar_module("bar-clock", {
  where = "right",
  icon = "schedule",
  every_seconds = 10,
  text = function() return os.date("HH:mm") end,
  on_click = function() plugin.notify(os.date("EEEE, d MMMM")) end,
})
```

It is in the bar at once. Change something and save: it runs anew. Make a mistake: a card says what is wrong,
and the plugin stays off until you save again. Ready examples of each kind are in
[`examples/plugins/`](../../examples/plugins/README.md).

Everything of [Caulis's plugins](https://github.com/AristarkhKenebas/caulis/blob/main/docs/plugins.md) is there
(`plugin.bind`, `plugin.on`, `plugin.action`, `plugin.command`, `plugin.every`, `plugin.after`, `plugin.run`,
`plugin.windows`, `plugin.notify`, `plugin.get`, `plugin.set`, ...), and newm's parts:

| Call | What |
|---|---|
| `plugin.bar_module(name, { text, icon, where, every_seconds, on_click, on_right, on_middle, on_scroll })` | a module in the bars; the configuration may also name it in `left`, `center`, `right` |
| `plugin.launcher_provider(function(query) ... end)` | results: `{ title, comment, icon, kind, value, run }` |
| `plugin.launcher_panel(kind, function(result) ... end)` | the panel of results of a kind (Right opens it): `{ title, subtitle, facts, actions }` |
| `plugin.power_item(label, fn)` | a line in the bar's power menu |
| `plugin.menu(title, { { label, run }, ... })` | a menu at the pointer, now |
| `plugin.radial_item(label, fn)` | a sector of the radial menu |
| `plugin.key_help(keys, what)` | a line in the keys' help (Super+/) |
| `plugin.wallpaper(name, glsl)` | a moving wallpaper for `background { shader = "name" }` |
| `plugin.swipe(fingers, "up", fn)` | a swipe on the touchpad |

Themes are for jar plugins. `os.date` takes Java's date patterns (`"HH:mm"`, `"EEEE, d MMMM"`).

Each returns a handle: `handle.remove()`. Everything goes by itself when the plugin does.

The limit: one call may run half a second; a longer one, also inside `pcall`, disables the plugin.

## Tutorial: a jar plugin

Copy [`examples/plugins/jar`](../../examples/plugins/jar). `caulis-plugin.properties` says who it is:

```
id = my-plugin
version = 1.0
api = newm:0.1
main = example.ExamplePlugin
depends = other-plugin>=1.0, nice-to-have?
```

`api` is what it was written for. `newm:0.1` needs newm; `caulis:0.1` runs on any Caulis compositor. A
plugin for an API this newm does not offer is refused with a card; nothing breaks.

```kotlin
class ExamplePlugin : NewmPlugin {
    override fun enable(context: PluginContext<NewmPluginApi>) {
        val api = context.api
        api.barModule("example") { text { "hello" }; onClick { toggleOverview() } }
        api.onWindowOpened { window -> context.log.info("opened ${window.appId}") }
    }
}
```

Build it and copy the jar into the folder. It starts; copy a new one over it and it reloads. It gets:

- from newm: `barModule`, `launcherProvider`, `launcherPanel`, `powerMenuItem`, `showMenu`, `radialItem`, `keyHelp`, `theme`, `wallpaper`, `swipe`, and `layout`, the whole of newm, as `config.kts` has it;
- from Caulis ([the list](https://github.com/AristarkhKenebas/caulis/blob/main/docs/plugins.md)): window events, input interception, keys, actions, commands, timers, drawings, widgets, effects, shaders, Wayland protocols.

For more than a chip in the bar, `addWidget` with a `compose { }` of your own: its Compose is newm's.

What goes through `api` is taken away when the plugin goes, and what it throws is caught. What you do through
`api.caulis` or `api.layout` directly is not: put each closable into `context.scope`.

## When things go wrong

- **It throws**: it is disabled, a card says why, everything it added goes. `newm cmd plugin enable <id>` or a new file tries again.
- **Its new file does not work**: the one before goes on, with a card.
- **It holds up newm**: after 2 seconds the log gets its stack, after 5 its thread is interrupted, after 10 it is
  written down so that the next start leaves it off. When the call returns it is disabled, with a card. **A loop that
  never returns cannot be stopped from inside**: the desktop stays frozen until newm is killed, and starts without
  that plugin the next time.
- **It stays in memory after unloading**: the log says so, 30 seconds later. Eight of those and hot reloads wait for a restart.

With no plugin in the folder, plugins cost one thread waiting in the kernel: nothing per frame, no timers.
