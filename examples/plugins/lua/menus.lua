-- id: menus
-- version: 1.0
-- api: newm:0.1
-- description: A line in the power menu, a menu of your own on a key, a sector of the radial menu.

plugin.power_item("Say goodbye", function() plugin.notify("Goodbye") end)

plugin.bind("Super+F7", function()
  plugin.menu("Layouts", {
    { label = "Workspace 1", run = function() plugin.run("workspace 1") end },
    { label = "Workspace 2", run = function() plugin.run("workspace 2") end },
  })
end)

plugin.radial_item("Hello", function() plugin.notify("From the ring") end)
