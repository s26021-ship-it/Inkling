package com.project.inkling.ui.settings

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationTimeTest {
    @Test
    fun hour12_showsMidnightAndNoonAsTwelve() {
        assertEquals(12, time(0, 0).hour12)
        assertEquals(12, time(12, 0).hour12)
        assertEquals(11, time(23, 0).hour12)
        assertEquals(1, time(13, 0).hour12)
    }

    @Test
    fun meridiem_splitsAtNoon() {
        assertEquals(false, time(0, 0).isAfternoon)
        assertEquals(false, time(11, 59).isAfternoon)
        assertEquals(true, time(12, 0).isAfternoon)
    }

    @Test
    fun stepHour_wrapsInsideTheSameMeridiem() {
        assertEquals(time(0, 5), time(11, 5).stepHour(1))
        assertEquals(time(1, 0), time(0, 0).stepHour(1))
        assertEquals(time(11, 0), time(0, 0).stepHour(-1))
        assertEquals(time(12, 0), time(23, 0).stepHour(1))
        assertEquals(time(23, 0), time(12, 0).stepHour(-1))
    }

    @Test
    fun stepMinute_wrapsWithoutChangingHour() {
        assertEquals(time(8, 0), time(8, 55).stepMinute(1))
        assertEquals(time(8, 55), time(8, 0).stepMinute(-1))
    }

    @Test
    fun stepMinute_snapsToNextMultipleOfFiveInThatDirection() {
        assertEquals(time(8, 10), time(8, 7).stepMinute(1))
        assertEquals(time(8, 5), time(8, 7).stepMinute(-1))
        assertEquals(time(8, 0), time(8, 58).stepMinute(1))
        assertEquals(time(8, 0), time(8, 3).stepMinute(-1))
    }

    @Test
    fun withAfternoon_keepsClockPosition() {
        assertEquals(time(12, 30), time(0, 30).withAfternoon(true))
        assertEquals(time(0, 30), time(12, 30).withAfternoon(false))
        assertEquals(time(8, 30), time(8, 30).withAfternoon(false))
    }

    @Test
    fun clockText_padsMinute() {
        assertEquals("8:00", time(8, 0).clockText())
        assertEquals("12:00", time(0, 0).clockText())
        assertEquals("12:05", time(12, 5).clockText())
    }

    private fun time(hour: Int, minute: Int) = LocalTime.of(hour, minute)
}
