package com.project.inkling.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

interface CurrentTime {
    // 지금 시각을 읽는다.
    fun now(): Instant

    // 앱을 켜 둔 채 시간대가 바뀔 수 있어 값을 보관하지 말고 쓸 때마다 부른다.
    fun zone(): ZoneId

    // 지금 시간대의 오늘 날짜를 읽는다.
    fun today(): LocalDate = now().atZone(zone()).toLocalDate()
}
