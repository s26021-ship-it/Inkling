package com.project.inkling.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class ReadingRecord(
    val status: ReadingStatus,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
)

val Book.readingRecord: ReadingRecord
    get() = ReadingRecord(status, startDate, endDate)

// 한쪽 날짜가 비어 있으면 아직 비교할 수 없으므로 올바른 기간으로 본다.
fun isValidReadingPeriod(startDate: LocalDate?, endDate: LocalDate?): Boolean {
    return startDate == null || endDate == null || !endDate.isBefore(startDate)
}

// 시작일과 끝난 날을 모두 센 읽은 날 수를 구하고, 구할 수 없으면 null을 돌려준다.
fun readingDays(startDate: LocalDate?, endDate: LocalDate?): Int? {
    if (startDate == null || endDate == null || !isValidReadingPeriod(startDate, endDate)) {
        return null
    }
    return ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1
}

// 독서 상태를 바꾸고, 완독으로 바꿀 때 비어 있는 끝난 날을 오늘로 채운다.
fun ReadingRecord.changedTo(newStatus: ReadingStatus, today: LocalDate): ReadingRecord {
    // 이미 완독인 책의 끝난 날은 사용자가 일부러 비웠을 수 있다.
    if (newStatus == status) return this

    val shouldFillEndDate = newStatus == ReadingStatus.FINISHED &&
        endDate == null &&
        isValidReadingPeriod(startDate, today)
    return copy(
        status = newStatus,
        endDate = if (shouldFillEndDate) today else endDate,
    )
}
