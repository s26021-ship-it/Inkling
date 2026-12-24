package com.project.inkling.ui.share

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ShareViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val exporter = FakeExporter()
    private val image = ShareCardImage { true }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun uiState_startsWithNavyPageOnThoughtOff() = runTest(dispatcher) {
        val share = share(page = 98, thought = "생각")

        val content = share.content()

        assertEquals(Color(0xFF1F2A44).toArgb(), content.backgroundArgb)
        assertTrue(content.isPageIncluded)
        assertFalse(content.isThoughtIncluded)
        share.close()
    }

    @Test
    fun missingPageAndThought_keepsTogglesOff() = runTest(dispatcher) {
        val share = share(page = null, thought = null)

        share.viewModel.onPageIncludedChange(true)
        share.viewModel.onThoughtIncludedChange(true)

        assertFalse(share.content().isPageIncluded)
        assertFalse(share.content().isThoughtIncluded)
        share.close()
    }

    @Test
    fun deletedQuote_isNotFound() = runTest(dispatcher) {
        val share = share()

        share.fixture.quotes.deleteQuote(QUOTE_ID)

        assertEquals(ShareUiState.NotFound, share.viewModel.uiState.value)
        share.close()
    }

    @Test
    fun choices_surviveRecreation() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val share = share(page = 98, thought = "생각", handle = handle)
        share.viewModel.onBackgroundSelected(Color(0xFF71332D))
        share.viewModel.onPageIncludedChange(false)
        share.viewModel.onThoughtIncludedChange(true)
        share.viewModel.onCustomColorClick()

        val recreated = ShareViewModel(QUOTE_ID, exporter, share.fixture.quotes, handle)
        val subscription = recreated.uiState.launchIn(this)

        val content = recreated.uiState.value as ShareUiState.Content
        assertEquals(Color(0xFF71332D).toArgb(), content.backgroundArgb)
        assertFalse(content.isPageIncluded)
        assertTrue(content.isThoughtIncluded)
        assertTrue(content.isColorPickerOpen)
        subscription.cancel()
        share.close()
    }

    @Test
    fun repeatedSave_exportsOnce_thenNotifies() = runTest(dispatcher) {
        val share = share()
        exporter.gate = CompletableDeferred()

        share.viewModel.onSaveClick()
        share.viewModel.onShareClick()
        assertEquals(ShareExport.SaveImage, share.content().pendingExport)
        share.viewModel.onCardCaptured(image)
        share.viewModel.onCardCaptured(image)
        share.viewModel.onSaveClick()
        exporter.gate?.complete(Unit)

        assertEquals(1, exporter.saveCount)
        assertNull(share.content().pendingExport)
        assertEquals(ShareNotice.IMAGE_SAVED, share.content().notice?.message)
        share.viewModel.onNoticeDismissed(share.content().notice!!.id)
        assertNull(share.content().notice)
        share.close()
    }

    @Test
    fun failedSave_notifiesFailure() = runTest(dispatcher) {
        val share = share()
        exporter.isSaveSuccessful = false

        share.viewModel.onSaveClick()
        share.viewModel.onCardCaptured(image)

        assertEquals(ShareNotice.IMAGE_SAVE_FAILED, share.content().notice?.message)
        share.close()
    }

    @Test
    fun share_keepsUriUntilLaunched_andBlocksAnotherExport() = runTest(dispatcher) {
        val share = share()

        share.viewModel.onShareClick()
        share.viewModel.onCardCaptured(image)
        share.viewModel.onSaveClick()

        assertEquals(FakeExporter.URI, share.content().pendingShareUri)
        assertNull(share.content().pendingExport)
        share.viewModel.onShareLaunched(true)
        assertNull(share.content().pendingShareUri)
        assertNull(share.content().notice)
        share.close()
    }

    @Test
    fun shareFailures_notify() = runTest(dispatcher) {
        val share = share()
        exporter.shareUri = null

        share.viewModel.onShareClick()
        share.viewModel.onCardCaptured(image)
        assertEquals(ShareNotice.SHARE_FAILED, share.content().notice?.message)

        share.viewModel.onSaveClick()
        share.viewModel.onCaptureFailed()
        assertEquals(ShareNotice.IMAGE_SAVE_FAILED, share.content().notice?.message)
        assertNull(share.content().pendingExport)
        share.close()
    }

    private suspend fun TestScope.share(
        page: Int? = 98,
        thought: String? = null,
        handle: SavedStateHandle = SavedStateHandle(),
    ): Share {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("book"))
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote(QUOTE_ID, page, thought)))
        val viewModel = ShareViewModel(QUOTE_ID, exporter, fixture.quotes, handle)
        val subscription = viewModel.uiState.launchIn(this)
        return Share(fixture, viewModel) { subscription.cancel() }
    }

    private class Share(
        val fixture: RecordTestFixture,
        val viewModel: ShareViewModel,
        val close: () -> Unit,
    ) {
        fun content() = viewModel.uiState.value as ShareUiState.Content
    }

    private class FakeExporter : ShareImageExporter {
        var isSaveSuccessful = true
        var shareUri: String? = URI
        var saveCount = 0
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun saveToGallery(image: ShareCardImage): Boolean {
            saveCount++
            gate?.await()
            return isSaveSuccessful
        }

        override suspend fun createShareUri(image: ShareCardImage): String? = shareUri

        companion object {
            const val URI = "content://share/card.png"
        }
    }

    private companion object {
        const val QUOTE_ID = "quote"
    }
}
