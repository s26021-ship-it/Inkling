package com.project.inkling.ui.bookshelf.add

import com.project.inkling.data.draft.FilledBookDraft

internal fun FilledBook.toDraft() = FilledBookDraft(
    title = title,
    author = author,
    publishYear = publishYear,
    isbn13 = isbn13,
    description = description,
    coverUrl = coverUrl,
    publisher = publisher,
)

internal fun FilledBookDraft.toFilledBook() = FilledBook(
    title = title,
    author = author,
    publishYear = publishYear,
    isbn13 = isbn13,
    description = description,
    coverUrl = coverUrl,
    publisher = publisher,
)
