package com.project.inkling

import android.app.Application
import com.project.inkling.di.appModule
import org.koin.core.context.startKoin

class InklingApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            modules(appModule)
        }
    }
}
