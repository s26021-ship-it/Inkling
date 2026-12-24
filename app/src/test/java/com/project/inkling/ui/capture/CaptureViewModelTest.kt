package com.project.inkling.ui.capture

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CaptureViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val page = BookPage.fromText("한 문장.")
    private val image = FakePageImage()
    private val store = RecognizedPageStore()
    private val takePhoto: suspend (Boolean) -> PageImage = { image }

    private fun TestScope.viewModel(
        recognizer: PageRecognizer = FakePageRecognizer(page),
        fixture: RecordTestFixture = RecordTestFixture(backgroundScope),
        permission: CameraPermission = CameraPermission.GRANTED,
    ): CaptureViewModel {
        val viewModel = CaptureViewModel(
            SavedStateHandle(),
            recognizer,
            store,
            fixture.books,
            fixture.settings,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        viewModel.onCameraPermissionChanged(permission)
        viewModel.onCameraStatusChanged(CameraStatus.READY, hasFlash = true)
        return viewModel
    }

    private val CaptureViewModel.state get() = uiState.value

    @Test
    fun shutter_withRecognizedPage_storesItAndAsksToMoveOnce() = runTest {
        val viewModel = viewModel()

        viewModel.onShutterClick(takePhoto)

        assertEquals(true, viewModel.state.isPageRecognized)
        assertEquals(page, store.latest.value?.page)
        assertTrue(image.isReleased)
        assertEquals(false, viewModel.state.isRecognizing)
        viewModel.onPageRecognizedHandled()
        assertEquals(false, viewModel.state.isPageRecognized)
    }

    @Test
    fun shutter_withoutText_showsFailureSheetUntilDismissed() = runTest {
        val viewModel = viewModel(FakePageRecognizer(null))

        viewModel.onShutterClick(takePhoto)

        assertEquals(CaptureSheetType.RECOGNITION_FAILED, viewModel.state.sheet)
        assertNull(store.latest.value)
        assertTrue(image.isReleased)
        viewModel.onSheetDismissed()
        assertNull(viewModel.state.sheet)
    }

    @Test
    fun failures_showFailureSheetAndStopLoading() = runTest {
        listOf(IOException(), IllegalStateException(), OutOfMemoryError()).forEach { failure ->
            val viewModel = viewModel(FakePageRecognizer { throw failure })

            viewModel.onShutterClick(takePhoto)

            assertEquals(CaptureSheetType.RECOGNITION_FAILED, viewModel.state.sheet)
            assertEquals(false, viewModel.state.isRecognizing)
        }
    }

    @Test
    fun closedCamera_resetsWithoutSheet() = runTest {
        val viewModel = viewModel()

        viewModel.onShutterClick { throw CameraClosedException() }

        assertNull(viewModel.state.sheet)
        assertEquals(false, viewModel.state.isRecognizing)
    }

    @Test
    fun captureFailingWithoutSuspending_afterEarlierRead_stopsLoading() = runTest {
        val viewModel = viewModel()
        viewModel.onShutterClick(takePhoto)

        viewModel.onShutterClick { throw IOException() }

        assertEquals(false, viewModel.state.isRecognizing)
    }

    @Test
    fun repeatedTaps_readOnceWhileRecognizing() = runTest {
        val result = CompletableDeferred<BookPage?>()
        val recognizer = FakePageRecognizer { result.await() }
        val viewModel = viewModel(recognizer)

        viewModel.onShutterClick(takePhoto)
        viewModel.onShutterClick(takePhoto)
        viewModel.onPhotoPicked { FakePageImage() }

        assertEquals(true, viewModel.state.isRecognizing)
        assertEquals(false, viewModel.state.isShutterEnabled)
        assertEquals(false, viewModel.onPickPhotoClick())
        assertEquals(1, recognizer.readCount)
        result.complete(page)
        assertEquals(false, viewModel.state.isRecognizing)
    }

    @Test
    fun cancel_dropsLateResult() = runTest {
        val result = CompletableDeferred<BookPage?>()
        // 취소할 수 없는 인식기가 늦게 결과를 줘도 저장하지 않는다.
        val viewModel = viewModel(
            FakePageRecognizer { withContext(NonCancellable) { result.await() } },
        )
        viewModel.onShutterClick(takePhoto)

        viewModel.cancelRecognition()
        result.complete(page)

        assertNull(store.latest.value)
        assertNull(viewModel.state.sheet)
        assertEquals(false, viewModel.state.isRecognizing)
        assertEquals(false, viewModel.state.isPageRecognized)
        assertTrue(image.isReleased)
    }

    @Test
    fun cancelledRead_doesNotHideLoadingOfNextRead() = runTest {
        val first = CompletableDeferred<BookPage?>()
        val second = CompletableDeferred<BookPage?>()
        val results = ArrayDeque(listOf(first, second))
        val viewModel = viewModel(
            FakePageRecognizer {
                val result = results.removeFirst()
                withContext(NonCancellable) { result.await() }
            },
        )
        viewModel.onShutterClick(takePhoto)
        viewModel.cancelRecognition()
        viewModel.onShutterClick(takePhoto)

        first.complete(page)

        assertEquals(true, viewModel.state.isRecognizing)
        second.complete(page)
        assertEquals(true, viewModel.state.isPageRecognized)
    }

    @Test
    fun picker_opensOnce_andCancellingDoesNothing() = runTest {
        val recognizer = FakePageRecognizer(page)
        val viewModel = viewModel(recognizer)

        assertEquals(true, viewModel.onPickPhotoClick())
        assertEquals(false, viewModel.onPickPhotoClick())
        viewModel.onPhotoPicked(null)

        assertEquals(0, recognizer.readCount)
        assertNull(viewModel.state.sheet)
        assertEquals(true, viewModel.onPickPhotoClick())
    }

    @Test
    fun unreadablePhoto_showsFailureSheet() = runTest {
        val viewModel = viewModel()

        viewModel.onPhotoPicked { throw SecurityException() }

        assertEquals(CaptureSheetType.RECOGNITION_FAILED, viewModel.state.sheet)
    }

    @Test
    fun deniedCamera_showsSheetOnce_againOnShutter_andStillPicksPhoto() = runTest {
        val recognizer = FakePageRecognizer(page)
        val viewModel = viewModel(recognizer, permission = CameraPermission.DENIED)

        assertEquals(CaptureSheetType.NO_PERMISSION, viewModel.state.sheet)
        viewModel.onSheetDismissed()
        // 화면이 다시 만들어져 같은 값을 넘겨도 다시 띄우지 않는다.
        viewModel.onCameraPermissionChanged(CameraPermission.DENIED)
        assertNull(viewModel.state.sheet)

        viewModel.onShutterClick(takePhoto)
        assertEquals(CaptureSheetType.NO_PERMISSION, viewModel.state.sheet)
        assertEquals(0, recognizer.readCount)

        viewModel.onPhotoPicked { image }
        assertEquals(true, viewModel.state.isPageRecognized)
    }

    @Test
    fun grantedLater_closesPermissionSheet() = runTest {
        val viewModel = viewModel(permission = CameraPermission.DENIED)

        viewModel.onCameraPermissionChanged(CameraPermission.GRANTED)

        assertNull(viewModel.state.sheet)
        assertEquals(true, viewModel.state.isShutterEnabled)
    }

    @Test
    fun unknownPermission_neitherShowsSheetNorShoots() = runTest {
        val recognizer = FakePageRecognizer(page)
        val viewModel = viewModel(recognizer, permission = CameraPermission.UNKNOWN)

        viewModel.onShutterClick(takePhoto)

        assertNull(viewModel.state.sheet)
        assertEquals(false, viewModel.state.isShutterEnabled)
        assertEquals(0, recognizer.readCount)
    }

    @Test
    fun flash_isPassedToCamera_onlyWithFlashUnit() = runTest {
        val viewModel = viewModel()
        val requested = mutableListOf<Boolean>()
        val shoot: suspend (Boolean) -> PageImage = { requested += it; FakePageImage() }

        viewModel.onShutterClick(shoot)
        viewModel.onFlashClick()
        viewModel.onShutterClick(shoot)
        viewModel.onCameraStatusChanged(CameraStatus.READY, hasFlash = false)
        viewModel.onShutterClick(shoot)

        assertEquals(listOf(false, true, false), requested)
    }

    @Test
    fun book_followsLastSelectedBook() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        val viewModel = viewModel(fixture = fixture)
        assertNull(viewModel.state.book)

        fixture.books.addBook(sampleNewBook("book", title = "어린 왕자"))
        fixture.settings.setLastSelectedBook("book")

        assertEquals("어린 왕자", viewModel.state.book?.title)
    }

    @Test
    fun book_prefersChosenBookOverLastSelected() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("last", title = "어린 왕자"))
        fixture.books.addBook(sampleNewBook("chosen", title = "모모"))
        fixture.settings.setLastSelectedBook("last")
        val viewModel = viewModel(fixture = fixture)

        viewModel.onBookChosen("chosen")

        assertEquals("모모", viewModel.state.book?.title)
    }
}
