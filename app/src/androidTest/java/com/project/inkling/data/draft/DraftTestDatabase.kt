package com.project.inkling.data.draft

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.domain.CurrentTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.koin.dsl.module
import org.koin.dsl.onClose

/** 실제 draft.db를 건드리지 않는 DB. 화면 테스트가 기다리지 않도록 부른 스레드에서 바로 처리한다. */
internal fun createInMemoryDraftDatabase(): DraftDatabase = Room.inMemoryDatabaseBuilder(
    InstrumentationRegistry.getInstrumentation().targetContext,
    DraftDatabase::class.java,
)
    .allowMainThreadQueries()
    .setQueryExecutor(Runnable::run)
    .setTransactionExecutor(Runnable::run)
    .build()

internal fun inMemoryDraftStore(database: DraftDatabase, currentTime: CurrentTime): DraftStore =
    RoomDraftStore(database.draftDao(), currentTime, CoroutineScope(Dispatchers.Unconfined))

/** 앱의 draftModule을 덮으므로 appModules 뒤에 둔다. */
internal val inMemoryDraftModule = module {
    single { createInMemoryDraftDatabase() } onClose { it?.close() }
    single { inMemoryDraftStore(get(), get()) }
}
