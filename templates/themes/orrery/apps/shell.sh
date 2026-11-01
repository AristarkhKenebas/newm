# {{title}} for bash and zsh, made by `newm theme apply --only bash` from newm's palette. `newm theme revert` removes it.
export LS_COLORS="di=38;2;{{info.semi}}:ln=38;2;{{accent2.semi}}:ex=38;2;{{good.semi}}:so=38;2;{{accent.semi}}:pi=38;2;{{warm.semi}}:bd=38;2;{{warn.semi}}:cd=38;2;{{warn.semi}}:or=38;2;{{bad.semi}}:*.tar=38;2;{{bad.semi}}:*.zip=38;2;{{bad.semi}}:*.gz=38;2;{{bad.semi}}:*.jpg=38;2;{{accent.semi}}:*.png=38;2;{{accent.semi}}:*.mp4=38;2;{{accent.semi}}:*.mp3=38;2;{{accent2.semi}}"
export GREP_COLORS="mt=38;2;{{warm.semi}}:fn=38;2;{{info.semi}}:ln=38;2;{{faint.semi}}:se=38;2;{{faint.semi}}"
export FZF_DEFAULT_OPTS="--color=bg+:{{raised}},fg:{{dim}},fg+:{{text}},hl:{{accent}},hl+:{{accent}},info:{{faint}},prompt:{{accent2}},pointer:{{warm}},marker:{{warm}},spinner:{{accent}},header:{{faint}},border:{{line}},gutter:{{background}}"
# Colours by name for a prompt of your own: PS1="\[$NEWM_ACCENT\]\w\[$NEWM_RESET\] \$ "
NEWM_ACCENT=$'\e[38;2;{{accent.semi}}m'
NEWM_TEAL=$'\e[38;2;{{accent2.semi}}m'
NEWM_WARM=$'\e[38;2;{{warm.semi}}m'
NEWM_DIM=$'\e[38;2;{{dim.semi}}m'
NEWM_RESET=$'\e[0m'
