package com.project.inkling.ui.bookshelf.add

/** 책 추가 화면에서 사용자가 한 일. */
sealed interface BookAddEvent {
    data object Back : BookAddEvent

    data object Search : BookAddEvent

    data object RetrySearch : BookAddEvent

    /** 검색 결과의 끝에 가까워졌다. */
    data object ResultsEndReach : BookAddEvent

    /** 검색 결과 한 줄이 보였다. */
    data class ResultShow(val foundBookId: String) : BookAddEvent

    /** 검색 결과의 "추가"나 "선택". */
    data class BookAction(val foundBookId: String) : BookAddEvent

    data class ShelfBookClick(val bookId: String) : BookAddEvent

    data class Register(val initialTitle: String) : BookAddEvent

    data class ToastDismiss(val toastId: Long) : BookAddEvent
}
