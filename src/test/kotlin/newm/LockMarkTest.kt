package newm

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LockMarkTest {
    @Test
    fun `a lock left by a crash locks a supervised restart, and a newm nobody restarts leaves the mark alone`() {
        val dir = Files.createTempDirectory("newm-lock-mark")
        try {
            val file = LockMark.file(supervised = true, runtimeDir = dir.toString())!!
            assertFalse(LockMark.leftLocked(file))
            LockMark.mark(file, true)
            assertTrue(LockMark.leftLocked(file))
            LockMark.mark(file, false)
            assertFalse(LockMark.leftLocked(file))
            LockMark.mark(file, true)
            val bystander = LockMark.file(supervised = false, runtimeDir = dir.toString())
            assertNull(bystander)
            LockMark.mark(bystander, false)
            assertFalse(LockMark.leftLocked(bystander))
            assertTrue(Files.exists(file))
            assertNull(LockMark.file(supervised = true, runtimeDir = "relative/dir"))
            assertNull(LockMark.file(supervised = true, runtimeDir = null))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
