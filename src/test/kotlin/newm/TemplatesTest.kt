package newm

import dev.caulis.wm.Caulis
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The ready configurations to choose from: they compile, in every language, and their notes are translated whole. */
class TemplatesTest {
    private fun text(name: String) = TemplatesTest::class.java.getResourceAsStream("/newm/templates/$name/config.kts")!!.use { String(it.readAllBytes()) }

    private fun run(text: String): Map<String, Any?> {
        val file = Files.createTempFile("template", ".kts")
        try {
            Files.writeString(file, text)
            val compiled = KtsConfig.compile(file)
            assertEquals(emptyList(), compiled.problems)
            val config = NewmConfig(Caulis())
            assertEquals(emptyList(), KtsConfig.run(compiled, config))
            return config.values
        } finally {
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun `each compiles and its notes have their words in every language`() {
        for (name in listOf("light", "bare", "calm", "classic", "glacier", "dawn", "drift", "plain", "ribbon", "harbor", "monk", "voyage", "vista", "carnival", "orrery")) {
            val source = text(name)
            run(source)
            for (language in TemplateText.languagesOf(name)) {
                val table = TemplateText.table(language, name)
                val notes = TemplateText.notes(source)
                assertEquals(emptyList(), notes.filter { it !in table }, "$name: notes without words in $language")
                assertEquals(emptyList(), table.keys.filter { it !in notes }, "$name: words for no note in $language")
                assertEquals(source, TemplateText.translate(TemplateText.translate(source, language, name), "en", name), "$name: back to English")
                run(TemplateText.translate(source, language, name))
            }
        }
    }

    @Test
    fun `the light one has no shader, no blur, no glide`() {
        val values = run(text("light"))
        @Suppress("UNCHECKED_CAST") val background = values["background"] as Map<String, Any?>
        assertTrue("shader" !in background)
        @Suppress("UNCHECKED_CAST") val focus = values["focus"] as Map<String, Any?>
        assertEquals(false, focus["animate_on_change"])
        assertTrue("theme" !in values)
    }

    @Test
    fun `the bare one has no bar and nothing drawn ahead`() {
        val values = run(text("bare"))
        @Suppress("UNCHECKED_CAST") val panels = values["panels"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST") val bar = (panels["top_bar"] as Map<String, Any?>)["native"] as Map<String, Any?>
        assertEquals(false, bar["enabled"])
        @Suppress("UNCHECKED_CAST") val warmup = values["warmup"] as Map<String, Any?>
        assertEquals(false, warmup["enabled"])
        assertEquals(false, warmup["compose"])
    }

    @Test
    fun `calm's lock hides the desktop`() {
        @Suppress("UNCHECKED_CAST") val panels = run(text("calm"))["panels"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST") val lock = panels["lock"] as Map<String, Any?>
        assertEquals(true, lock["transparent"])
    }

    @Test
    fun `the looks are self-contained, quiet, and keep every key of the default`() {
        val keysOf = { source: String -> Regex("""(?m)^\s*bind\("([^"]+)"""").findAll(source).map { it.groupValues[1] }.toSet() }
        val all = keysOf(text("."))
        assertTrue(all.size > 60, "the default has its keys")
        for (name in listOf("dawn", "drift", "plain", "ribbon", "harbor", "monk", "voyage", "vista", "carnival", "orrery")) {
            val source = text(name)
            assertEquals(emptySet(), all - keysOf(source), "$name: keys of the default")
            assertTrue("/home/" !in source && "\"/" !in source.substringBefore("\nkeys {"), "$name: no absolute paths")
            assertTrue(Regex("""(?i)\bapple\b|macos|\bmac\b""").find(source) == null, "$name: no one else's names")
        }
        @Suppress("UNCHECKED_CAST") val drift = run(text("drift"))["background"] as Map<String, Any?>
        assertTrue((drift["fps"] as Int) <= 20 && drift["resolution"] == 0.5 && (drift["pause_after"] as Int) > 0, "the moving one is cheap")
        @Suppress("UNCHECKED_CAST") val plain = run(text("plain"))["background"] as Map<String, Any?>
        assertTrue("path" !in plain && "shader" !in plain && "gradient" in plain, "the plain one has no picture")
        @Suppress("UNCHECKED_CAST") val dock = run(text("harbor"))["dock"] as Map<String, Any?>
        assertEquals(true, dock["enabled"])
        @Suppress("UNCHECKED_CAST") val carnival = run(text("carnival"))["background"] as Map<String, Any?>
        assertTrue((carnival["fps"] as Int) <= 20 && carnival["resolution"] == 0.5 && (carnival["pause_after"] as Int) > 0, "the live one is cheap")
        for (name in listOf("monk", "voyage")) {
            @Suppress("UNCHECKED_CAST") val animations = run(text(name))["animations"] as Map<String, Any?>
            assertEquals("none", animations["preset"], name)
        }
    }

    @Test
    fun `a ready configuration's picture is written beside it, and found`() {
        val dir = Files.createTempDirectory("templates")
        try {
            Templates.addReadyOnes(dir, "en")
            for (name in listOf("dawn", "harbor")) assertTrue(Files.size(dir.resolve("$name/wallpaper.jpg")) > 10_000, "$name's picture")
            assertTrue(Wallpaper.bytesOf("dawn/wallpaper.jpg")!!.size > 10_000, "newm's own copy when the folder has none")
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
