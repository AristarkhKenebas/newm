package newm.theme

import newm.bar.ThemeFolders
import java.nio.file.Files
import java.nio.file.Path

private const val THEME_USAGE = """newm theme: your programs in the colours of a theme of newm's. Nothing happens by itself, and all of it goes back.

  newm theme apply [name] [--only a,b] [--dry-run] [--no-live] [--force]
                     the theme (unset: your configuration's, else orrery) to the programs installed.
                     Each gets a new file of its own; a line in a file of yours only where it needs
                     one, once, with a backup. bash, zsh, gtk3 and gtk4 only with --only.
                     --dry-run says what it would do and writes nothing. --no-live leaves open
                     terminals alone. --force writes over a file that is not newm's.
  newm theme status  what is applied, and what was changed since
  newm theme revert [program,...] [--dry-run] [--force]
                     back: exactly what was done, your later changes staying. --force removes
                     newm's files you changed too.
What was done: ~/.local/state/newm/theme/manifest.json; backups beside it."""

/** `newm theme ...`. Returns the exit code. [ptsDir]: terminals to tell at once (null: none). */
fun themeCommand(args: List<String>, places: ThemePlaces = ThemePlaces.fromEnvironment(), say: (String) -> Unit = ::println, ptsDir: Path? = Path.of("/dev/pts")): Int {
    val command = args.firstOrNull()
    val flags = HashSet<String>()
    var only: Set<String>? = null
    val plain = ArrayList<String>()
    var i = 1
    while (i < args.size) {
        val a = args[i]
        when {
            a == "--only" && i + 1 < args.size -> only = args[++i].split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            a.startsWith("--only=") -> only = a.removePrefix("--only=").split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            a in setOf("--dry-run", "--force", "--no-live") -> flags += a
            a.startsWith("-") -> {
                say("newm theme: \"$a\" is not an option\n\n$THEME_USAGE")
                return 2
            }
            else -> plain += a
        }
        i++
    }
    val engine = ThemeEngine(places, say)
    val dry = "--dry-run" in flags
    try {
        return when (command) {
            "apply" -> {
                val name = plain.firstOrNull() ?: configuredTheme(places)
                say("${if (dry) "Would apply" else "Applying"} $name:")
                val code = engine.apply(name, only, dry, "--force" in flags)
                if (!dry && "--no-live" !in flags && ptsDir != null) ThemeFolders.palette(name, places.config.resolve("newm"))?.let { LiveColors.apply(it, ptsDir, say) }
                code
            }
            "revert" -> {
                val names = if (plain.isEmpty()) only else plain.flatMap { it.split(',') }.toSet()
                val code = engine.revert(names, dry, "--force" in flags)
                if (!dry && names == null && "--no-live" !in flags && ptsDir != null) LiveColors.reset(ptsDir, say)
                code
            }
            "status" -> engine.status(configuredTheme(places))
            null, "help", "--help", "-h" -> {
                say(THEME_USAGE)
                0
            }
            else -> {
                say("newm theme: \"$command\" is not a command\n\n$THEME_USAGE")
                2
            }
        }
    } catch (e: Refused) {
        say("newm theme: ${e.message}")
        return 1
    }
}

// The theme your config.kts names (a plain `theme = "name"` line), else newm's.
private fun configuredTheme(places: ThemePlaces): String {
    val file = places.config.resolve("newm/config.kts")
    if (Files.isRegularFile(file)) {
        Regex("""(?m)^\s*theme\s*=\s*"([a-z0-9_-]+)"""").find(Files.readString(file))?.let {
            val name = it.groupValues[1]
            if (ThemeFolders.palette(name, places.config.resolve("newm")) != null) return name
        }
    }
    return ThemeEngine.BASE_THEME
}

/**
 * Terminals already open take the colours at once by being told so (the same escape codes a
 * program in them could send); those of other people, or that do not read, are left alone. Each
 * terminal gets it in a thread of its own: one that is stuck holds nothing up.
 */
internal object LiveColors {
    private fun send(ptsDir: Path, text: String): Int {
        val mine = System.getProperty("user.name")
        val terminals = Files.list(ptsDir).use { list -> list.filter { it.fileName.toString().all(Char::isDigit) }.toList() }
        var told = 0
        val threads = terminals.filter { runCatching { Files.getOwner(it).name == mine && Files.isWritable(it) }.getOrDefault(false) }.map { pts ->
            told++
            Thread {
                runCatching { java.io.FileOutputStream(pts.toFile()).use { it.write(text.toByteArray()) } }
            }.apply {
                isDaemon = true
                start()
            }
        }
        threads.forEach { it.join(300) }
        return told
    }

    fun apply(palette: newm.bar.ThemePalette, ptsDir: Path, say: (String) -> Unit) {
        val text = StringBuilder()
        for (n in 0..15) palette.hex("color$n")?.let { text.append("\u001b]4;$n;#$it\u001b\\") }
        mapOf(10 to "text", 11 to "background", 12 to "cursor", 17 to "selection").forEach { (code, role) -> palette.hex(role)?.let { text.append("\u001b]$code;#$it\u001b\\") } }
        say("Terminals open now told: ${send(ptsDir, text.toString())}")
    }

    fun reset(ptsDir: Path, say: (String) -> Unit) {
        say("Terminals open now told to go back: ${send(ptsDir, "\u001b]104\u001b\\\u001b]110\u001b\\\u001b]111\u001b\\\u001b]112\u001b\\\u001b]117\u001b\\")}")
    }
}
