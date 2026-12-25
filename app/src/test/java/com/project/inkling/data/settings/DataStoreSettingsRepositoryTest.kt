package com.project.inkling.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.project.inkling.data.repository.InMemoryRecordStore
import com.project.inkling.data.repository.InMemoryRecordsRepository
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.InitialRecordsProvider
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreSettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun seenFlags_surviveANewRepository_whileOtherSettingsStayInMemory() = runTest {
        val file = File(folder.root, "settings.preferences_pb")
        withRepository(file) { repository, records ->
            assertFalse(repository.observeSettings().first().isStartScreenSeen)
            assertFalse(repository.observeSettings().first().isNotificationGuideSeen)
            repository.markStartScreenSeen()
            repository.markNotificationGuideSeen()
            repository.setNotificationEnabled(true)
            records.clearAllRecords()
            assertTrue(repository.observeSettings().first().isStartScreenSeen)
        }

        withRepository(file) { repository, _ ->
            val settings = repository.observeSettings().first()
            assertTrue(settings.isStartScreenSeen)
            assertTrue(settings.isNotificationGuideSeen)
            assertFalse(settings.isNotificationEnabled)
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
        }
    }

    private suspend fun kotlinx.coroutines.test.TestScope.withRepository(
        file: File,
        block: suspend (DataStoreSettingsRepository, InMemoryRecordsRepository) -> Unit,
    ) {
        val scope = CoroutineScope(backgroundScope.coroutineContext + kotlinx.coroutines.Job())
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { file }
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
        scope.coroutineContext.job.cancelAndJoin()
    }
}
