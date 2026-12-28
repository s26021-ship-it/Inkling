package com.project.inkling.ui.bookshelf.add

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.data.draft.DraftStore
import com.project.inkling.data.draft.memoryDraftStore
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import com.project.inkling.domain.BookSearchOutcome
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.CoverColor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BookRegisterViewModelTest {
    private fun TestScope.createViewModel(
        books: BookRepository,
        initialTitle: String = "",
        handle: SavedStateHandle = SavedStateHandle(),
        search: FakeSearchRepository = FakeSearchRepository(
            outcome = { BookSearchOutcome.Found(listOf(plague)) },
        ),
        drafts: DraftStore = memoryDraftStore(),
    ) = BookRegisterViewModel(initialTitle, handle, books, search, drafts)
        .cancelledAfterTest()
        .also { settle() }

    private fun TestScope.write(viewModel: BookRegisterViewModel, title: String, author: String) {
        type(viewModel.uiState.value.fields.title, title)
        type(viewModel.uiState.value.fields.author, author)
    }

    private fun TestScope.fillWith(viewModel: BookRegisterViewModel) {
        viewModel.openSearchSheet()
        type(viewModel.uiState.value.searchQuery, "페스트")
        viewModel.submitSearch()
        settle()
        viewModel.onSearchResultSelected(
            (viewModel.uiState.value.search as BookSearchState.Results).books.single().id,
        )
        viewModel.dismissSheet()
        settle()
    }

    private fun TestScope.save(viewModel: BookRegisterViewModel) {
        viewModel.onAddClick()
        advanceTimeBy(200)
        settle()
    }

    @Test
    fun saveNeedsTrimmedTitleAndAuthor_andSavesTrimmedValuesOnce() = runViewModelTest { fixture ->
        val books = CountingBookRepository(fixture.books)
        val viewModel = createViewModel(books)
        write(viewModel, "  달빛 서재 ", "   ")
        assertFalse(viewModel.uiState.value.canSave)
        viewModel.onAddClick()

        write(viewModel, "  달빛 서재 ", " 홍길동 ")
        type(viewModel.uiState.value.fields.publisher, " 민음사 ")
        type(viewModel.uiState.value.fields.pageCount, "240")
        assertTrue(viewModel.uiState.value.canSave)
        viewModel.onAddClick()
        save(viewModel)

        val saved = books.addedBooks.single()
        assertEquals("달빛 서재", saved.title)
        assertEquals("홍길동", saved.author)
        assertEquals("민음사", saved.publisher)
        assertEquals(240, saved.pageCount)
        assertEquals(BookSource.MANUAL, saved.source)
        assertEquals(CoverColor.DEFAULT_MANUAL, saved.coverColor)
        assertEquals(saved.id, viewModel.uiState.value.addedBookId)
    }

    @Test
    fun sameBookWarning_excludesOwnId_andClearsWhenEdited() = runViewModelTest { fixture ->
        val handle = SavedStateHandle(mapOf("bookId" to "own"))
        fixture.books.addBook(sampleNewBook("own", title = "데미안", author = "헤르만 헤세"))
        val viewModel = createViewModel(fixture.books, handle = handle)

        write(viewModel, "데미안", "헤르만 헤세")
        assertNull(viewModel.uiState.value.sameBook)

        fixture.books.addBook(
            sampleNewBook("other", title = "데미안", author = "헤르만 헤세")
                .copy(publisher = "민음사"),
        )
        repeat(3) { index ->
            fixture.quotes.addQuotes("other", listOf(sampleNewQuote("quote$index")))
        }
        settle()
        val sameBook = viewModel.uiState.value.sameBook!!
        assertEquals("other", sameBook.bookId)
        assertEquals(3, sameBook.quoteCount)

        type(viewModel.uiState.value.fields.title, "데미안 2")
        assertNull(viewModel.uiState.value.sameBook)
    }

    @Test
    fun filledFromSearch_hasNoColorCover_andKeepsLibraryData() = runViewModelTest { fixture ->
        val books = CountingBookRepository(fixture.books)
        val viewModel = createViewModel(books)

        fillWith(viewModel)
        assertTrue(viewModel.uiState.value.isCoverFetched)
        assertNull(viewModel.uiState.value.coverColor)
        assertEquals("민음사", viewModel.uiState.value.fields.publisher.text.toString())
        assertEquals("", viewModel.uiState.value.fields.pageCount.text.toString())

        save(viewModel)
        val saved = books.addedBooks.single()
        assertEquals(BookSource.LIBRARY, saved.source)
        assertEquals(plague.isbn13, saved.isbn13)
        assertEquals(plague.coverUrl, saved.coverUrl)
        assertEquals(2011, saved.publishYear)
        assertNull(saved.coverColor)
    }

    @Test
    fun fetchedCover_isShownOnlyWhenTheLibraryHasOne() = runViewModelTest { fixture ->
        val withCover = createViewModel(fixture.books)
        fillWith(withCover)
        assertEquals(
            BookCoverImage.Library(plague.coverUrl!!),
            withCover.uiState.value.coverImage,
        )
        withCover.useColorCover()
        assertNull(withCover.uiState.value.coverImage)

        val withoutCover = createViewModel(
            fixture.books,
            search = FakeSearchRepository(
                outcome = { BookSearchOutcome.Found(listOf(plague.copy(coverUrl = null))) },
            ),
        )
        fillWith(withoutCover)
        assertTrue(withoutCover.uiState.value.isCoverFetched)
        assertNull(withoutCover.uiState.value.coverImage)
    }

    @Test
    fun filledThenTitleEdited_dropsLibraryData_andColorButtonPicksDefault() =
        runViewModelTest { fixture ->
            val books = CountingBookRepository(fixture.books)
            val viewModel = createViewModel(books)
            fillWith(viewModel)

            viewModel.useColorCover()
            assertEquals(CoverColor.DEFAULT_MANUAL, viewModel.uiState.value.coverColor)
            assertFalse(viewModel.uiState.value.isCoverFetched)

            type(viewModel.uiState.value.fields.title, "페스트 개정판")
            save(viewModel)

            val saved = books.addedBooks.single()
            assertEquals(BookSource.MANUAL, saved.source)
            assertNull(saved.isbn13)
            assertNull(saved.description)
            assertNull(saved.coverUrl)
            assertNull(saved.publishYear)
            assertEquals(CoverColor.DEFAULT_MANUAL, saved.coverColor)
        }

    @Test
    fun colorCoverButton_keepsLibraryDataButDropsCoverUrl() = runViewModelTest { fixture ->
        val books = CountingBookRepository(fixture.books)
        val viewModel = createViewModel(books)
        fillWith(viewModel)

        viewModel.useColorCover()
        save(viewModel)

        val saved = books.addedBooks.single()
        assertEquals(BookSource.LIBRARY, saved.source)
        assertEquals(plague.isbn13, saved.isbn13)
        assertEquals(plague.publishYear, saved.publishYear)
        assertNull(saved.coverUrl)
        assertEquals(CoverColor.DEFAULT_MANUAL, saved.coverColor)
    }

    @Test
    fun leaveDialog_onlyWhenChangedFromInitialValues() = runViewModelTest { fixture ->
        val viewModel = createViewModel(fixture.books, initialTitle = "달빛 서재")
        assertEquals("달빛 서재", viewModel.uiState.value.fields.title.text.toString())
        assertFalse(viewModel.uiState.value.isDirty)
        assertTrue(viewModel.onBackClick())

        viewModel.pickCoverColor(CoverColor(0x71332D))
        settle()
        assertTrue(viewModel.uiState.value.isDirty)
        assertFalse(viewModel.onBackClick())
        assertTrue(viewModel.uiState.value.isLeaveDialogShown)
        viewModel.dismissLeaveDialog()

        viewModel.pickCoverColor(CoverColor.DEFAULT_MANUAL)
        settle()
        assertFalse(viewModel.uiState.value.isDirty)
    }

    @Test
    fun formColorSheetsAndDialog_surviveRestore() = runViewModelTest { fixture ->
        val handle = SavedStateHandle()
        val viewModel = createViewModel(fixture.books, handle = handle)
        fillWith(viewModel)
        type(viewModel.uiState.value.fields.pageCount, "100")
        viewModel.openColorSheet()
        viewModel.onBackClick()
        settle()
        val bookId = handle.get<String>("bookId")

        val books = CountingBookRepository(fixture.books)
        val restored = createViewModel(books, handle = handle)
        with(restored.uiState.value) {
            assertEquals("페스트", fields.title.text.toString())
            assertEquals("100", fields.pageCount.text.toString())
            assertEquals(BookRegisterSheet.Color, sheet)
            assertTrue(isLeaveDialogShown)
            assertTrue(isCoverFetched)
        }
        save(restored)
        val saved = books.addedBooks.single()
        assertEquals(bookId, saved.id)
        assertEquals(plague.isbn13, saved.isbn13)
    }
}
