package uz.angrykitten.pulchi.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class CurrentCycleTest {

    private fun day(y: Int, m: Int, d: Int) = Calendar.getInstance().apply { set(y, m - 1, d, 12, 0, 0) }

    @Test
    fun `start day 1 is always the calendar month`() {
        assertEquals(2026 to 12, currentCycleYearMonth(1, day(2026, 12, 5)))
    }

    @Test
    fun `before the start day belongs to the previous cycle`() {
        assertEquals(2026 to 11, currentCycleYearMonth(25, day(2026, 12, 5)))
        assertEquals(2025 to 12, currentCycleYearMonth(25, day(2026, 1, 3)))
    }

    @Test
    fun `on or after the start day is this month's cycle`() {
        assertEquals(2026 to 12, currentCycleYearMonth(25, day(2026, 12, 25)))
        assertEquals(2026 to 12, currentCycleYearMonth(25, day(2026, 12, 31)))
    }

    @Test
    fun `start day beyond month length is clamped`() {
        // 31st in February clamps to the 28th: 28 Feb 2026 starts February's cycle.
        assertEquals(2026 to 2, currentCycleYearMonth(31, day(2026, 2, 28)))
        assertEquals(2026 to 1, currentCycleYearMonth(31, day(2026, 2, 27)))
    }
}
