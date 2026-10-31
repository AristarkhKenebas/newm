-- id: launcher-notes
-- version: 1.0
-- api: newm:0.1
-- description: Things to find in the launcher, with a panel (Right opens it).

local notes = {
  { title = "Wi-Fi of the office", text = "guest network, ask at the desk" },
  { title = "Bike lock", text = "the code is on the fridge" },
}

plugin.launcher_provider(function(query)
  local found = {}
  for _, note in ipairs(notes) do
    if string.find(string.lower(note.title), string.lower(query), 1, true) then
      found[#found + 1] = {
        title = note.title, comment = note.text, kind = "note", value = note.text, icon = "accessories-text-editor",
        run = function() plugin.notify(note.text) end,
      }
    end
  end
  return found
end)

plugin.launcher_panel("note", function(result)
  return {
    title = result.title,
    subtitle = "A note of launcher-notes",
    facts = { Text = result.value },
    actions = { { name = "Show it", run = function() plugin.notify(result.value) end } },
  }
end)
