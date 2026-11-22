package newm

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LockMarkTest {
    @Test
    fun `a lock left by a crash locks a supervised restart, a fresh start clears it`() {
        val dir = Files.createTempDirectory("newm-lock-mark")
        try {
            val file = LockMark.file(dir.toString())!!
            assertFalse(LockMark.leftLocked(file, supervised = true))
            LockMark.mark(file, true)
            assertTrue(LockMark.leftLocked(file, supervised = true))
            assertFalse(LockMark.leftLocked(file, supervised = false))
            assertFalse(Files.exists(file))
            LockMark.mark(file, true)
            LockMark.mark(file, false)
            assertFalse(LockMark.leftLocked(file, supervised = true))
            assertNull(LockMark.file("relative/dir"))
            assertNull(LockMark.file(null))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
