-- {{title}} for Neovim, made by `newm theme apply` from newm's palette. `newm theme revert` removes it.
vim.cmd.highlight 'clear'
if vim.fn.exists 'syntax_on' == 1 then vim.cmd.syntax 'reset' end
vim.o.background = 'dark'
vim.o.termguicolors = true
vim.g.colors_name = '{{theme}}'

-- Colours by role. No colour is written below this table.
local c = {
  bg = '{{background}}', surface = '{{surface}}', raised = '{{raised}}', line = '{{line}}', deep = '{{deep}}',
  text = '{{text}}', dim = '{{dim}}', faint = '{{faint}}', accent = '{{accent}}', teal = '{{accent2}}', warm = '{{warm}}',
  good = '{{good}}', warn = '{{warn}}', bad = '{{bad}}', info = '{{info}}', selection = '{{selection}}', cursor = '{{cursor}}',
}
-- See through in terminals with a transparent background: `vim.g.newm_theme_transparent = true` in your init.lua.
local back = vim.g.newm_theme_transparent and 'NONE' or c.bg

local groups = {
  Normal = { fg = c.text, bg = back }, NormalNC = { fg = c.text, bg = back }, NormalFloat = { fg = c.text, bg = c.surface }, FloatBorder = { fg = c.line, bg = c.surface }, FloatTitle = { fg = c.accent, bg = c.surface, bold = true },
  Cursor = { fg = c.bg, bg = c.cursor }, CursorLine = { bg = c.surface }, CursorColumn = { bg = c.surface }, CursorLineNr = { fg = c.accent }, LineNr = { fg = c.faint }, SignColumn = { bg = 'NONE' }, ColorColumn = { bg = c.surface },
  Visual = { bg = c.selection }, Search = { fg = c.bg, bg = c.warm }, IncSearch = { fg = c.bg, bg = c.accent }, CurSearch = { fg = c.bg, bg = c.accent }, MatchParen = { fg = c.warm, bold = true },
  Pmenu = { fg = c.dim, bg = c.surface }, PmenuSel = { fg = c.text, bg = c.selection }, PmenuSbar = { bg = c.surface }, PmenuThumb = { bg = c.line },
  StatusLine = { fg = c.dim, bg = c.surface }, StatusLineNC = { fg = c.faint, bg = c.surface }, WinBar = { fg = c.dim }, WinSeparator = { fg = c.line }, TabLine = { fg = c.faint, bg = c.surface }, TabLineSel = { fg = c.text, bg = c.raised }, TabLineFill = { bg = c.surface },
  Folded = { fg = c.faint, bg = c.surface }, FoldColumn = { fg = c.faint }, NonText = { fg = c.line }, Whitespace = { fg = c.line }, EndOfBuffer = { fg = c.line }, Directory = { fg = c.info }, Title = { fg = c.accent, bold = true },
  ErrorMsg = { fg = c.bad }, WarningMsg = { fg = c.warn }, MoreMsg = { fg = c.teal }, Question = { fg = c.teal }, ModeMsg = { fg = c.dim }, SpecialKey = { fg = c.faint }, QuickFixLine = { bg = c.raised },
  DiffAdd = { bg = c.raised, fg = c.good }, DiffChange = { bg = c.raised, fg = c.warn }, DiffDelete = { fg = c.bad }, DiffText = { bg = c.selection },
  SpellBad = { undercurl = true, sp = c.bad }, SpellCap = { undercurl = true, sp = c.warn }, SpellLocal = { undercurl = true, sp = c.info }, SpellRare = { undercurl = true, sp = c.accent },

  Comment = { fg = c.faint }, Constant = { fg = c.warm }, String = { fg = c.good }, Character = { fg = c.good }, Number = { fg = c.warm }, Boolean = { fg = c.warm }, Float = { fg = c.warm },
  Identifier = { fg = c.text }, Function = { fg = c.info }, Statement = { fg = c.accent }, Keyword = { fg = c.accent }, Conditional = { fg = c.accent }, Repeat = { fg = c.accent }, Label = { fg = c.accent }, Operator = { fg = c.dim }, Exception = { fg = c.bad },
  PreProc = { fg = c.teal }, Include = { fg = c.teal }, Define = { fg = c.teal }, Macro = { fg = c.teal }, Type = { fg = c.teal }, StorageClass = { fg = c.accent }, Structure = { fg = c.teal }, Typedef = { fg = c.teal },
  Special = { fg = c.warm }, SpecialChar = { fg = c.warm }, Delimiter = { fg = c.dim }, Tag = { fg = c.accent }, Underlined = { fg = c.info, underline = true }, Error = { fg = c.bad }, Todo = { fg = c.warn, bold = true },

  ['@variable'] = { fg = c.text }, ['@variable.builtin'] = { fg = c.warm }, ['@variable.parameter'] = { fg = c.dim }, ['@variable.member'] = { fg = c.text }, ['@property'] = { fg = c.text },
  ['@constant'] = { fg = c.warm }, ['@constant.builtin'] = { fg = c.warm }, ['@module'] = { fg = c.teal }, ['@string'] = { fg = c.good }, ['@string.escape'] = { fg = c.warm }, ['@string.special'] = { fg = c.warm },
  ['@character'] = { fg = c.good }, ['@number'] = { fg = c.warm }, ['@boolean'] = { fg = c.warm }, ['@type'] = { fg = c.teal }, ['@type.builtin'] = { fg = c.teal }, ['@attribute'] = { fg = c.teal },
  ['@function'] = { fg = c.info }, ['@function.builtin'] = { fg = c.info }, ['@function.call'] = { fg = c.info }, ['@function.method'] = { fg = c.info }, ['@constructor'] = { fg = c.teal },
  ['@keyword'] = { fg = c.accent }, ['@keyword.return'] = { fg = c.accent }, ['@keyword.function'] = { fg = c.accent }, ['@operator'] = { fg = c.dim }, ['@punctuation'] = { fg = c.dim }, ['@comment'] = { fg = c.faint },
  ['@tag'] = { fg = c.accent }, ['@tag.attribute'] = { fg = c.teal }, ['@tag.delimiter'] = { fg = c.faint },
  ['@markup.heading'] = { fg = c.accent, bold = true }, ['@markup.link'] = { fg = c.info }, ['@markup.raw'] = { fg = c.good }, ['@markup.list'] = { fg = c.warm }, ['@markup.strong'] = { bold = true }, ['@markup.italic'] = { italic = true },
  ['@lsp.type.parameter'] = { fg = c.dim }, ['@lsp.type.variable'] = { fg = c.text }, ['@lsp.type.function'] = { fg = c.info }, ['@lsp.type.type'] = { fg = c.teal },

  DiagnosticError = { fg = c.bad }, DiagnosticWarn = { fg = c.warn }, DiagnosticInfo = { fg = c.info }, DiagnosticHint = { fg = c.teal }, DiagnosticOk = { fg = c.good },
  DiagnosticUnderlineError = { undercurl = true, sp = c.bad }, DiagnosticUnderlineWarn = { undercurl = true, sp = c.warn }, DiagnosticUnderlineInfo = { undercurl = true, sp = c.info }, DiagnosticUnderlineHint = { undercurl = true, sp = c.teal },
  LspReferenceText = { bg = c.raised }, LspReferenceRead = { bg = c.raised }, LspReferenceWrite = { bg = c.raised }, LspInlayHint = { fg = c.faint },

  GitSignsAdd = { fg = c.good }, GitSignsChange = { fg = c.warn }, GitSignsDelete = { fg = c.bad },
  TelescopeNormal = { fg = c.dim, bg = c.surface }, TelescopeBorder = { fg = c.line, bg = c.surface }, TelescopeSelection = { fg = c.text, bg = c.selection }, TelescopeMatching = { fg = c.accent }, TelescopeTitle = { fg = c.accent },
  BlinkCmpMenu = { fg = c.dim, bg = c.surface }, BlinkCmpMenuBorder = { fg = c.line, bg = c.surface }, BlinkCmpMenuSelection = { fg = c.text, bg = c.selection }, BlinkCmpLabelMatch = { fg = c.accent }, BlinkCmpKind = { fg = c.teal }, BlinkCmpDoc = { bg = c.surface }, BlinkCmpDocBorder = { fg = c.line, bg = c.surface },
  CmpItemAbbrMatch = { fg = c.accent }, CmpItemKind = { fg = c.teal }, CmpItemMenu = { fg = c.faint },
  WhichKey = { fg = c.accent }, WhichKeyDesc = { fg = c.dim }, WhichKeyGroup = { fg = c.teal }, WhichKeySeparator = { fg = c.faint }, WhichKeyNormal = { bg = c.surface }, MiniStatuslineFilename = { fg = c.dim, bg = c.surface }, MiniStatuslineFileinfo = { fg = c.faint, bg = c.surface },
  MiniStatuslineModeNormal = { fg = c.bg, bg = c.accent, bold = true }, MiniStatuslineModeInsert = { fg = c.bg, bg = c.good, bold = true }, MiniStatuslineModeVisual = { fg = c.bg, bg = c.warm, bold = true }, MiniStatuslineModeReplace = { fg = c.bg, bg = c.bad, bold = true }, MiniStatuslineModeCommand = { fg = c.bg, bg = c.teal, bold = true },
  NeoTreeNormal = { fg = c.dim, bg = c.deep }, NeoTreeNormalNC = { fg = c.dim, bg = c.deep }, NeoTreeDirectoryName = { fg = c.info }, NeoTreeDirectoryIcon = { fg = c.info }, NeoTreeGitModified = { fg = c.warn }, NeoTreeGitAdded = { fg = c.good },
  TodoFgTODO = { fg = c.info }, TodoBgTODO = { fg = c.bg, bg = c.info }, TodoFgNOTE = { fg = c.teal }, TodoBgNOTE = { fg = c.bg, bg = c.teal }, TodoFgFIX = { fg = c.bad }, TodoBgFIX = { fg = c.bg, bg = c.bad }, TodoFgWARN = { fg = c.warn }, TodoBgWARN = { fg = c.bg, bg = c.warn },
}
for name, style in pairs(groups) do vim.api.nvim_set_hl(0, name, style) end

-- The terminal inside nvim.
for i, color in ipairs { '{{color0}}', '{{color1}}', '{{color2}}', '{{color3}}', '{{color4}}', '{{color5}}', '{{color6}}', '{{color7}}', '{{color8}}', '{{color9}}', '{{color10}}', '{{color11}}', '{{color12}}', '{{color13}}', '{{color14}}', '{{color15}}' } do
  vim.g['terminal_color_' .. (i - 1)] = color
end
