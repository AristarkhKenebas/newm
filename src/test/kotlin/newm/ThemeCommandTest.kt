package newm

import newm.bar.ThemeFolders
import newm.bar.ThemePalette
import newm.theme.ThemePlaces
import newm.theme.themeCommand
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** `newm theme` on a temp home with a fixture configuration per program. */
class ThemeCommandTest {
    private val fixtures = linkedMapOf(
        ".config/foot/foot.ini" to "# my foot\n[main]\nfont=monospace:size=11\n",
        ".config/alacritty/alacritty.toml" to "[window]\nopacity = 0.9\n",
        ".config/ghostty/config" to "background = #1a1b1a\npalette = 0=#1a1b1a\nfont-size = 11",
        ".config/kitty/kitty.conf" to "font_size 11\n",
        ".config/starship.toml" to "add_newline = false\n\n[character]\nsuccess_symbol = \"x\"\n",
        ".config/Code/User/settings.json" to "{\n    // my comment, with a \"quote\"\n    \"workbench.colorTheme\": \"Old\", /* stays */\n    \"editor.fontSize\": 12,\n}\n",
        ".config/VSCodium/User/settings.json" to "{\n    \"a\": { \"workbench.colorTheme\": \"not this one\" }\n}\n",
        ".vscode/extensions/extensions.json" to "[{\"identifier\":{\"id\":\"x.y\"},\"version\":\"1\"}]",
        ".config/zed/settings.json" to "// zed\n{}\n",
        ".config/helix/config.toml" to "theme = \"onedark\"\n[editor]\nline-number = \"relative\"\n",
        ".config/btop/btop.conf" to "#* btop\ncolor_theme = \"Default\"\ntheme_background = true\n",
        ".config/bat/config" to "--style=plain\n",
        ".config/nvim/init.lua" to "vim.cmd.colorscheme 'tokyonight-night'\n",
        ".config/tmux/tmux.conf" to "set -g mouse on\n",
        ".config/fuzzel/fuzzel.ini" to "font=Inter\n",
        ".bashrc" to "alias ls='ls --color'\n",
        ".config/gtk-3.0/gtk.css" to "@import url(\"mine.css\");\n",
    )

    private inner class Home(val root: Path = Files.createTempDirectory("newm-theme"), create: Boolean = true) : AutoCloseable {
        val bin: Path = root.resolve("bin")
        val output = ArrayList<String>()
        val places = ThemePlaces(root, root.resolve(".config"), root.resolve(".local/state"), root.resolve(".local/share"), listOf(bin))

        init {
            Files.createDirectories(bin)
            for (program in listOf("bash", "foot", "alacritty", "ghostty", "kitty", "fish", "starship", "nvim", "vim", "code", "codium", "zed", "hx", "btop", "tmux", "fuzzel", "cava", "wezterm")) {
                val file = bin.resolve(program)
                file.writeText("#!/bin/sh\n")
                file.toFile().setExecutable(true)
            }
            if (create) for ((name, text) in fixtures) put(name, text)
        }

        fun put(name: String, text: String): Path = root.resolve(name).also {
            Files.createDirectories(it.parent)
            it.writeText(text)
        }

        fun theme(vararg args: String): Int = themeCommand(args.toList(), places, { output += it }, null)

        /** Everything in the home but the fake programs and newm's own state: name to its bytes. */
        fun snapshot(state: Boolean = false): Map<String, String> = Files.walk(root).use { all ->
            all.filter { Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(it) }
                .filter { !it.startsWith(bin) && (state || !it.startsWith(root.resolve(".local/state"))) }
                .toList().associate { root.relativize(it).toString() to (if (Files.exists(it)) Files.readString(it) else "dangling") }
        }

        override fun close() {
            root.toFile().deleteRecursively()
        }
    }

    private fun original(name: String) = fixtures.getValue(name)

