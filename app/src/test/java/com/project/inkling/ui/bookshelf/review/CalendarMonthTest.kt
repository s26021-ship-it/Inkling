package com.project.inkling.ui.bookshelf.review

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarMonthTest {
    @Test
    fun cells_startOnSundayAndKeepSixWeeks() {
        // 2026년 11월 1일은 일요일, 12월 1일은 화요일이다.
        val november = calendarCells(YearMonth.of(2026, 11))
        val december = calendarCells(YearMonth.of(2026, 12))

        assertEquals(42, november.size)
        assertEquals(LocalDate.of(2026, 11, 1), november.first())
        assertNull(december[1])
        assertEquals(LocalDate.of(2026, 12, 1), december[2])
        assertEquals(31, december.filterNotNull().size)
    }

    @Test
    fun leapFebruary_has29Days() {
        assertEquals(29, calendarCells(YearMonth.of(2028, 2)).filterNotNull().size)
    }

    @Test
    fun endBeforeStart_cannotBeSelected() {
        val start = LocalDate.of(2026, 11, 2)

        assertFalse(isSelectableDate(start.minusDays(1), DateTarget.END, start, null))
        assertTrue(isSelectableDate(start, DateTarget.END, start, null))
        assertFalse(isSelectableDate(start.plusDays(1), DateTarget.START, null, start))
        assertTrue(isSelectableDate(start, DateTarget.START, null, start))
    }
}
