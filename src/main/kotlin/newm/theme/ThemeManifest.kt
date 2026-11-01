package newm.theme

import newm.Json
import java.nio.file.Files
import java.nio.file.Path

/** One thing done to a program: what `newm theme revert` undoes. As plain data: it is the file on disk. */
internal class Done(
    val kind: String,
    val path: String,
    val sha256: String? = null,
    val lines: List<String> = emptyList(),
    val old: String? = null,
    val new: String? = null,
    val key: String? = null,
    val addedNewline: Boolean = false,
    val createdFile: Boolean = false,
    val backup: String? = null,
    val before: String? = null,
    val folders: List<String> = emptyList(),
) {
    fun toMap(): Map<String, Any?> = linkedMapOf(
        "kind" to kind, "path" to path, "sha256" to sha256, "lines" to lines, "old" to old, "new" to new, "key" to key,
        "addedNewline" to addedNewline, "createdFile" to createdFile, "backup" to backup, "before" to before, "folders" to folders,
    ).filterValues { it != null && it != false && it != emptyList<String>() }

    companion object {
        const val FILE = "file"
        const val LINES = "lines"
        const val LINE = "line"
        const val JSON_KEY = "jsonKey"
        const val JSON_ENTRY = "jsonEntry"

        @Suppress("UNCHECKED_CAST")
        fun of(m: Map<String, Any?>) = Done(
            m["kind"] as String, m["path"] as String, m["sha256"] as String?, m["lines"] as List<String>? ?: emptyList(), m["old"] as String?, m["new"] as String?, m["key"] as String?,
            m["addedNewline"] as Boolean? ?: false, m["createdFile"] as Boolean? ?: false, m["backup"] as String?, m["before"] as String?, m["folders"] as List<String>? ?: emptyList(),
        )
    }
}

/** ~/.local/state/newm/theme/manifest.json: exactly what was done, per program, with checksums. */
internal class ThemeManifest(val file: Path) {
    var theme: String? = null
    val apps = LinkedHashMap<String, MutableList<Done>>()

    init {
        read()
    }

    @Suppress("UNCHECKED_CAST")
    private fun read() {
        if (Files.isRegularFile(file)) {
            val read = Json.parseObject(Files.readString(file))
            theme = read["theme"] as String?
            (read["apps"] as Map<String, Any?>?)?.forEach { (name, list) ->
                apps[name] = (list as List<Map<String, Any?>>).map(Done::of).toMutableList()
            }
        }
    }

    fun save() {
        if (apps.isEmpty()) {
            Files.deleteIfExists(file)
            return
        }
        ThemeFiles.write(file, Json.write(linkedMapOf("version" to 1, "theme" to theme, "apps" to apps.mapValues { (_, list) -> list.map { it.toMap() } })) + "\n")
    }
}
