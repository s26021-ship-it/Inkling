package com.project.inkling.di

import com.project.inkling.data.db.InklingDatabase
import com.project.inkling.data.repository.BookPresence
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.CacheClearingRecordsRepository
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.RecordsRepository
import com.project.inkling.data.repository.RoomBookRepository
import com.project.inkling.data.repository.RoomQuoteRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.data.settings.DataStoreSettingsRepository
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.context.GlobalContext

class AppKoinTest {
    /** 모듈 순서가 바뀌면 메모리 구현이 남아 시작 화면이 매번 다시 보인다. */
    @Test
    fun settingsRepository_isTheDataStoreImplementation() {
        val settings = GlobalContext.get().get<SettingsRepository>()

        assertTrue(settings is DataStoreSettingsRepository)
    }

    /** 모듈 순서가 바뀌면 메모리 구현이 남아 앱을 끌 때 기록이 사라진다. */
    @Test
    fun recordRepositories_areTheRoomImplementations() {
        val koin = GlobalContext.get()

        assertTrue(koin.get<BookRepository>() is RoomBookRepository)
        assertTrue(koin.get<QuoteRepository>() is RoomQuoteRepository)
        assertTrue(koin.get<RecordsRepository>() is CacheClearingRecordsRepository)
        assertSame(koin.get<BookRepository>(), koin.get<BookPresence>())
    }

    @Test
    fun database_isTheSameAfterKoinRestarts() {
        val database = GlobalContext.get().get<InklingDatabase>()

        MemoryRecordsRule().apply {
            before()
            after()
        }

        assertSame(database, GlobalContext.get().get<InklingDatabase>())
    }
}
