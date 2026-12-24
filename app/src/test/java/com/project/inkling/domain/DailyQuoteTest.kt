package com.project.inkling.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyQuoteTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val older = quote("b-older", "2026-12-01T00:00:00Z")
    private val newer = quote("a-newer", "2026-12-02T00:00:00Z")
    private val todayQuote = quote("today", "2026-12-23T01:00:00Z")

    @Test
    fun neverShownQuote_comesBeforeShownOnes() {
        assertEquals(newer, pick(listOf(older, newer), DailyPick(today.minusDays(1), older.id)))
    }

    @Test
    fun allShown_picksTheOneShownLongestAgo() {
        // older는 처음 보여 준 날이 가장 이르지만 마지막으로 보여 준 날은 어제다.
        val picks = arrayOf(
            DailyPick(today.minusDays(9), older.id),
            DailyPick(today.minusDays(5), newer.id),
            DailyPick(today.minusDays(1), older.id),
        )

        assertEquals(newer, pick(listOf(older, newer), *picks))
    }

    @Test
    fun ties_areBrokenByCreatedAtThenId() {
        val sameTime = newer.copy(id = "0-first")

        assertEquals(older, pick(listOf(newer, older)))
        assertEquals(sameTime, pick(listOf(newer, sameTime)))
    }

    @Test
    fun todayQuote_isUsedOnlyWithoutEarlierQuotes() {
        assertEquals(
            older,
            pick(listOf(todayQuote, older), DailyPick(today.minusDays(1), older.id)),
        )
        assertEquals(todayQuote, pick(listOf(todayQuote)))
        assertNull(pick(emptyList()))
    }

    @Test
    fun beforeToday_followsTheZone() {
        // UTC로는 22일이지만 서울에서는 이미 23일에 저장한 문장이다.
        val lateNight = quote("late", "2026-12-22T16:00:00Z")
        val shownYesterday = DailyPick(today.minusDays(1), older.id)
        val quotes = listOf(older, lateNight)

        assertEquals(lateNight, pickDailyQuote(quotes, listOf(shownYesterday), today, ZoneOffset.UTC))
        assertEquals(
            older,
            pickDailyQuote(quotes, listOf(shownYesterday), today, ZoneId.of("Asia/Seoul")),
        )
    }

    @Test
    fun nextQuote_goesAroundInCreatedOrder() {
        val quotes = listOf(todayQuote, newer, older)

        assertEquals(newer, nextQuoteAfter(older, quotes))
        assertEquals(todayQuote, nextQuoteAfter(newer, quotes))
        assertEquals(older, nextQuoteAfter(todayQuote, quotes))
        assertNull(nextQuoteAfter(older, listOf(older)))
    }

    private fun pick(quotes: List<Quote>, vararg pastPicks: DailyPick): Quote? {
        return pickDailyQuote(quotes, pastPicks.toList(), today, ZoneOffset.UTC)
    }

    private fun quote(id: String, createdAt: String) = Quote(
        id = id,
        bookId = "book",
        text = id,
        createdAt = Instant.parse(createdAt),
        updatedAt = Instant.parse(createdAt),
    )
}
