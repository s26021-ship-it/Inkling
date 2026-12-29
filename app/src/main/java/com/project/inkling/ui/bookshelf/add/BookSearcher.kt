package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.domain.BookSearchCursor
import com.project.inkling.domain.BookSearchFailure
import com.project.inkling.domain.BookSearchResult
import com.project.inkling.domain.withoutKnownBooks
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 검색 입력을 따라 책을 찾는다. 두 글자 이상 입력하고 0.4초 멈추면 요청하고, 키보드의 검색 키는 바로 요청한다.
 * 요청은 한 번에 하나만 살아 있어 늦게 온 이전 답이 새 결과를 덮지 않는다. 다음 쪽은 보이는 줄 뒤에만 붙인다.
 */
internal class BookSearcher(
    private val queryState: TextFieldState,
    private val coroutineScope: CoroutineScope,
    private val searchRepository: BookSearchRepository,
    private val bookRepository: BookRepository,
    savedStateHandle: SavedStateHandle,
) {
    // 같은 책의 id가 다시 검색하거나 화면이 복원돼도 같도록 화면마다 한 번 정한다.
    private val idSeed: String = savedStateHandle.get<String>(KEY_ID_SEED)
        ?: UUID.randomUUID().toString().also { savedStateHandle[KEY_ID_SEED] = it }

    private val shown = MutableStateFlow<Shown?>(null)
    private var requestJob: Job? = null
    private var nextPageJob: Job? = null
    private var requestedQuery: String? = null
    private var startedQuery: String? = null

    // 받은 목록은 그대로 두고, 표지를 채운 결과만 책 id로 따로 둔다.
    private val supplemented = MutableStateFlow<Map<String, BookSearchResult>>(emptyMap())
    private val requestedIds = mutableSetOf<String>()
    private var listedBooks: Map<String, BookSearchResult> = emptyMap()
    private var supplementJob = newSupplementJob()
    private var supplementRound = 0

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<BookSearchState> = shown.flatMapLatest(::toSearchState)

    fun start() {
        coroutineScope.launch {
            snapshotFlow { currentQuery() }.collect(::onQueryChanged)
        }
    }

    fun submit() {
        val query = currentQuery()
        if (query.isEmpty()) return
        val isRequesting = requestJob?.isActive == true || nextPageJob?.isActive == true
        val isAnswered = (shown.value as? Answer)?.let { it.failure == null || it.hasBooks } == true
        val isHandled = query == requestedQuery && query == startedQuery &&
            (isRequesting || isAnswered)
        if (isHandled) return

        cancelRequests()
        requestedQuery = query
        requestJob = coroutineScope.launch { request(query) }
    }

    /** 목록의 끝에 가까워졌다. 실패한 뒤에는 [retry]를 누를 때까지 더 받지 않는다. */
    fun loadNextPage() {
        val answer = shown.value as? Answer ?: return
        if (answer.next != null && answer.failure == null) requestNextPage(answer)
    }

    /** 받지 못한 쪽부터 다시 받는다. */
    fun retry() {
        val answer = shown.value as? Answer ?: return
        if (answer.failure != null) requestNextPage(answer)
    }

    /** 목록에 보인 책이다. 도서관에 표지가 없거나 기본 이미지면 표지와 책 소개를 채운다. */
    fun supplement(foundBookId: String) {
        val result = listedBooks[foundBookId] ?: return
        if (!requestedIds.add(foundBookId)) return
        coroutineScope.launch(supplementJob) {
            val answer = searchRepository.supplement(result)
            currentCoroutineContext().ensureActive()
            if (answer != result) supplemented.update { it + (foundBookId to answer) }
        }
    }

    private fun newSupplementJob() = SupervisorJob(coroutineScope.coroutineContext[Job])

    private fun cancelSupplements() {
        supplementJob.cancel()
        supplementJob = newSupplementJob()
    }

    // 새 답의 줄이 다시 요청할 수 있게 차수를 올린다. 채운 책은 다시 요청하지 않는다.
    private fun startSupplementRound(results: List<BookSearchResult>): Int {
        val ids = withIds(results).mapTo(mutableSetOf()) { it.id }
        supplemented.update { books -> books.filterKeys(ids::contains) }
        requestedIds.clear()
        requestedIds += supplemented.value.keys
        return ++supplementRound
    }

    private fun currentQuery(): String = queryState.text.toString().trim()

    private fun onQueryChanged(query: String) {
        if (query == requestedQuery) return

        cancelRequests()
        startedQuery = null
        // 다른 검색어의 "결과 없음"은 바로 치운다. 책 목록은 새 답이 올 때까지 둔다.
        val previous = shown.value
        if (previous != null && previous.query != query && !previous.hasBooks) shown.value = null

        if (query.length < MIN_QUERY_LENGTH) {
            cancelSupplements()
            requestedQuery = null
            shown.value = null
            return
        }
        requestedQuery = query
        requestJob = coroutineScope.launch {
            delay(DEBOUNCE_MILLIS)
            request(query)
        }
    }

    private fun cancelRequests() {
        requestJob?.cancel()
        nextPageJob?.cancel()
    }

    private suspend fun request(query: String) {
        startedQuery = query
        // 다른 검색어를 찾기 시작하면 앞 검색어의 보완은 필요 없다.
        if (shown.value?.query != query) cancelSupplements()
        if (shown.value?.hasBooks != true) shown.value = Searching(query)
        val page = searchRepository.searchPage(query)
        // 취소를 따르지 않는 구현이 늦게 돌려줘도 버린다.
        currentCoroutineContext().ensureActive()
        // 차수를 답에 담아야 앞과 같은 답도 새 상태로 나간다.
        val round = startSupplementRound(page.books)
        shown.value = Answer(query, page.books, page.next, page.failure, round)
    }

    private fun requestNextPage(answer: Answer) {
        // 새 검색어를 치는 동안 남아 있는 옛 목록에는 이어 붙이지 않는다.
        val isCurrent = answer.query == currentQuery() && answer.query == requestedQuery
        val isRequesting = requestJob?.isActive == true || nextPageJob?.isActive == true
        if (!isCurrent || isRequesting) return

        nextPageJob = coroutineScope.launch {
            if (!answer.hasBooks) shown.value = Searching(answer.query)
            var latest = answer
            // 모두 이미 보이는 책이면 목록이 그대로라 스크롤 신호가 다시 오지 않는다.
            for (attempt in 1..MAX_PAGES_AT_ONCE) {
                latest = withNextPage(latest)
                val hasNewBooks = latest.books.size > answer.books.size
                if (hasNewBooks || latest.next == null || latest.failure != null) break
            }
            shown.value = latest
        }
    }

    private suspend fun withNextPage(answer: Answer): Answer {
        val page = searchRepository.searchPage(answer.query, answer.next)
        currentCoroutineContext().ensureActive()
        return answer.copy(
            books = answer.books + withoutKnownBooks(page.books, known = answer.books),
            next = page.next,
            failure = page.failure,
        )
    }

    private fun toSearchState(shown: Shown?): Flow<BookSearchState> = when (shown) {
        null -> flowOf(BookSearchState.Idle)
        is Searching -> flowOf(BookSearchState.Searching(shown.query))
        is Answer -> if (shown.hasBooks) toResults(shown) else flowOf(toEmptyState(shown))
    }

    private fun toEmptyState(answer: Answer): BookSearchState = when (answer.failure) {
        null -> BookSearchState.NoResults(answer.query)
        BookSearchFailure.UNAVAILABLE -> BookSearchState.Unavailable(answer.query)
        BookSearchFailure.OFFLINE, BookSearchFailure.OTHER ->
            BookSearchState.Failed(answer.query, answer.failure)
    }

    // 결과와 "책장에 있음"이 어긋나지 않게 같은 흐름에서 짝짓는다.
    private fun toResults(answer: Answer): Flow<BookSearchState> {
        // id는 몇 번째로 겹친 책인지로 구분하므로 쪽마다가 아니라 받은 목록 전체에 매긴다.
        val foundBooks = withIds(answer.books)
        listedBooks = foundBooks.associate { it.id to it.result }
        return combine(
            bookRepository.observeShelfMatches(answer.books),
            supplemented,
        ) { matches, supplementedBooks ->
            BookSearchState.Results(
                query = answer.query,
                books = foundBooks.mapIndexed { index, found ->
                    found.copy(
                        result = supplementedBooks[found.id] ?: found.result,
                        shelfBookId = matches[index],
                    )
                },
                supplementRound = answer.supplementRound,
                isComplete = answer.next == null && answer.failure == null,
                failure = answer.failure,
            )
        }
    }

    private fun withIds(results: List<BookSearchResult>): List<FoundBook> {
        val occurrences = mutableMapOf<String, Int>()
        return results.map { result ->
            val source = listOf(
                idSeed,
                result.title,
                result.author,
                result.publisher,
                result.publishYear,
                result.isbn13,
            ).joinToString(separator = "\u0000")
            // id에 넣는 값이 같은 결과가 여러 개여도 목록의 키가 겹치지 않게 몇 번째인지 함께 쓴다.
            val occurrence = occurrences.getOrDefault(source, 0)
            occurrences[source] = occurrence + 1
            FoundBook(
                id = UUID.nameUUIDFromBytes("$source\u0000$occurrence".toByteArray()).toString(),
                result = result,
            )
        }
    }

    /** 지금 보여 줄 것과 그 검색어. */
    private sealed interface Shown {
        val query: String
        val hasBooks: Boolean
    }

    private data class Searching(override val query: String) : Shown {
        override val hasBooks = false
    }

    private data class Answer(
        override val query: String,
        val books: List<BookSearchResult>,
        val next: BookSearchCursor?,
        val failure: BookSearchFailure?,
        val supplementRound: Int,
    ) : Shown {
        override val hasBooks: Boolean
            get() = books.isNotEmpty()
    }

    private companion object {
        const val KEY_ID_SEED = "searchIdSeed"
        const val MIN_QUERY_LENGTH = 2
        const val DEBOUNCE_MILLIS = 400L
        const val MAX_PAGES_AT_ONCE = 5
    }
}
