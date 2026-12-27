package com.project.inkling.data.draft

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.project.inkling.data.db.truncateWal
import com.project.inkling.data.repository.logDeletionProblem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 모두 지우면 WAL 파일에 남은 글도 없앤다. 자주 부르는 저장과 개별 삭제 뒤에는 비우지 않는다. */
internal class WalErasingDraftDao(
    private val draftDao: DraftDao,
    private val database: RoomDatabase,
) : DraftDao by draftDao {
    override suspend fun deleteAll() {
        draftDao.deleteAll()
        withContext(Dispatchers.IO) {
            eraseFromWal { database.openHelper.writableDatabase }
        }
    }
}

/** 지난 실행이 내용을 지우고 WAL을 비우기 전에 끝났을 수 있어, 열 때마다 비운다. */
internal class DraftWalCallback : RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) = eraseFromWal { db }
}

// 못 비워도 내용은 이미 지워졌으므로 삭제나 DB 열기를 실패로 만들지 않는다.
private inline fun eraseFromWal(openDatabase: () -> SupportSQLiteDatabase) {
    try {
        if (!openDatabase().truncateWal()) logDeletionProblem("draft checkpoint busy")
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        logDeletionProblem("draft checkpoint failed: ${exception.javaClass.simpleName}")
    }
}
