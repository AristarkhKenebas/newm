package newm.bar

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.caulis.log.Logger
import newm.Json
import newm.ui.kit.Elevation
import newm.ui.kit.UiTokens
import java.nio.file.Files
import java.nio.file.Path

private val log = Logger("colors")

/**
 * A theme's colours as palette.toml writes them: named colours, and what each role and terminal
 * colour is by name. The only place colours come from; everything is made from it.
 */
class ThemePalette(val name: String, val title: String, val colors: Map<String, String>, val roles: Map<String, String>, val ansi: Map<String, String>) {
    /**
     * What a placeholder of [text] means: `{{name}}` "#rrggbb", `{{name.hex}}` "rrggbb", `{{name.rgb}}`
     * "r, g, b", `{{name.semi}}` "r;g;b" (a terminal's codes), `{{name.vec3}}` GLSL's vec3(r, g, b), `{{name/80}}` with alpha ("#rrggbb80"),
     * `{{theme}}` the theme's name, `{{title}}` its title. A name that does not exist is an error: never half a theme.
     */
    fun fill(text: String): String = PLACEHOLDER.replace(text) { m ->
        val (name, form, alpha) = Triple(m.groupValues[1], m.groupValues[2], m.groupValues[3])
        when (name) {
            "theme" -> this.name
            "title" -> title
            else -> {
                val hex = hex(name) ?: throw IllegalArgumentException("no colour \"$name\" in the palette of $this")
                when {
                    alpha.isNotEmpty() -> "#$hex$alpha"
                    form == "hex" -> hex
                    form == "rgb" -> rgb(hex).joinToString(", ")
                    form == "semi" -> rgb(hex).joinToString(";")
                    form == "vec3" -> rgb(hex).joinToString(", ", "vec3(", ")") { "%.4f".format(java.util.Locale.ROOT, it / 255.0) }
                    form.isEmpty() -> "#$hex"
                    else -> throw IllegalArgumentException("{{$name.$form}}: a colour is written as .hex, .rgb, .semi or .vec3")
                }
            }
        }
    }

    /** The colour of a role, an ansi name or a name, as rrggbb. */
    fun hex(name: String): String? = colors[roles[name] ?: ansi[name] ?: name]?.drop(1)

    override fun toString() = name

    companion object {
        private val PLACEHOLDER = Regex("""\{\{\s*([a-zA-Z0-9_]+)(?:\.([a-z0-9]+))?(?:/([0-9A-Fa-f]{2}))?\s*}}""")
        private val HEX = Regex("#[0-9a-fA-F]{6}")
        private val KEY = Regex("[a-zA-Z0-9_]+")
        val REQUIRED_ROLES = listOf("background", "surface", "raised", "line", "text", "dim", "faint", "accent", "accent2", "warm", "good", "warn", "bad", "info", "cursor", "selection", "deep")

        private fun rgb(hex: String) = listOf(hex.substring(0, 2), hex.substring(2, 4), hex.substring(4, 6)).map { it.toInt(16) }

        /** How well [a] reads on [b] (WCAG's ratio, 1..21), both rrggbb. */
        fun contrast(a: String, b: String): Double {
            fun lum(hex: String) = rgb(hex).map { it / 255.0 }.map { if (it <= 0.03928) it / 12.92 else Math.pow((it + 0.055) / 1.055, 2.4) }.let { 0.2126 * it[0] + 0.7152 * it[1] + 0.0722 * it[2] }
            val (x, y) = lum(a) to lum(b)
            return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
        }

        /**
         * Reads palette.toml: only `key = "value"` under [colors], [roles] and [ansi]. A mistake
         * (a colour not #rrggbb, a role naming no colour, a role or terminal colour missing) is an
         * IllegalArgumentException saying which line; nothing in it can run or name a file.
         */
        fun parse(text: String, fallbackName: String): ThemePalette {
            val sections = HashMap<String, LinkedHashMap<String, String>>()
            var section = ""
            for ((i, raw) in text.lines().withIndex()) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                if (line.startsWith("[") && line.endsWith("]")) {
                    section = line.substring(1, line.length - 1).trim()
                    continue
                }
                val m = Regex("""^([a-zA-Z0-9_]+)\s*=\s*"([^"]*)"\s*(#.*)?$""").find(line) ?: throw IllegalArgumentException("palette.toml, line ${i + 1}: not key = \"value\"")
                sections.getOrPut(section) { LinkedHashMap() }[m.groupValues[1]] = m.groupValues[2]
            }
            val colors = sections["colors"].orEmpty()
            for ((k, v) in colors) require(HEX.matches(v) && KEY.matches(k)) { "palette.toml: colour $k is not #rrggbb: \"$v\"" }
            val roles = sections["roles"].orEmpty()
            val ansi = sections["ansi"].orEmpty()
            for ((k, v) in roles + ansi) require(v in colors) { "palette.toml: $k names no colour: \"$v\"" }
            for (role in REQUIRED_ROLES) require(role in roles) { "palette.toml: the role $role is missing" }
            for (n in 0..15) require("color$n" in ansi) { "palette.toml: the terminal's color$n is missing" }
            val top = sections[""].orEmpty()
            // (They go into what programs read: a theme from elsewhere can say nothing else there.)
            require(Regex("[a-z0-9][a-z0-9_-]{0,63}").matches(top["name"] ?: fallbackName)) { "palette.toml: name is letters, digits, - and _" }
            require(Regex("[A-Za-z0-9][A-Za-z0-9 _-]{0,63}").matches(top["title"] ?: fallbackName)) { "palette.toml: title is letters, digits, spaces, - and _" }
            return ThemePalette(top["name"] ?: fallbackName, top["title"] ?: fallbackName, colors.mapValues { it.value.lowercase() }, roles, ansi)
        }
    }
}

