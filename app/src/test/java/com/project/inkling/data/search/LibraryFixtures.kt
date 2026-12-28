package com.project.inkling.data.search

import com.project.inkling.domain.BookSearchResult

/** 실제로 받은 응답의 견본. 형식은 docs/API_NOTES.md에 있다. */
internal fun librarySample(name: String): String =
    checkNotNull(LibraryFixtures::class.java.getResource("/library/$name.json")).readText()

private object LibraryFixtures

internal fun result(title: String, isbn: String? = null) =
    BookSearchResult(title, "저자", isbn13 = isbn)

/** 메모리에 두는 캐시 표. [isFailing]이면 모든 함수가 실패한다. */
internal class FakeSearchPageDao : SearchPageDao {
    val rows = mutableListOf<SearchPageEntity>()
    var isFailing = false

    override suspend fun find(query: String, field: String, page: Int): SearchPageEntity? {
        check(!isFailing)
        return rows.firstOrNull { it.query == query && it.field == field && it.page == page }
    }

    override suspend fun upsert(entity: SearchPageEntity) {
        check(!isFailing)
        rows.removeAll {
            it.query == entity.query && it.field == entity.field && it.page == entity.page
        }
        rows += entity
    }

    override suspend fun deleteOutside(cutoff: Long, now: Long) {
        rows.removeAll { it.savedAt !in cutoff..now }
    }

    override suspend fun keepLatestQueries(maxQueryCount: Int) {
        val latest = rows.groupBy { it.query }.entries
            .sortedByDescending { (_, pages) -> pages.maxOf { it.savedAt } }
            .take(maxQueryCount)
            .map { it.key }
        rows.removeAll { it.query !in latest }
    }

    override suspend fun deleteAll() {
        check(!isFailing)
        rows.clear()
    }
}
