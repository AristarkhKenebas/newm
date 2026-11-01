" {{title}} for Vim, made by `newm theme apply` from newm's palette. `newm theme revert` removes it.
set background=dark
highlight clear
if exists('syntax_on') | syntax reset | endif
let g:colors_name = '{{theme}}'
function! s:h(group, fg, bg) abort
  execute 'highlight' a:group 'guifg=' . a:fg 'guibg=' . a:bg 'gui=NONE cterm=NONE'
endfunction
let s:bg = '{{background}}' | let s:surface = '{{surface}}' | let s:raised = '{{raised}}' | let s:line = '{{line}}'
let s:text = '{{text}}' | let s:dim = '{{dim}}' | let s:faint = '{{faint}}' | let s:accent = '{{accent}}' | let s:teal = '{{accent2}}' | let s:warm = '{{warm}}'
let s:good = '{{good}}' | let s:warn = '{{warn}}' | let s:bad = '{{bad}}' | let s:info = '{{info}}' | let s:sel = '{{selection}}' | let s:cur = '{{cursor}}'
call s:h('Normal', s:text, s:bg) | call s:h('Cursor', s:bg, s:cur) | call s:h('CursorLine', 'NONE', s:surface) | call s:h('CursorLineNr', s:accent, 'NONE') | call s:h('LineNr', s:faint, 'NONE')
call s:h('Visual', 'NONE', s:sel) | call s:h('Search', s:bg, s:warm) | call s:h('IncSearch', s:bg, s:accent) | call s:h('MatchParen', s:warm, 'NONE')
call s:h('Pmenu', s:dim, s:surface) | call s:h('PmenuSel', s:text, s:sel) | call s:h('StatusLine', s:dim, s:surface) | call s:h('StatusLineNC', s:faint, s:surface) | call s:h('VertSplit', s:line, 'NONE')
call s:h('TabLine', s:faint, s:surface) | call s:h('TabLineSel', s:text, s:raised) | call s:h('TabLineFill', s:faint, s:surface) | call s:h('Folded', s:faint, s:surface) | call s:h('SignColumn', s:faint, 'NONE')
call s:h('NonText', s:line, 'NONE') | call s:h('SpecialKey', s:faint, 'NONE') | call s:h('Directory', s:info, 'NONE') | call s:h('Title', s:accent, 'NONE') | call s:h('ErrorMsg', s:bad, 'NONE') | call s:h('WarningMsg', s:warn, 'NONE')
call s:h('DiffAdd', s:good, s:raised) | call s:h('DiffChange', s:warn, s:raised) | call s:h('DiffDelete', s:bad, 'NONE') | call s:h('DiffText', 'NONE', s:sel)
call s:h('Comment', s:faint, 'NONE') | call s:h('Constant', s:warm, 'NONE') | call s:h('String', s:good, 'NONE') | call s:h('Identifier', s:text, 'NONE') | call s:h('Function', s:info, 'NONE')
call s:h('Statement', s:accent, 'NONE') | call s:h('Operator', s:dim, 'NONE') | call s:h('PreProc', s:teal, 'NONE') | call s:h('Type', s:teal, 'NONE') | call s:h('Special', s:warm, 'NONE')
call s:h('Underlined', s:info, 'NONE') | call s:h('Error', s:bad, 'NONE') | call s:h('Todo', s:warn, 'NONE')
