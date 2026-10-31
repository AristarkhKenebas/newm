package newm.bar

import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertSame

/** The same font name is the same FontFamily (else Compose lays every text out anew). */
class FontsKeptTest {
    @Test
    fun `asked twice, one family`() {
        assertSame(fontFamilyOf("monospace"), fontFamilyOf("monospace"))
        assertNull(configuredFont(null))
    }
}
