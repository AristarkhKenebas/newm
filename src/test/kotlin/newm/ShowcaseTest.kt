package newm

import dev.caulis.wm.Caulis
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The showcase configuration (templates/showcase/config.kts): it compiles, in every language, and its notes are translated whole. */
class ShowcaseTest {

    private val showcase = ShowcaseTest::class.java.getResourceAsStream("/newm/templates/showcase/config.kts")!!.use { String(it.readAllBytes()) }

    // Compiles and runs [text] as config.kts: its settings.
    private fun run(text: String): Map<String, Any?> {
        val file = Files.createTempFile("showcase", ".kts")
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
    fun `the showcase compiles, in English and in each language, with the look it promises`() {
        val values = run(showcase)
        assertEquals("jadefire", values["theme"])
        @Suppress("UNCHECKED_CAST")
        assertEquals("dragon-eye", (values["background"] as Map<String, Any?>)["shader"])
        for (language in TemplateText.languagesOf("showcase")) run(TemplateText.translate(showcase, language, "showcase"))
    }

    @Test
    fun `the showcase has four windows a screen in a grid, and the arrows to go and move`() {
        @Suppress("UNCHECKED_CAST")
        val screens = run(showcase)["screens"] as Map<String, Any?>
        assertEquals(4, screens["windows_per_screen"])
        assertEquals("grid", screens["layout"])
        for ((arrow, way) in listOf("Left" to "left", "Down" to "down", "Up" to "up", "Right" to "right")) {
            assertTrue(Regex("""bind\("Super\+$arrow",\s+"focus-$way"\)""").containsMatchIn(showcase), "Super+$arrow")
            assertTrue(Regex("""bind\("Super\+Shift\+$arrow",\s+"move-window-$way"\)""").containsMatchIn(showcase), "Super+Shift+$arrow")
        }
    }

    @Test
    fun `the task manager has its key, and the keys' help lists it`() {
        val values = run(showcase)
        @Suppress("UNCHECKED_CAST")
        val entries = keyHelpEntries(KeyHelpSources(bindings = values["key_help"] as List<Pair<String, String>>, actions = values["key_actions"] as Map<String, String>))
        val key = keyHelpWords(KeyNotation.toNewm("Ctrl+Shift+Escape"))
        assertTrue(entries.any { key in it.keys && it.what == "Task manager" }, "$key in the help: $entries")
    }

    @Test
    fun `every note has its words in every language, and no words are left over`() {
        val notes = TemplateText.notes(showcase)
        assertTrue(notes.size > 40, "${notes.size} notes")
        for (language in TemplateText.languagesOf("showcase")) {
            val table = TemplateText.table(language, "showcase")
            assertEquals(emptyList(), notes.filter { it !in table }, "notes of the showcase without words in showcase.$language.txt")
            assertEquals(emptyList(), table.keys.filter { it !in notes }, "words in showcase.$language.txt for notes the showcase has no more")
            val translated = TemplateText.translate(showcase, language, "showcase")
            assertEquals(TemplateText.code(showcase), TemplateText.code(translated), "$language: the code changed")
            assertEquals(showcase, TemplateText.translate(translated, "en", "showcase"), "$language: back to English")
        }
    }

    @Test
    fun `it is among the templates written for a new user`() {
        val dir = Files.createTempDirectory("newm-templates")
        try {
            Templates.copyTo(dir, "ru")
            val ru = Files.readString(dir.resolve("showcase/config.kts"))
            assertTrue("theme = \"jadefire\"" in ru && "витрина" in ru, ru.take(300))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
