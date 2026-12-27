package com.project.inkling.ui.bookshelf

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.draft.memoryDraftModule
import com.project.inkling.di.appModule
import com.project.inkling.ui.bookshelf.detail.SavedQuoteIds
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.verify

class BookshelfModuleTest {
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun bookshelfModule_hasEveryConstructorDependency() {
        module { includes(appModule, memoryDraftModule, bookshelfModule) }.verify(
            extraTypes = listOf(SavedStateHandle::class, String::class, SavedQuoteIds::class),
        )
    }
}
