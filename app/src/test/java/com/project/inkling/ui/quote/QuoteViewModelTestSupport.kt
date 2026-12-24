package com.project.inkling.ui.quote

import androidx.compose.runtime.snapshots.Snapshot
import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.domain.Book
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.Quote
import com.project.inkling.domain.ReadingStatus
import java.time.Instant
import kotlin.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
internal fun runViewModelTest(testBody: suspend TestScope.() -> Unit) = runTest {
    Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
    try {
        testBody()
    } finally {
        Dispatchers.resetMain()
    }
}

// 화면 밖에서 바꾼 입력 칸의 값을 snapshotFlow에 알린다.
@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.settle() {
    Snapshot.sendApplyNotifications()
    runCurrent()
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.pass(duration: Duration) {
    advanceTimeBy(duration)
    runCurrent()
}

internal fun testBook(id: String, title: String = id) = Book(
    id = id,
    title = title,
    author = "저자",
    source = BookSource.LIBRARY,
    status = ReadingStatus.READING,
    createdAt = Instant.parse("2026-01-01T00:00:00Z"),
    updatedAt = Instant.parse("2026-01-01T00:00:00Z"),
)

internal fun testQuote(
    id: String,
    bookId: String = "book",
    createdAt: String = "2026-12-01T00:00:00Z",
    page: Int? = null,
    thought: String? = null,
) = Quote(
    id = id,
    bookId = bookId,
    text = "문장 $id",
    page = page,
    thought = thought,
    thoughtAt = thought?.let { Instant.parse(createdAt) },
    createdAt = Instant.parse(createdAt),
    updatedAt = Instant.parse(createdAt),
)

internal fun TestScope.fixtureOf(
    vararg quotes: Quote,
    books: List<Book> = listOf(testBook("book"), testBook("other")),
) = RecordTestFixture(backgroundScope, InitialRecords(books = books, quotes = quotes.toList()))
