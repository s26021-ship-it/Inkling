package com.project.inkling.ui.bookshelf.add

import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.domain.BookSearchResult
import kotlinx.coroutines.withTimeoutOrNull

private const val SAVE_WAIT_MILLIS = 2_000L

/** 담기 직전의 보완. 늦거나 실패하면 받은 것을 돌려준다. 기본 이미지로 확인한 주소는 뺀다. */
internal suspend fun BookSearchRepository.supplementWithin(
    result: BookSearchResult,
): BookSearchResult = withTimeoutOrNull(SAVE_WAIT_MILLIS) { supplement(result, isSaving = true) }
        ?: withoutKnownPlaceholder(result)
