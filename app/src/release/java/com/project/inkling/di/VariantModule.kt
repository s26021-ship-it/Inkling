package com.project.inkling.di

import com.project.inkling.data.repository.EmptyRecordsProvider
import com.project.inkling.data.repository.InitialRecordsProvider
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val variantModule = module {
    singleOf(::EmptyRecordsProvider) { bind<InitialRecordsProvider>() }
}

/** 출시 빌드에는 debug 통과 값이 없다. */
internal val proxyDebugToken: String = ""
