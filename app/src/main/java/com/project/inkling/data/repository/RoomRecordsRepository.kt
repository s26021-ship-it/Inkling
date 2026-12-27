package com.project.inkling.data.repository

import androidx.room.withTransaction
import com.project.inkling.data.db.InklingDatabase
import com.project.inkling.data.draft.DraftStore

class RoomRecordsRepository(
    private val database: InklingDatabase,
    private val quoteDeletions: QuoteDeletions,
    private val draftStore: DraftStore,
) : RecordsRepository {
    override suspend fun clearAllRecords() = quoteDeletions.eraseInOrder {
        // DB 파일이 달라 한 번에 지울 수 없다. 작성 중인 글이 남았는데 다 지웠다고 알리지 않도록
        // 먼저 지우고, 못 지우면 기록도 그대로 둔 채 실패로 끝낸다.
        check(draftStore.clearAll()) { "drafts not cleared" }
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
