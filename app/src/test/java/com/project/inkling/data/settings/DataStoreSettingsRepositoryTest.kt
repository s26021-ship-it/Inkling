package com.project.inkling.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.project.inkling.data.repository.InMemoryRecordStore
import com.project.inkling.data.repository.InMemoryRecordsRepository
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.InitialRecordsProvider
import com.project.inkling.domain.AppSettings
import com.project.inkling.domain.QuoteFont
import java.io.File
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreSettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun seenFlagsAndNotificationSettings_surviveANewRepository() = runTest {
        val file = settingsFile()
        withRepository(file) { repository, records ->
            assertFalse(repository.observeSettings().first().isStartScreenSeen)
            assertFalse(repository.observeSettings().first().isNotificationGuideSeen)
            assertFalse(repository.observeSettings().first().isNotificationRationaleSeen)
            repository.markNotificationRationaleSeen()
            repository.markStartScreenSeen()
            repository.markNotificationGuideSeen()
            repository.setNotificationEnabled(true)
            repository.setNotificationTime(LocalTime.of(21, 30))
            records.clearAllRecords()
            assertTrue(repository.observeSettings().first().isStartScreenSeen)
        }

        withRepository(file) { repository, _ ->
            val settings = repository.observeSettings().first()
            assertTrue(settings.isStartScreenSeen)
            assertTrue(settings.isNotificationGuideSeen)
            assertTrue(settings.isNotificationRationaleSeen)
            assertTrue(settings.isNotificationEnabled)
            assertEquals(LocalTime.of(21, 30), settings.notificationTime)
        }
    }

    @Test
    fun notificationTurnedOffAgain_staysOffInANewRepository() = runTest {
        val file = settingsFile()
        withRepository(file) { repository, _ ->
            repository.setNotificationEnabled(true)
            repository.setNotificationEnabled(false)
            assertFalse(repository.observeSettings().first().isNotificationEnabled)
        }

        withRepository(file) { repository, _ ->
            assertFalse(repository.observeSettings().first().isNotificationEnabled)
        }
    }

    @Test
    fun outOfRangeMinute_readsAsDefaultTime() = runTest {
        val file = settingsFile()
        listOf(-1, 1_440).forEach { minute ->
            withDataStore(file) { dataStore, _ ->
                dataStore.edit { it[intPreferencesKey("notification_minute")] = minute }
            }
            withRepository(file) { repository, _ ->
                assertEquals(
                    AppSettings.DEFAULT_NOTIFICATION_TIME,
                    repository.observeSettings().first().notificationTime,
                )
            }
        }
    }

    @Test
    fun quoteFont_survivesClearingRecordsAndANewRepository() = runTest {
        val file = settingsFile()
        // 마지막에는 기본 글꼴로 되돌린다.
        (QuoteFont.entries.drop(1) + QuoteFont.DEFAULT).forEach { quoteFont ->
            withRepository(file) { repository, records ->
                repository.setQuoteFont(quoteFont)
                records.clearAllRecords()
                assertEquals(quoteFont, repository.observeSettings().first().quoteFont)
            }

            withRepository(file) { repository, _ ->
                assertEquals(quoteFont, repository.observeSettings().first().quoteFont)
            }
        }
    }

    @Test
    fun missingOrUnknownQuoteFont_readsAsNotoSerif() = runTest {
        val file = settingsFile()
        withRepository(file) { repository, _ ->
            assertEquals(QuoteFont.NOTO_SERIF, repository.observeSettings().first().quoteFont)
        }

        withDataStore(file) { dataStore, _ ->
            dataStore.edit { it[stringPreferencesKey("quote_font")] = "unknown_font" }
        }
        withRepository(file) { repository, _ ->
            assertEquals(QuoteFont.NOTO_SERIF, repository.observeSettings().first().quoteFont)
        }
    }

    @Test
    fun callerCancelledWhileSaving_stillSaves() = runTest {
        val file = settingsFile()
        withRepository(file) { repository, _ ->
            val caller = launch(start = CoroutineStart.UNDISPATCHED) {
                repository.setNotificationEnabled(true)
            }
            caller.cancelAndJoin()
        }

        withRepository(file) { repository, _ ->
            assertTrue(repository.observeSettings().first().isNotificationEnabled)
        }
    }

    @Test
    fun corruptedOrUnreadableFile_readsAsNotSeen_andMarkingStillWorks() = runTest {
        // 파일 자리에 폴더가 있으면 읽기와 쓰기가 모두 IOException이 된다.
        val unreadable = folder.newFolder("settings.preferences_pb")
        withRepository(unreadable) { repository, _ ->
            assertFalse(repository.observeSettings().first().isStartScreenSeen)
            repository.markStartScreenSeen()
            assertTrue(repository.observeSettings().first().isStartScreenSeen)

            repository.setNotificationEnabled(true)
            repository.setNotificationTime(LocalTime.of(7, 5))
            val turnedOn = repository.observeSettings().first()
            assertTrue(turnedOn.isNotificationEnabled)
            assertEquals(LocalTime.of(7, 5), turnedOn.notificationTime)

            repository.setNotificationEnabled(false)
            assertFalse(repository.observeSettings().first().isNotificationEnabled)

            repository.setQuoteFont(QuoteFont.NANUM_PEN)
            assertEquals(QuoteFont.NANUM_PEN, repository.observeSettings().first().quoteFont)
        }
    }

    private fun settingsFile() = File(folder.root, "settings.preferences_pb")

    private suspend fun TestScope.withRepository(
        file: File,
        block: suspend (DataStoreSettingsRepository, InMemoryRecordsRepository) -> Unit,
    ) = withDataStore(file) { dataStore, scope ->
        val store = InMemoryRecordStore(
            object : InitialRecordsProvider {
                override fun createInitialRecords() = InitialRecords()
            },
            scope,
        )
        block(
            DataStoreSettingsRepository(InMemorySettingsRepository(store), dataStore),
            InMemoryRecordsRepository(store),
        )
    }

    private suspend fun TestScope.withDataStore(
        file: File,
        block: suspend (DataStore<Preferences>, CoroutineScope) -> Unit,
    ) {
        val scope = CoroutineScope(backgroundScope.coroutineContext + Job())
        block(PreferenceDataStoreFactory.create(scope = scope) { file }, scope)
        scope.coroutineContext.job.cancelAndJoin()
    }
}
