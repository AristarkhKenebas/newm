" Made by `newm theme apply`; `newm theme revert` removes it. Vim reads this folder by itself: no
" vimrc is made or changed (one made would turn Vim's defaults off).
if has('termguicolors') | set termguicolors | endif
silent! colorscheme {{theme}}
