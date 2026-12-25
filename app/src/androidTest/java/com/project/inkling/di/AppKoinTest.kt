package com.project.inkling.di

import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.data.settings.DataStoreSettingsRepository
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
}
