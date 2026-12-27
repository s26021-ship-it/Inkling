package com.project.inkling.ui.quote.save

import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.draft.DraftKey
import com.project.inkling.data.draft.DraftStore
import com.project.inkling.data.draft.FakeDraftDao
import com.project.inkling.data.draft.QuoteSaveDraft
import com.project.inkling.data.draft.clear
import com.project.inkling.data.draft.memoryDraftStore
import com.project.inkling.data.repository.AddQuotesResult
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.domain.Book
import com.project.inkling.domain.NewQuote
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 문장 저장과 직접 입력의 쓰던 내용 복구. ViewModel마다 저장소를 새로 만들어 앱을 다시 켠 상황을 만든다. */
@OptIn(ExperimentalCoroutinesApi::class)
class QuoteSaveDraftTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dao = FakeDraftDao()
    private lateinit var fixture: RecordTestFixture

    private suspend fun TestScope.prepare(vararg bookIds: String) {
        fixture = RecordTestFixture(backgroundScope)
        bookIds.forEach { id -> fixture.books.addBook(sampleNewBook(id)) }
    }

    private fun TestScope.open(
        quotes: List<String> = emptyList(),
        bookId: String? = null,
        handle: SavedStateHandle = SavedStateHandle(),
        books: BookRepository = fixture.books,
        quoteRepository: QuoteRepository = fixture.quotes,
        store: DraftStore = memoryDraftStore(fixture.time, dao),
    ): QuoteSaveViewModel = QuoteSaveViewModel(
        args = QuoteSaveArgs(quotes, bookId),
        savedStateHandle = handle,
        bookRepository = books,
        quoteRepository = quoteRepository,
        settingsRepository = fixture.settings,
        draftStore = store,
    ).also { settle() }

    private val QuoteSaveViewModel.state: QuoteSaveUiState
        get() = uiState.value

    private val QuoteSaveViewModel.text: String
        get() = state.quotes.first().textState.text.toString()

    private fun TestScope.write(viewModel: QuoteSaveViewModel, text: String) {
        viewModel.state.quotes.first().textState.setTextAndPlaceCursorAtEnd(text)
        settle()
    }

    /** onCleared 없이 앱이 죽는다. */
    private fun QuoteSaveViewModel.kill() = viewModelScope.cancel()

    private suspend fun TestScope.stored(
        key: DraftKey<QuoteSaveDraft> = DraftKey.DirectInput,
    ): QuoteSaveDraft? = memoryDraftStore(fixture.time, dao).read(key)

    @Test
    fun directInput_reopened_asksAndContinues() = runTest {
        prepare("a", "b")
        val first = open(bookId = "a")
        write(first, "쓰던 문장")
        first.state.quotes.single().thoughtState.setTextAndPlaceCursorAtEnd("생각")
        first.state.pageState.setTextAndPlaceCursorAtEnd("12")
        first.selectBook("b")
        settle()
        val quoteId = first.state.quotes.single().id
        first.kill()

        val second = open(bookId = "a")
        assertTrue(second.state.showsDraftDialog)
        assertEquals("", second.text)
        second.continueDraft()
        settle()

        assertFalse(second.state.showsDraftDialog)
        assertEquals("쓰던 문장", second.text)
        assertEquals("생각", second.state.quotes.single().thoughtState.text.toString())
        assertEquals("12", second.state.pageState.text.toString())
        assertEquals("b", second.state.selectedBook?.id)
        assertEquals(quoteId, second.state.quotes.single().id)
        assertTrue(second.state.isSaveEnabled)
    }

    @Test
    fun directInput_startNew_deletesDraftAndUsesNewId() = runTest {
        prepare("a")
        val first = open(bookId = "a")
        write(first, "쓰던 문장")
        val quoteId = first.state.quotes.single().id
        first.kill()

        val second = open(bookId = "a")
        second.startNewDraft()
        settle()

        assertEquals("", second.text)
        assertEquals("a", second.state.selectedBook?.id)
        assertNotEquals(quoteId, second.state.quotes.single().id)
        assertNull(stored())
    }

    @Test
    fun whileAsking_nothingIsWrittenOrSaved_andRecreatedScreenAsksAgain() = runTest {
        prepare("a")
        open(bookId = "a").also { write(it, "쓰던 문장") }.kill()
        val handle = SavedStateHandle()
        val asking = open(bookId = "a", handle = handle)

        write(asking, "묻는 중에 바뀐 글")
        asking.saveDraftNow()
        assertFalse(asking.state.isSaveEnabled)
        asking.save()
        assertFalse(asking.requestClose())
        settle()
        assertNull(asking.state.leaveTarget)
        assertEquals(0, fixture.quotes.observeQuoteCount().first())
        asking.clear()
        assertEquals("쓰던 문장", stored()?.quotes?.single()?.text)

        val recreated = open(bookId = "a", handle = handle)
        assertTrue(recreated.state.showsDraftDialog)
        recreated.continueDraft()
        settle()
        assertEquals("쓰던 문장", recreated.text)
    }

    @Test
    fun recreatedScreen_restoresWithoutAsking() = runTest {
        prepare("a")
        val handle = SavedStateHandle()
        val first = open(bookId = "a", handle = handle)
        write(first, "쓰던 문장")
        first.kill()

        val second = open(bookId = "a", handle = handle)

        assertFalse(second.state.showsDraftDialog)
        assertEquals("쓰던 문장", second.text)
        assertEquals(first.state.quotes.single().id, second.state.quotes.single().id)
    }

    @Test
    fun recreatedEmptyUpperScreen_keepsLowerDraft() = runTest {
        val (lowerHandle, upperHandle) = killWithEmptyUpperScreen()

        // 시스템이 정리한 뒤에는 보이는 위 화면만 먼저 만들어진다.
        val upper = open(bookId = "a", handle = upperHandle)
        assertEquals("", upper.text)
        assertTrue(upper.requestClose())
        upper.clear()

        assertEquals("아래 글", open(bookId = "a", handle = lowerHandle).text)
    }

    @Test
    fun lowerScreenRecreatedWhileEmptyUpperIsOpen_isRestored() = runTest {
        val (lowerHandle, upperHandle) = killWithEmptyUpperScreen()

        // 뒤로 가기 미리 보기처럼 두 화면이 함께 있을 수 있다.
        val store = memoryDraftStore(fixture.time, dao)
        open(bookId = "a", handle = upperHandle, store = store)
        val lower = open(bookId = "a", handle = lowerHandle, store = store)

        assertEquals("아래 글", lower.text)
        assertEquals("아래 글", stored()?.quotes?.single()?.text)
    }

    /** 글을 쓴 화면 위에 빈 화면을 연 채 앱이 꺼진다. 아래, 위 화면의 상태를 돌려준다. */
    private suspend fun TestScope.killWithEmptyUpperScreen(): List<SavedStateHandle> {
        prepare("a")
        val handles = List(2) { SavedStateHandle() }
        val store = memoryDraftStore(fixture.time, dao)
        val lower = open(bookId = "a", handle = handles[0], store = store)
        write(lower, "아래 글")
        val upper = open(bookId = "a", handle = handles[1], store = store)
        lower.kill()
        upper.kill()
        return handles
    }

    @Test
    fun recreatedScreen_withDeletedBook_clearsOnlyTheSelection() = runTest {
        prepare("a", "b")
        fixture.settings.setLastSelectedBook("b")
        val handle = SavedStateHandle()
        open(bookId = "a", handle = handle).also { write(it, "쓰던 문장") }.kill()
        fixture.books.deleteBook("a")

        val second = open(bookId = "a", handle = handle)

        assertEquals("쓰던 문장", second.text)
        assertNull(second.state.selectedBookId)
    }

    @Test
    fun bookDeletedWhileOpen_keepsDraftWithoutBook() = runTest {
        prepare("a")
        val viewModel = open(bookId = "a")
        write(viewModel, "쓰던 문장")

        fixture.books.deleteBook("a")
        settle()

        assertEquals("쓰던 문장", viewModel.text)
        assertEquals("쓰던 문장", stored()?.quotes?.single()?.text)
        assertNull(stored()?.bookId)
    }

    @Test
    fun reopenedAfterBookDeleted_doesNotAsk() = runTest {
        prepare("a")
        open(bookId = "a").also { write(it, "쓰던 문장") }.kill()
        fixture.books.deleteBook("a")

        val second = open()

        assertFalse(second.state.showsDraftDialog)
        assertNull(stored())
    }

    @Test
    fun failedBookLookup_isNotTreatedAsDeleted() = runTest {
        prepare("a")
        open(bookId = "a").also { write(it, "쓰던 문장") }.kill()
        val brokenBooks = object : BookRepository by fixture.books {
            override suspend fun getBook(bookId: String): Book? = error("조회 실패")
        }

        val second = open(books = brokenBooks)

        assertTrue(second.state.showsDraftDialog)
    }

    @Test
    fun bookPickedOnThisScreen_winsOverDraft() = runTest {
        prepare("a", "b")
        open(bookId = "a").also { write(it, "쓰던 문장") }.kill()

        val second = open()
        second.selectBook("b")
        second.continueDraft()
        settle()

        assertEquals("b", second.state.selectedBook?.id)
    }

    @Test
    fun recognizedQuotes_sameArgs_continueWithoutAsking() = runTest {
        prepare("a")
        val quotes = listOf("하나", "둘")
        val first = open(quotes, "a")
        write(first, "고친 하나")
        first.removeQuote(first.state.quotes[1].id)
        settle()
        first.kill()

        val second = open(quotes, "a")

        assertFalse(second.state.showsDraftDialog)
        assertEquals(listOf(first.state.quotes.single().id), second.state.quotes.map { it.id })
        assertEquals("고친 하나", second.text)
    }

    @Test
    fun recognizedQuotes_otherArgs_replaceOldDraft() = runTest {
        prepare("a")
        open(listOf("하나"), "a").kill()

        val second = open(listOf("다른 문장"), "a")

        assertEquals("다른 문장", second.text)
        assertEquals(listOf("다른 문장"), stored(DraftKey.QuoteSave)?.source?.quotes)
    }

    @Test
    fun saved_leavesNoDraft_evenIfScreenDisappearsWhileSaving() = runTest {
        prepare("a")
        val gate = CompletableDeferred<Unit>()
        val slowQuotes = object : QuoteRepository by fixture.quotes {
            override suspend fun addQuotes(
                bookId: String,
                newQuotes: List<NewQuote>,
            ): AddQuotesResult {
                gate.await()
                return fixture.quotes.addQuotes(bookId, newQuotes)
            }
        }
        val viewModel = open(bookId = "a", quoteRepository = slowQuotes)
        write(viewModel, "쓰던 문장")

        viewModel.save()
        settle()
        viewModel.clear()
        assertNotNull(stored())
        gate.complete(Unit)
        settle()

        assertEquals(1, fixture.quotes.observeQuoteCount().first())
        assertNull(stored())
    }

    @Test
    fun killedRightAfterSave_recreatedScreenFinishesWithoutSavingAgain() = runTest {
        prepare("a")
        val handle = SavedStateHandle()
        val first = open(listOf("하나", "둘"), "a", handle)
        val rowsBeforeSave = dao.rows.toMap()
        first.save()
        settle()
        first.kill()
        // Draft를 지우기 전에 죽었다.
        dao.rows.putAll(rowsBeforeSave)

        val second = open(listOf("하나", "둘"), "a", handle)

        assertEquals("a", second.state.savedResult?.bookId)
        assertEquals(first.state.quotes.map { it.id }, second.state.savedResult?.quoteIds)
        assertFalse(second.state.isSaveEnabled)
        assertNull(stored(DraftKey.QuoteSave))
        assertEquals(2, fixture.quotes.observeQuoteCount().first())
    }

    @Test
    fun alreadySavedDraft_isNotOfferedAgain() = runTest {
        prepare("a")
        val first = open(bookId = "a")
        write(first, "쓰던 문장")
        val rowsBeforeSave = dao.rows.toMap()
        first.save()
        settle()
        first.kill()
        dao.rows.putAll(rowsBeforeSave)

        val second = open(bookId = "a")

        assertFalse(second.state.showsDraftDialog)
        assertNull(stored())
    }

    @Test
    fun failedSave_keepsDraft() = runTest {
        prepare("a")
        val missingBook = object : QuoteRepository by fixture.quotes {
            override suspend fun addQuotes(bookId: String, newQuotes: List<NewQuote>) =
                AddQuotesResult.BookNotFound
        }
        val viewModel = open(bookId = "a", quoteRepository = missingBook)
        write(viewModel, "쓰던 문장")

        viewModel.save()
        settle()
        write(viewModel, "더 쓴 문장")

        assertEquals("더 쓴 문장", stored()?.quotes?.single()?.text)
    }

    @Test
    fun leaving_deletesDraft_andLateWritesDoNotReviveIt() = runTest {
        prepare("a")
        val viewModel = open(listOf("하나"), "a")
        assertNotNull(stored(DraftKey.QuoteSave))

        viewModel.requestClose()
        viewModel.confirmLeave()
        write(viewModel, "늦은 글")
        viewModel.saveDraftNow()
        viewModel.clear()

        assertNull(stored(DraftKey.QuoteSave))
    }

    @Test
    fun leavingWhileLoading_keepsOldDraft() = runTest {
        prepare("a")
        open(listOf("하나"), "a").also { write(it, "고친 하나") }.kill()
        val gate = CompletableDeferred<Unit>()
        val slowBooks = object : BookRepository by fixture.books {
            override suspend fun getBook(bookId: String): Book? {
                gate.await()
                return fixture.books.getBook(bookId)
            }
        }
        val second = open(listOf("하나"), "a", books = slowBooks)

        second.requestClose()
        second.confirmLeave()
        gate.complete(Unit)
        settle()
        second.clear()

        assertEquals("고친 하나", stored(DraftKey.QuoteSave)?.quotes?.single()?.text)
    }

    @Test
    fun keepWriting_keepsDraft() = runTest {
        prepare("a")
        val viewModel = open(listOf("하나"), "a")

        viewModel.requestClose()
        viewModel.dismissLeaveDialog()
        settle()

        assertNotNull(stored(DraftKey.QuoteSave))
    }

    @Test
    fun clearedText_deletesDraftAtOnce() = runTest {
        prepare("a")
        val viewModel = open(bookId = "a")
        write(viewModel, "쓰던 문장")
        viewModel.state.quotes.single().textState.setTextAndPlaceCursorAtEnd("쓰던 문장!")
        applyInput()

        viewModel.state.quotes.single().textState.clearText()
        applyInput()

        assertTrue(dao.rows.isEmpty())
    }

    @Test
    fun recognizedQuotes_allCleared_deletesDraftButStillAsksBeforeLeaving() = runTest {
        prepare("a")
        val viewModel = open(listOf("하나"), "a")
        val quote = viewModel.state.quotes.single()
        quote.thoughtState.setTextAndPlaceCursorAtEnd("생각")
        viewModel.state.pageState.setTextAndPlaceCursorAtEnd("12")

        write(viewModel, "")
        assertNotNull(stored(DraftKey.QuoteSave))
        quote.thoughtState.clearText()
        settle()
        assertNotNull(stored(DraftKey.QuoteSave))
        viewModel.state.pageState.clearText()
        settle()

        assertNull(stored(DraftKey.QuoteSave))
        assertFalse(viewModel.requestClose())
        settle()
        assertEquals(LeaveTarget.CLOSE, viewModel.state.leaveTarget)
    }

    @Test
    fun continuousTyping_isSavedEveryHalfSecond() = runTest {
        prepare("a")
        val viewModel = open(bookId = "a")
        val writesBefore = dao.writeCount
        val textState = viewModel.state.quotes.single().textState

        repeat(20) { index ->
            textState.setTextAndPlaceCursorAtEnd("글자 $index")
            applyInput()
            advanceTimeBy(100)
        }

        // 2초 동안 멈추지 않고 입력해도 0.5초마다 한 번씩만 쓴다.
        assertTrue("${dao.writeCount - writesBefore}", dao.writeCount - writesBefore in 4..5)
        settle()
        assertEquals("글자 19", stored()?.quotes?.single()?.text)
    }

    @Test
    fun screenHiddenOrCleared_savesTheLastInputAtOnce() = runTest {
        prepare("a")
        val viewModel = open(bookId = "a")
        val textState = viewModel.state.quotes.single().textState
        write(viewModel, "하나")
        textState.setTextAndPlaceCursorAtEnd("둘")
        applyInput()

        textState.setTextAndPlaceCursorAtEnd("셋")
        viewModel.saveDraftNow()
        assertEquals("셋", stored()?.quotes?.single()?.text)

        textState.setTextAndPlaceCursorAtEnd("넷")
        viewModel.clear()
        assertEquals("넷", stored()?.quotes?.single()?.text)
    }

    @Test
    fun brokenDatabase_doesNotStopWritingAndSaving() = runTest {
        prepare("a")
        dao.isFailing = true
        val viewModel = open(bookId = "a")

        write(viewModel, "쓰던 문장")
        viewModel.save()
        settle()

        assertNotNull(viewModel.state.savedResult)
    }

    private fun TestScope.applyInput() {
        Snapshot.sendApplyNotifications()
        runCurrent()
    }
}
