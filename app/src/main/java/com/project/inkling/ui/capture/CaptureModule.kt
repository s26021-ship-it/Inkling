package com.project.inkling.ui.capture

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** 촬영과 밑줄 긋기. captureVariantModule은 debug와 release가 따로 둔다. */
val captureModule = module {
    includes(captureVariantModule)
    viewModelOf(::CaptureViewModel)
    viewModelOf(::UnderlineViewModel)
}
