package com.project.inkling.ui.quote

import com.project.inkling.ui.quote.detail.QuoteDetailViewModel
import com.project.inkling.ui.quote.edit.QuoteEditViewModel
import com.project.inkling.ui.quote.list.QuoteListViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val quoteModule = module {
    viewModelOf(::QuoteListViewModel)
    viewModel { parameters ->
        QuoteDetailViewModel(
            quoteId = parameters.get(),
            quoteRepository = get(),
            currentTime = get(),
            applicationScope = get(),
        )
    }
    viewModel { parameters ->
        QuoteEditViewModel(
            quoteId = parameters.get(),
            savedStateHandle = get(),
            quoteRepository = get(),
            bookRepository = get(),
        )
    }
}
