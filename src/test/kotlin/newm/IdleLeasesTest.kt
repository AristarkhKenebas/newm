package newm

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IdleLeasesTest {
    @Test
    fun `each caller holds its own lease, and one never renewed runs out`() {
        val leases = IdleLeases(lasting = 30_000)
        leases.take("talk", 0)
        leases.take("film", 5_000)
        leases.give("talk")
        assertTrue(leases.held(10_000), "the film's lease still holds after the talk ended")
        assertFalse(leases.held(35_000), "a caller killed without saying so lets go in the end")
        leases.take("film", 40_000)
        leases.take("film", 60_000)
        assertTrue(leases.held(85_000))
        assertFalse(leases.held(90_000))
    }
}
