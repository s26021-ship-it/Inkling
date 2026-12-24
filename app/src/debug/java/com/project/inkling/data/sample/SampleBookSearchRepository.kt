package com.project.inkling.data.sample

import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.domain.BookSearchOutcome
import com.project.inkling.domain.BookSearchResult

// 진짜 검색이 아니다. 화면을 확인하려고 정해 둔 견본 목록 안에서만 찾는다.
class SampleBookSearchRepository : BookSearchRepository {
    override suspend fun search(query: String): BookSearchOutcome {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return BookSearchOutcome.Found(emptyList())

        return BookSearchOutcome.Found(
            SAMPLE_BOOKS.filter { sampleBook ->
                sampleBook.title.contains(trimmedQuery, ignoreCase = true) ||
                    sampleBook.author.contains(trimmedQuery, ignoreCase = true)
            },
        )
    }

    private companion object {
        val SAMPLE_BOOKS = listOf(
            BookSearchResult(
                title = "데미안",
                author = "헤르만 헤세",
                publisher = "민음사",
                publishYear = 2000,
                pageCount = 240,
            ),
            BookSearchResult(
                title = "데미안",
                author = "헤르만 헤세",
                publisher = "문학동네",
                publishYear = 2013,
            ),
            BookSearchResult(
                title = "데미안 (영문판)",
                author = "Hermann Hesse",
                publisher = "Penguin",
                publishYear = 2017,
            ),
            BookSearchResult(
                title = "페스트",
                author = "알베르 카뮈",
                publisher = "민음사",
                publishYear = 2011,
            ),
            BookSearchResult(
                title = "페스트",
                author = "알베르 카뮈",
                publisher = "열린책들",
                publishYear = 2014,
            ),
            BookSearchResult(
                title = "페스트",
                author = "알베르 카뮈",
                publisher = "문학동네",
                publishYear = 2015,
            ),
        )
    }
}
