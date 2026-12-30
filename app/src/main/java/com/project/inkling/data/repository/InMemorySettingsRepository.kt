package com.project.inkling.data.repository

import com.project.inkling.domain.AppSettings
import com.project.inkling.domain.QuoteFont
import java.time.LocalTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class InMemorySettingsRepository(
    private val recordStore: InMemoryRecordStore,
    private val bookPresence: BookPresence = InMemoryBookPresence(recordStore),
) : SettingsRepository {
    // 고른 책이 없으면 책을 찾지 않는다. 시작 화면이 DB가 열리기를 기다리지 않게 한다.
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeSettings(): Flow<AppSettings> {
        return recordStore.observe(RecordState::settings)
            .flatMapLatest { settings ->
                val bookId = settings.lastSelectedBookId
                if (bookId == null) {
                    flowOf(settings)
                } else {
                    bookPresence.observeHasBook(bookId).map { hasBook ->
                        if (hasBook) settings else settings.copy(lastSelectedBookId = null)
                    }
                }
            }
            .distinctUntilChanged()
    }

    override suspend fun markStartScreenSeen() {
        updateSettings { settings -> settings.copy(isStartScreenSeen = true) }
    }

    override suspend fun markNotificationGuideSeen() {
        updateSettings { settings -> settings.copy(isNotificationGuideSeen = true) }
    }

    override suspend fun markNotificationRationaleSeen() {
        updateSettings { settings -> settings.copy(isNotificationRationaleSeen = true) }
    }

    override suspend fun setNotificationEnabled(isEnabled: Boolean) {
        updateSettings { settings -> settings.copy(isNotificationEnabled = isEnabled) }
    }

    override suspend fun setNotificationTime(time: LocalTime) {
        updateSettings { settings -> settings.copy(notificationTime = time) }
    }

    override suspend fun setLastSelectedBook(bookId: String): UpdateResult {
        if (!bookPresence.hasBook(bookId)) return UpdateResult.NotFound
        updateSettings { settings -> settings.copy(lastSelectedBookId = bookId) }
        return UpdateResult.Updated
    }

    override suspend fun setQuoteFont(quoteFont: QuoteFont) {
        updateSettings { settings -> settings.copy(quoteFont = quoteFont) }
    }

    private fun updateSettings(change: (AppSettings) -> AppSettings) {
        recordStore.update { recordState ->
            recordState.copy(settings = change(recordState.settings)) returning Unit
        }
    }
}
