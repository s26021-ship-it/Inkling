package com.project.inkling.ui.home

import androidx.compose.runtime.Immutable
import com.project.inkling.domain.CoverColor
import java.time.LocalDate

sealed interface HomeUiState {
    data object Loading : HomeUiState

    /** 모은 문장이 하나도 없다. */
    data object Empty : HomeUiState

    @Immutable
    data class Content(
        // 오늘의 문장이 삭제 대기 중이면 null이고 카드만 숨긴다.
        val dailyQuote: DailyQuoteCardState?,
        val finishedBookCount: Int,
        val quoteCount: Int,
        val recentQuotes: List<HomeQuote>,
    ) : HomeUiState
}

@Immutable
data class DailyQuoteCardState(
    val date: LocalDate,
    val quote: HomeQuote,
)

@Immutable
data class HomeQuote(
    val id: String,
    val text: String,
    val bookTitle: String,
    val author: String,
    val coverColor: CoverColor?,
    val page: Int?,
    val savedDate: LocalDate,
)