    @Test
    fun `apply then revert gives every file back byte for byte`() = Home().use { h ->
        val before = h.snapshot()
        assertEquals(0, h.theme("apply", "orrery", "--only", "foot,alacritty,ghostty,kitty,starship,fish,nvim,vim,code,codium,zed,helix,btop,tmux,fuzzel,cava,wezterm,bash,gtk3"), h.output.joinToString("\n"))
        val applied = h.snapshot()
        assertNotEquals(before, applied)
        assertTrue(applied.getValue(".config/foot/foot.ini").startsWith("# added by"), "the line at the top, where foot reads it")
        assertTrue(original(".config/foot/foot.ini") in applied.getValue(".config/foot/foot.ini"))
        assertEquals(0, h.theme("revert"), h.output.joinToString("\n"))
        assertEquals(before, h.snapshot(), h.output.joinToString("\n"))
        assertFalse(h.root.resolve(".local/state/newm/theme/manifest.json").exists(), "nothing left to undo")
    }

    @Test
    fun `a dry run writes nothing, apply or revert`() = Home().use { h ->
        val before = h.snapshot(state = true)
        assertEquals(0, h.theme("apply", "--dry-run"))
        assertEquals(before, h.snapshot(state = true))
        assertTrue(h.output.any { "would do" in it })
        h.theme("apply")
        val applied = h.snapshot(state = true)
        assertEquals(0, h.theme("revert", "--dry-run"))
        assertEquals(applied, h.snapshot(state = true))
    }

    @Test
    fun `applying twice changes nothing, and adds no second line`() = Home().use { h ->
        h.theme("apply")
        val once = h.snapshot()
        val manifest = h.root.resolve(".local/state/newm/theme/manifest.json").readText()
        assertEquals(0, h.theme("apply"))
        assertEquals(once, h.snapshot())
        assertEquals(manifest, h.root.resolve(".local/state/newm/theme/manifest.json").readText())
        assertEquals(1, Regex("include=").findAll(once.getValue(".config/foot/foot.ini")).count())
        assertEquals(1, Regex("""palettes\.newm""").findAll(once.getValue(".config/starship.toml")).count())
    }

    @Test
    fun `a user's edit in between survives`() = Home().use { h ->
        h.theme("apply")
        val foot = h.root.resolve(".config/foot/foot.ini")
        foot.writeText(foot.readText() + "pad=8x8\n")
        val settings = h.root.resolve(".config/Code/User/settings.json")
        settings.writeText(settings.readText().replace("\"editor.fontSize\": 12", "\"editor.fontSize\": 14"))
        val btop = h.root.resolve(".config/btop/btop.conf")
        btop.writeText(btop.readText().replace("theme_background = true", "theme_background = false"))
        assertEquals(0, h.theme("revert"))
        assertEquals(original(".config/foot/foot.ini") + "pad=8x8\n", foot.readText())
        assertTrue("\"editor.fontSize\": 14" in settings.readText() && "\"Old\"" in settings.readText())
        assertEquals("#* btop\ncolor_theme = \"Default\"\ntheme_background = false\n", btop.readText())
        assertTrue(h.output.any { "later changes are kept" in it })
    }

    @Test
    fun `a file of newm's changed by the user stays, and a setting changed to another stays`() = Home().use { h ->
        h.theme("apply")
        val own = h.root.resolve(".config/foot/newm-orrery.ini")
        own.writeText(own.readText() + "# mine\n")
        val settings = h.root.resolve(".config/Code/User/settings.json")
        settings.writeText(settings.readText().replace("\"Orrery\"", "\"Mine\""))
        assertEquals(1, h.theme("revert"))
        assertTrue(own.exists(), "kept, and said so")
        assertTrue(h.output.any { "was changed since" in it })
        assertTrue("\"Mine\"" in settings.readText())
        assertEquals(0, h.theme("revert", "--force"))
        assertFalse(own.exists())
    }

    @Test
    fun `JSON with comments survives, and only the top level's key changes`() = Home().use { h ->
        h.theme("apply")
        val code = h.root.resolve(".config/Code/User/settings.json").readText()
        assertTrue("// my comment, with a \"quote\"" in code && "/* stays */" in code)
        assertTrue("\"workbench.colorTheme\": \"Orrery\"" in code)
        val codium = h.root.resolve(".config/VSCodium/User/settings.json").readText()
        assertTrue("\"not this one\"" in codium, "a nested one of the same name is left")
        assertTrue(codium.indexOf("\"workbench.colorTheme\": \"Orrery\",") < codium.indexOf("\"a\""), codium)
        assertTrue(h.root.resolve(".config/zed/settings.json").readText().contains("\"theme\": \"Orrery\"\n}"), "no comma in what was empty")
        // The editor's list of extensions: the new one in it, valid.
        val list = Json.parse(h.root.resolve(".vscode/extensions/extensions.json").readText()) as List<*>
        assertEquals(2, list.size)
        assertTrue(h.root.resolve(".vscode/extensions/newm.orrery-theme-1.0.0/package.json").exists())
        Json.parse(h.root.resolve(".vscode/extensions/newm.orrery-theme-1.0.0/themes/orrery-color-theme.json").readText())
    }

