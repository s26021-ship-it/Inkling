package com.project.inkling.ui.navigation

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val navigationModule = module {
    viewModelOf(::DeletedQuoteViewModel)
    viewModelOf(::QuoteMoreViewModel)
}
