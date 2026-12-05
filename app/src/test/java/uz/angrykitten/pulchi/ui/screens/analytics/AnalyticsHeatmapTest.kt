package uz.angrykitten.pulchi.ui.screens.analytics

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import uz.angrykitten.pulchi.ui.util.getMonthRange
import java.util.Calendar
import java.util.TimeZone

/** Stats heatmap cells follow the real period range, not the calendar month of the selection. */
class AnalyticsHeatmapTest {

    private lateinit var savedZone: TimeZone

    @Before fun saveZone() { savedZone = TimeZone.getDefault() }
    @After fun restoreZone() { TimeZone.setDefault(savedZone) }

    private fun at(y: Int, m: Int, d: Int, h: Int = 0): Long =
        Calendar.getInstance().apply { clear(); set(y, m - 1, d, h, 0, 0) }.timeInMillis

    @Test
    fun `cycle crossing months gets distinct cells for Nov 25 to Dec 24`() {
        val (start, end) = getMonthRange(2026, 11, 25)
        assertEquals(at(2026, 11, 25) to at(2026, 12, 25), start to end)
        val layout = heatmapLayout(start, end)

        assertEquals(30, layout.days.size)
        // 25 Nov 2026 is a Wednesday → two blanks in a Monday-first grid.
        assertEquals(2, layout.leadingBlanks)
        assertEquals(5, layout.rows)
        with(layout.days.first()) { assertEquals(Triple(2026, 11, 25), Triple(year, month, dayOfMonth)); assertTrue(showsMonth) }
        with(layout.days.last()) { assertEquals(Triple(2026, 12, 24), Triple(year, month, dayOfMonth)); assertEquals(29, offset) }
        val dec1 = layout.days.single { it.month == 12 && it.dayOfMonth == 1 }
        assertEquals(6, dec1.offset)
        assertTrue(dec1.showsMonth)
        assertEquals(listOf(0, 6), layout.days.filter { it.showsMonth }.map { it.offset })
        assertEquals((0 until 30).toList(), layout.days.map { it.offset })

        // Nov 1 and Dec 1 no longer collide: Dec 1 is offset 6, and there is no Nov 1 in the range.
        assertEquals(6, heatmapDayOffset(start, at(2026, 12, 1, 15)))
        assertEquals(0, heatmapDayOffset(start, at(2026, 11, 25, 23)))
        assertEquals(29, heatmapDayOffset(start, at(2026, 12, 24, 23)))
    }

    @Test
    fun `calendar month layout is the plain month grid`() {
        val (start, end) = getMonthRange(2026, 2, 1)
        val layout = heatmapLayout(start, end)
        assertEquals(28, layout.days.size)
        // 1 Feb 2026 is a Sunday → six blanks.
        assertEquals(6, layout.leadingBlanks)
        assertEquals((1..28).toList(), layout.days.map { it.dayOfMonth })
        assertEquals((0 until 28).toList(), layout.days.map { it.offset })
        assertFalse(layout.days.any { it.showsMonth })
    }

    @Test
    fun `offsets count local days across a DST change`() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        // US DST starts 8 Mar 2026: the 1 Mar – 31 Mar range has a 23-hour day.
        val start = at(2026, 3, 1)
        val end = at(2026, 4, 1)
        val layout = heatmapLayout(start, end)
        assertEquals(31, layout.days.size)
        assertEquals(30, heatmapDayOffset(start, at(2026, 3, 31, 0)))
        assertEquals(8, heatmapDayOffset(start, at(2026, 3, 9, 0)))
    }

    @Test
    fun `empty range has no cells`() {
        val t = at(2026, 1, 1)
        assertEquals(0, heatmapLayout(t, t).days.size)
        assertEquals(0, heatmapLayout(t, t).rows)
    }
}
