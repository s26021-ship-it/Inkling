package com.project.inkling.data.repository

import com.project.inkling.domain.BookSource
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.NewBook
import com.project.inkling.domain.NewQuote
import java.time.Instant
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.toJavaDuration
import kotlinx.coroutines.CoroutineScope

class FakeCurrentTime(
    var instant: Instant = Instant.parse("2026-12-23T03:00:00Z"),
    var currentZone: ZoneId = ZoneId.of("Asia/Seoul"),
) : CurrentTime {
    override fun now(): Instant = instant

    override fun zone(): ZoneId = currentZone

    fun advanceBy(duration: Duration) {
        instant += duration.toJavaDuration()
    }
}

class RecordTestFixture(
    applicationScope: CoroutineScope,
    initialRecords: InitialRecords = InitialRecords(),
) {
    val time = FakeCurrentTime()
    private val recordStore = InMemoryRecordStore(
        initialRecordsProvider = object : InitialRecordsProvider {
            override fun createInitialRecords() = initialRecords
        },
        applicationScope = applicationScope,
    )
    val books: BookRepository = InMemoryBookRepository(recordStore, time)
    val quotes: QuoteRepository = InMemoryQuoteRepository(recordStore, time)
    val settings: SettingsRepository = InMemorySettingsRepository(recordStore)
    val records: RecordsRepository = InMemoryRecordsRepository(recordStore)
}

fun sampleNewBook(
    id: String,
    title: String = id,
    author: String = "저자",
) = NewBook(
    id = id,
    title = title,
    author = author,
    source = BookSource.LIBRARY,
)

fun sampleNewQuote(
    id: String,
    page: Int? = null,
    thought: String? = null,
) = NewQuote(
    id = id,
    text = "문장 $id",
    page = page,
    thought = thought,
)
