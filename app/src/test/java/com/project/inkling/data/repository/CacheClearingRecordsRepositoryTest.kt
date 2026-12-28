package com.project.inkling.data.repository

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CacheClearingRecordsRepositoryTest {
    private val steps = mutableListOf<String>()
    private val records = object : RecordsRepository {
        override suspend fun clearAllRecords() {
            steps += "records"
        }
    }

    @Test
    fun caches_areClearedFirst_evenWithoutAnyBook() = runTest {
        CacheClearingRecordsRepository(records, backgroundScope) { steps += "caches" }
            .clearAllRecords()

        assertEquals(listOf("caches", "records"), steps)
    }

    @Test
    fun leavingTheScreen_doesNotStopTheDeletion() = runTest {
        val repository = CacheClearingRecordsRepository(records, this) {
            delay(100)
            steps += "caches"
        }
        val screen = launch { repository.clearAllRecords() }
        runCurrent()

        screen.cancel()
        advanceUntilIdle()

        assertEquals(listOf("caches", "records"), steps)
    }
}
