package com.project.inkling.data.repository

import com.project.inkling.domain.BookSearchOutcome

// 도서관 API를 붙이기 전까지 출시 빌드가 검색되는 것처럼 보이지 않게 한다.
class UnavailableBookSearchRepository : BookSearchRepository {
    override suspend fun search(query: String): BookSearchOutcome = BookSearchOutcome.Unavailable
}
