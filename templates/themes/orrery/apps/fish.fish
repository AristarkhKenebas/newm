# {{title}} for fish, made by `newm theme apply` from newm's palette. `newm theme revert` removes it.
# Globals: they stand above your universal colours while this file is here, and change nothing of them.
status is-interactive; or exit 0
set -g fish_color_normal {{text.hex}}
set -g fish_color_command {{accent2.hex}}
set -g fish_color_keyword {{accent.hex}}
set -g fish_color_quote {{good.hex}}
set -g fish_color_redirection {{info.hex}}
set -g fish_color_end {{warm.hex}}
set -g fish_color_error {{bad.hex}}
set -g fish_color_param {{dim.hex}}
set -g fish_color_option {{dim.hex}}
set -g fish_color_comment {{faint.hex}}
set -g fish_color_selection --background={{selection.hex}}
set -g fish_color_search_match --background={{raised.hex}}
set -g fish_color_operator {{warm.hex}}
set -g fish_color_escape {{accent.hex}}
set -g fish_color_autosuggestion {{faint.hex}}
set -g fish_color_cwd {{accent2.hex}}
set -g fish_color_user {{accent.hex}}
set -g fish_color_host {{dim.hex}}
set -g fish_pager_color_progress {{faint.hex}}
set -g fish_pager_color_prefix {{accent.hex}}
set -g fish_pager_color_completion {{text.hex}}
set -g fish_pager_color_description {{faint.hex}}
set -g fish_pager_color_selected_background --background={{raised.hex}}
set -gx LS_COLORS "di=38;2;{{info.semi}}:ln=38;2;{{accent2.semi}}:ex=38;2;{{good.semi}}:so=38;2;{{accent.semi}}:pi=38;2;{{warm.semi}}:bd=38;2;{{warn.semi}}:cd=38;2;{{warn.semi}}:or=38;2;{{bad.semi}}:*.tar=38;2;{{bad.semi}}:*.zip=38;2;{{bad.semi}}:*.gz=38;2;{{bad.semi}}:*.jpg=38;2;{{accent.semi}}:*.png=38;2;{{accent.semi}}:*.mp4=38;2;{{accent.semi}}:*.mp3=38;2;{{accent2.semi}}"
set -gx FZF_DEFAULT_OPTS "--color=bg+:{{raised}},fg:{{dim}},fg+:{{text}},hl:{{accent}},hl+:{{accent}},info:{{faint}},prompt:{{accent2}},pointer:{{warm}},marker:{{warm}},spinner:{{accent}},header:{{faint}},border:{{line}},gutter:{{background}}"
