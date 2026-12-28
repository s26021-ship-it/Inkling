package com.project.inkling.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.cover.coverImage
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.DailyQuoteState
import com.project.inkling.domain.QuoteWithBook
import com.project.inkling.ui.format.toLocalDate
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    private val quoteRepository: QuoteRepository,
    private val bookRepository: BookRepository,
    private val currentTime: CurrentTime,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private var otherQuoteJob: Job? = null

    // 올해와 오늘은 구독할 때마다 다시 계산한다.
    val uiState: StateFlow<HomeUiState> = flow {
        val year = currentTime.today().year
        emitAll(
            combine(
                observeCardQuote(),
                bookRepository.observeFinishedCount(year),
                quoteRepository.observeQuoteCount(),
                quoteRepository.observeRecentQuotes(RECENT_QUOTE_LIMIT),
            ) { dailyQuote, finishedBookCount, quoteCount, recentQuotes ->
                if (quoteCount == 0) {
                    HomeUiState.Empty
                } else {
                    HomeUiState.Content(
                        dailyQuote = dailyQuote,
                        finishedBookCount = finishedBookCount,
                        quoteCount = quoteCount,
                        recentQuotes = recentQuotes.map { it.toHomeQuote() },
                    )
                }
            },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = HomeUiState.Loading,
    )

    // 카드의 문장만 다음 문장으로 바꾼다. 오늘의 문장 기록은 그대로다.
    fun onOtherQuoteClick() {
        val card = (uiState.value as? HomeUiState.Content)?.dailyQuote ?: return
        if (otherQuoteJob?.isActive == true) return
        otherQuoteJob = viewModelScope.launch {
            val nextQuote = quoteRepository.nextQuote(card.quote.id) ?: return@launch
            savedStateHandle[KEY_OTHER_QUOTE] =
                arrayListOf(card.date.toString(), nextQuote.quote.id)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeCardQuote(): Flow<DailyQuoteCardState?> {
        val otherQuote = savedStateHandle
            .getStateFlow<ArrayList<String>?>(KEY_OTHER_QUOTE, null)
            .flatMapLatest { pick ->
                if (pick == null) {
                    flowOf(null)
                } else {
                    val (pickedOn, quoteId) = pick
                    quoteRepository.observeQuote(quoteId).map { quote ->
                        quote?.let { LocalDate.parse(pickedOn) to it }
                    }
                }
            }
        return combine(quoteRepository.observeDailyQuote(), otherQuote) { daily, other ->
            if (daily !is DailyQuoteState.Shown) return@combine null
            // 날짜가 바뀌었거나 고른 문장이 지워지면 오늘의 문장으로 돌아간다.
            val quote = other?.takeIf { (pickedOn, _) -> pickedOn == daily.date }?.second
                ?: daily.quote
            DailyQuoteCardState(date = daily.date, quote = quote.toHomeQuote())
        }
    }

    private fun QuoteWithBook.toHomeQuote() = HomeQuote(
        id = quote.id,
        text = quote.text,
        bookTitle = book.title,
        author = book.author,
        coverColor = book.coverColor,
        coverImage = book.coverImage,
        page = quote.page,
        savedDate = quote.createdAt.toLocalDate(currentTime.zone()),
    )

    private companion object {
        const val KEY_OTHER_QUOTE = "home_other_quote"
        const val RECENT_QUOTE_LIMIT = 2
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
