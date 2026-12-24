package com.project.inkling.ui.capture

import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val captureVariantModule = module {
    singleOf(::SampleCaptureSource) { bind<CaptureSource>() }
}
