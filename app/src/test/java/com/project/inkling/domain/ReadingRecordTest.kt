package com.project.inkling.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingRecordTest {
    private val start = LocalDate.of(2026, 11, 2)
    private val end = LocalDate.of(2026, 11, 20)

    @Test
    fun readingDays_countsBothEnds() {
        assertEquals(19, readingDays(start, end))
        assertEquals(1, readingDays(start, start))
    }

    @Test
    fun readingDays_isNullWithoutValidPeriod() {
        assertNull(readingDays(null, end))
        assertNull(readingDays(start, null))
        assertNull(readingDays(end, start))
    }

    @Test
    fun period_isInvalidOnlyWhenEndIsBeforeStart() {
        assertTrue(isValidReadingPeriod(start, start))
        assertTrue(isValidReadingPeriod(start, null))
        assertTrue(isValidReadingPeriod(null, end))
        assertFalse(isValidReadingPeriod(end, start))
    }

    @Test
    fun changedToFinished_fillsOnlyEmptyEndDate() {
        val reading = ReadingRecord(ReadingStatus.READING, start, endDate = null)

        assertEquals(
            ReadingRecord(ReadingStatus.FINISHED, start, end),
            reading.changedTo(ReadingStatus.FINISHED, today = end),
        )
        assertEquals(
            end,
            reading.copy(endDate = end)
                .changedTo(ReadingStatus.FINISHED, today = end.plusDays(5))
                .endDate,
        )
    }

    @Test
    fun changedToFinished_keepsEndDateEmptyWhenStartIsInTheFuture() {
        val futureReading = ReadingRecord(ReadingStatus.READING, end, endDate = null)

        assertNull(futureReading.changedTo(ReadingStatus.FINISHED, today = start).endDate)
    }

    @Test
    fun changedTo_keepsDatesForOtherStatusAndFilledRecord() {
        val finished = ReadingRecord(ReadingStatus.FINISHED, start, end)

        assertEquals(
            finished.copy(status = ReadingStatus.STOPPED),
            finished.changedTo(ReadingStatus.STOPPED, today = end),
        )
        assertEquals(finished, finished.changedTo(ReadingStatus.FINISHED, today = end.plusDays(5)))
        val reading = ReadingRecord(ReadingStatus.READING, start, endDate = null)
        assertEquals(reading, reading.changedTo(ReadingStatus.READING, today = end))
    }

    @Test
    fun finishedAgain_fillsEmptyEndDateUnlessStartIsInTheFuture() {
        val finishedWithoutEnd = ReadingRecord(ReadingStatus.FINISHED, start, endDate = null)

        assertEquals(
            finishedWithoutEnd.copy(endDate = end),
            finishedWithoutEnd.changedTo(ReadingStatus.FINISHED, today = end),
        )
        val futureFinished = finishedWithoutEnd.copy(startDate = end)
        assertEquals(futureFinished, futureFinished.changedTo(ReadingStatus.FINISHED, today = start))
    }
}
