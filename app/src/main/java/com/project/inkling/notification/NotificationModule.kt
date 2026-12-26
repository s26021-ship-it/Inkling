package com.project.inkling.notification

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import org.koin.dsl.onClose

// settings와 마찬가지로 프로세스에 하나만 두고, 자동 백업에 넣지 않는다.
private val Context.notificationLogDataStore by preferencesDataStore(
    name = "notification_log",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

val notificationModule = module {
    // DataStore를 등록하면 다른 파일의 것과 타입이 같아 섞이므로 여기서 바로 넘긴다.
    single { DailyNotificationLog(androidContext().notificationLogDataStore) }
    singleOf(::AndroidDailyNotificationAlarm) { bind<DailyNotificationAlarm>() }
    singleOf(::AndroidDailyNotificationPublisher) { bind<DailyNotificationPublisher>() }
    singleOf(::DailyNotificationSync)
    single(createdAtStart = true) {
        DailyNotificationObserver(get(), get(), get()).apply { start() }
    } onClose { observer -> observer?.stop() }
}
