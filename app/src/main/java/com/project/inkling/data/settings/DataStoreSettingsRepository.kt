package com.project.inkling.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.domain.AppSettings
import com.project.inkling.domain.QuoteFont
import java.io.IOException
import java.time.LocalTime
import java.time.temporal.ChronoField
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * 시작 화면과 알림 안내를 봤는지, 알림 권한 설명이 가능했던 적, 알림 켬과 시간, 문장 글꼴을 [dataStore]에 남기고, 마지막에
 * 고른 책은 [memory]에 맡긴다. 파일에 쓰지 못해도 이번 실행에서는 바꾼 값으로 이어 간다.
 */
class DataStoreSettingsRepository(
    private val memory: InMemorySettingsRepository,
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository by memory {
    // 파일을 읽지 못하면 알림도 꺼짐으로 읽혀, 이번 실행에서는 예약한 알림이 취소된다.
    private val stored: Flow<Preferences> = dataStore.data.catch { exception ->
        if (exception is IOException) emit(emptyPreferences()) else throw exception
    }

    // 끈 것도 남겨야 하므로 "봄"처럼 파일의 값과 합치지 않고 덮어쓴다.
    private val changedSettings = MutableStateFlow(ChangedSettings())

    override fun observeSettings(): Flow<AppSettings> =
        combine(
            memory.observeSettings(),
            stored,
            changedSettings,
        ) { settings, preferences, changed ->
            settings.copy(
                isStartScreenSeen =
                    settings.isStartScreenSeen || preferences[StartScreenSeen] == true,
                isNotificationGuideSeen =
                    settings.isNotificationGuideSeen || preferences[NotificationGuideSeen] == true,
                isNotificationRationaleSeen = settings.isNotificationRationaleSeen ||
                    preferences[NotificationRationaleSeen] == true,
                isNotificationEnabled = changed.isEnabled
                    ?: preferences[NotificationEnabled]
                    ?: settings.isNotificationEnabled,
                notificationTime = (changed.minuteOfDay ?: preferences[NotificationMinute])
                    ?.toTimeOrNull()
                    ?: settings.notificationTime,
                quoteFont = changed.quoteFont
                    ?: preferences[QuoteFontId]?.let(QuoteFont::fromId)
                    ?: settings.quoteFont,
            )
        }

    override suspend fun markStartScreenSeen() {
        memory.markStartScreenSeen()
        store { preferences -> preferences[StartScreenSeen] = true }
    }

    override suspend fun markNotificationGuideSeen() {
        memory.markNotificationGuideSeen()
        store { preferences -> preferences[NotificationGuideSeen] = true }
    }

    override suspend fun markNotificationRationaleSeen() {
        memory.markNotificationRationaleSeen()
        store { preferences -> preferences[NotificationRationaleSeen] = true }
    }

    override suspend fun setNotificationEnabled(isEnabled: Boolean) {
        changedSettings.update { it.copy(isEnabled = isEnabled) }
        store { preferences -> preferences[NotificationEnabled] = isEnabled }
    }

    override suspend fun setNotificationTime(time: LocalTime) {
        val minuteOfDay = time.get(ChronoField.MINUTE_OF_DAY)
        changedSettings.update { it.copy(minuteOfDay = minuteOfDay) }
        store { preferences -> preferences[NotificationMinute] = minuteOfDay }
    }

    override suspend fun setQuoteFont(quoteFont: QuoteFont) {
        changedSettings.update { it.copy(quoteFont = quoteFont) }
        store { preferences -> preferences[QuoteFontId] = quoteFont.id }
    }

    private suspend fun store(change: (MutablePreferences) -> Unit) {
        try {
            // 누르고 바로 화면을 떠나면 viewModelScope가 취소되어 저장이 사라질 수 있다.
            withContext(NonCancellable) {
                dataStore.edit { preferences -> change(preferences) }
            }
        } catch (_: IOException) {
            // 다음 실행에서 예전 값으로 보일 뿐이라 알리지 않는다.
        }
    }

    private fun Int.toTimeOrNull(): LocalTime? =
        takeIf { it in 0 until MINUTES_PER_DAY }?.let { LocalTime.of(it / 60, it % 60) }

    /** 이번 실행에서 바꾼 설정. null은 바꾸지 않은 것이다. */
    private data class ChangedSettings(
        val isEnabled: Boolean? = null,
        val minuteOfDay: Int? = null,
        val quoteFont: QuoteFont? = null,
    )

    private companion object {
        const val MINUTES_PER_DAY = 24 * 60
        val StartScreenSeen = booleanPreferencesKey("start_screen_seen")
        val NotificationGuideSeen = booleanPreferencesKey("notification_guide_seen")
        val NotificationEnabled = booleanPreferencesKey("notification_enabled")
        val NotificationRationaleSeen = booleanPreferencesKey("notification_rationale_seen")
        val NotificationMinute = intPreferencesKey("notification_minute")
        val QuoteFontId = stringPreferencesKey("quote_font")
    }
}
