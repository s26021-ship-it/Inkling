package com.project.inkling.ui.quote.save

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.draft.DraftKey
import com.project.inkling.data.draft.FakeDraftDao
import com.project.inkling.data.draft.memoryDraftStore
import com.project.inkling.data.draft.quoteSaveDraft
import com.project.inkling.data.draft.reviewDraft
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class UnsavedQuoteViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dao = FakeDraftDao()

    private suspend fun TestScope.fixture(): RecordTestFixture =
        RecordTestFixture(backgroundScope).also { it.books.addBook(sampleNewBook("a")) }

    private fun TestScope.store(fixture: RecordTestFixture) = memoryDraftStore(fixture.time, dao)

    private fun TestScope.start(
        fixture: RecordTestFixture,
        handle: SavedStateHandle = SavedStateHandle(),
    ) = UnsavedQuoteViewModel(handle, store(fixture), fixture.books, fixture.quotes)
        .also { settle() }

    @Test
    fun draft_isOfferedWithItsFirstArgs_onlyOnce() = runTest {
        val fixture = fixture()
        val draft = quoteSaveDraft("고친 문장", bookId = "a")
        store(fixture).open(DraftKey.QuoteSave)
            .save(draft.copy(source = draft.source.copy(bookId = "a", page = 7)))
        val handle = SavedStateHandle()
        val viewModel = start(fixture, handle)
        val expected = QuoteSaveArgs(listOf("인식한 문장"), "a", 7)
        assertEquals(expected, viewModel.unsavedQuote.value)

        // 답하기 전에 다시 만들어지면 다시 묻는다.
        val recreated = start(fixture, handle)
        assertEquals(expected, recreated.continueWriting())
        assertNull(recreated.continueWriting())
        assertNull(recreated.unsavedQuote.value)
        assertEquals(1, dao.rows.size)

        assertNull(start(fixture, handle).unsavedQuote.value)
    }

    @Test
    fun discard_deletesDraft() = runTest {
        val fixture = fixture()
        store(fixture).open(DraftKey.QuoteSave).save(quoteSaveDraft("쓰던 문장"))
        val viewModel = start(fixture)

        viewModel.discard()
        settle()

        assertNull(viewModel.unsavedQuote.value)
        assertTrue(dao.rows.isEmpty())
    }

    @Test
    fun draftOfDeletedBook_andExpiredDraft_areRemoved() = runTest {
        val fixture = fixture()
        store(fixture).open(DraftKey.review("a")).save(reviewDraft("a", "오래된 감상"))
        fixture.time.advanceBy(31.days)
        store(fixture).open(DraftKey.QuoteSave).save(quoteSaveDraft("쓰던 문장", bookId = "gone"))
        store(fixture).open(DraftKey.DirectInput).save(quoteSaveDraft("직접 쓴 문장", bookId = "a"))

        assertNull(start(fixture).unsavedQuote.value)

        assertEquals(setOf("direct_input"), dao.rows.keys)
    }

    @Test
    fun alreadySavedDraft_isRemovedWithoutAsking() = runTest {
        val fixture = fixture()
        fixture.quotes.addQuotes("a", listOf(sampleNewQuote("quote")))
        store(fixture).open(DraftKey.QuoteSave).save(quoteSaveDraft("쓰던 문장", id = "quote"))

        assertNull(start(fixture).unsavedQuote.value)

        assertTrue(dao.rows.isEmpty())
    }

    @Test
    fun directInputDraft_isNotOfferedAtStart() = runTest {
        val fixture = fixture()
        store(fixture).open(DraftKey.DirectInput).save(quoteSaveDraft("직접 쓴 문장"))

        assertNull(start(fixture).unsavedQuote.value)
        assertEquals(1, dao.rows.size)
    }

    @Test
    fun args_toStringHidesQuotes() {
        assertTrue("비밀" !in QuoteSaveArgs(listOf("비밀")).toString())
    }
}
