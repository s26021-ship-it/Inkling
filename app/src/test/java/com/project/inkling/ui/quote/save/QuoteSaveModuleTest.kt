package com.project.inkling.ui.quote.save

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.draft.memoryDraftModule
import com.project.inkling.di.appModule
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.verify

class QuoteSaveModuleTest {
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun quoteSaveModule_hasEveryConstructorDependency() {
        module { includes(appModule, memoryDraftModule, quoteSaveModule) }
            .verify(extraTypes = listOf(QuoteSaveArgs::class, SavedStateHandle::class))
    }
}
