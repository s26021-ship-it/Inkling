package com.project.inkling.ui.bookshelf.add

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.draft.memoryDraftModule
import com.project.inkling.di.appModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.koin.test.verify.verify

class BookAddModuleTest {
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun bookAddModule_hasEveryConstructorDependency() {
        module { includes(appModule, memoryDraftModule, bookAddModule) }.verify(
            extraTypes = listOf(SavedStateHandle::class, Boolean::class, String::class),
        )
    }

    @Test
    fun viewModels_areCreatedWithScreenParameters() = runViewModelTest {
        val koinApplication = koinApplication {
            modules(appModule, memoryDraftModule, bookAddModule)
        }
        val koin = koinApplication.koin
        try {
            val add = koin.get<BookAddViewModel> { parametersOf(true, SavedStateHandle()) }
                .cancelledAfterTest()
            val register = koin.get<BookRegisterViewModel> {
                parametersOf("달빛 서재", SavedStateHandle())
            }.cancelledAfterTest()
            assertEquals(true, add.uiState.value.isSelecting)
            assertEquals("달빛 서재", register.uiState.value.fields.title.text.toString())
        } finally {
            koin.get<CoroutineScope>().cancel()
            koinApplication.close()
        }
    }
}
