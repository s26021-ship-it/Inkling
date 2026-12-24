package com.project.inkling.data

import com.project.inkling.domain.CurrentTime
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class DeviceCurrentTime : CurrentTime {
    // DB에 밀리초로 저장하므로 그보다 작은 단위는 처음부터 버린다.
    override fun now(): Instant = Instant.now().truncatedTo(ChronoUnit.MILLIS)

    override fun zone(): ZoneId = ZoneId.systemDefault()
}
