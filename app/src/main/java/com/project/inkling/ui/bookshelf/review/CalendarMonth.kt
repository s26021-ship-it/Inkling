package com.project.inkling.ui.bookshelf.review

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** 고를 날짜가 시작일인지 끝난 날인지. */
enum class DateTarget { START, END }

private const val DAYS_IN_WEEK = 7
private const val WEEKS_IN_MONTH = 6

/** 일요일부터 시작하는 6주 달력. 그 달이 아닌 칸은 null이다. 주 수를 고정해 달을 넘겨도 높이가 같다. */
internal fun calendarCells(month: YearMonth): List<LocalDate?> {
    val firstDay = month.atDay(1)
    val leading = (firstDay.dayOfWeek.value - DayOfWeek.SUNDAY.value + DAYS_IN_WEEK) % DAYS_IN_WEEK
    return List(WEEKS_IN_MONTH * DAYS_IN_WEEK) { index ->
        val day = index - leading + 1
        if (day in 1..month.lengthOfMonth()) month.atDay(day) else null
    }
}

/** 끝난 날이 시작일보다 빨라지는 날짜는 고를 수 없다. */
internal fun isSelectableDate(
    date: LocalDate,
    target: DateTarget,
    startDate: LocalDate?,
    endDate: LocalDate?,
): Boolean = when (target) {
    DateTarget.START -> endDate == null || !date.isAfter(endDate)
    DateTarget.END -> startDate == null || !date.isBefore(startDate)
}
