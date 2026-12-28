package com.project.inkling.ui.bookshelf.list

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.domain.Book
import com.project.inkling.domain.BookSort
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.bookshelf.applySnapshots
import com.project.inkling.ui.bookshelf.collect
import com.project.inkling.ui.bookshelf.viewModelTest
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookListViewModelTest {
    private val handle = SavedStateHandle()

    private fun BookListViewModel.content() = uiState.value as BookListUiState.Content

    @Test
    fun emptyShelf_isEmptyState() = viewModelTest {
        val fixture = RecordTestFixture(backgroundScope)
        val viewModel = BookListViewModel(handle, fixture.books)
        assertEquals(BookListUiState.Loading, viewModel.uiState.value)
        collect(viewModel.uiState)

        assertEquals(BookListUiState.Empty, viewModel.uiState.value)
    }

    @Test
    fun queryAndStatusWithoutMatch_keepsContentWithNoBooks() = viewModelTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("데미안"))
        val viewModel = BookListViewModel(handle, fixture.books)
        collect(viewModel.uiState)

        viewModel.content().query.setTextAndPlaceCursorAtEnd("없는 책")
        applySnapshots()

        assertEquals(0, viewModel.content().books.size)
        assertEquals(1, viewModel.content().bookCount)
        assertEquals("없는 책", handle.get<String>("query"))
    }

    @Test
    fun filterAndSort_areAppliedAndSaved() = viewModelTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("b"))
        fixture.books.addBook(sampleNewBook("a").copy(status = ReadingStatus.READING))
        val viewModel = BookListViewModel(handle, fixture.books)
        collect(viewModel.uiState)

        assertEquals(BookSort.RATING_HIGH, viewModel.content().sort)
        viewModel.onSortSelected(BookSort.TITLE)
        assertEquals(listOf("a", "b"), viewModel.content().books.map(BookListItem::id))
        viewModel.onStatusFilterSelected(ReadingStatus.READING)
        assertEquals(listOf("a"), viewModel.content().books.map(BookListItem::id))

        val restored = BookListViewModel(handle, fixture.books)
        collect(restored.uiState)
        assertEquals(BookSort.TITLE, restored.content().sort)
        assertEquals(ReadingStatus.READING, restored.content().statusFilter)
    }

    @Test
    fun showAll_clearsQueryAndStatusAndKeepsSort() = viewModelTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("b"))
        fixture.books.addBook(sampleNewBook("a").copy(status = ReadingStatus.READING))
        val viewModel = BookListViewModel(handle, fixture.books)
        collect(viewModel.uiState)
        viewModel.onSortSelected(BookSort.TITLE)
        viewModel.onStatusFilterSelected(ReadingStatus.WANT)
        viewModel.content().query.setTextAndPlaceCursorAtEnd("없는 책")
        applySnapshots()
        assertEquals(0, viewModel.content().books.size)

        viewModel.onShowAllClick()

        // 검색어를 저장하는 흐름을 기다리지 않아도 바로 전체 책이 나온다.
        assertEquals(listOf("a", "b"), viewModel.content().books.map(BookListItem::id))
        applySnapshots()
        assertEquals("", viewModel.content().query.text.toString())
        assertNull(viewModel.content().statusFilter)
        assertEquals(BookSort.TITLE, viewModel.content().sort)
        assertEquals("", handle.get<String>("query"))
        assertEquals("", handle.get<String>("status"))
        assertEquals(BookSort.TITLE.name, handle.get<String>("sort"))
    }

    @Test
    fun coverColor_isUsedForEveryBookThatHasOne() = viewModelTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(
            sampleNewBook("manual").copy(
                source = BookSource.MANUAL,
                coverColor = CoverColor.DEFAULT_MANUAL,
            ),
        )
        // 검색한 책도 색 표지로 바꿔 담을 수 있다.
        fixture.books.addBook(
            sampleNewBook("colored").copy(coverColor = CoverColor.DEFAULT_MANUAL),
        )
        fixture.books.addBook(sampleNewBook("library").copy(coverUrl = "url"))
        val viewModel = BookListViewModel(handle, fixture.books)
        collect(viewModel.uiState)

        val books = viewModel.content().books.associateBy(BookListItem::id)
        assertEquals(CoverColor.DEFAULT_MANUAL, books.getValue("manual").coverColor)
        assertEquals(CoverColor.DEFAULT_MANUAL, books.getValue("colored").coverColor)
        assertNull(books.getValue("library").coverColor)
        assertNull(books.getValue("colored").coverImage)
        // 표지 파일을 저장하기 전에는 도서관 주소로 보여 준다.
        assertEquals(BookCoverImage.Library("url"), books.getValue("library").coverImage)
    }

    @Test
    fun savedCover_isShownFromTheFile() = viewModelTest {
        val book = Book(
            id = "book",
            title = "데미안",
            author = "헤르만 헤세",
            source = BookSource.LIBRARY,
            coverUrl = "url",
            coverFile = "cover.jpg",
            status = ReadingStatus.WANT,
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH,
        )
        val fixture = RecordTestFixture(backgroundScope, InitialRecords(books = listOf(book)))
        val viewModel = BookListViewModel(handle, fixture.books)
        collect(viewModel.uiState)

        assertEquals(
            BookCoverImage.Stored("cover.jpg", libraryUrl = "url"),
            viewModel.content().books.single().coverImage,
        )
    }
}
