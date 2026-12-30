package com.project.inkling.data.repository

import com.project.inkling.domain.BookSearchOutcome

// 프록시 주소 없이 빌드한 앱이 검색되는 것처럼 보이지 않게 한다.
class UnavailableBookSearchRepository : BookSearchRepository {
    override suspend fun search(query: String): BookSearchOutcome = BookSearchOutcome.Unavailable
}
