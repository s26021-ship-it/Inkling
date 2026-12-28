package com.project.inkling.di

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.data.cover.CoverFiles
import com.project.inkling.data.cover.CoverSource
import com.project.inkling.data.cover.DirectoryCoverFiles
import com.project.inkling.data.db.InklingDatabase
import com.project.inkling.data.db.RecordsCallback
import com.project.inkling.data.draft.inMemoryDraftModule
import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.data.repository.InitialRecordsProvider
import com.project.inkling.data.repository.UnavailableBookSearchRepository
import com.project.inkling.data.search.SearchCacheDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.onClose

/**
 * 앱의 Koin에서 DB를 메모리로, 도서관 통신을 가짜로 바꿔 새로 켠다. 앱과 같은 콜백을 써서 처음 기록도 같다.
 * 기기에 남은 inkling.db, draft.db와 앞 테스트의 영향을 받지 않는다. 끝나면 앱의 구성으로 되돌린다.
 */
internal class MemoryRecordsRule(private val overrides: Module = module {}) : ExternalResource() {
    public override fun before() {
        stopKoin()
        startKoin {
            androidContext(targetContext())
            modules(
                appModules + memoryDatabaseModule + offlineSearchModule + inMemoryDraftModule +
                    overrides,
            )
        }
    }

    // 앱이 처음에 만든 전역 관찰은 앱의 inkling.db를 보므로, 여기서 만든 메모리 DB만 닫는다.
    public override fun after() {
        val koin = GlobalContext.get()
        val memoryDatabase = koin.get<InklingDatabase>()
        val applicationScope = koin.get<CoroutineScope>()
        stopKoin()
        // 닫힌 DB를 쓰는 일이 남지 않게 진행 중인 일을 먼저 끝낸다.
        runBlocking { applicationScope.coroutineContext.job.cancelAndJoin() }
        memoryDatabase.close()
        startInklingKoin(targetContext())
    }

    private fun targetContext() = InstrumentationRegistry.getInstrumentation().targetContext
}

private val memoryDatabaseModule = module {
    single<InklingDatabase> {
        Room.inMemoryDatabaseBuilder<InklingDatabase>(androidContext())
            .addCallback(RecordsCallback(get<InitialRecordsProvider>()))
            .build()
    }
}

/** 도서관에 요청을 보내지 않고, 앱의 표지 폴더와 cache.db를 건드리지 않는다. */
private val offlineSearchModule = module {
    single<SearchCacheDatabase> {
        Room.inMemoryDatabaseBuilder<SearchCacheDatabase>(androidContext()).build()
    } onClose { it?.close() }
    single<BookSearchRepository> { UnavailableBookSearchRepository() }
    single<CoverSource> { CoverSource { null } }
    single<CoverFiles> { DirectoryCoverFiles(androidContext().cacheDir.resolve("test_covers")) }
}
