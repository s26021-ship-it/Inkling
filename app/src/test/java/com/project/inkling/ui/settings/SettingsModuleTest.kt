package com.project.inkling.ui.settings

import com.project.inkling.di.appModule
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.verify

class SettingsModuleTest {
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun settingsModule_hasEveryConstructorDependency() {
        module { includes(appModule, settingsModule) }.verify()
    }
}
