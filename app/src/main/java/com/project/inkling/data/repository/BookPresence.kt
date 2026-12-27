package com.project.inkling.data.repository

import kotlinx.coroutines.flow.Flow

/** 설정이 "마지막에 고른 책"이 아직 책장에 있는지 확인하는 방법이다. */
interface BookPresence {
    // 책이 있는지 한 번 확인한다.
    suspend fun hasBook(bookId: String): Boolean

    // 책이 지워지거나 다시 담기는 것을 관찰한다.
    fun observeHasBook(bookId: String): Flow<Boolean>
}

class InMemoryBookPresence(
    private val recordStore: InMemoryRecordStore,
) : BookPresence {
    override suspend fun hasBook(bookId: String): Boolean {
        return bookId in recordStore.currentState.books
    }

    override fun observeHasBook(bookId: String): Flow<Boolean> {
        return recordStore.observe { recordState -> bookId in recordState.books }
    }
}
