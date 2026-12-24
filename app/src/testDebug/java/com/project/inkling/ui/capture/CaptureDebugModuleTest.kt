package com.project.inkling.ui.capture

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.SettingsRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.koinApplication
import org.koin.test.verify.verify

class CaptureDebugModuleTest {
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun captureModule_hasEveryConstructorDependency() {
        captureModule.verify(
            extraTypes = listOf(
                SavedStateHandle::class,
                BookRepository::class,
                SettingsRepository::class,
            ),
        )
    }

    @Test
    fun debugBuild_recognizesSamplePage() = runTest {
        val koinApplication = koinApplication { modules(captureModule) }

        val page = koinApplication.koin.get<CaptureSource>().recognizedPage()

        assertEquals(92, page?.pageNumber)
        assertEquals(
            "네 장미를 그토록 소중하게 만든 건 네가 장미에게 들인 시간이야.",
            sentenceRanges(page!!.text)[2].let { quoteText(page.text, it) },
        )
        koinApplication.close()
    }
}
