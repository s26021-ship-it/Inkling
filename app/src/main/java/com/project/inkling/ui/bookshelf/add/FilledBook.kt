package com.project.inkling.ui.bookshelf.add

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.domain.BookSearchResult

/** 검색으로 채웠을 때 입력 칸에 보이지 않는 정보까지 저장해 둔다. */
internal data class FilledBook(
    val title: String,
    val author: String,
    val publishYear: Int?,
    val isbn13: String?,
    val description: String?,
    val coverUrl: String?,
) {
    /** 제목과 저자를 그대로 둬야 가져온 판의 정보가 맞다. */
    fun isIntact(currentTitle: CharSequence, currentAuthor: CharSequence): Boolean =
        currentTitle.toString().trim() == title && currentAuthor.toString().trim() == author

    fun saveTo(savedStateHandle: SavedStateHandle) {
        savedStateHandle[KEY_TITLE] = title
        savedStateHandle[KEY_AUTHOR] = author
        savedStateHandle[KEY_PUBLISH_YEAR] = publishYear
        savedStateHandle[KEY_ISBN] = isbn13
        savedStateHandle[KEY_DESCRIPTION] = description
        savedStateHandle[KEY_COVER_URL] = coverUrl
    }

    companion object {
        private const val KEY_TITLE = "filledTitle"
        private const val KEY_AUTHOR = "filledAuthor"
        private const val KEY_PUBLISH_YEAR = "filledPublishYear"
        private const val KEY_ISBN = "filledIsbn"
        private const val KEY_DESCRIPTION = "filledDescription"
        private const val KEY_COVER_URL = "filledCoverUrl"

        fun from(result: BookSearchResult) = FilledBook(
            title = result.title.trim(),
            author = result.author.trim(),
            publishYear = result.publishYear,
            isbn13 = result.isbn13,
            description = result.description,
            coverUrl = result.coverUrl,
        )

        fun restoreFrom(savedStateHandle: SavedStateHandle): FilledBook? {
            val title = savedStateHandle.get<String>(KEY_TITLE) ?: return null
            return FilledBook(
                title = title,
                author = savedStateHandle.get<String>(KEY_AUTHOR).orEmpty(),
                publishYear = savedStateHandle.get<Int>(KEY_PUBLISH_YEAR),
                isbn13 = savedStateHandle.get<String>(KEY_ISBN),
                description = savedStateHandle.get<String>(KEY_DESCRIPTION),
                coverUrl = savedStateHandle.get<String>(KEY_COVER_URL),
            )
        }
    }
}
