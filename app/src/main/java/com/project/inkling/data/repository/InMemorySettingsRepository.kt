package com.project.inkling.data.repository

import com.project.inkling.domain.AppSettings
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow

class InMemorySettingsRepository(
    private val recordStore: InMemoryRecordStore,
) : SettingsRepository {
    override fun observeSettings(): Flow<AppSettings> = recordStore.observe(RecordState::settings)

    override suspend fun markStartScreenSeen() {
        updateSettings { settings -> settings.copy(isStartScreenSeen = true) }
    }

    override suspend fun markNotificationGuideSeen() {
        updateSettings { settings -> settings.copy(isNotificationGuideSeen = true) }
    }

    override suspend fun setNotificationEnabled(isEnabled: Boolean) {
        updateSettings { settings -> settings.copy(isNotificationEnabled = isEnabled) }
    }

    override suspend fun setNotificationTime(time: LocalTime) {
        updateSettings { settings -> settings.copy(notificationTime = time) }
    }

    override suspend fun setLastSelectedBook(bookId: String): UpdateResult {
        return recordStore.update { recordState ->
            if (bookId !in recordState.books) {
                recordState returning UpdateResult.NotFound
            } else {
                recordState.copy(
                    settings = recordState.settings.copy(lastSelectedBookId = bookId),
                ) returning UpdateResult.Updated
            }
        }
    }

    private fun updateSettings(change: (AppSettings) -> AppSettings) {
        recordStore.update { recordState ->
            recordState.copy(settings = change(recordState.settings)) returning Unit
        }
    }
}
