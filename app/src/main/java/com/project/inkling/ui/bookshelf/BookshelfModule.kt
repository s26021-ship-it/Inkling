package com.project.inkling.ui.bookshelf

import com.project.inkling.ui.bookshelf.detail.BookDetailViewModel
import com.project.inkling.ui.bookshelf.detail.EditBookViewModel
import com.project.inkling.ui.bookshelf.list.BookListViewModel
import com.project.inkling.ui.bookshelf.review.ReviewViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** 책장 화면의 ViewModel. bookId와 저장한 문장은 화면이 parametersOf로 넘긴다. */
val bookshelfModule = module {
    viewModelOf(::BookListViewModel)
    viewModelOf(::BookDetailViewModel)
    viewModelOf(::ReviewViewModel)
    viewModelOf(::EditBookViewModel)
}
