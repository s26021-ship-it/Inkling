package com.project.inkling.data.backup

import androidx.room.withTransaction
import com.project.inkling.data.db.InklingDatabase
import com.project.inkling.data.repository.QuoteDeletions
import com.project.inkling.domain.CurrentTime

/** 실제로 더한 수. [quotes]에는 삭제 대기에서 되살린 문장도 들어간다. */
data class ImportedCounts(
    val books: Int,
    val quotes: Int,
)

/** 기록을 백업 모양으로 읽고, 백업에만 있는 기록을 DB에 더한다. */
internal class BackupRecords(
    private val database: InklingDatabase,
    private val quoteDeletions: QuoteDeletions,
    private val currentTime: CurrentTime,
) {
    private val bookDao = database.bookDao()
    private val quoteDao = database.quoteDao()
    private val dailyPickDao = database.dailyPickDao()

    suspend fun countBooks(): Int = bookDao.count()

    suspend fun read(): BackupFile {
        val (books, quotes, dailyPicks) = database.withTransaction {
            Triple(
                bookDao.findAll(),
                quoteDao.findAllVisible(),
                dailyPickDao.findAllOfVisibleQuotes(),
            )
        }
        return BackupFile(
            format = BackupCodec.FORMAT,
            version = BackupCodec.VERSION,
            books = books.map { book -> book.toBackup() },
            quotes = quotes.map { quote -> quote.toBackup() },
            dailyPicks = dailyPicks.map { pick -> pick.toBackup() },
        )
    }

    // 이미 있는 기록은 고치지 않는다. 화면을 떠나도 끝까지 더하고, 중간에 실패하면 모두 되돌린다.
    suspend fun merge(file: BackupFile): ImportedCounts = quoteDeletions.inOrderToTheEnd {
        val dailyPicks = file.dailyPicks.withoutFuture(currentTime.today())
        val quoteIdChunks = file.quotes.map(BackupQuote::id).chunked(MAX_BOUND_IDS)
        val (deletionIds, importedCounts) = database.withTransaction {
            val pendingIds = quoteIdChunks.flatMap { ids -> quoteDao.findDeletionIds(ids) }
            val restoredCount = quoteIdChunks.sumOf { ids -> quoteDao.restore(ids) }
            val addedBookCount = file.books.count { book ->
                bookDao.insertIfAbsent(book.toEntity()) != ALREADY_EXISTS
            }
            val addedQuoteCount = addNewQuotes(file.quotes, quoteIdChunks)
            // 문장이 모두 들어간 뒤라야 외래 키가 맞는다.
            dailyPicks.forEach { pick -> dailyPickDao.insertIfAbsent(pick.toEntity()) }
            checkTotalCounts()
            pendingIds to ImportedCounts(addedBookCount, restoredCount + addedQuoteCount)
        }
        quoteDeletions.cancelPurges(deletionIds)
        importedCounts
    }

    // 넘으면 예외로 트랜잭션을 되돌린다. 넘은 채로 두면 다시 백업할 수 없다.
    private suspend fun checkTotalCounts() {
        check(bookDao.count() <= MAX_BOOKS) { "too many books" }
        check(quoteDao.count() <= MAX_QUOTES) { "too many quotes" }
        check(dailyPickDao.count() <= MAX_DAILY_PICKS) { "too many daily picks" }
    }

    private suspend fun addNewQuotes(
        quotes: List<BackupQuote>,
        quoteIdChunks: List<List<String>>,
    ): Int {
        val existingIds = quoteIdChunks
            .flatMap { ids -> quoteDao.findExistingIds(ids) }
            .toSet()
        val firstOrder = quoteDao.nextSavedOrder()
        val newQuotes = quotes
            .filterNot { quote -> quote.id in existingIds }
            .mapIndexed { index, quote -> quote.toEntity(savedOrder = firstOrder + index) }
        quoteDao.insert(newQuotes)
        return newQuotes.size
    }

    private companion object {
        // SQLite가 한 번에 바인드할 수 있는 수보다 넉넉히 작게 나눈다.
        const val MAX_BOUND_IDS = 500
        const val ALREADY_EXISTS = -1L
    }
}
