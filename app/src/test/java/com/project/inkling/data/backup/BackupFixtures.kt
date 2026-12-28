package com.project.inkling.data.backup

internal fun sampleBook(id: String) = BackupBook(
    id = id,
    title = "제목 $id",
    author = "저자",
    source = "LIBRARY",
    status = "WANT",
    createdAt = 1,
    updatedAt = 2,
)

internal fun fullBook() = BackupBook(
    id = "b2",
    title = "제목",
    author = "저자",
    publisher = "출판사",
    isbn13 = "9780000000000",
    description = "소개",
    publishYear = 2020,
    pageCount = 300,
    source = "MANUAL",
    coverUrl = "https://example.com/cover.jpg",
    coverColor = "#1F2A44",
    status = "FINISHED",
    rating = 9,
    startDate = "2026-12-01",
    endDate = "2026-12-20",
    review = "감상",
    reviewedAt = 5,
    createdAt = 3,
    updatedAt = 4,
)

internal fun sampleQuote(id: String, bookId: String) = BackupQuote(
    id = id,
    bookId = bookId,
    text = "문장 $id",
    createdAt = 1,
    updatedAt = 1,
)

internal fun backupOf(
    books: List<BackupBook> = emptyList(),
    quotes: List<BackupQuote> = emptyList(),
    dailyPicks: List<BackupDailyPick> = emptyList(),
) = BackupFile(BackupCodec.FORMAT, BackupCodec.VERSION, books, quotes, dailyPicks)