/**
 * Looks in folders: themes/<name>/ next to the configuration (a user's, or from elsewhere one day),
 * else one that came with newm. palette.toml has the colours; theme.json what they are used for,
 * by name; wallpaper.glsl and border.glsl are newm's shaders for it, GPU code only. Nothing in a
 * folder can run a program or point outside of it.
 */
object ThemeFolders {
    /** Those that come with newm. */
    val BUILT_IN = listOf("orrery")

    // What may come from a theme's settings: its looks, not its programs.
    private val ALLOWED_SETTINGS = setOf("colors", "color_scheme", "focus", "background", "special_workspace", "notifications", "osd", "panels", "view", "reveal")
    private val ALLOWED_PANELS = setOf("lock")
    private val NAME = Regex("[a-z0-9][a-z0-9_-]{0,63}")
    private val FILE = Regex("[a-zA-Z0-9][a-zA-Z0-9_.-]{0,63}")
    private val made = HashMap<String, NewmTheme?>()

    private fun configDir(): Path {
        val home = System.getenv("HOME") ?: System.getProperty("user.home")
        return Path.of(System.getenv("XDG_CONFIG_HOME")?.takeIf { it.startsWith("/") } ?: "$home/.config", "newm")
    }

    /** A theme's folder of the user's, if [name] can be one and it is there. */
    fun folder(name: String, base: Path = configDir()): Path? {
        if (!NAME.matches(name)) return null
        return base.resolve("themes").resolve(name).takeIf { Files.isDirectory(it) }
    }

    /** The text of [file] in theme [name]: the user's folder's, else newm's own (null: none; a name that could lead outside: none). Placeholders filled. */
    fun text(name: String, file: String): String? {
        val raw = rawText(name, file) ?: return null
        val palette = palette(name) ?: return raw
        return runCatching { palette.fill(raw) }.getOrElse {
            log.warn("Theme $name, $file: ${it.message}")
            null
        }
    }

    /** [file] as it is, the user's folder's first. */
    fun rawText(name: String, file: String, base: Path = configDir()): String? {
        if (!NAME.matches(name) || !file.split('/').all { FILE.matches(it) }) return null
        folder(name, base)?.resolve(file)?.takeIf { Files.isRegularFile(it) }?.let { return Files.readString(it) }
        return ThemeFolders::class.java.getResourceAsStream("/newm/templates/themes/$name/$file")?.use { String(it.readAllBytes()) }
    }

    /** The palette of theme [name], or null. */
    fun palette(name: String, base: Path = configDir()): ThemePalette? {
        val text = rawText(name, "palette.toml", base) ?: return null
        return runCatching { ThemePalette.parse(text, name) }.getOrElse {
            log.warn("Theme $name: ${it.message}")
            null
        }
    }

