package com.project.inkling.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.domain.AppSettings
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine

/**
 * 시작 화면과 알림 안내를 봤는지만 [dataStore]에 남기고, 나머지 설정은 [memory]에 맡긴다.
 * 파일을 읽거나 쓰지 못해도 이번 실행에서는 [memory]의 값으로 이어 간다.
 */
class DataStoreSettingsRepository(
    private val memory: InMemorySettingsRepository,
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository by memory {
    private val stored: Flow<Preferences> = dataStore.data.catch { exception ->
        if (exception is IOException) emit(emptyPreferences()) else throw exception
    }

    override fun observeSettings(): Flow<AppSettings> =
        combine(memory.observeSettings(), stored) { settings, preferences ->
            settings.copy(
                isStartScreenSeen =
                    settings.isStartScreenSeen || preferences[StartScreenSeen] == true,
                isNotificationGuideSeen =
                    settings.isNotificationGuideSeen || preferences[NotificationGuideSeen] == true,
            )
        }

    override suspend fun markStartScreenSeen() {
        memory.markStartScreenSeen()
        store(StartScreenSeen)
    }

    override suspend fun markNotificationGuideSeen() {
        memory.markNotificationGuideSeen()
        store(NotificationGuideSeen)
    }

    private suspend fun store(key: Preferences.Key<Boolean>) {
        try {
            dataStore.edit { preferences -> preferences[key] = true }
        } catch (_: IOException) {
            // 다음 실행에서 한 번 더 보일 뿐이라 알리지 않는다.
        }
    }

    private companion object {
        val StartScreenSeen = booleanPreferencesKey("start_screen_seen")
        val NotificationGuideSeen = booleanPreferencesKey("notification_guide_seen")
    }
}
