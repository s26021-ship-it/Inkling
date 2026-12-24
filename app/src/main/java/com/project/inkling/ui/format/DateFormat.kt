package com.project.inkling.ui.format

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 저장한 시각을 [zone]의 날짜로 바꾼다. */
fun Instant.toLocalDate(zone: ZoneId): LocalDate = atZone(zone).toLocalDate()

/** "2026년 11월 12일" */
fun dateText(date: LocalDate): String = DateTextFormatter.format(date)

/** "2026.11.02" */
fun fullDateText(date: LocalDate): String = FullDateFormatter.format(date)

/** "2026년 12월" */
fun yearMonthText(date: LocalDate): String = YearMonthFormatter.format(date)

// 앱 문구가 한국어뿐이라 날짜도 기기 언어를 따르지 않는다.
internal fun koreanDateFormatter(pattern: String): DateTimeFormatter =
    DateTimeFormatter.ofPattern(pattern, Locale.KOREAN)

private val DateTextFormatter = koreanDateFormatter("yyyy년 M월 d일")
private val FullDateFormatter = koreanDateFormatter("yyyy.MM.dd")
private val YearMonthFormatter = koreanDateFormatter("yyyy년 M월")
