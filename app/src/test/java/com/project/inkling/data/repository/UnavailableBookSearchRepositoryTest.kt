package com.project.inkling.data.repository

import com.project.inkling.domain.BookSearchOutcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class UnavailableBookSearchRepositoryTest {
    @Test
    fun search_isAlwaysUnavailable() = runTest {
        assertEquals(BookSearchOutcome.Unavailable, UnavailableBookSearchRepository().search("데미안"))
    }
}
