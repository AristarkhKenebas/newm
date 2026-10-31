-- id: bar-clock
-- version: 1.0
-- api: newm:0.1
-- description: The time in the bar. A click tells the date, the wheel counts.

local count = tonumber(plugin.get("count", "0"))

plugin.bar_module("bar-clock", {
  where = "right",
  icon = "schedule",
  every_seconds = 10,
  text = function() return os.date("HH:mm") .. " · " .. count end,
  on_click = function() plugin.notify(os.date("EEEE, d MMMM")) end,
  on_scroll = function(notches)
    count = count + notches
    plugin.set("count", tostring(count))
  end,
})
