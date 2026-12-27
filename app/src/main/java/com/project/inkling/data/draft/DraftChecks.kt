package com.project.inkling.data.draft

import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.domain.Quote
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

// 조회에 실패한 것은 지워진 것으로 보지 않는다.
internal suspend fun BookRepository.isMissing(bookId: String): Boolean =
    lookUp(onFailure = false) { getBook(bookId) == null }

internal suspend fun BookRepository.isSaved(bookId: String): Boolean =
    lookUp(onFailure = false) { getBook(bookId) != null }

// 미리 정한 id로 이미 저장된 문장을 찾는다.
internal suspend fun QuoteRepository.findSaved(quoteIds: List<String>): List<Quote> =
    lookUp(onFailure = emptyList()) {
        quoteIds.mapNotNull { quoteId -> observeQuote(quoteId).first()?.quote }
    }

private inline fun <T> lookUp(onFailure: T, search: () -> T): T = try {
    search()
} catch (exception: CancellationException) {
    throw exception
} catch (_: Exception) {
    onFailure
}
