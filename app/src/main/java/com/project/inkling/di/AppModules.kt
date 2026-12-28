package com.project.inkling.di

import android.content.Context
import com.project.inkling.notification.notificationModule
import com.project.inkling.ui.bookshelf.add.bookAddModule
import com.project.inkling.ui.bookshelf.bookshelfModule
import com.project.inkling.ui.capture.captureModule
import com.project.inkling.ui.home.homeModule
import com.project.inkling.ui.navigation.navigationModule
import com.project.inkling.ui.quote.quoteModule
import com.project.inkling.ui.quote.save.quoteSaveModule
import com.project.inkling.ui.settings.settingsModule
import com.project.inkling.ui.share.shareModule
import com.project.inkling.ui.start.startModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin

val appModules = listOf(
    appModule,
    databaseModule,
    searchModule,
    backupModule,
    bookAddModule,
    bookshelfModule,
    captureModule,
    draftModule,
    homeModule,
    navigationModule,
    notificationModule,
    quoteModule,
    quoteSaveModule,
    settingsModule,
    shareModule,
    startModule,
    androidModule,
)

/** 앱과 계측 테스트가 같은 구성으로 Koin을 켠다. */
fun startInklingKoin(context: Context): KoinApplication = startKoin {
    androidContext(context.applicationContext)
    modules(appModules)
}
