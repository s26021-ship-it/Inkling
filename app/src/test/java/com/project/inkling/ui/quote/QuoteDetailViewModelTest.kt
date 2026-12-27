package com.project.inkling.ui.quote

import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.UpdateResult
import com.project.inkling.ui.quote.detail.MoreSelection
import com.project.inkling.ui.quote.detail.QuoteDetailContent
import com.project.inkling.ui.quote.detail.QuoteDetailExit
import com.project.inkling.ui.quote.detail.QuoteDetailViewModel
import com.project.inkling.ui.quote.detail.QuoteMoreAction
import com.project.inkling.ui.quote.detail.QuoteThoughtState
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuoteDetailViewModelTest {
    @Test
    fun savingWhileStillWriting_keepsTheInput() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val viewModel = viewModel(fixture)

        viewModel.write("생각 ")
        viewModel.saveThought()
        settle()

        assertEquals("생각 ", fixture.thought())
        assertTrue(viewModel.content().thought is QuoteThoughtState.Write)

        viewModel.finishThought()
        settle()
        assertEquals("생각 ", (viewModel.content().thought as QuoteThoughtState.Read).text)
    }

    @Test
    fun unsavedDraft_isReportedOnlyWhenSavingWouldChangeSomething() = runViewModelTest {
        val viewModel = viewModel(fixtureOf(testQuote("1")))
        assertFalse(viewModel.hasUnsavedThought)

        viewModel.write("  ")
        assertFalse(viewModel.hasUnsavedThought)
        viewModel.write("초안")
        assertTrue(viewModel.hasUnsavedThought)
        viewModel.saveThought()
        assertFalse(viewModel.hasUnsavedThought)
        viewModel.draft().clearText()
        assertTrue(viewModel.hasUnsavedThought)
    }

    @Test
    fun blankThought_isNotSavedButClearingASavedDraftRemovesIt() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val viewModel = viewModel(fixture)
        val updatedAt = fixture.quote().updatedAt
        fixture.time.advanceBy(1.seconds)

        viewModel.write("   ")
        viewModel.finishThought()
        assertEquals(updatedAt, fixture.quote().updatedAt)

        viewModel.write("지울 생각")
        viewModel.saveThought()
        viewModel.draft().clearText()
        viewModel.finishThought()
        settle()

        assertNull(fixture.thought())
    }

    @Test
    fun oldDraft_doesNotOverwriteALaterEdit() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val viewModel = viewModel(fixture)
        viewModel.write("처음")
        viewModel.finishThought()

        fixture.quotes.updateThought("1", "고친 생각")
        viewModel.saveThought()
        viewModel.finishThought()
        settle()

        assertEquals("고친 생각", fixture.thought())
    }

    @Test
    fun clearedViewModel_savesTheDraft() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val store = ViewModelStore()
        val viewModel = ViewModelProvider.create(
            store,
            viewModelFactory { initializer { viewModel(fixture) } },
        )[QuoteDetailViewModel::class]
        viewModel.write("남길 생각")

        store.clear()
        settle()

        assertEquals("남길 생각", fixture.thought())
    }

    @Test
    fun finishThoughtAndWait_returnsOnlyAfterTheThoughtIsStored() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val gate = CompletableDeferred<Unit>()
        val slowQuotes = object : QuoteRepository by fixture.quotes {
            override suspend fun updateThought(quoteId: String, thought: String?): UpdateResult {
                gate.await()
                return fixture.quotes.updateThought(quoteId, thought)
            }
        }
        val viewModel = viewModel(fixture, slowQuotes)
        viewModel.write("새 생각")

        val leaving = launch { viewModel.finishThoughtAndWait() }
        settle()
        assertFalse(leaving.isCompleted)
        assertNull(fixture.thought())

        gate.complete(Unit)
        settle()
        assertTrue(leaving.isCompleted)
        assertEquals("새 생각", fixture.thought())
    }

    @Test
    fun finishThoughtAndWait_returnsAtOnceWithoutADraft() = runViewModelTest {
        val viewModel = viewModel(fixtureOf(testQuote("1")))

        val leaving = launch { viewModel.finishThoughtAndWait() }
        settle()

        assertTrue(leaving.isCompleted)
    }

    @Test
    fun delete_savesTheThoughtBeforeAskingToDelete() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val viewModel = viewModel(fixture)
        viewModel.write("지워도 남는 생각")

        viewModel.delete()
        viewModel.delete()
        settle()

        assertEquals(QuoteDetailExit.Deleted("1"), viewModel.uiState.value.exit)
        // 지우는 일은 아직이고 생각은 이미 저장돼 있다.
        assertEquals("지워도 남는 생각", fixture.thought())
        viewModel.onExitConsumed()
        assertNull(viewModel.uiState.value.exit)
    }

    @Test
    fun dismissToast_clearsOnlyTheEditedToastItWasGiven() = runViewModelTest {
        val viewModel = viewModel(fixtureOf(testQuote("1")))
        viewModel.onQuoteEdited()
        val firstId = viewModel.uiState.value.editedToastId!!
        viewModel.onQuoteEdited()
        val secondId = viewModel.uiState.value.editedToastId!!

        viewModel.dismissToast(firstId)
        assertEquals(secondId, viewModel.uiState.value.editedToastId)
        viewModel.dismissToast(secondId)
        assertNull(viewModel.uiState.value.editedToastId)
    }

    @Test
    fun quoteRemovedElsewhere_goesBack() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val viewModel = viewModel(fixture)

        fixture.quotes.deleteQuote("1")
        settle()

        assertEquals(QuoteDetailExit.Back, viewModel.uiState.value.exit)
    }

    @Test
    fun quoteRestoredBeforeComingBack_doesNotClose() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val viewModel = viewModel(fixture)
        fixture.quotes.deleteQuote("1")
        settle()

        fixture.quotes.restoreQuote("1")
        settle()

        assertNull(viewModel.uiState.value.exit)
    }

    @Test
    fun otherQuotes_areFromTheSameBookByPage() = runViewModelTest {
        val fixture = fixtureOf(
            testQuote("1", page = 98),
            testQuote("2", page = 120),
            testQuote("3", page = 9),
            testQuote("4", bookId = "other"),
        )
        val viewModel = viewModel(fixture)
        settle()

        assertEquals(listOf("3", "2"), viewModel.content().otherQuotes.map { it.id })
    }

    @Test
    fun moreSelection_ignoresSecondChoiceAndDropsItWhenSheetComesBack() {
        val selection = MoreSelection()
        selection.onSheetMoved(100f)
        assertTrue(selection.select(QuoteMoreAction.SHARE))
        selection.onSheetMoved(300f)
        assertFalse(selection.select(QuoteMoreAction.DELETE))

        selection.onSheetMoved(100f)

        assertNull(selection.take())
        assertTrue(selection.select(QuoteMoreAction.COPY))
        assertEquals(QuoteMoreAction.COPY, selection.take())
    }

    private fun viewModel(
        fixture: RecordTestFixture,
        quoteRepository: QuoteRepository = fixture.quotes,
    ) = QuoteDetailViewModel(
        quoteId = "1",
        quoteRepository = quoteRepository,
        currentTime = fixture.time,
        applicationScope = CoroutineScope(Dispatchers.Main),
    )

    private fun QuoteDetailViewModel.content() =
        uiState.value.content as QuoteDetailContent.Content

    private fun QuoteDetailViewModel.draft() =
        (content().thought as QuoteThoughtState.Write).state

    private fun QuoteDetailViewModel.write(text: String) {
        draft().setTextAndPlaceCursorAtEnd(text)
    }

    private suspend fun RecordTestFixture.quote() = quotes.observeQuote("1").first()!!.quote

    private suspend fun RecordTestFixture.thought() = quote().thought
}
