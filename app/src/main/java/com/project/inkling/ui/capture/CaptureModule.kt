package com.project.inkling.ui.capture

import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** 촬영과 밑줄 긋기. */
val captureModule = module {
    singleOf(::MlKitPageRecognizer) { bind<PageRecognizer>() }
    singleOf(::RecognizedPageStore)
    viewModelOf(::CaptureViewModel)
    viewModelOf(::UnderlineViewModel)
}
