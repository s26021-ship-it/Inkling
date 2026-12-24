package com.project.inkling.di

import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.RecordsRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.data.repository.sampleNewBook
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.koinApplication
import org.koin.test.verify.verify

class AppModuleTest {
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun appModule_hasEveryConstructorDependency() {
        appModule.verify()
    }

    @Test
    fun everyRepository_isCreatedAndSharesOneStore() = runTest {
        val koinApplication = koinApplication { modules(appModule) }
        val koin = koinApplication.koin
        try {
            val books = koin.get<BookRepository>()
            assertNotNull(koin.get<QuoteRepository>())
            assertNotNull(koin.get<BookSearchRepository>())
            books.addBook(sampleNewBook("shared"))
            assertEquals("shared", books.getBook("shared")?.id)

            koin.get<SettingsRepository>().setLastSelectedBook("shared")
            koin.get<RecordsRepository>().clearAllRecords()

            assertEquals(0, books.observeBookCount().first())
        } finally {
            koin.get<CoroutineScope>().cancel()
            koinApplication.close()
        }
    }
}
