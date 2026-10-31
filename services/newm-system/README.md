# newm-system

The computer's state for the bars: `Status`, `NetworkManager`, `Bluetooth` and its agent, `Sound`, `PowerProfiles`, `Media`, `SystemStats`.

- Kind: service (change = restart).
- Entry points: those classes.
- Depends on: newm-util, caulis-wm, caulis-compose. Used by: the bars' views.
- Threads: D-Bus replies on the event loop, polling on its own threads; state is Compose state.
- Testing: `WifiPasswordTest` and others in the root project.
