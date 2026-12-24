package com.project.inkling.di

import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.domain.BookSearchOutcome
import com.project.inkling.domain.DailyQuoteState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.koin.dsl.koinApplication

class ReleaseModuleTest {
    @Test
    fun release_startsEmptyAndCannotSearch() = runTest {
        val koinApplication = koinApplication { modules(appModule) }
        val koin = koinApplication.koin
        try {
            assertEquals(0, koin.get<BookRepository>().observeBookCount().first())
            assertEquals(0, koin.get<QuoteRepository>().observeQuoteCount().first())
            assertEquals(
                DailyQuoteState.None,
                koin.get<QuoteRepository>().observeDailyQuote().first(),
            )
            assertEquals(
                BookSearchOutcome.Unavailable,
                koin.get<BookSearchRepository>().search("데미안"),
            )
        } finally {
            koinApplication.close()
        }
    }
}
