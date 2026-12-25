package com.project.inkling.ui.start

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val startModule = module {
    viewModelOf(::StartViewModel)
}
