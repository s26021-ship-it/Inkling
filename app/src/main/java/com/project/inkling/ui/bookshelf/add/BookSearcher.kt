package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.domain.BookSearchOutcome
import com.project.inkling.domain.BookSearchResult
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * 검색 입력을 따라 책을 찾는다. 두 글자 이상 입력하고 0.4초 멈추면 요청하고, 키보드의 검색 키는 바로 요청한다.
 * 요청은 한 번에 하나만 살아 있어 늦게 온 이전 답이 새 결과를 덮지 않는다.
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

    private val answer = MutableStateFlow<Answer?>(null)
    private var requestJob: Job? = null
    private var requestedQuery: String? = null
    private var startedQuery: String? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<BookSearchState> = answer.flatMapLatest(::toSearchState)

    fun start() {
        coroutineScope.launch {
            snapshotFlow { queryState.text.toString().trim() }.collect(::onQueryChanged)
        }
    }

    fun submit() {
        val query = queryState.text.toString().trim()
        if (query.isEmpty()) return
        val isHandled = query == requestedQuery && query == startedQuery &&
            (requestJob?.isActive == true || answer.value?.outcome is BookSearchOutcome.Found)
        if (isHandled) return

        requestJob?.cancel()
        requestedQuery = query
        requestJob = coroutineScope.launch { request(query) }
    }

    private fun onQueryChanged(query: String) {
        if (query == requestedQuery) return

        requestJob?.cancel()
        startedQuery = null
        // 다른 검색어의 "결과 없음"은 바로 치운다. 책 목록은 새 답이 올 때까지 둔다.
        val shown = answer.value
        if (shown != null && shown.query != query && !shown.hasBooks) answer.value = null

        if (query.length < MIN_QUERY_LENGTH) {
            requestedQuery = null
            answer.value = null
            return
        }
        requestedQuery = query
        requestJob = coroutineScope.launch {
            delay(DEBOUNCE_MILLIS)
            request(query)
        }
    }

    private suspend fun request(query: String) {
        startedQuery = query
        val outcome = searchRepository.search(query)
        // 취소를 따르지 않는 구현이 늦게 돌려줘도 버린다.
        currentCoroutineContext().ensureActive()
        answer.value = Answer(query, outcome)
    }

    private fun toSearchState(shown: Answer?): Flow<BookSearchState> {
        if (shown == null) return flowOf(BookSearchState.Idle)
        return when (val outcome = shown.outcome) {
            BookSearchOutcome.Unavailable -> flowOf(BookSearchState.Unavailable(shown.query))

            is BookSearchOutcome.Found -> if (outcome.books.isEmpty()) {
                flowOf(BookSearchState.NoResults(shown.query))
            } else {
                // 결과와 "책장에 있음"이 어긋나지 않게 같은 흐름에서 짝짓는다.
                val foundBooks = withIds(outcome.books)
                bookRepository.observeShelfMatches(outcome.books).map { matches ->
                    BookSearchState.Results(
                        query = shown.query,
                        books = foundBooks.mapIndexed { index, found ->
                            found.copy(shelfBookId = matches[index])
                        },
                    )
                }
            }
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

    private data class Answer(val query: String, val outcome: BookSearchOutcome) {
        val hasBooks: Boolean
            get() = outcome is BookSearchOutcome.Found && outcome.books.isNotEmpty()
    }

    private companion object {
        const val KEY_ID_SEED = "searchIdSeed"
        const val MIN_QUERY_LENGTH = 2
        const val DEBOUNCE_MILLIS = 400L
    }
}
