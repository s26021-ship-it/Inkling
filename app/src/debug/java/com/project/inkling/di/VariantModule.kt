package com.project.inkling.di

import com.project.inkling.BuildConfig
import com.project.inkling.data.repository.InitialRecordsProvider
import com.project.inkling.data.sample.SampleRecordsProvider
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val variantModule = module {
    singleOf(::SampleRecordsProvider) { bind<InitialRecordsProvider>() }
}

/** 프록시가 debug 빌드를 통과시키는 값. 빌드할 때 넣지 않았으면 비어 있다. */
internal val proxyDebugToken: String = BuildConfig.PROXY_DEBUG_TOKEN
