package com.project.inkling.ui.capture

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class UnderlineViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val page = BookPage.fromText("첫 문장이야. 둘째 문장이야. 셋째 문장이야.")
    private val savedStateHandle = SavedStateHandle()

    private fun TestScope.viewModel(
        fixture: RecordTestFixture = RecordTestFixture(backgroundScope),
        source: CaptureSource = FakeCaptureSource(page),
    ) = UnderlineViewModel(
        savedStateHandle,
        source,
        fixture.books,
        fixture.settings,
    )

    private val UnderlineViewModel.quotes: List<String>
        get() = uiState.value.quotes.map { it.text }

    @Test
    fun tap_picksSentencesInPickOrder() = runTest {
        val viewModel = viewModel()

        viewModel.onTextTapped(page.text.indexOf("둘째"))
        viewModel.onTextTapped(0)

        assertEquals(listOf("둘째 문장이야.", "첫 문장이야."), viewModel.quotes)
    }

    @Test
    fun undo_revertsOneGestureAtATime_andSelectionIsNotAGesture() = runTest {
        val viewModel = viewModel()
        viewModel.onTextTapped(0)
        viewModel.onTextDragged(TextSpan(8, 10))
        viewModel.onQuoteClick(1)
        viewModel.onTextTapped(0)

        viewModel.onUndo()

        assertEquals(listOf("첫 문장이야."), viewModel.quotes)
        viewModel.onUndo()
        assertTrue(viewModel.quotes.isEmpty())
        assertEquals(false, viewModel.uiState.value.canUndo)
    }

    @Test
    fun eraser_tapRemovesWholeHighlight_dragRemovesPart() = runTest {
        val viewModel = viewModel()
        viewModel.onTextTapped(0)
        viewModel.onTextTapped(page.text.indexOf("둘째"))
        viewModel.onToolSelected(UnderlineTool.ERASER)

        viewModel.onTextDragged(TextSpan(0, 2))
        assertEquals(listOf("문장이야.", "둘째 문장이야."), viewModel.quotes)

        viewModel.onTextTapped(page.text.indexOf("둘째"))
        assertEquals(listOf("문장이야."), viewModel.quotes)
    }

    @Test
    fun handleDrag_isOneUndoStep() = runTest {
        val viewModel = viewModel()
        viewModel.onTextTapped(0)

        viewModel.onHandleDragged(1, TextSpan(0, page.text.indexOf("둘째") + 2))

        assertEquals(listOf("첫 문장이야. 둘째"), viewModel.quotes)
        viewModel.onUndo()
        assertEquals(listOf("첫 문장이야."), viewModel.quotes)
    }

    @Test
    fun sentenceToggle_addsThenRemoves() = runTest {
        val viewModel = viewModel()
        val first = sentenceRanges(page.text).first()

        viewModel.onSentenceToggled(first)
        assertEquals(1, viewModel.quotes.size)
        viewModel.onSentenceToggled(first)
        assertTrue(viewModel.quotes.isEmpty())
    }

    @Test
    fun exit_asksOnlyWhenSomethingIsPicked() = runTest {
        val viewModel = viewModel()
        assertEquals(true, viewModel.onExitRequested(UnderlineExit.BACK))

        viewModel.onTextTapped(0)

        assertEquals(false, viewModel.onExitRequested(UnderlineExit.RETAKE))
        assertTrue(viewModel.uiState.value.isLeaveDialogVisible)
        assertEquals(UnderlineExit.RETAKE, viewModel.onLeaveConfirmed())
        assertEquals(false, viewModel.uiState.value.isLeaveDialogVisible)
    }

    @Test
    fun savedState_restoresHighlightsAndTool() = runTest {
        val viewModel = viewModel()
        viewModel.onTextTapped(0)
        viewModel.onToolSelected(UnderlineTool.ERASER)

        val restored = viewModel()

        assertEquals(listOf("첫 문장이야."), restored.quotes)
        assertEquals(UnderlineTool.ERASER, restored.uiState.value.tool)
    }

    @Test
    fun selection_carriesQuotesAndBook() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("book"))
        fixture.settings.setLastSelectedBook("book")
        val viewModel = viewModel(fixture)
        viewModel.onTextTapped(0)
        testScheduler.advanceUntilIdle()

        assertEquals(PickedSelection(listOf("첫 문장이야."), "book", null), viewModel.pickedSelection())
    }

    @Test
    fun selection_withoutBookHasNullId() = runTest {
        assertNull(viewModel().pickedSelection().bookId)
    }

    @Test
    fun chosenBook_winsOverLastSelected_andSurvivesRestore() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("last"))
        fixture.books.addBook(sampleNewBook("chosen"))
        fixture.settings.setLastSelectedBook("last")

        viewModel(fixture).onBookChosen("chosen")
        val restored = viewModel(fixture)
        restored.onBookChosen(null)
        testScheduler.advanceUntilIdle()

        assertEquals("chosen", restored.pickedSelection().bookId)
    }

    @Test
    fun missingPage_showsEmptyBoard_withoutCrash() = runTest {
        viewModel().onTextTapped(0)

        val restored = viewModel(source = FakeCaptureSource(null))

        assertEquals(HighlightBoard(), restored.uiState.value.board)
        assertEquals(false, restored.uiState.value.canUndo)
        assertEquals(PickedSelection(emptyList(), null, null), restored.pickedSelection())
    }

    @Test
    fun latePage_restoresHighlightsWhenItArrives() = runTest {
        viewModel().onTextTapped(0)
        val arrival = CompletableDeferred<BookPage?>()

        val restored = viewModel(source = LateCaptureSource(arrival))
        assertTrue(restored.quotes.isEmpty())
        arrival.complete(page)

        assertEquals(listOf("첫 문장이야."), restored.quotes)
    }

    @Test
    fun shorterPage_dropsHighlightsBeyondItsLength() = runTest {
        val first = viewModel()
        first.onTextTapped(0)
        first.onTextTapped(page.text.indexOf("셋째"))

        val restored = viewModel(source = FakeCaptureSource(BookPage.fromText("첫 문장이야.")))

        assertEquals(listOf("첫 문장이야."), restored.quotes)
        assertEquals(listOf("첫 문장이야."), restored.pickedSelection().quotes)
    }

    @Test
    fun selection_carriesRecognizedPageNumber() = runTest {
        val source = FakeCaptureSource(BookPage.fromText("한 문장.", pageNumber = 92))

        assertEquals(92, viewModel(source = source).pickedSelection().pageNumber)
    }

    @Test
    fun undo_keepsOnlyLastFiftySteps() = runTest {
        val viewModel = viewModel()
        val first = sentenceRanges(page.text).first()
        repeat(60) { viewModel.onSentenceToggled(first) }

        var steps = 0
        while (viewModel.uiState.value.canUndo && steps < 100) {
            viewModel.onUndo()
            steps++
        }

        assertEquals(50, steps)
        // 버린 것보다 앞의 빈 상태로 건너뛰지 않는다.
        assertEquals(emptyList<String>(), viewModel.quotes)
    }
}
