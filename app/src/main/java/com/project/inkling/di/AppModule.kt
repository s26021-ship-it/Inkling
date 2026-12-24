package com.project.inkling.di

import org.koin.dsl.module

val appModule = module {
    includes(dataModule, variantModule)
}