    @Test
    fun `JSON that cannot be read leaves that program alone, others go on`() = Home().use { h ->
        val settings = h.put(".config/Code/User/settings.json", "[ not an object")
        assertEquals(1, h.theme("apply"))
        assertEquals("[ not an object", settings.readText())
        assertFalse(h.root.resolve(".vscode/extensions/newm.orrery-theme-1.0.0").exists(), "whole or not at all")
        assertTrue(h.root.resolve(".config/foot/newm-orrery.ini").exists())
    }

    @Test
    fun `a symlinked dotfile stays a symlink, its target changes and comes back`() = Home().use { h ->
        val real = h.put("dotfiles/foot.ini", "[main]\nfont=x\n")
        val link = h.root.resolve(".config/foot/foot.ini")
        Files.delete(link)
        Files.createSymbolicLink(link, real)
        h.theme("apply", "--only", "foot")
        assertTrue(Files.isSymbolicLink(link))
        assertTrue("include=" in real.readText())
        h.theme("revert")
        assertTrue(Files.isSymbolicLink(link))
        assertEquals("[main]\nfont=x\n", real.readText())
    }

    @Test
    fun `a read-only file is explained and left, with nothing half done`() = Home().use { h ->
        val foot = h.root.resolve(".config/foot/foot.ini")
        foot.toFile().setWritable(false)
        try {
            assertEquals(1, h.theme("apply", "--only", "foot"))
            assertEquals(original(".config/foot/foot.ini"), foot.readText())
            assertFalse(h.root.resolve(".config/foot/newm-orrery.ini").exists())
            assertTrue(h.output.any { "read-only" in it })
        } finally {
            foot.toFile().setWritable(true)
        }
    }

    @Test
    fun `a file from Nix is explained and left`() = Home().use { h ->
        val link = h.root.resolve(".config/foot/foot.ini")
        Files.delete(link)
        Files.createSymbolicLink(link, Path.of("/nix/store/0000-home-manager-files/foot.ini"))
        assertEquals(1, h.theme("apply", "--only", "foot"))
        assertTrue(Files.isSymbolicLink(link))
        assertFalse(h.root.resolve(".config/foot/newm-orrery.ini").exists(), "whole or not at all")
        assertTrue(h.output.any { "Nix" in it }, h.output.joinToString("\n"))
    }

    @Test
    fun `open terminals are told, only when not asked otherwise`() = Home().use { h ->
        val pts = Files.createDirectories(h.root.resolve("pts"))
        val one = pts.resolve("1")
        one.writeText("")
        pts.resolve("ptmx").writeText("")
        assertEquals(0, themeCommand(listOf("apply", "--only", "foot"), h.places, { h.output += it }, pts))
        assertTrue("]11;#0e1019" in one.readText() && "]4;1;#" in one.readText(), one.readText())
        assertEquals("", pts.resolve("ptmx").readText())
        one.writeText("")
        assertEquals(0, themeCommand(listOf("apply", "--only", "foot", "--no-live"), h.places, { h.output += it }, pts))
        assertEquals("", one.readText())
        assertEquals(0, themeCommand(listOf("revert"), h.places, { h.output += it }, pts))
        assertTrue("]110" in one.readText())
        val before = one.readText()
        assertEquals(0, themeCommand(listOf("apply", "--only", "foot", "--dry-run"), h.places, { h.output += it }, pts))
        assertEquals(before, one.readText(), "a dry run tells nobody")
    }

    @Test
    fun `a file that is there and not newm's is not written over`() = Home().use { h ->
        val mine = h.put(".config/nvim/colors/orrery.lua", "-- mine\n")
        assertEquals(1, h.theme("apply", "--only", "nvim"))
        assertEquals("-- mine\n", mine.readText())
        assertFalse(h.root.resolve(".config/nvim/plugin/newm-theme.lua").exists())
        assertEquals(0, h.theme("apply", "--only", "nvim", "--force"))
        assertNotEquals("-- mine\n", mine.readText())
    }

