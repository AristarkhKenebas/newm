-- newm — your configuration in Lua (~/.config/newm/config.lua).
--
-- Change anything and save: newm takes it on at once. A mistake shows up on screen with its
-- line, and the settings before stay. Lines starting with -- are notes.
-- (newm reads config.kts first: to use this file, move it next to config.kts and remove that one.)
--
-- The guide: https://github.com/AristarkhKenebas/newm/blob/master/docs/en/other-formats.md (the names: docs/en/settings.md, in snake_case).

background = {
  path = "resource:wallpaper.jpg",   -- newm's own; or "~/Pictures/wallpaper.jpg"
  anim = true,                       -- the wallpaper moves a little with the view
}

corner_radius = 24                   -- the screen's own corners
anim_time = 0.3                      -- how long moving and zooming take (seconds), with animations on

-- Animations: off unless turned on; preset = "newm" is newm's usual look. Each by name as Hyprland's
-- (camelCase): true/false, a look, or { enabled, millis (or speed), curve, style }. The guide's
-- animations page lists every name.
animations = {
  preset = "none",                   -- "newm": all of newm's usual animations on
  -- curves = { snappy = { bezier = { 0.05, 0.9, 0.1, 1.05 } } },
  -- windows = { enabled = true, millis = 250, curve = "snappy" },
  -- popupsIn = { enabled = true, style = "popin 90%" },
  -- gestureSmoothing = false,
}

view = {
  corner_radius = 14,
  padding = 8,
}

-- Rules for some windows, by their app id (`newm cmd debug` lists them).
rules = {
  { app_id = "pavucontrol", float = true },
  { app_id = "mpv", float = true },
  { app_id = "imv", float = true },
  { app_id = "Alacritty", blur = { radius = 6, passes = 4 } },
  { app_id = "foot", blur = { radius = 6, passes = 4 } },
}

focus = {
  enabled = true,
  color = "#E5E9F0AA",
  distance = 4,
  width = 2,
}

