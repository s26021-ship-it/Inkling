package com.project.inkling.di

import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.data.repository.EmptyRecordsProvider
import com.project.inkling.data.repository.InitialRecordsProvider
import com.project.inkling.data.repository.UnavailableBookSearchRepository
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val variantModule = module {
    singleOf(::EmptyRecordsProvider) { bind<InitialRecordsProvider>() }
    singleOf(::UnavailableBookSearchRepository) { bind<BookSearchRepository>() }
}