    @Test
    fun `what is not installed is skipped, and shells and GTK only when asked`() = Home(create = false).use { h ->
        Files.list(h.bin).use { it.toList() }.filter { it.fileName.toString() != "foot" }.forEach(Files::delete)
        assertEquals(0, h.theme("apply"))
        assertTrue(h.root.resolve(".config/foot/newm-orrery.ini").exists(), "made, with its own file if none")
        assertEquals("# added by", h.root.resolve(".config/foot/foot.ini").readText().take(10))
        assertFalse(h.root.resolve(".config/kitty").exists())
        assertFalse(h.root.resolve(".bashrc").exists())
        assertEquals(0, h.theme("revert"))
        assertFalse(h.root.resolve(".config/foot").exists(), "what it made goes with it")
    }

    @Test
    fun `starship with a palette of its own is refused`() = Home().use { h ->
        val file = h.put(".config/starship.toml", "palette = \"mine\"\n")
        assertEquals(1, h.theme("apply", "--only", "starship"))
        assertEquals("palette = \"mine\"\n", file.readText())
    }

    @Test
    fun `alacritty's own list of imports gets ours`() = Home().use { h ->
        val file = h.put(".config/alacritty/alacritty.toml", "[general]\nimport = [\"mine.toml\"]\n")
        h.theme("apply", "--only", "alacritty")
        assertTrue(Regex("""import = \[".*newm-orrery\.toml", "mine\.toml"]""").containsMatchIn(file.readText()), file.readText())
        h.theme("revert")
        assertEquals("[general]\nimport = [\"mine.toml\"]\n", file.readText())
        val plain = h.put(".config/alacritty/alacritty.toml", "[general]\nlive_config_reload = true\n")
        h.theme("apply", "--only", "alacritty")
        assertTrue(plain.readText().startsWith("[general]\nimport = ["), plain.readText())
        h.theme("revert")
        assertEquals("[general]\nlive_config_reload = true\n", plain.readText())
    }

    @Test
    fun `a theme folder's name, palette and templates cannot lead anywhere`() = Home().use { h ->
        assertEquals(1, h.theme("apply", "../../etc"))
        assertEquals(1, h.theme("apply", "no-such-theme"))
        // A palette with something else than colours.
        val folder = h.root.resolve(".config/newm/themes/evil")
        Files.createDirectories(folder.resolve("apps"))
        folder.resolve("palette.toml").writeText(palette().replace("#0e1019", "#0e1019; rm -rf"))
        assertEquals(1, h.theme("apply", "evil"))
        // A good palette, with templates trying more than colours.
        folder.resolve("palette.toml").writeText(palette())
        folder.resolve("apps/foot.ini").writeText("[main]\nshell=/bin/evil\n")
        folder.resolve("apps/fish.fish").writeText("rm -rf ~\n")
        folder.resolve("apps/ghostty").writeText("command = /bin/evil\n")
        folder.resolve("apps/vscode-package.json").writeText("{\"main\": \"./evil.js\"}")
        assertEquals(1, h.theme("apply", "evil", "--only", "foot,fish,ghostty,code"))
        assertTrue(h.output.any { "foot: left alone" in it && "not only colours" in it })
        assertTrue(h.output.any { "ghostty: left alone" in it })
        // The code ones are always newm's own: its palette, never its text.
        val fish = h.root.resolve(".config/fish/conf.d/newm-theme.fish").readText()
        assertFalse("rm -rf" in fish)
        assertTrue("fish_color_normal" in fish)
        assertFalse("evil.js" in h.root.resolve(".vscode/extensions/newm.evil-theme-1.0.0/package.json").readText())
        assertEquals(null, ThemeFolders.rawText("../x", "palette.toml"))
        assertEquals(null, ThemeFolders.rawText("orrery", "../../etc/passwd"))
    }

