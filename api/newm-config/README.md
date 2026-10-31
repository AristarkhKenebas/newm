# newm-config

Settings by dotted path (`Config`, `configuredValue`), JSON, key notation.

- Kind: stable.
- Entry points: `Config`, `configuredValue`, `Json`, `keyNames`.
- Depends on: caulis-log. Used by: everything.
- Threads: event loop for reads; `take` on load.
- Testing: `ConfigTest`-style tests live in the root project (`DataConfigTest`, `KeyNotationTest`).
