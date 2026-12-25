package com.project.inkling

import android.app.Application
import com.project.inkling.di.startInklingKoin
import com.project.inkling.widget.observeRecordsForWidgets

class InklingApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val koin = startInklingKoin(this).koin
        observeRecordsForWidgets(this, koin.get(), koin.get(), koin.get())
    }
}
