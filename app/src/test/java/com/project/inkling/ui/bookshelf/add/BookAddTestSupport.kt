package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.AddBookResult
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.domain.BookSearchOutcome
import com.project.inkling.domain.BookSearchResult
import com.project.inkling.domain.NewBook
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext

internal val demian = BookSearchResult("데미안", "헤르만 헤세", publisher = "민음사", publishYear = 2000)
internal val plague = BookSearchResult(
    title = "페스트",
    author = "알베르 카뮈",
    publisher = "민음사",
    publishYear = 2011,
    isbn13 = "9788937462672",
    description = "소개",
    coverUrl = "https://example.com/cover.jpg",
)

/** 요청한 검색어를 기록한다. [delays]에 있는 검색어는 취소를 무시하고 늦게 답한다. */
internal class FakeSearchRepository(
    var outcome: (String) -> BookSearchOutcome = { BookSearchOutcome.Found(listOf(demian)) },
    private val delays: Map<String, Long> = emptyMap(),
) : BookSearchRepository {
    val queries = mutableListOf<String>()
    val supplementRequests = mutableListOf<String>()
    val supplementedBooks = mutableListOf<BookSearchResult>()
    val cancelledSupplements = mutableListOf<String>()

    /** 보완에 걸리는 시간과 답. 정하지 않으면 채우지 못한 것처럼 그대로 돌려준다. */
    var supplementDelayMillis = 0L
    var supplementOf: (BookSearchResult) -> BookSearchResult = { it }

    override suspend fun supplement(
        result: BookSearchResult,
        isSaving: Boolean,
    ): BookSearchResult {
        supplementRequests += result.title
        supplementedBooks += result
        try {
            delay(supplementDelayMillis)
        } catch (exception: CancellationException) {
            cancelledSupplements += result.title
            throw exception
        }
        return supplementOf(result)
    }

    override suspend fun search(query: String): BookSearchOutcome {
        queries += query
        delays[query]?.let { delayMillis ->
            withContext(NonCancellable) { delay(delayMillis) }
        }
        return outcome(query)
    }
}

/** 저장 횟수를 세고 저장을 늦춘다. */
internal class CountingBookRepository(
    private val delegate: BookRepository,
    private val addDelayMillis: Long = 100,
) : BookRepository by delegate {
    val addedBooks = mutableListOf<NewBook>()

    override suspend fun addBook(newBook: NewBook): AddBookResult {
        addedBooks += newBook
        delay(addDelayMillis)
        return delegate.addBook(newBook)
    }
}

private val viewModels = mutableListOf<ViewModel>()

/** 테스트가 끝날 때 이 ViewModel의 코루틴을 멈춘다. 남으면 다음 테스트의 상태 알림에 깨어난다. */
internal fun <T : ViewModel> T.cancelledAfterTest(): T = also { viewModels += it }

@OptIn(ExperimentalCoroutinesApi::class)
internal fun runViewModelTest(body: suspend TestScope.(RecordTestFixture) -> Unit) = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
        body(RecordTestFixture(backgroundScope))
    } finally {
        viewModels.forEach { viewModel -> viewModel.viewModelScope.cancel() }
        viewModels.clear()
        testScheduler.runCurrent()
        Dispatchers.resetMain()
    }
}

/** 입력과 그에 따른 코루틴을 지금 시각에서 끝까지 처리한다. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.settle() {
    Snapshot.sendApplyNotifications()
    runCurrent()
    Snapshot.sendApplyNotifications()
    runCurrent()
}

internal fun BookSearchResult.withCover() = copy(
    coverUrl = "https://search1.kakaocdn.net/thumb?fname=a",
    description = "카카오 소개",
)

internal fun TestScope.type(state: TextFieldState, text: String) {
    state.setTextAndPlaceCursorAtEnd(text)
    settle()
}
