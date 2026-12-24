package com.project.inkling.ui.format

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DateFormatTest {
    private val date = LocalDate.of(2026, 11, 2)

    @Test
    fun datesFollowFigmaText() {
        assertEquals("2026년 11월 2일", dateText(date))
        assertEquals("2026.11.02", fullDateText(date))
        assertEquals("2026년 11월", yearMonthText(date))
        assertEquals("2026년 1월", yearMonthText(LocalDate.of(2026, 1, 31)))
    }

    @Test
    fun instantUsesGivenZone() {
        val instant = Instant.parse("2026-11-11T15:00:00Z")

        assertEquals(LocalDate.of(2026, 11, 12), instant.toLocalDate(ZoneId.of("Asia/Seoul")))
        assertEquals(LocalDate.of(2026, 11, 11), instant.toLocalDate(ZoneId.of("UTC")))
    }
}
