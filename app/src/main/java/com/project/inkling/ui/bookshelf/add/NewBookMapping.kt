package com.project.inkling.ui.bookshelf.add

import com.project.inkling.domain.BookSearchResult
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.NewBook

/** 검색 결과를 그대로 담는다. 색을 고른 적이 없으므로 색 표지가 아니다. */
internal fun BookSearchResult.toNewBook(id: String): NewBook = NewBook(
    id = id,
    title = title,
    author = author,
    publisher = publisher,
    publishYear = publishYear,
    pageCount = pageCount,
    isbn13 = isbn13,
    description = description,
    source = BookSource.LIBRARY,
    coverUrl = coverUrl,
)
