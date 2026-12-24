package com.project.inkling.ui.settings

import java.time.LocalTime

// 알림 시간은 기기 언어에 따라 숫자와 오전·오후 표기가 바뀌지 않도록 DateTimeFormatter를 쓰지 않는다.
internal val LocalTime.isAfternoon: Boolean
    get() = hour >= HOURS_PER_MERIDIEM

internal val LocalTime.hour12: Int
    get() = (hour % HOURS_PER_MERIDIEM).let { if (it == 0) HOURS_PER_MERIDIEM else it }

internal val LocalTime.minuteText: String
    get() = minute.toString().padStart(2, '0')

internal fun LocalTime.clockText(): String = "$hour12:$minuteText"

/** 오전·오후는 그대로 두고 1~12시 안에서 돈다. */
internal fun LocalTime.stepHour(direction: Int): LocalTime {
    val meridiemStart = hour / HOURS_PER_MERIDIEM * HOURS_PER_MERIDIEM
    return withHour(meridiemStart + (hour + direction).mod(HOURS_PER_MERIDIEM))
}

/** 누른 방향의 다음 5분 배수로 옮긴다. 시는 바꾸지 않는다. */
internal fun LocalTime.stepMinute(direction: Int): LocalTime {
    val stepIndex = if (direction > 0) {
        minute / MINUTE_STEP + 1
    } else {
        (minute + MINUTE_STEP - 1) / MINUTE_STEP - 1
    }
    return withMinute((stepIndex * MINUTE_STEP).mod(MINUTES_PER_HOUR))
}

internal fun LocalTime.withAfternoon(isAfternoon: Boolean): LocalTime {
    val meridiemStart = if (isAfternoon) HOURS_PER_MERIDIEM else 0
    return withHour(meridiemStart + hour % HOURS_PER_MERIDIEM)
}

private const val HOURS_PER_MERIDIEM = 12
private const val MINUTES_PER_HOUR = 60
private const val MINUTE_STEP = 5
