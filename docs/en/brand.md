# The Jadefire look

newm's own look: a glowing reptile's eye in the dark — deep emerald melting into jade, gold-amber
round the slit, a rim of ember fire, all of it on near-black green. One line turns it on:

```kotlin
theme = "jadefire"
```

It sets, wherever your configuration says nothing itself:

- **the colours** of the bar, its menus, the notification cards, the compositor's notices and the
  lock screen — dark and light (`colors { source = "jadefire" }` alone sets only these; the
  colours menu offers it too);
- **the focus border**: the shader `"jadefire"` — jade flowing into amber along the border, a
  spark going round, an urgent window pulsing ember (`focus { shader = "jadefire"; fps = 30 }`: its flow drawn 30 times a second),
  and a living glow outward from it, barely reaching the neighbours (`focus { glowSize = 16.0 }`; `0.0`: none);
- **the wallpaper**: `"dragon-eye"`, a dragon's face close up, whose slit pupil follows the pointer
  (`background { shader = "dragon-eye" }`). A picture of your own (`background { path }`) keeps
  its place.

What you set yourself always wins: `theme = "jadefire"` and `focus { width = 2.0 }` is Jadefire
with a thinner border. The [showcase configuration](showcase.md) shows all of it set up.

## The emblem

![The Jadefire emblem](../assets/brand/logo-256.png)

A dragon's eye in the side of its head: a slit pupil in an iris gold at the heart, jade further
out, ringed with fire; a heavy jade lid running back into an amber-tipped horn, a thick lower lid,
scales below. Dark inside and edged with deep emerald, it shows on light and dark pages alike and
stays clear down to 24 pixels. `docs/assets/brand/logo.svg` is the emblem (seven plain parts with
notes, simple to redraw), `logo-256.png` a picture of it. `banner.svg` is the repository's banner
and social preview (text over `banner-art.jpg`), `banner.png` its picture at 1280×640.

## The colours

| Token | Dark | | Token | Light |
|---|---|---|---|---|
| `abyss` | `#060908` | the deepest dark, behind everything | `paper` | `#f2f5ef` |
| `night` | `#0b110e` | backgrounds | `mist` | `#e3ebe4` |
| `basalt` | `#111a15` | surfaces: islands, cards, menus | `stone` | `#cbd8cf` |
| `moss` | `#18241d` | raised surfaces | | |
| `slate` | `#22322a` | lines and edges | | |
| `emerald_deep` | `#0b5d3b` | the iris's rim | `emerald_deep` | `#0b5d3b` |
| `emerald` | `#13995f` | | `emerald` | `#0e8a57` |
| `jade` | `#3ddc97` | **the accent** | `jade` | `#2fb37a` |
| `jade_pale` | `#a6f4cf` | | | |
| `amber` | `#f2b33d` | **the highlight**, warnings | `amber` | `#b7791f` |
| `gold` | `#ffd772` | the glow round the slit | | |
| `ember` | `#e8552d` | **alerts**, urgent windows | `ember` | `#c2410c` |
| `ember_deep` | `#b3261e` | errors | | |
| `bone` | `#e8f0ea` | text | `ink` | `#10201a` |
| `lichen` | `#a3b5aa` | quieter text | `lichen` | `#4a5d52` |
| `fog` | `#66786e` | hints | | |

With Jadefire on, newm writes them to `~/.cache/newm/colors.json` and `colors.css` (and the
`-light` ones) — `@define-color jade #3ddc97;` — for waybar, GTK and your scripts; also by role:
`background`, `surface`, `text`, `accent`, `highlight`, `alert`.

## The terminal

With Jadefire on, newm writes it for terminals to `~/.cache/newm/themes/jadefire/`, next to its
colours (your own terminal configuration is never touched; the files are also in
`templates/themes/jadefire/`, to copy and change). One line in your configuration turns each on:

| For | File | Add this line |
|---|---|---|
| foot, at the very top of `~/.config/foot/foot.ini` | `foot.ini` | `include=~/.cache/newm/themes/jadefire/foot.ini` |
| Alacritty, in `~/.config/alacritty/alacritty.toml` | `alacritty.toml` | `[general]` then `import = ["~/.cache/newm/themes/jadefire/alacritty.toml"]` |
| your shell's start-up file (bash, zsh, fish) | `terminal.env` | `source ~/.cache/newm/themes/jadefire/terminal.env` |

`terminal.env` gives what runs inside the terminal the same colours: `BAT_THEME`,
`FZF_DEFAULT_OPTS`, `GREP_COLORS`, `COLORTERM`, and `JADEFIRE_JADE`, `JADEFIRE_AMBER`,
`JADEFIRE_EMBER`, `JADEFIRE_NIGHT`, `JADEFIRE_BONE` for your prompt and scripts. The terminals are
a little see-through (`alpha`, `opacity`: 0.88); newm blurs what is behind them with the showcase's
window rule.

Also good with it: a cursor theme such as Bibata Modern Classic
(`cursor { theme = "Bibata-Modern-Classic"; size = 24 }`).

## The wallpapers

newm's moving wallpapers are drawn in these colours (each takes `shaderColors` of your own too):

| Name | What |
|---|---|
| `dragon-eye` | close up on a dragon's head: heavy scaled lids with a wet rim, a brow ridge throwing its shadow, iridescent overlapping scales flowing round the eye, horns, the snout and a mouth with fire inside; the iris breathes, the slit pupil follows the pointer and narrows when it moves fast; the lids breathe too and blink now and then, the third eyelid sliding across first |
| `ember-sky` | jade and amber curtains of light over a night sky; embers rise and gather round the pointer |
| `scales` | a dragon's flank close up: overlapping keeled scales of many shapes, iridescent, a sheen gliding over the slow swell of the body; ripples run out from each click |
| `deep-forest` | a calm, misty dark green; glowing spores drift along slow currents and step aside for the pointer |
| `molten` | slow lava-lamp blobs of amber and ember with a jade glow; the pointer is a warm blob of its own |

See [every setting](settings.md#background--) for their settings.

## The design tokens

Corners, room, type sizes, shadows and states come from one set of tokens (`ui { }` in
[every setting](settings.md)). Jadefire's: corners 5, 8, 12, 16, 20; deep dark shadows; edges lit
from above; a thin line going from jade into amber on what is chosen, levels filling the same way.
Every menu, card, the launcher, the lock screen and the screenshot tool are built from one kit, so a
token changed reaches them all.