    /** The look of a theme in a folder, or null. Made once per run: a theme's bar colours are asked for at each drawing. */
    fun named(name: String): NewmTheme? {
        if (!NAME.matches(name)) return null
        if (name in made) return made[name]
        return runCatching { make(name) }.getOrElse {
            log.warn("Theme $name cannot be used: ${it.message}")
            null
        }.also { made[name] = it }
    }

    private fun color(palette: ThemePalette, text: String): Color {
        val hex = palette.fill(text).removePrefix("#")
        val rgb = hex.take(6).toLong(16)
        val a = if (hex.length == 8) hex.substring(6).toLong(16) else 255L
        return Color((a shl 24 or rgb).toInt())
    }

    @Suppress("UNCHECKED_CAST")
    private fun make(name: String): NewmTheme? {
        val palette = palette(name) ?: return null
        val spec = Json.parseObject(rawText(name, "theme.json") ?: "{}")
        val bar = spec["bar"] as? Map<String, Any?> ?: emptyMap()
        fun c(key: String, fallback: String) = color(palette, bar[key] as? String ?: fallback)
        val colors = BarColors(
            island = c("island", "{{surface/D6}}"), text = c("text", "{{text}}"), dim = c("dim", "{{dim}}"), accent = c("accent", "{{accent}}"),
            hover = c("hover", "{{text/1C}}"), edge = c("edge", "{{accent/38}}"), warning = c("warning", "{{warn}}"), danger = c("danger", "{{bad}}"),
        )
        val tokens = LinkedHashMap<String, String>()
        palette.colors.forEach { (k, v) -> tokens[k] = v }
        palette.roles.keys.forEach { tokens[it] = "#" + palette.hex(it) }
        val settings = (spec["settings"] as? Map<String, Any?> ?: emptyMap()).filterKeys { key ->
            (key in ALLOWED_SETTINGS).also { if (!it) log.warn("Theme $name: its setting \"$key\" is left out (a theme sets looks only)") }
        }
        log.info { "Theme $name read: ${palette.colors.size} colours" }
        return NewmTheme(name, colors, colors, tokens, tokens, fillSettings(palette, name, settings) as Map<String, Any?>, ui(spec["ui"] as? Map<String, Any?>))
    }

    // Placeholders filled throughout; "./file" a file of the theme's own folder; only the lock's look of panels.
    @Suppress("UNCHECKED_CAST")
    private fun fillSettings(palette: ThemePalette, name: String, value: Any?, key: String = ""): Any? = when (value) {
        is String -> palette.fill(value).let { text ->
            if (text.startsWith("./")) {
                val file = text.drop(2)
                require(FILE.matches(file)) { "\"$text\" is not a file of the theme's folder" }
                folder(name)?.resolve(file)?.toString() ?: throw IllegalArgumentException("$file is not in its folder")
            } else {
                text
            }
        }
        is Map<*, *> -> (value as Map<String, Any?>).filterKeys { key != "panels" || it in ALLOWED_PANELS }.mapValues { (k, v) -> fillSettings(palette, name, v, k) }
        is List<*> -> value.map { fillSettings(palette, name, it, key) }
        else -> value
    }

    private fun ui(spec: Map<String, Any?>?): UiTokens {
        spec ?: return UiTokens.DEFAULT
        val d = UiTokens.DEFAULT
        fun f(key: String, default: Float) = (spec[key] as? Number)?.toFloat() ?: default
        fun elevation(key: String, default: Elevation) = (spec[key] as? List<*>)?.let { Elevation(((it[0] as Number).toFloat()).dp, (it[1] as Number).toFloat()) } ?: default
        return d.copy(
            radiusXs = f("radiusXs", d.radiusXs), radiusSm = f("radiusSm", d.radiusSm), radiusMd = f("radiusMd", d.radiusMd), radiusLg = f("radiusLg", d.radiusLg), radiusXl = f("radiusXl", d.radiusXl),
            fill = f("fill", d.fill), fillHover = f("fillHover", d.fillHover), selected = f("selected", d.selected), surfaceOpacity = f("surfaceOpacity", d.surfaceOpacity),
            marker = spec["marker"] as? Boolean ?: d.marker, gradientLevels = spec["gradientLevels"] as? Boolean ?: d.gradientLevels, litEdges = spec["litEdges"] as? Boolean ?: d.litEdges,
            elevationLow = elevation("elevationLow", d.elevationLow), elevationMid = elevation("elevationMid", d.elevationMid), elevationHigh = elevation("elevationHigh", d.elevationHigh),
        )
    }
}
