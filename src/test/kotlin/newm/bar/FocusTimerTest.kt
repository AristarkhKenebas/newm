package newm.bar

import kotlin.test.Test
import kotlin.test.assertEquals

/** The focus timer's clock and the graphs' readings, without a screen. */
class FocusTimerTest {
    @Test
    fun `work, a break, the end`() {
        val c = FocusClock()
        assertEquals(FocusClock.Phase.IDLE, c.phase)
        c.start(0, 25)
        assertEquals(FocusClock.Phase.FOCUS, c.phase)
        assertEquals(1500, c.left(0))
        c.next(1_500_000, 5)
        assertEquals(FocusClock.Phase.BREAK, c.phase)
        assertEquals(300, c.left(1_500_000))
        c.next(1_800_000, 5)
        assertEquals(FocusClock.Phase.IDLE, c.phase)
        c.start(0, 1)
        c.next(60_000, 0)
        assertEquals(FocusClock.Phase.IDLE, c.phase, "no break")
    }

    @Test
    fun `it wakes only when its words change`() {
        val c = FocusClock()
        c.start(0, 25)
        assertEquals(60_000, c.nextChange(0))
        assertEquals(30_000, c.nextChange(30_000))
        assertEquals(1000, c.nextChange(1_450_000), "the last minute by the second")
        assertEquals("25m", FocusClock.words(1500))
        assertEquals("2m", FocusClock.words(61))
        assertEquals("60s", FocusClock.words(60))
    }

    @Test
    fun `readings keep the last ones, oldest first`() {
        val r = Readings(3)
        r.add(1f); r.add(2f)
        assertEquals(listOf(1f, 2f), (0 until r.count).map { r[it] })
        r.add(3f); r.add(4f)
        assertEquals(listOf(2f, 3f, 4f), (0 until r.count).map { r[it] })
    }
}
