package com.project.inkling.notification

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoField
import kotlinx.coroutines.flow.first

/** 예약한 알림과 마지막으로 보낸 날짜를 남긴다. */
internal class DailyNotificationLog(private val dataStore: DataStore<Preferences>) {
    // 읽지 못하면 null이다. 빈 기록으로 보면 보낸 날짜를 지우고 덮어쓰게 된다.
    suspend fun read(): NotificationRecord? {
        val preferences = try {
            dataStore.data.first()
        } catch (_: IOException) {
            return null
        }
        val scheduledDate = preferences[ScheduledDate]?.toDateOrNull()
        val scheduledTime = preferences[ScheduledMinute]?.toTimeOrNull()
        return NotificationRecord(
            scheduled = if (scheduledDate == null || scheduledTime == null) {
                null
            } else {
                ScheduledNotification(scheduledDate, scheduledTime)
            },
            sentDate = preferences[SentDate]?.toDateOrNull(),
        )
    }

    // 보낸 날짜와 다음 예약이 어긋나지 않도록 한 번에 쓴다. 쓰지 못하면 false다.
    suspend fun write(record: NotificationRecord): Boolean =
        try {
            dataStore.edit { preferences ->
                preferences.putOrRemove(ScheduledDate, record.scheduled?.date?.toEpochDay())
                preferences.putOrRemove(
                    ScheduledMinute,
                    record.scheduled?.time?.get(ChronoField.MINUTE_OF_DAY),
                )
                preferences.putOrRemove(SentDate, record.sentDate?.toEpochDay())
            }
            true
        } catch (_: IOException) {
            false
        }

    // 잘못된 값에서 예외가 나면 매번 예약하기 전에 멈추므로 없는 값으로 읽는다.
    private fun Long.toDateOrNull(): LocalDate? =
        takeIf(ChronoField.EPOCH_DAY.range()::isValidValue)?.let(LocalDate::ofEpochDay)

    private fun Int.toTimeOrNull(): LocalTime? =
        takeIf { ChronoField.MINUTE_OF_DAY.range().isValidValue(it.toLong()) }
            ?.let { LocalTime.of(it / 60, it % 60) }

    private fun <T : Any> MutablePreferences.putOrRemove(
        key: Preferences.Key<T>,
        stored: T?,
    ) {
        if (stored == null) remove(key) else set(key, stored)
    }

    private companion object {
        val ScheduledDate = longPreferencesKey("scheduled_date")
        val ScheduledMinute = intPreferencesKey("scheduled_minute")
        val SentDate = longPreferencesKey("sent_date")
    }
}
