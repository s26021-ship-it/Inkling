package com.project.inkling.data.repository

import com.project.inkling.domain.Book
import com.project.inkling.domain.DailyPick
import com.project.inkling.domain.Quote

data class InitialRecords(
    val books: List<Book> = emptyList(),
    val quotes: List<Quote> = emptyList(),
    val dailyPicks: List<DailyPick> = emptyList(),
)

// DB를 처음 만들 때와 메모리 저장소의 처음 내용이다. debug는 견본, release는 빈 값을 준다.
interface InitialRecordsProvider {
    // 처음 넣어 둘 기록을 만든다.
    fun createInitialRecords(): InitialRecords
}
