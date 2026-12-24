package com.project.inkling.data.repository

import com.project.inkling.domain.BookSearchOutcome

interface BookSearchRepository {
    // 제목이나 저자로 책을 찾는다.
    suspend fun search(query: String): BookSearchOutcome
}
