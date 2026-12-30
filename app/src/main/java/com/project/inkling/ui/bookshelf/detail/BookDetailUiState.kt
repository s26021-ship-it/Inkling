package com.project.inkling.ui.bookshelf.detail

import androidx.compose.runtime.Immutable
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.domain.BookQuoteSort
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.ReadingStatus
import java.time.LocalDate

/** 방금 저장한 문장의 id. ViewModel에 처음 한 번 넘긴다. */
data class SavedQuoteIds(val ids: List<String> = emptyList())

@Immutable
data class BookDetailBook(
    val id: String,
    val title: String,
    val author: String,
    val publisher: String?,
    val publishYear: Int?,
    val pageCount: Int?,
    val isbn: String?,
    val description: String?,
    val source: BookSource,
    val coverColor: CoverColor?,
    val status: ReadingStatus,
    val rating: Int?,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val review: String?,
    val reviewedOn: LocalDate?,
    val coverImage: BookCoverImage? = null,
)

@Immutable
data class BookDetailQuote(
    val id: String,
    val text: String,
    val page: Int?,
    val thought: String?,
    val savedOn: LocalDate,
    val isJustSaved: Boolean,
    val isSavedToday: Boolean,
)

enum class BookDetailOverlay { NONE, MORE, STATUS, DELETE_CONFIRM }

sealed interface BookDetailToast {
    val id: Long

    /** @param isOnlyEndDateFilled 이미 완독인 책의 빈 끝난 날만 채웠는지. */
    data class StatusChanged(
        override val id: Long,
        val status: ReadingStatus,
        val isOnlyEndDateFilled: Boolean = false,
    ) : BookDetailToast

    data class QuotesSaved(override val id: Long, val count: Int) : BookDetailToast
}

/** 화면을 닫아야 하는 이유. */
enum class BookDetailExit {
    /** 책을 지웠다. 책 목록으로 간다. */
    DELETED,

    /** 책이 없다. 앞 화면으로 간다. */
    GONE,
}

sealed interface BookDetailUiState {
    data object Loading : BookDetailUiState

    data class Content(
        val book: BookDetailBook,
        val quotes: List<BookDetailQuote>,
        val quoteSort: BookQuoteSort,
        val savedQuoteCount: Int,
        val isInfoExpanded: Boolean,
        val overlay: BookDetailOverlay,
        val toast: BookDetailToast?,
        val exit: BookDetailExit? = null,
    ) : BookDetailUiState

    data class Closed(val exit: BookDetailExit?) : BookDetailUiState
}
