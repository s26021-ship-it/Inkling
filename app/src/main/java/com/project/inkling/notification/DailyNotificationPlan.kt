package com.project.inkling.notification

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** 예약한 알림. 시간대가 바뀌어도 그곳의 [time]에 울리도록 순간이 아니라 날짜와 시각으로 둔다. */
internal data class ScheduledNotification(
    val date: LocalDate,
    val time: LocalTime,
) {
    fun instantAt(zone: ZoneId): Instant = date.atTime(time).atZone(zone).toInstant()
}

/** 다시 켜져도 이어 가려고 남기는 것. */
internal data class NotificationRecord(
    val scheduled: ScheduledNotification? = null,
    val sentDate: LocalDate? = null,
)

/** @param due 지금 보내야 하는 알림. 없으면 null이다. */
internal data class NotificationPlan(
    val today: LocalDate,
    val due: ScheduledNotification?,
    val next: ScheduledNotification,
)

// 지금 보낼 알림과 다음에 예약할 알림을 정한다.
internal fun planDailyNotification(
    time: LocalTime,
    record: NotificationRecord,
    now: Instant,
    zone: ZoneId,
): NotificationPlan {
    val today = now.atZone(zone).toLocalDate()
    // 서쪽으로 이동하면 보낸 날짜가 내일일 수 있다. 그보다 뒤면 기기 시계가 틀렸던 것이라 믿지 않는다.
    val sentDate = record.sentDate?.takeIf { it <= today.plusDays(1) }
    val due = record.scheduled?.takeIf { scheduled ->
        // 시각이 다르면 사용자가 방금 바꾼 것이라 다음 날부터 보낸다.
        scheduled.time == time &&
            isStillWorthSending(scheduled, now, zone) &&
            (sentDate == null || scheduled.date > sentDate)
    }
    val firstDate = maxOf(today, sentDate?.plusDays(1) ?: today)
    val next = generateSequence(firstDate) { it.plusDays(1) }
        .map { date -> ScheduledNotification(date, time) }
        .first { it.instantAt(zone) > now }
    return NotificationPlan(today, due, next)
}

// 정확한 알람이 아니라 밤늦은 알림은 자정을 넘겨 울릴 수 있어, 날이 바뀌어도 잠시는 보낸다.
// 예약한 날에는 기기를 늦게 켜도 보낸다.
private fun isStillWorthSending(
    scheduled: ScheduledNotification,
    now: Instant,
    zone: ZoneId,
): Boolean {
    val scheduledAt = scheduled.instantAt(zone)
    val isSameDay = scheduled.date == now.atZone(zone).toLocalDate()
    return scheduledAt <= now && (isSameDay || now <= scheduledAt + LATE_LIMIT)
}

private val LATE_LIMIT: Duration = Duration.ofHours(2)
