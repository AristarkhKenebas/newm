package newm.bar

import dev.caulis.wm.Caulis.Backend
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Another notification daemon (mako, dunst) is closed for newm's own only when newm is the
 * session's compositor and that daemon's own display is gone: a nested or headless newm on
 * the user's bus never closes the live session's daemon (it closed the owner's mako once), and
 * a session still running on another console (GNOME, another newm) keeps its own.
 */
class NotificationTakeOverTest {
    private val ours = "/run/user/1000/wayland-0"
    private val theirs = "/run/user/1000/wayland-1"

    private fun decide(
        mode: String = "stale",
        backend: Backend? = Backend.SCREEN,
        startedBefore: Boolean = true,
        otherDisplay: String? = theirs,
        otherDisplayLive: Boolean = false,
    ) = takeOverDecision(mode, backend, alive = true, sameUser = true, startedBefore = startedBefore, otherDisplay = otherDisplay, ourDisplay = ours, otherDisplayLive = otherDisplayLive)

    @Test
    fun `headless or nested newm never closes another daemon, whatever takeOver says`() {
        for (backend in listOf(Backend.HEADLESS, Backend.NESTED, null)) {
            for (mode in listOf("stale", "always", "never")) {
                assertFalse(decide(mode = mode, backend = backend), "$mode on $backend")
            }
        }
    }

    @Test
    fun `a daemon whose display is gone is closed, a live session's is not`() {
        assertTrue(decide(otherDisplay = theirs, otherDisplayLive = false))
        assertFalse(decide(otherDisplay = theirs, otherDisplayLive = true, startedBefore = true), "another console's session, started earlier")
        assertTrue(decide(otherDisplay = ours, startedBefore = true), "left on a socket name newm took again")
        assertFalse(decide(otherDisplay = ours, startedBefore = false), "this session's own")
        assertFalse(decide(otherDisplay = null), "no display known")
        assertTrue(decide(mode = "always", otherDisplay = null, otherDisplayLive = true))
        assertFalse(decide(mode = "never"))
    }

    @Test
    fun `another user's daemon or one already gone is left alone`() {
        assertFalse(takeOverDecision("stale", Backend.SCREEN, alive = true, sameUser = false, startedBefore = true, otherDisplay = theirs, ourDisplay = ours, otherDisplayLive = false))
        assertFalse(takeOverDecision("always", Backend.SCREEN, alive = false, sameUser = true, startedBefore = true, otherDisplay = null, ourDisplay = null, otherDisplayLive = false))
    }

    @Test
    fun `display sockets are found where Wayland puts them and listening ones are told apart`() {
        assertEquals(theirs, displaySocket("wayland-1", "/run/user/1000/"))
        assertEquals("/tmp/w", displaySocket("/tmp/w", null))
        assertNull(displaySocket("wayland-1", null))
        assertNull(displaySocket("", "/run/user/1000"))
        val table = """
            Num       RefCount Protocol Flags    Type St Inode Path
            0000000000000000: 00000002 00000000 00010000 0001 01 4242 /run/user/1000/wayland-0
            0000000000000000: 00000003 00000000 00000000 0001 03 4243 /run/user/1000/wayland-1
            0000000000000000: 00000002 00000000 00010000 0001 01 4244 @/tmp/.X11-unix/X0
        """.trimIndent()
        assertTrue(listening(table, ours))
        assertFalse(listening(table, theirs), "a connected client socket, nobody listening")
        assertFalse(listening(table, "/run/user/1000/wayland-9"))
        assertFalse(listening(null, ours))
    }
}
