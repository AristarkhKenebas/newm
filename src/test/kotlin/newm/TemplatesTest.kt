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
        for (name in listOf("light", "bare", "calm", "classic", "glacier")) {
            val source = text(name)
            run(source)
            for (language in TemplateText.LANGUAGES) {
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
}
