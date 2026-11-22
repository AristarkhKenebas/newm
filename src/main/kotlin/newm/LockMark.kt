package newm

import dev.caulis.log.Logger
import java.nio.file.Files
import java.nio.file.Path

internal object LockMark {
    private val log = Logger("lock")

    fun file(runtimeDir: String? = System.getenv("XDG_RUNTIME_DIR")): Path? =
        runtimeDir?.takeIf { it.startsWith("/") }?.let { Path.of(it, "newm-locked") }

    fun leftLocked(file: Path?, supervised: Boolean): Boolean {
        if (file == null || !Files.exists(file)) return false
        if (supervised) return true
        runCatching { Files.deleteIfExists(file) }
        return false
    }

    fun mark(file: Path?, locked: Boolean) {
        file ?: return
        runCatching { if (locked) Files.writeString(file, "") else Files.deleteIfExists(file) }
            .onFailure { log.warn("$file cannot be ${if (locked) "written" else "removed"}, so a restart after a crash may not lock again: $it") }
    }
}
