package newm.theme

import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** Reading and writing a user's files carefully: through a symlink to what it points to, atomically, keeping its rights. */
internal object ThemeFiles {
    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun sha256(text: String): String = sha256(text.toByteArray())

    fun sha256(file: Path): String? = if (Files.isRegularFile(file)) sha256(Files.readAllBytes(file)) else null

    /** What [file] really is: a symlink (a dotfiles folder's) followed, also one pointing nowhere yet. */
    fun real(file: Path): Path {
        var path: Path = file.toAbsolutePath().normalize()
        var left = 40
        while (Files.isSymbolicLink(path) && left-- > 0) path = path.parent.resolve(Files.readSymbolicLink(path)).normalize()
        return if (Files.exists(path)) path.toRealPath() else (path.parent?.takeIf { Files.exists(it) }?.toRealPath()?.resolve(path.fileName) ?: path)
    }

    /** Why [file] (to be written or made) must be left alone, or null if it can be written. */
    fun whyNotWritable(file: Path): String? {
        val real = real(file)
        if (real.startsWith("/nix/store")) return "it comes from Nix (home-manager?): read-only, so change your Nix configuration instead"
        if (Files.exists(real, LinkOption.NOFOLLOW_LINKS)) {
            if (!Files.isRegularFile(real)) return "it is not a plain file"
            if (!Files.isWritable(real)) return "it is read-only"
        }
        // Its folder, or the nearest there is above it: a new file goes in there, and a change is a new file put over the old.
        var dir: Path? = real.parent
        while (dir != null && !Files.exists(dir)) dir = dir.parent
        if (dir == null || !Files.isWritable(dir)) return "its folder ($dir) is read-only"
        return null
    }

    /** Writes [text] to [file] all at once, through a symlink, with the rights it had. Returns the folders it had to make. */
    fun write(file: Path, text: String): List<Path> {
        val real = real(file)
        val made = makeFolders(real.parent)
        val temp = Files.createTempFile(real.parent, ".newm-theme-", ".tmp")
        try {
            Files.writeString(temp, text)
            if (Files.exists(real)) runCatching { Files.setPosixFilePermissions(temp, Files.getPosixFilePermissions(real)) }
            else runCatching { Files.setPosixFilePermissions(temp, java.nio.file.attribute.PosixFilePermissions.fromString("rw-r--r--")) }
            Files.move(temp, real, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temp)
        }
        return made
    }

    private fun makeFolders(dir: Path): List<Path> {
        val missing = ArrayList<Path>()
        var at: Path? = dir
        while (at != null && !Files.exists(at)) {
            missing.add(at)
            at = at.parent
        }
        Files.createDirectories(dir)
        return missing
    }
}
