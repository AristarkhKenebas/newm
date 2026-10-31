# newm-tray

The tray: StatusNotifier watcher and items.

- Kind: service (change = restart).
- Entry points: `Tray`, `TrayItem`.
- Depends on: newm-ui-kit, caulis-wm. Used by: the bar.
- Threads: D-Bus replies on the event loop; items are Compose state.
- Testing: Tests live in the root project.
