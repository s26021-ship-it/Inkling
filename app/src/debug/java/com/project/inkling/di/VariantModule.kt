package com.project.inkling.di

import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.data.repository.InitialRecordsProvider
import com.project.inkling.data.sample.SampleBookSearchRepository
import com.project.inkling.data.sample.SampleRecordsProvider
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val variantModule = module {
    singleOf(::SampleRecordsProvider) { bind<InitialRecordsProvider>() }
    singleOf(::SampleBookSearchRepository) { bind<BookSearchRepository>() }
}
