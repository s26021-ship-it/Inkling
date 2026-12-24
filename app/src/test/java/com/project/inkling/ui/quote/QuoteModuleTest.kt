package com.project.inkling.ui.quote

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.InitialRecordsProvider
import com.project.inkling.di.dataModule
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.verify

class QuoteModuleTest {
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun quoteViewModels_canBeBuiltFromTheDataModule() {
        module { includes(dataModule, quoteModule) }.verify(
            extraTypes = listOf(
                SavedStateHandle::class,
                InitialRecordsProvider::class,
                String::class,
            ),
        )
    }
}
