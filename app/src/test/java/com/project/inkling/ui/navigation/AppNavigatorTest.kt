package com.project.inkling.ui.navigation

import androidx.compose.runtime.mutableStateOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNavigatorTest {
    private val home = mutableListOf<AppKey>(AppKey.Home)
    private val books = mutableListOf<AppKey>(AppKey.BookList)
    private val tab = mutableStateOf(AppTab.HOME)
    private val results = mutableStateOf<Map<String, EntryResult>>(emptyMap())
    private val navigator = AppNavigator(home, books, tab, results)

    @Test
    fun push_onlyFromTheTopKey_soRepeatedClicksOpenOnce() {
        val detail = AppKey.QuoteDetail("q1")

        navigator.push(AppKey.Home, detail)
        navigator.push(AppKey.Home, AppKey.QuoteDetail("q1"))

        assertEquals(listOf(AppKey.Home, detail), home)
    }

    @Test
    fun close_removesOwnKeyOnce_andNeverTheRoot() {
        val settings = AppKey.Settings()
        navigator.push(AppKey.Home, settings)

        navigator.close(settings)
        navigator.close(settings)
        navigator.close(AppKey.Home)

        assertEquals(listOf(AppKey.Home), home)
    }

    @Test
    fun keys_withTheSameArgumentsKeepSeparateIds() {
        assertTrue(AppKey.QuoteDetail("q1").id != AppKey.QuoteDetail("q1").id)
    }

    @Test
    fun back_onBookListRootGoesToHomeTab_andBooksStackIsKept() {
        navigator.selectTab(AppKey.Home, AppTab.BOOKS)

        navigator.back()

        assertEquals(AppTab.HOME, tab.value)
        assertEquals(listOf(AppKey.BookList), books)
        assertEquals(listOf(AppKey.Home), home)
    }

    @Test
    fun finishSave_leavesBookListAndSavedDetail_andClearsTheHomeStack() {
        val capture = AppKey.Capture(bookId = null)
        val underline = AppKey.Underline(bookId = null)
        val save = AppKey.QuoteSave(listOf("문장"), bookId = null, page = null)
        navigator.push(AppKey.Home, capture)
        navigator.push(capture, underline)
        navigator.push(underline, save)

        navigator.finishSave(save, "b1", listOf("s1"))
        navigator.finishSave(save, "b1", listOf("s1"))

        assertEquals(AppTab.BOOKS, tab.value)
        assertEquals(listOf(AppKey.Home), home)
        val detail = books.last() as AppKey.BookDetail
        assertEquals(2, books.size)
        assertEquals("b1", detail.bookId)
        assertEquals(listOf("s1"), detail.savedQuoteIds)
    }

    @Test
    fun pickedBook_returnsToTheCallerWithInputKept() {
        val save = AppKey.QuoteSave(listOf("문장"), bookId = null, page = null)
        val add = AppKey.BookAdd(isSelecting = true)
        val register = AppKey.BookRegister(initialTitle = "", isSelecting = true)
        navigator.push(AppKey.Home, save)
        navigator.push(save, add)
        navigator.push(add, register)

        navigator.returnPickedBook(register, "b1")

        assertEquals(listOf(AppKey.Home, save), home)
        assertEquals("b1", navigator.result(save).pickedBookId)
        navigator.consumePickedBook(save)
        assertNull(navigator.result(save).pickedBookId)
    }

    @Test
    fun registeredBook_outsideSaving_replacesRegisterWithDetail() {
        val add = AppKey.BookAdd(isSelecting = false)
        val register = AppKey.BookRegister(initialTitle = "", isSelecting = false)
        navigator.selectTab(AppKey.Home, AppTab.BOOKS)
        navigator.push(AppKey.BookList, add)
        navigator.push(add, register)

        navigator.openRegisteredBook(register, "b1")

        assertEquals(3, books.size)
        assertEquals(add, books[1])
        assertEquals("b1", (books[2] as AppKey.BookDetail).bookId)
    }

    @Test
    fun deletedQuote_goesToTheBookDetailOrQuoteListBelow() {
        val list = AppKey.QuoteList()
        val detail = AppKey.QuoteDetail("q1")
        navigator.push(AppKey.Home, list)
        navigator.push(list, detail)

        assertTrue(navigator.closeDeletedQuote(detail, "q1", 3))

        assertEquals("q1", navigator.result(list).deletedQuoteId)
        assertEquals(3L, navigator.result(list).deletionId)
    }

    @Test
    fun deletedQuote_withoutAReceiver_isReportedToTheCaller() {
        val detail = AppKey.QuoteDetail("q1")
        navigator.push(AppKey.Home, detail)

        assertEquals(false, navigator.closeDeletedQuote(detail, "q1", 3))

        assertEquals(listOf(AppKey.Home), home)
    }

    @Test
    fun edited_isMarkedOnTheEntryBelow_andResultsAreDroppedWithTheEntry() {
        val detail = AppKey.QuoteDetail("q1")
        val edit = AppKey.QuoteEdit("q1")
        navigator.push(AppKey.Home, detail)
        navigator.push(detail, edit)

        navigator.closeEdited(edit)

        assertTrue(navigator.result(detail).isEdited)
        navigator.close(detail)
        assertTrue(results.value.isEmpty())
    }

    @Test
    fun openBook_popsToAnExistingDetailOfTheSameBook() {
        val book = AppKey.BookDetail("b1", emptyList())
        val quote = AppKey.QuoteDetail("q1")
        navigator.push(AppKey.Home, book)
        navigator.push(book, quote)

        navigator.openBook(quote, "b1")

        assertEquals(listOf(AppKey.Home, book), home)
    }

    @Test
    fun cameraFromDirectInput_returnsToTheCaptureBelowOrReplacesItself() {
        val capture = AppKey.Capture(bookId = null)
        val direct = AppKey.DirectInput(bookId = null)
        navigator.push(AppKey.Home, capture)
        navigator.push(capture, direct)

        navigator.openCamera(direct)

        assertEquals(listOf(AppKey.Home, capture), home)
    }

    @Test
    fun deleteBookAndReset_returnToTheRoots() {
        val book = AppKey.BookDetail("b1", emptyList())
        navigator.push(AppKey.Home, book)

        navigator.closeDeletedBook(book)

        assertEquals(AppTab.BOOKS, tab.value)
        assertEquals(listOf(AppKey.Home), home)
        assertEquals(listOf(AppKey.BookList), books)

        navigator.push(AppKey.BookList, AppKey.Settings())
        navigator.reset()

        assertEquals(AppTab.HOME, tab.value)
        assertEquals(listOf(AppKey.BookList), books)
    }

    @Test
    fun pushOnTop_opensTheWidgetQuoteOverTheCurrentStack_once() {
        navigator.pushOnTop(AppKey.QuoteDetail("q1"))
        navigator.pushOnTop(AppKey.QuoteDetail("q1"))

        assertEquals(2, home.size)
    }

    @Test
    fun openBook_keepsWritingScreensAboveTheExistingDetail() {
        val detail = AppKey.BookDetail("b1", emptyList())
        val save = AppKey.QuoteSave(listOf("문장"), bookId = null, page = null)
        val quote = AppKey.QuoteDetail("q1")
        books.addAll(listOf(detail, save, quote))
        tab.value = AppTab.BOOKS

        navigator.openBook(quote, "b1")

        assertEquals(listOf(AppKey.BookList, detail, save, quote), books.dropLast(1))
        assertEquals("b1", (books.last() as AppKey.BookDetail).bookId)
    }

    @Test
    fun closeDeletedBook_closesOnlyItselfAboveAWritingScreen() {
        val input = AppKey.DirectInput(bookId = null)
        val detail = AppKey.BookDetail("b1", emptyList())
        home.addAll(listOf(input, detail))

        navigator.closeDeletedBook(detail)

        assertEquals(listOf(AppKey.Home, input), home)
        assertEquals(AppTab.HOME, tab.value)
    }

    @Test
    fun quoteSaveKey_doesNotPrintTheSentences() {
        val save = AppKey.QuoteSave(listOf("비밀 문장"), bookId = null, page = 3)

        assertTrue("비밀 문장" !in save.toString())
    }
}
