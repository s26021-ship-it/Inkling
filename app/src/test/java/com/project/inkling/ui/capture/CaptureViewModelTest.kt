package com.project.inkling.ui.capture

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CaptureViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val page = BookPage.fromText("한 문장.")

    private fun TestScope.viewModel(
        source: CaptureSource,
        fixture: RecordTestFixture = RecordTestFixture(backgroundScope),
    ): CaptureViewModel {
        val viewModel =
            CaptureViewModel(SavedStateHandle(), source, fixture.books, fixture.settings)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        return viewModel
    }

    @Test
    fun shutter_withRecognizedPage_asksToMoveOnce() = runTest {
        val viewModel = viewModel(FakeCaptureSource(page))

        viewModel.onShutterClick()

        assertEquals(true, viewModel.uiState.value.isPageRecognized)
        viewModel.onPageRecognizedHandled()
        assertEquals(false, viewModel.uiState.value.isPageRecognized)
        assertNull(viewModel.uiState.value.sheet)
    }

    @Test
    fun shutter_withoutText_showsFailureSheetUntilDismissed() = runTest {
        val viewModel = viewModel(FakeCaptureSource(null))

        viewModel.onShutterClick()

        assertEquals(CaptureSheetType.RECOGNITION_FAILED, viewModel.uiState.value.sheet)
        viewModel.onSheetDismissed()
        assertNull(viewModel.uiState.value.sheet)
    }

    @Test
    fun noCamera_showsSheetAgainOnShutter_butStillPicksPhoto() = runTest {
        val source = FakeCaptureSource(page)
        val viewModel = viewModel(source)

        viewModel.onCameraAvailabilityChanged(false)
        assertEquals(CaptureSheetType.NO_PERMISSION, viewModel.uiState.value.sheet)
        assertEquals(emptyList<Int>(), viewModel.uiState.value.viewfinderLineWidths)
        viewModel.onSheetDismissed()
        // 화면이 다시 만들어져 같은 값을 넘겨도 다시 띄우지 않는다.
        viewModel.onCameraAvailabilityChanged(false)
        assertNull(viewModel.uiState.value.sheet)

        viewModel.onShutterClick()
        assertEquals(CaptureSheetType.NO_PERMISSION, viewModel.uiState.value.sheet)
        assertEquals(0, source.readCount)

        viewModel.onPickPhotoClick()
        assertEquals(true, viewModel.uiState.value.isPageRecognized)
    }

    @Test
    fun book_followsLastSelectedBook() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        val viewModel = viewModel(FakeCaptureSource(page), fixture)
        assertNull(viewModel.uiState.value.book)

        fixture.books.addBook(sampleNewBook("book", title = "어린 왕자"))
        fixture.settings.setLastSelectedBook("book")

        assertEquals("어린 왕자", viewModel.uiState.value.book?.title)
    }

    @Test
    fun book_prefersChosenBookOverLastSelected() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("last", title = "어린 왕자"))
        fixture.books.addBook(sampleNewBook("chosen", title = "모모"))
        fixture.settings.setLastSelectedBook("last")
        val viewModel = viewModel(FakeCaptureSource(page), fixture)

        viewModel.onBookChosen("chosen")

        assertEquals("모모", viewModel.uiState.value.book?.title)
    }
}