panels = {
  top_bar = {                        -- newm's own bar (enabled = false: none, or another bar program)
    enabled = true,
    height = 32, margin = 6, corner_radius = 12,
    theme = "auto",                  -- "light", "dark"
    left = { "window" },
    center = { "clock" },
    right = { "tray", "layout", "bluetooth", "network", "volume", "battery", "notifications", "power" },
    clock = "HH:mm", date = "EEE d MMM",
    -- style = "classic",            -- the original newm's bar, with texts = function() return { sys.cpu(), sys.time() } end
  },
  -- bar = { cmd = "waybar" },       -- a bar program of your own (waybar in newm's look: bars/waybar)
  lock = { w = 0.6, h = 0.6, corner_radius = 32 },
  launcher = { w = 0.7, h = 0.7, corner_radius = 24 },
}

-- keyboard = { layouts = "us,ru", options = "grp:alt_shift_toggle" }   -- unset: the system's layouts
input = { tap_to_click = true, natural_scroll = false, focus_follows_mouse = true }

-- Keys: "L" Logo, "S" Shift, "C" Ctrl, "A" Alt; "L-" is Logo tapped alone.
-- An action is a text ("move -1 0", "launch firefox", "volume +5") or a function.
local terminal = newm.terminal()     -- $TERMINAL, else the first installed (alacritty, foot, kitty, ...); or "foot"

keys = {
  ["L-Return"] = "launch " .. terminal,
  ["L-d"] = "enter_launcher_overlay",
  ["L-h"] = "move -1 0", ["L-j"] = "move 0 1", ["L-k"] = "move 0 -1", ["L-l"] = "move 1 0",
  ["L-Left"] = "move -1 0", ["L-Down"] = "move 0 1", ["L-Up"] = "move 0 -1", ["L-Right"] = "move 1 0",
  ["L-t"] = "launch " .. terminal,
  ["L-Tab"] = "recent-window", ["A-Tab"] = "recent-window", ["L-S-Tab"] = "cycle_views -1",
  ["L-z"] = "maximize-window", ["L-C-equal"] = "even-windows", ["L-space"] = "next-keyboard-layout", ["A-F4"] = "close_focused_view",
  ["L-bracketleft"] = "previous-wall", ["L-bracketright"] = "next-wall",
  ["L-S-h"] = "move_focused_view -1 0", ["L-S-j"] = "move_focused_view 0 1",
  ["L-S-k"] = "move_focused_view 0 -1", ["L-S-l"] = "move_focused_view 1 0",
  ["L-C-h"] = "resize_focused_view -1 0", ["L-C-j"] = "resize_focused_view 0 1",
  ["L-C-k"] = "resize_focused_view 0 -1", ["L-C-l"] = "resize_focused_view 1 0",
  ["L-S-Left"] = "move_focused_view -1 0", ["L-S-Down"] = "move_focused_view 0 1",
  ["L-S-Up"] = "move_focused_view 0 -1", ["L-S-Right"] = "move_focused_view 1 0",
  ["L-C-Left"] = "resize_focused_view -1 0", ["L-C-Down"] = "resize_focused_view 0 1",
  ["L-C-Up"] = "resize_focused_view 0 -1", ["L-C-Right"] = "resize_focused_view 1 0",
  ["L-u"] = "basic_scale 1", ["L-n"] = "basic_scale -1",
  ["L-"] = "toggle_overview",
  ["L-q"] = "close_focused_view",
  ["L-f"] = "toggle_fullscreen",
  ["L-v"] = "toggle_clipboard",
  ["L-S-v"] = "toggle_focused_view_floating",
  ["L-1"] = "go-to-digit 1", ["L-S-1"] = "window-to-digit 1", ["L-A-1"] = "wall-here 1",
  ["L-2"] = "go-to-digit 2", ["L-S-2"] = "window-to-digit 2", ["L-A-2"] = "wall-here 2",
  ["L-3"] = "go-to-digit 3", ["L-S-3"] = "window-to-digit 3", ["L-A-3"] = "wall-here 3",
  ["L-4"] = "go-to-digit 4", ["L-S-4"] = "window-to-digit 4", ["L-A-4"] = "wall-here 4",
  ["L-5"] = "go-to-digit 5", ["L-S-5"] = "window-to-digit 5", ["L-A-5"] = "wall-here 5",
  ["L-6"] = "go-to-digit 6", ["L-S-6"] = "window-to-digit 6", ["L-A-6"] = "wall-here 6",
  ["L-7"] = "go-to-digit 7", ["L-S-7"] = "window-to-digit 7", ["L-A-7"] = "wall-here 7",
  ["L-8"] = "go-to-digit 8", ["L-S-8"] = "window-to-digit 8", ["L-A-8"] = "wall-here 8",
  ["L-9"] = "go-to-digit 9", ["L-S-9"] = "window-to-digit 9", ["L-A-9"] = "wall-here 9",
  ["L-0"] = "go-to-digit 10", ["L-S-0"] = "window-to-digit 10", ["L-A-0"] = "wall-here 10",
  ["L-S-f"] = "fit_focused_view", ["L-s"] = "next-layout",
  ["L-minus"] = "basic_scale 1", ["L-equal"] = "basic_scale -1",
  ["L-slash"] = "toggle_key_help",
  ["L-p"] = "ensure_locked dim=true",
  ["L-C"] = "update_config",
  ["L-S-Escape"] = "terminate",
  ["XF86MonBrightnessUp"] = "brightness +5", ["XF86MonBrightnessDown"] = "brightness -5",
  ["XF86AudioRaiseVolume"] = "volume +5", ["XF86AudioLowerVolume"] = "volume -5",
  ["XF86AudioMute"] = "volume mute", ["XF86AudioMicMute"] = "mic-mute",
  ["L-S-s"] = "screenshot",
  ["Print"] = "screenshot",
  ["L-Print"] = "screenshot_screen",
  ["A-Print"] = "screenshot_window",
}

-- Programs at the start.
startup = {
  -- "mako",
}

-- Programs with the session, one after another once newm is shown (once per session).
autostart = {
  stagger_ms = 400,
  entries = {
    -- { app = { "waybar" } },
    -- { app = { "nm-applet", "--indicator" }, delay_ms = 2000, if_not_running = true, restart = "on_crash" },
    -- { shell = "sleep 1; notify-send hi" },
  },
}

-- Dark until ready, then newm fades in; a sound with it ("airy", "classic", "glass", "soft").
reveal = { enabled = true, fade_ms = 600 }
startup_sound = { enabled = true, preset = "airy", volume = 0.8 }

energy = { idle_times = { 120, 300, 600 } }  -- seconds: dim, lock, suspend
