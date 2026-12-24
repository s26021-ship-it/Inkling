package com.project.inkling.ui.share

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** 문장 id와 그림을 내보낼 곳은 화면이 `parametersOf`로 넘긴다. */
val shareModule = module {
    viewModel { parameters ->
        ShareViewModel(
            quoteId = parameters.get(),
            exporter = parameters.get(),
            quoteRepository = get(),
            savedStateHandle = get(),
        )
    }
}
