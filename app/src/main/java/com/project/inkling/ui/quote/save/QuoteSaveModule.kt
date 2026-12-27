package com.project.inkling.ui.quote.save

import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val quoteSaveModule = module {
    viewModel { parameters ->
        QuoteSaveViewModel(parameters.get(), get(), get(), get(), get(), get())
    }
    viewModelOf(::BookPickerViewModel)
    viewModelOf(::UnsavedQuoteViewModel)
}
