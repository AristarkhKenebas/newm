package newm.theme

import java.nio.file.Path

/** Where a program's files live: from HOME and XDG_CONFIG_HOME alone, nothing from a theme. */
class ThemePlaces(val home: Path, val config: Path, val state: Path, val data: Path, val path: List<Path>, val zdot: Path = home) {
    /** Is [name] a program on the PATH? */
    fun has(name: String) = path.any { java.nio.file.Files.isExecutable(it.resolve(name)) }

    /** "~/x" for a file in the home, for lines going into a user's files. */
    fun tilde(file: Path): String = if (file.startsWith(home)) "~/" + home.relativize(file) else file.toString()

    companion object {
        fun fromEnvironment(env: Map<String, String> = System.getenv()): ThemePlaces {
            val home = Path.of(env["HOME"] ?: System.getProperty("user.home"))
            fun xdg(name: String, fallback: String) = env[name]?.takeIf { it.startsWith("/") }?.let(Path::of) ?: home.resolve(fallback)
            return ThemePlaces(
                home, xdg("XDG_CONFIG_HOME", ".config"), xdg("XDG_STATE_HOME", ".local/state"), xdg("XDG_DATA_HOME", ".local/share"),
                (env["PATH"] ?: "").split(':').filter { it.startsWith("/") }.map(Path::of), env["ZDOTDIR"]?.takeIf { it.startsWith("/") }?.let(Path::of) ?: home,
            )
        }
    }
}

/** One change to a file of the user's: as small as can be, and undone exactly. */
sealed class Edit {
    abstract val file: Path

    /** [lines] added, once, if [present] is not in the file: at the top, the end, or right after the line [after] matches. */
    class Lines(override val file: Path, val lines: List<String>, val present: Regex, val where: Where = Where.END, val after: Regex? = null) : Edit()

    /** The line [matches] matches becomes [line]; none such: [line] is added at the top. */
    class Line(override val file: Path, val matches: Regex, val line: String) : Edit()

    /** In a JSON-with-comments file: the top level's [key] set to [value] (JSON text); the old value kept for going back. */
    class JsonKey(override val file: Path, val key: String, val value: String) : Edit()

    /** A JSON array's file (VS Code's extensions.json) gets [entry] (JSON text) if there is such a file and none with [id] in it. */
    class JsonListEntry(override val file: Path, val entry: String, val id: String) : Edit()

    enum class Where { TOP, END, AFTER }
}

/** A new file of its own for a program: [template] of the theme's apps/ folder, filled from the palette, written to [target]. */
class NewFile(val template: String, val target: Path)

/** A program run after writing, or after going back (`bat cache --build`). Plain arguments, no shell. */
class AppCommand(val program: String, val arguments: List<String>)

/**
 * How one program gets a theme. [code]: its theme files are programs in their own right (shell, Lua,
 * Vim script): only the templates that come with newm are used for it, never a theme folder's.
 * [optional]: only with `--only` (a shell's start-up file, GTK's look of every program).
 */
class ThemeApp(
    val name: String,
    /** Installed if one of these is on the PATH, or [folder] exists. */
    val programs: List<String>,
    val folder: Path?,
    val files: List<NewFile>,
    val edits: List<Edit> = emptyList(),
    val code: Boolean = false,
    val optional: Boolean = false,
    /** Which template lines a theme folder's own template may have (data only); empty with [code]. */
    val allowed: Regex? = null,
    /** After apply and after revert. */
    val after: List<AppCommand> = emptyList(),
    /** Said to the user: what is left for them, or what wins over the theme. */
    val note: String? = null,
    /** Lines in its own file meaning the user's colours will win. */
    val ownColors: Pair<Path, Regex>? = null,
    val ownColorsNote: String? = null,
)

