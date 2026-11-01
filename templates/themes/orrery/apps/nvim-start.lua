-- Made by `newm theme apply`; `newm theme revert` removes it. Nvim reads this folder by itself, your
-- init.lua stays as it is. Once nvim has started: over what init.lua chose. :colorscheme <another> still works.
vim.api.nvim_create_autocmd('VimEnter', {
  once = true,
  callback = function() pcall(vim.cmd.colorscheme, '{{theme}}') end,
})
