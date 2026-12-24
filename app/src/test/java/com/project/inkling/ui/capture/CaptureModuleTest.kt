package com.project.inkling.ui.capture

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.SettingsRepository
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.koinApplication
import org.koin.test.verify.verify

class CaptureModuleTest {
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
    fun everyBuild_usesOnDeviceRecognizer() {
        val koinApplication = koinApplication { modules(captureModule) }

        assertTrue(koinApplication.koin.get<PageRecognizer>() is MlKitPageRecognizer)
        koinApplication.close()
    }
}
