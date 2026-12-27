package com.project.inkling.data.db

import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 지운 글이 WAL 파일에 남지 않게 본 파일로 옮기고 비운다. 본 파일의 빈자리는 Android의 SQLite가 0으로 덮는다.
 * 트랜잭션 밖에서 부른다. 다른 연결이 읽는 중이라 다 비우지 못하면 false다. WAL이 아닌 DB에서는 아무 일도 없다.
 */
internal fun SupportSQLiteDatabase.truncateWal(): Boolean {
    return query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
        var isBusy = false
        // 첫 칸이 0이 아니면 끝내지 못한 것이다. 끝까지 읽어야 실행이 마무리된다.
        while (cursor.moveToNext()) {
            if (cursor.getInt(0) != 0) isBusy = true
        }
        !isBusy
    }
}
