package com.project.inkling.notification

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyNotificationPlanTest {
    @Test
    fun next_isTodayBeforeTheTime_andTomorrowAtOrAfterIt() {
        assertEquals(TODAY, plan(now = seoul(7, 59)).next.date)
        assertEquals(TODAY.plusDays(1), plan(now = seoul(8, 0)).next.date)
        assertEquals(TODAY.plusDays(1), plan(now = seoul(8, 1)).next.date)
    }

    @Test
    fun due_startsExactlyAtTheScheduledInstant() {
        val record = NotificationRecord(scheduled = ScheduledNotification(TODAY, EIGHT))

        assertNull(plan(record, seoul(7, 59)).due)
        assertEquals(record.scheduled, plan(record, seoul(8, 0)).due)
        assertEquals(record.scheduled, plan(record, seoul(23, 59)).due)
    }

    @Test
    fun due_afterMidnight_lastsForTwoHoursInclusive() {
        val time = LocalTime.of(23, 55)
        val scheduled = ScheduledNotification(TODAY.minusDays(1), time)
        val record = NotificationRecord(scheduled = scheduled)

        assertEquals(scheduled, plan(record, seoul(1, 55), time = time).due)
        assertNull(plan(record, seoul(1, 56), time = time).due)
    }

    @Test
    fun due_onTheSameDay_lastsLongerThanTwoHours() {
        val record = NotificationRecord(scheduled = ScheduledNotification(TODAY, EIGHT))

        assertEquals(record.scheduled, plan(record, seoul(18, 0)).due)
    }

    @Test
    fun missingLocalTime_movesForwardOnThatDayOnly() {
        // 뉴욕은 2026-03-08 02:00에서 03:00으로 건너뛴다.
        val time = LocalTime.of(2, 30)
        val next = plan(time = time, now = newYork(8, 1, 0), zone = NEW_YORK).next

        assertEquals(newYork(8, 3, 30), next.instantAt(NEW_YORK))
        assertEquals(
            newYork(9, 2, 30),
            plan(time = time, now = newYork(8, 3, 30), zone = NEW_YORK)
                .next.instantAt(NEW_YORK),
        )
    }

    @Test
    fun repeatedLocalTime_isUsedOnlyOnce() {
        // 뉴욕은 2026-11-01 01:30이 두 번 온다.
        val time = LocalTime.of(1, 30)
        val firstOccurrence = Instant.parse("2026-11-01T05:30:00Z")
        val secondOccurrence = Instant.parse("2026-11-01T06:30:00Z")
        val before = Instant.parse("2026-11-01T04:00:00Z")

        val first = plan(time = time, now = before, zone = NEW_YORK).next
        assertEquals(firstOccurrence, first.instantAt(NEW_YORK))

        val sent = NotificationRecord(scheduled = first, sentDate = first.date)
        val later = plan(sent, secondOccurrence, NEW_YORK, time)
        assertNull(later.due)
        assertEquals(LocalDate.of(2026, 11, 2), later.next.date)
    }

    @Test
    fun movingWest_doesNotSendTheSameDateAgain() {
        val record = NotificationRecord(
            scheduled = ScheduledNotification(TODAY.plusDays(1), EIGHT),
            sentDate = TODAY,
        )

        // 서울 12월 23일 9시는 로스앤젤레스의 12월 22일 16시다.
        val plan = plan(record, seoul(9, 0), LOS_ANGELES)

        assertNull(plan.due)
        assertEquals(TODAY.plusDays(1), plan.next.date)
    }

    @Test
    fun movingEast_skipsThePassedDateAndUsesTheNewLocalDate() {
        val record = NotificationRecord(
            scheduled = ScheduledNotification(TODAY.minusDays(1), EIGHT),
            sentDate = TODAY.minusDays(2),
        )

        assertNull(plan(record, seoul(1, 0)).due)
        assertEquals(ScheduledNotification(TODAY, EIGHT), plan(record, seoul(1, 0)).next)
    }

    @Test
    fun recordsFromAClockSetToTheFuture_areIgnored() {
        val future = LocalDate.of(2030, 1, 1)
        val record = NotificationRecord(ScheduledNotification(future, EIGHT), sentDate = future)

        val plan = plan(record, seoul(7, 0))

        assertNull(plan.due)
        assertEquals(TODAY, plan.next.date)
    }

    private fun plan(
        record: NotificationRecord = NotificationRecord(),
        now: Instant,
        zone: ZoneId = SEOUL,
        time: LocalTime = EIGHT,
    ) = planDailyNotification(time, record, now, zone)

    private fun seoul(hour: Int, minute: Int): Instant =
        TODAY.atTime(hour, minute).atZone(SEOUL).toInstant()

    private fun newYork(day: Int, hour: Int, minute: Int): Instant =
        ZonedDateTime.of(2026, 3, day, hour, minute, 0, 0, NEW_YORK).toInstant()

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 12, 23)
        val EIGHT: LocalTime = LocalTime.of(8, 0)
        val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")
        val NEW_YORK: ZoneId = ZoneId.of("America/New_York")
        val LOS_ANGELES: ZoneId = ZoneId.of("America/Los_Angeles")
    }
}