/** Every program newm knows how to theme, for [theme] and these [places]. Nothing else is ever written. */
fun themeApps(theme: String, places: ThemePlaces): List<ThemeApp> {
    val c = places.config
    val h = places.home
    val data = places.data.resolve("newm/theme")
    val mark = "# added by `newm theme apply`; `newm theme revert` removes it"
    fun bat() = if (places.has("batcat") && !places.has("bat")) "batcat" else "bat"
    fun vscode(name: String, program: String, extensions: Path, user: Path): ThemeApp {
        val folderName = "newm.$theme-theme-1.0.0"
        val folder = extensions.resolve(folderName)
        val id = "newm.$theme-theme"
        val entry = """{"identifier":{"id":"$id"},"version":"1.0.0","location":{"${'$'}mid":1,"path":"$folder","scheme":"file"},"relativeLocation":"$folderName"}"""
        return ThemeApp(
            name, listOf(program), user.parent,
            listOf(NewFile("vscode-package.json", folder.resolve("package.json")), NewFile("vscode-theme.json", folder.resolve("themes/$theme-color-theme.json"))),
            listOf(Edit.JsonListEntry(extensions.resolve("extensions.json"), entry, id), Edit.JsonKey(user.resolve("settings.json"), "workbench.colorTheme", "\"{{title}}\"")),
            allowed = JSON_ONLY,
        )
    }
    return listOf(
        ThemeApp(
            "foot", listOf("foot"), c.resolve("foot"), listOf(NewFile("foot.ini", c.resolve("foot/newm-$theme.ini"))),
            listOf(Edit.Lines(c.resolve("foot/foot.ini"), listOf(mark, "include=${places.tilde(c.resolve("foot/newm-$theme.ini"))}"), Regex("""(?m)^include=.*newm-$theme\.ini\s*$"""), Edit.Where.TOP)),
            allowed = Regex("""^(\[colors(-dark|-light)?]|\[cursor]|[a-z0-9_-]+=[#0-9a-fA-F. ]+)$"""),
            ownColors = c.resolve("foot/foot.ini") to Regex("""(?m)^\[colors"""), ownColorsNote = "foot.ini has [colors] of its own: they win over the theme. Comment them out to see it",
        ),
        ThemeApp(
            "alacritty", listOf("alacritty"), c.resolve("alacritty"), listOf(NewFile("alacritty.toml", c.resolve("alacritty/newm-$theme.toml"))),
            listOf(Edit.Lines(c.resolve("alacritty/alacritty.toml"), listOf("import = [\"${places.tilde(c.resolve("alacritty/newm-$theme.toml"))}\"]"), Regex("""newm-$theme\.toml"""), Edit.Where.AFTER, Regex("""^\[general]\s*$"""))),
            allowed = Regex("""^(\[colors(\.[a-z_]+)?]|[a-z_0-9]+ *= *"#[0-9a-fA-F]{6}")$"""),
            ownColors = c.resolve("alacritty/alacritty.toml") to Regex("""(?m)^\[colors"""), ownColorsNote = "alacritty.toml has [colors] of its own: they win over what it imports. Comment them out to see the theme",
        ),
        ThemeApp(
            "ghostty", listOf("ghostty"), c.resolve("ghostty"), listOf(NewFile("ghostty", c.resolve("ghostty/themes/$theme"))),
            // (A file read after the configuration wins over its own colours; `theme =` would not.)
            listOf(Edit.Lines(c.resolve("ghostty/config"), listOf(mark, "config-file = ?themes/$theme"), Regex("""(?m)^config-file\s*=\s*\??themes/$theme\s*$"""))),
            allowed = Regex("""^(background|foreground|cursor-color|cursor-text|selection-background|selection-foreground) *= *#?[0-9a-fA-F]{6}$|^palette *= *[0-9]{1,2}=#[0-9a-fA-F]{6}$"""),
        ),
        ThemeApp(
            "kitty", listOf("kitty"), c.resolve("kitty"), listOf(NewFile("kitty.conf", c.resolve("kitty/newm-$theme.conf"))),
            listOf(Edit.Lines(c.resolve("kitty/kitty.conf"), listOf(mark, "include newm-$theme.conf"), Regex("""(?m)^include\s+newm-$theme\.conf\s*$"""))),
            allowed = Regex("""^[a-z_0-9]+ +(#[0-9a-fA-F]{6}|none)$"""),
        ),
        ThemeApp(
            "wezterm", listOf("wezterm"), c.resolve("wezterm"), listOf(NewFile("wezterm.toml", c.resolve("wezterm/colors/$theme.toml"))),
            allowed = Regex("""^(\[colors]|\[metadata]|[a-z_]+ *= *("[#0-9a-zA-Z_ -]+"|\[[#"0-9a-fA-F, ]+]))$"""),
            note = "wezterm's own file is Lua and is left alone: add config.color_scheme = \"$theme\" to it",
        ),
        ThemeApp(
            "fish", listOf("fish"), c.resolve("fish"), listOf(NewFile("fish.fish", c.resolve("fish/conf.d/newm-theme.fish"))),
            code = true, note = "new fish windows take it; in one open now: source ~/.config/fish/conf.d/newm-theme.fish",
        ),
        ThemeApp(
            "starship", listOf("starship"), null, listOf(),
            listOf(
                Edit.Lines(c.resolve("starship.toml"), listOf(mark, "palette = \"newm-$theme\""), Regex("""(?m)^palette\s*=\s*"newm-$theme""""), Edit.Where.TOP),
                Edit.Lines(c.resolve("starship.toml"), listOf(mark, TEMPLATE_LINE + "starship-palette.toml"), Regex("""(?m)^\[palettes\.newm-$theme]""")),
            ),
            allowed = null, note = "the palette names the 16 terminal colours by name: styles written by number (fg:243) or #hex stay as they are",
            ownColors = c.resolve("starship.toml") to Regex("""(?m)^palette\s*=\s*["'](?!newm-)"""), ownColorsNote = "REFUSE",
        ),
        ThemeApp(
            "bash", listOf("bash"), null, listOf(NewFile("shell.sh", data.resolve("shell.sh"))),
            listOf(Edit.Lines(h.resolve(".bashrc"), listOf(mark, "[ -f ${places.tilde(data.resolve("shell.sh"))} ] && . ${places.tilde(data.resolve("shell.sh"))}"), Regex("""newm/theme/shell\.sh"""))),
            code = true, optional = true,
        ),
        ThemeApp(
            "zsh", listOf("zsh"), null, listOf(NewFile("shell.sh", data.resolve("shell.sh"))),
            listOf(Edit.Lines(places.zdot.resolve(".zshrc"), listOf(mark, "[ -f ${places.tilde(data.resolve("shell.sh"))} ] && . ${places.tilde(data.resolve("shell.sh"))}"), Regex("""newm/theme/shell\.sh"""))),
            code = true, optional = true,
        ),
        // Both in folders the editors read by themselves: nothing of the user's is touched.
        ThemeApp(
            "nvim", listOf("nvim"), c.resolve("nvim"), listOf(NewFile("nvim.lua", c.resolve("nvim/colors/$theme.lua")), NewFile("nvim-start.lua", c.resolve("nvim/plugin/newm-theme.lua"))),
            code = true, note = "the colour scheme is chosen when nvim has started, over what init.lua chose; :colorscheme <another> still works",
        ),
        ThemeApp(
            "vim", listOf("vim"), h.resolve(".vim"), listOf(NewFile("vim.vim", h.resolve(".vim/colors/$theme.vim")), NewFile("vim-start.vim", h.resolve(".vim/plugin/newm-theme.vim"))),
            code = true,
        ),
        vscode("code", "code", h.resolve(".vscode/extensions"), c.resolve("Code/User")),
        vscode("codium", "codium", h.resolve(".vscode-oss/extensions"), c.resolve("VSCodium/User")),
        ThemeApp(
            "zed", listOf("zed", "zeditor"), c.resolve("zed"), listOf(NewFile("zed.json", c.resolve("zed/themes/$theme.json"))),
            listOf(Edit.JsonKey(c.resolve("zed/settings.json"), "theme", "\"{{title}}\"")), allowed = JSON_ONLY,
        ),
        ThemeApp(
            "helix", listOf("hx", "helix"), c.resolve("helix"), listOf(NewFile("helix.toml", c.resolve("helix/themes/$theme.toml"))),
            listOf(Edit.Line(c.resolve("helix/config.toml"), Regex("""^theme\s*=.*$"""), "theme = \"$theme\"")),
            allowed = Regex("""^("?[a-z_.]+"? *= *("[#a-z_0-9]+"|\{[^$`]*})|\[palette]|[a-z_0-9]+ *= *"#[0-9a-fA-F]{6}")$"""),
        ),
        ThemeApp(
            "gtk3", listOf(), c.resolve("gtk-3.0"), listOf(NewFile("gtk.css", c.resolve("gtk-3.0/newm-$theme.css"))),
            listOf(Edit.Lines(c.resolve("gtk-3.0/gtk.css"), listOf("@import url(\"newm-$theme.css\"); /* added by `newm theme apply`; `newm theme revert` removes it */"), Regex("""newm-$theme\.css"""), Edit.Where.TOP)),
            optional = true, allowed = Regex("""^@define-color [a-z_0-9]+ #[0-9a-fA-F]{6};$"""), note = "only colours programs name; a program's own theme may ignore them",
        ),
        ThemeApp(
            "gtk4", listOf(), c.resolve("gtk-4.0"), listOf(NewFile("gtk.css", c.resolve("gtk-4.0/newm-$theme.css"))),
            listOf(Edit.Lines(c.resolve("gtk-4.0/gtk.css"), listOf("@import url(\"newm-$theme.css\"); /* added by `newm theme apply`; `newm theme revert` removes it */"), Regex("""newm-$theme\.css"""), Edit.Where.TOP)),
            optional = true, allowed = Regex("""^@define-color [a-z_0-9]+ #[0-9a-fA-F]{6};$"""), note = "only colours programs name; a program's own theme may ignore them",
        ),
        ThemeApp(
            "btop", listOf("btop"), c.resolve("btop"), listOf(NewFile("btop.theme", c.resolve("btop/themes/$theme.theme"))),
            listOf(Edit.Line(c.resolve("btop/btop.conf"), Regex("""^color_theme\s*=.*$"""), "color_theme = \"$theme\"")),
            allowed = Regex("""^theme\[[a-z_]+]\s*=\s*"#?[0-9a-fA-F]*"$"""), note = "close btop first: it writes its settings over when it ends",
        ),
        ThemeApp(
            "bat", listOf("bat", "batcat"), null, listOf(NewFile("bat.tmTheme", c.resolve("bat/themes/$theme.tmTheme"))),
            listOf(Edit.Lines(c.resolve("bat/config"), listOf(mark, "--theme=\"$theme\""), Regex("""(?m)^--theme="$theme"\s*$"""))),
            allowed = XML_ONLY, after = listOf(AppCommand(bat(), listOf("cache", "--build"))),
            ownColors = c.resolve("bat/config") to Regex("""(?m)^--theme="""), ownColorsNote = "bat's config chooses its own --theme: the last line wins, which is the theme's",
        ),
        ThemeApp(
            "tmux", listOf("tmux"), null, listOf(NewFile("tmux.conf", c.resolve("tmux/newm-$theme.conf"))),
            listOf(Edit.Lines(c.resolve("tmux/tmux.conf"), listOf(mark, "source-file -q ${places.tilde(c.resolve("tmux/newm-$theme.conf"))}"), Regex("""newm-$theme\.conf"""))),
            code = true,
        ),
        ThemeApp(
            "fuzzel", listOf("fuzzel"), c.resolve("fuzzel"), listOf(NewFile("fuzzel.ini", c.resolve("fuzzel/newm-$theme.ini"))),
            listOf(Edit.Lines(c.resolve("fuzzel/fuzzel.ini"), listOf(mark, "include=${places.tilde(c.resolve("fuzzel/newm-$theme.ini"))}"), Regex("""newm-$theme\.ini"""), Edit.Where.TOP)),
            allowed = Regex("""^(\[colors]|[a-z-]+=[0-9a-fA-F]{8})$"""),
        ),
        ThemeApp(
            "cava", listOf("cava"), c.resolve("cava"), listOf(NewFile("cava", c.resolve("cava/themes/$theme"))),
            allowed = Regex("""^(\[color]|[a-z_0-9]+ *= *'#[0-9a-fA-F]{6}')$"""), note = "cava's config is left alone: under [color] write theme = '$theme'",
        ),
    )
}

// A line of an [Edit.Lines] that stands for a template's text.
internal const val TEMPLATE_LINE = "template:"

// Whole-file formats that hold no code; what they say is checked by being read.
internal val JSON_ONLY = Regex("^json$")
internal val XML_ONLY = Regex("^xml$")