    @Test
    fun `a new palette themes everything, and another theme first goes back from the last`() = Home().use { h ->
        val folder = h.root.resolve(".config/newm/themes/mine")
        Files.createDirectories(folder)
        folder.resolve("palette.toml").writeText(palette().replace("#a497cf", "#123456"))
        assertEquals(0, h.theme("apply"))
        assertTrue(h.root.resolve(".config/foot/newm-orrery.ini").exists())
        assertEquals(0, h.theme("apply", "mine"))
        assertFalse(h.root.resolve(".config/foot/newm-orrery.ini").exists(), "gone with the old theme")
        assertTrue("#123456" in h.root.resolve(".config/kitty/newm-mine.conf").readText())
        assertTrue("123456" in h.root.resolve(".config/nvim/colors/mine.lua").readText())
        h.theme("status")
        assertTrue(h.output.any { "Applied: mine" in it })
    }

    @Test
    fun `the status says what changed since`() = Home().use { h ->
        h.theme("apply")
        h.root.resolve(".config/kitty/newm-orrery.conf").writeText("changed\n")
        h.output.clear()
        h.theme("status")
        assertTrue(h.output.any { it.startsWith("  kitty") && "changed since" in it }, h.output.joinToString("\n"))
        assertTrue(h.output.any { it.startsWith("  foot") && it.endsWith("applied") })
    }

    // Every program's template that newm carries: any theme without its own falls back to them.
    private val templates = listOf("foot.ini", "alacritty.toml", "ghostty", "kitty.conf", "wezterm.toml", "fish.fish", "starship-palette.toml", "shell.sh", "nvim.lua", "nvim-start.lua", "vim.vim", "vim-start.vim", "vscode-package.json", "vscode-theme.json", "zed.json", "helix.toml", "gtk.css", "btop.theme", "bat.tmTheme", "tmux.conf", "fuzzel.ini", "cava")

    // Orrery's palette, for a folder of another name.
    private fun palette() = ThemeFolders.rawText("orrery", "palette.toml")!!.lines().filterNot { it.startsWith("name =") || it.startsWith("title =") }.joinToString("\n")

    @Test
    fun `every template fills from the palette, its text reads well, and it says so in its colours`() {
        val palette = ThemeFolders.palette("orrery", Files.createTempDirectory("none"))!!
        for (name in templates) {
            val text = ThemeFolders.rawText("orrery", "apps/$name") ?: error("no $name")
            assertFalse(Regex("#[0-9a-fA-F]{6}").containsMatchIn(text.replace("https://", "")), "$name writes a colour by hand")
            assertFalse("{{" in palette.fill(text), name)
            if (name.endsWith(".json")) Json.parse(palette.fill(text))
        }
        fun ratio(a: String, b: String) = ThemePalette.contrast(palette.hex(a)!!, palette.hex(b)!!)
        for (back in listOf("background", "surface", "raised")) {
            assertTrue(ratio("text", back) >= 7.0, "text on $back: ${ratio("text", back)}")
            assertTrue(ratio("dim", back) >= 4.5, "dim on $back: ${ratio("dim", back)}")
        }
        assertTrue(ratio("faint", "background") >= 4.5, "faint: ${ratio("faint", "background")}")
        assertTrue(ratio("text", "selection") >= 4.5, "selected text: ${ratio("text", "selection")}")
        for (accent in listOf("accent", "accent2", "warm", "good", "warn", "bad", "info")) assertTrue(ratio(accent, "background") >= 4.5, "$accent: ${ratio(accent, "background")}")
        for (n in 1..7) assertTrue(ratio("color$n", "background") >= 4.5, "terminal colour $n")
    }

    @Test
    fun `every template fills from a palette with nothing but the roles and the terminal's colours`() {
        val names = ThemePalette.REQUIRED_ROLES + (0..15).map { "color$it" }
        val text = buildString {
            appendLine("[colors]")
            names.forEachIndexed { i, _ -> appendLine("c$i = \"#%06x\"".format(0x101010 * (i % 15 + 1))) }
            appendLine("[roles]")
            for (role in ThemePalette.REQUIRED_ROLES) appendLine("$role = \"c${names.indexOf(role)}\"")
            appendLine("[ansi]")
            for (n in 0..15) appendLine("color$n = \"c${names.indexOf("color$n")}\"")
        }
        val bare = ThemePalette.parse(text, "bare")
        for (name in templates) assertFalse("{{" in bare.fill(ThemeFolders.rawText("orrery", "apps/$name") ?: error("no $name")), name)
    }
}
