package com.project.inkling.data.repository

import com.project.inkling.domain.NewQuote
import com.project.inkling.domain.Quote
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

// 메모리와 DB 저장소가 같은 규칙으로 문장을 고치도록 함께 쓴다.

// 토스트가 사라지는 순간에 누른 되돌리기도 받아 주는 여유다.
internal val PURGE_MARGIN: Duration = 2.seconds

internal fun NewQuote.toQuote(bookId: String, savedAt: Instant): Quote {
    return Quote(
        id = id,
        bookId = bookId,
        text = text,
        page = page,
        createdAt = savedAt,
        updatedAt = savedAt,
    ).withThought(thought, savedAt)
}

internal fun Quote.withThought(newThought: String?, changedAt: Instant): Quote {
    val savedThought = newThought.blankToNull()
    if (savedThought == thought) return this
    return copy(
        thought = savedThought,
        thoughtAt = changedAt.takeIf { savedThought != null },
    )
}

// 그달의 시작부터 다음 달 시작 전까지다(UTC 밀리초). 서머타임이 바뀌는 달도 기기 시간대의 자정에서 나뉜다.
internal fun YearMonth.toMillisRange(zone: ZoneId): OpenEndRange<Long> {
    return atDay(1).startMillis(zone)..<plusMonths(1).atDay(1).startMillis(zone)
}

internal fun LocalDate.startMillis(zone: ZoneId): Long {
    return atStartOfDay(zone).toInstant().toEpochMilli()
}
