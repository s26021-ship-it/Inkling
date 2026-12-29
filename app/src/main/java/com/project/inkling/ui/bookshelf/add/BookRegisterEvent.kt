package com.project.inkling.ui.bookshelf.add

import com.project.inkling.domain.CoverColor

/** 직접 등록 화면에서 사용자가 한 일. */
sealed interface BookRegisterEvent {
    data object Back : BookRegisterEvent

    data object Leave : BookRegisterEvent

    data object KeepWriting : BookRegisterEvent

    data object ContinueDraft : BookRegisterEvent

    data object StartNewDraft : BookRegisterEvent

    data object OpenSearchSheet : BookRegisterEvent

    data object OpenColorSheet : BookRegisterEvent

    data object DismissSheet : BookRegisterEvent

    data object Search : BookRegisterEvent

    data object RetrySearch : BookRegisterEvent

    /** 검색 결과의 끝에 가까워졌다. */
    data object ResultsEndReach : BookRegisterEvent

    /** 검색 결과 한 줄이 보였다. */
    data class ResultShow(val foundBookId: String) : BookRegisterEvent

    data class ResultSelect(val foundBookId: String) : BookRegisterEvent

    data class ColorPick(val color: CoverColor) : BookRegisterEvent

    data object UseColorCover : BookRegisterEvent

    data object Add : BookRegisterEvent

    data class OpenSameBook(val bookId: String) : BookRegisterEvent
}
