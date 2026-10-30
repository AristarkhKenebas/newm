package newm

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** install.sh --deps names exactly the packages the install pages name: the two stay together. */
class InstallDepsTest {
    private val COMMANDS = setOf("sudo", "doas", "pacman", "apt", "install", "dnf", "zypper", "xbps-install", "apk", "add", "emerge")

    private fun deps(system: String): List<String> {
        val process = ProcessBuilder("sh", "install.sh", "--deps", system).redirectErrorStream(true).start()
        val out = process.inputStream.readAllBytes().decodeToString()
        assertEquals(0, process.waitFor(), out)
        return out.lines().filter { it.startsWith("sudo ") || it.startsWith("doas ") }.flatMap { it.split(' ').filter { w -> !w.startsWith("-") && w !in COMMANDS } }
    }

    @Test
    fun `each package is on the system's install page, a terminal and the portals among them`() {
        for ((system, page) in mapOf("arch" to "arch", "debian" to "debian-ubuntu", "fedora" to "fedora", "opensuse" to "opensuse", "void" to "void", "alpine" to "alpine", "gentoo" to "gentoo")) {
            val packages = deps(system)
            val words = Files.readString(Path.of("docs/en/install/$page.md")).split(Regex("\\s+")).toSet()
            assertEquals(emptyList(), packages.filter { it !in words }, "$system: not on its page")
            assertTrue(packages.any { it.endsWith("foot") } && packages.any { it.endsWith("xdg-desktop-portal-wlr") } && packages.any { "dejavu" in it }, system)
        }
    }

    @Test
    fun `an unknown system is told so`() {
        val process = ProcessBuilder("sh", "install.sh", "--deps", "plan9").redirectErrorStream(true).start()
        assertEquals(2, process.waitFor())
    }
}
