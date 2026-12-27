package com.project.inkling.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.project.inkling.data.repository.InitialRecordsProvider

@Database(
    entities = [BookEntity::class, QuoteEntity::class, DailyPickEntity::class],
    version = 1,
)
abstract class InklingDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    abstract fun quoteDao(): QuoteDao

    abstract fun dailyPickDao(): DailyPickDao

    companion object {
        // 이름을 바꾸면 res/xml의 백업 규칙도 바꿔야 한다.
        const val FILE_NAME = "inkling.db"

        @Volatile
        private var instance: InklingDatabase? = null

        // 같은 파일을 두 번 열면 서로의 변경을 모른다. Koin을 다시 시작해도 프로세스에 하나만 두고 닫지 않는다.
        fun getInstance(
            context: Context,
            initialRecordsProvider: InitialRecordsProvider,
        ): InklingDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room
                    .databaseBuilder<InklingDatabase>(context.applicationContext, FILE_NAME)
                    // 기본값은 저메모리 기기에서 백업 규칙에 없는 -journal 파일을 쓴다.
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .addCallback(RecordsCallback(initialRecordsProvider))
                    .build()
                    .also { database -> instance = database }
            }
        }
    }
}
