package com.project.inkling.di

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.data.settings.DataStoreSettingsRepository
import com.project.inkling.data.settings.SETTINGS_STORE_NAME
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

// 파일 하나에 DataStore가 둘이면 예외라 Koin을 다시 시작해도 프로세스에 하나만 둔다.
// 이 파일은 res/xml의 백업 규칙에서 자동 백업에 넣지 않는다.
private val Context.settingsDataStore by preferencesDataStore(
    name = SETTINGS_STORE_NAME,
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Context가 있어야 만드는 것. [appModule]의 메모리 설정 저장소를 덮으므로 뒤에 둔다. */
val androidModule = module {
    single<SettingsRepository> {
        DataStoreSettingsRepository(
            memory = get<InMemorySettingsRepository>(),
            dataStore = androidContext().settingsDataStore,
        )
    }
}
