-- id: gestures-and-keys
-- version: 1.0
-- api: newm:0.1
-- description: Five fingers up shows a notice; a key does too, and the keys' help tells.

plugin.swipe(5, "up", function() plugin.notify("Five fingers up") end)

plugin.bind("Super+F6", function() plugin.notify("Super+F6") end)
plugin.key_help("Super+F6", "Says which key it was (a plugin)")
