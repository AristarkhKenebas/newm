# Your programs in newm's colours

**English** · [Русский](../ru/app-themes.md)

`newm theme` carries a theme's palette to your terminal, shell, editors and more. It never runs by
itself, installing newm does nothing to your programs, and all of it goes back.

```sh
newm theme apply --dry-run    # what it would do; writes nothing
newm theme apply              # your configuration's theme (or orrery) to the programs installed
newm theme apply orrery --only foot,nvim
newm theme status             # what is applied, what you changed since
newm theme revert             # everything back; or: newm theme revert code,nvim
```

## How it stays out of your way

- **A new file of its own for each program**, in the place that program reads themes from.
- **A line in a file of yours only where a program needs one**: one marked line (and its comment),
  added once. The file is first copied to `~/.local/state/newm/theme/backups/<date>/<program>/`.
- **Exactly what was done** is in `~/.local/state/newm/theme/manifest.json`, with checksums. `revert`
  removes that and nothing else: your own later changes in that file stay. With nothing changed, the
  file is byte for byte what it was.
- **A file of newm's that you changed stays**, and `revert` says so (`--force` removes it).
- **A file that is there and is not newm's is not written over** (`--force` does). That program is left
  alone whole: never half a theme.
- **Programs not installed are skipped.** A dotfile that is a symlink stays one, its target is
  changed. A read-only file, or one from Nix (`/nix/store`, home-manager), is left alone and explained:
  put the same lines in your Nix configuration instead.
- **Open terminals** take the colours at once by the usual escape codes (`--no-live`: they do not).

## What is touched, per program

| Program | Its own new file | In your file |
|---|---|---|
| foot | `~/.config/foot/newm-<theme>.ini` | `foot.ini`: `include=` at the top. Your own `[colors-dark]` wins, and you are told. foot 1.26 or newer |
| Alacritty | `~/.config/alacritty/newm-<theme>.toml` | `alacritty.toml`: in `import`, first. Your own `[colors]` win, and you are told |
| Ghostty | `~/.config/ghostty/themes/<theme>` | `config`: `config-file = ?themes/<theme>` at the end, which wins over colours in the file itself (they stay there, for going back) |
| kitty | `~/.config/kitty/newm-<theme>.conf` | `kitty.conf`: `include` at the end |
| WezTerm | `~/.config/wezterm/colors/<theme>.toml` | nothing: add `config.color_scheme = "<theme>"` to your Lua |
| fish | `~/.config/fish/conf.d/newm-theme.fish` | nothing. Its colours are globals, above your universal ones, which are not changed |
| starship | none | `starship.toml`: `palette =` at the top, `[palettes.newm-<theme>]` at the end. Names (`red`) take the colours; a style written by number or `#hex` stays. A palette of your own: left alone |
| bash, zsh (only `--only bash`) | `~/.local/share/newm/theme/shell.sh`: `LS_COLORS`, `GREP_COLORS`, fzf, colours by name for a prompt | `.bashrc`, `.zshrc`: one line sourcing it. Your `PS1` stays |
| Neovim | `~/.config/nvim/colors/<theme>.lua`, `~/.config/nvim/plugin/newm-theme.lua` | nothing. Chosen once nvim has started, over what `init.lua` chose; any plugin manager is fine. `vim.g.newm_theme_transparent = true` for a see-through terminal |
| Vim | `~/.vim/colors/<theme>.vim`, `~/.vim/plugin/newm-theme.vim` | nothing (no vimrc is made: one would turn Vim's defaults off) |
| VS Code, VSCodium | a real colour theme in `~/.vscode/extensions/newm.<theme>-theme-1.0.0/` (`~/.vscode-oss/...`) | `settings.json`: `workbench.colorTheme`, comments and order kept; the extensions' list gets one entry |
| Zed | `~/.config/zed/themes/<theme>.json` | `settings.json`: `theme` |
| Helix | `~/.config/helix/themes/<theme>.toml` | `config.toml`: the `theme =` line |
| GTK 3, GTK 4 (only `--only gtk3,gtk4`) | `~/.config/gtk-3.0/newm-<theme>.css` | `gtk.css`: `@import` at the top. Only named colours: a program's own theme may ignore them |
| btop | `~/.config/btop/themes/<theme>.theme` | `btop.conf`: the `color_theme` line. Close btop first, it writes its settings over when it ends |
| bat | `~/.config/bat/themes/<theme>.tmTheme` | `bat/config`: `--theme=`; `bat cache --build` runs after |
| tmux | `~/.config/tmux/newm-<theme>.conf` | `tmux.conf`: `source-file` |
| fuzzel | `~/.config/fuzzel/newm-<theme>.ini` | `fuzzel.ini`: `include=` |
| cava | `~/.config/cava/themes/<theme>` | nothing: under `[color]` write `theme = '<theme>'` |

Firefox and other browsers are not themed: a browser's look needs an add-on of its own.

## Rolling back

`newm theme revert` is all it takes. If the manifest is gone: the backups are next to it, and each new
file says at its top who made it.

## A theme of your own

A theme is one folder, `~/.config/newm/themes/<name>/`, with no absolute paths: copy
`themes/orrery` and change `palette.toml`. It has named colours, then `[roles]` and `[ansi]` saying
what each is for. **That alone themes every program above**; `theme.json` says what newm itself does
with the colours (`{{name}}`, `{{name.hex}}`, `{{name/80}}`), `wallpaper.glsl` and `border.glsl` are
optional. Then `theme = "<name>"` in your configuration and `newm theme apply`.

In `apps/` a theme may have its own template for a program, named as in `themes/orrery/apps/`.

**What a theme can do is limited on purpose**, since themes may come from others: a palette holds
only `#rrggbb` colours; a template for foot, Alacritty, Ghostty, kitty, btop and the like may hold only
colour lines, one for VS Code or Zed only JSON, and is refused if it holds more; those for fish, bash,
zsh, Neovim, Vim, tmux are programs in their own right and always come from newm, with your palette in
them; files go only where this page says; a name with `/` or `..` is refused; `theme.json` sets only the
look, never a program to start. So applying a theme never runs anything from it.
