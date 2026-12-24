package com.project.inkling.data.repository

sealed interface AddBookResult {
    data object Added : AddBookResult

    // 같은 id의 책이 이미 있어 기존 값을 그대로 뒀다.
    data object AlreadyAdded : AddBookResult
}

sealed interface AddQuotesResult {
    // 이미 있던 id는 [count]에 들어가지 않는다.
    data class Added(val count: Int) : AddQuotesResult

    data object BookNotFound : AddQuotesResult
}

sealed interface UpdateResult {
    data object Updated : UpdateResult

    data object NotFound : UpdateResult
}

sealed interface UpdateQuoteResult {
    data object Updated : UpdateQuoteResult

    data object NotFound : UpdateQuoteResult

    // 옮길 책이 없어 문장을 그대로 뒀다.
    data object BookNotFound : UpdateQuoteResult
}

sealed interface SaveReviewResult {
    data object Saved : SaveReviewResult

    // 별점이 0~10 밖이다.
    data object InvalidRating : SaveReviewResult

    data object InvalidPeriod : SaveReviewResult

    data object NotFound : SaveReviewResult
}

sealed interface DeleteQuoteResult {
    // [deletionId]는 이번 삭제만 가리킨다. 되돌린 뒤 다시 지우면 값이 달라진다.
    data class Deleted(val deletionId: Long) : DeleteQuoteResult

    data object NotFound : DeleteQuoteResult
}

sealed interface DeleteResult {
    data object Deleted : DeleteResult

    data object NotFound : DeleteResult
}
