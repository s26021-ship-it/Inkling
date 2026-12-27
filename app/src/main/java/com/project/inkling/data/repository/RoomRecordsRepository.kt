package com.project.inkling.data.repository

import androidx.room.withTransaction
import com.project.inkling.data.db.InklingDatabase

class RoomRecordsRepository(
    private val database: InklingDatabase,
    private val quoteDeletions: QuoteDeletions,
) : RecordsRepository {
    override suspend fun clearAllRecords() = quoteDeletions.eraseInOrder {
        val deletionIds = database.withTransaction {
            val pendingIds = database.quoteDao().findDeletionIds()
            database.dailyPickDao().deleteAll()
            database.quoteDao().deleteAll()
            database.bookDao().deleteAll()
            pendingIds
        }
        quoteDeletions.cancelPurges(deletionIds)
    }
}
