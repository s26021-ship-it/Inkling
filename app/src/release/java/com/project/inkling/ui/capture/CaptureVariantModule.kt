package com.project.inkling.ui.capture

import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

/** 카메라와 글자 인식이 아직 없어 아무 글도 돌려주지 않는다. */
class EmptyCaptureSource : CaptureSource {
    override val viewfinderLineWidths: List<Int> = emptyList()

    override suspend fun recognizedPage(): BookPage? = null
}

val captureVariantModule = module {
    singleOf(::EmptyCaptureSource) { bind<CaptureSource>() }
}
