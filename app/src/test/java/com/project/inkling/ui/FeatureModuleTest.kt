package com.project.inkling.ui

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.di.appModule
import com.project.inkling.ui.home.homeModule
import com.project.inkling.ui.share.ShareImageExporter
import com.project.inkling.ui.share.shareModule
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.verify

class FeatureModuleTest {
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun homeAndShareModules_haveEveryConstructorDependency() {
        module { includes(appModule, homeModule, shareModule) }.verify(
            // 문장 id, 내보내는 곳, 저장 상태는 화면에서 만들 때 들어온다.
            extraTypes = listOf(
                String::class,
                ShareImageExporter::class,
                SavedStateHandle::class,
            ),
        )
    }
}
