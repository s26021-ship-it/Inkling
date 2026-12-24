package com.project.inkling.ui.bookshelf.add

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** 화면 인자(고르는 중인지, 처음 제목)는 `parametersOf`로 넘긴다. #18에서 `InklingApplication`에 모은다. */
val bookAddModule = module {
    viewModelOf(::BookAddViewModel)
    viewModelOf(::BookRegisterViewModel)
}
