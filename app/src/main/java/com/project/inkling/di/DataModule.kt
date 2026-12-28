package com.project.inkling.di

import com.project.inkling.data.DeviceCurrentTime
import com.project.inkling.data.db.InklingDatabase
import com.project.inkling.data.repository.BookPresence
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.data.repository.InMemoryBookPresence
import com.project.inkling.data.repository.InMemoryBookRepository
import com.project.inkling.data.repository.InMemoryQuoteRepository
import com.project.inkling.data.repository.InMemoryRecordStore
import com.project.inkling.data.repository.InMemoryRecordsRepository
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.QuoteDeletions
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.RecordsRepository
import com.project.inkling.data.repository.RoomBookRepository
import com.project.inkling.data.repository.RoomQuoteRepository
import com.project.inkling.data.repository.RoomRecordsRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.data.repository.UnavailableBookSearchRepository
import com.project.inkling.domain.CurrentTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val dataModule = module {
    // 화면을 떠나도 끝나야 하는 작업용이다. 앱과 수명이 같아 따로 취소하지 않는다.
    single<CoroutineScope> { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    singleOf(::DeviceCurrentTime) { bind<CurrentTime>() }
    singleOf(::InMemoryRecordStore)
    singleOf(::InMemoryBookRepository) { bind<BookRepository>() }
    singleOf(::InMemoryQuoteRepository) { bind<QuoteRepository>() }
    singleOf(::InMemoryBookPresence) { bind<BookPresence>() }
    single { InMemorySettingsRepository(recordStore = get(), bookPresence = get()) }
        .bind<SettingsRepository>()
    singleOf(::InMemoryRecordsRepository) { bind<RecordsRepository>() }
    singleOf(::UnavailableBookSearchRepository) { bind<BookSearchRepository>() }
}

/** Context가 있어야 여는 DB. [dataModule]의 메모리 저장소를 덮으므로 [appModule] 뒤에 둔다. */
val databaseModule = module {
    single { InklingDatabase.getInstance(androidContext(), initialRecordsProvider = get()) }
    singleOf(::QuoteDeletions)
    singleOf(::RoomBookRepository) {
        bind<BookRepository>()
        bind<BookPresence>()
    }
    singleOf(::RoomQuoteRepository) { bind<QuoteRepository>() }
    singleOf(::RoomRecordsRepository) { bind<RecordsRepository>() }
}
