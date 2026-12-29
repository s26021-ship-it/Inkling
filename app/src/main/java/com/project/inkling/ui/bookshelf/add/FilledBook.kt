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
    /** 검색 결과의 출판사다. 입력 칸에서 고쳐도 그대로 두고, 표지를 다시 찾을 때만 쓴다. */
    val publisher: String? = null,
) {
    /** 제목과 저자를 그대로 둬야 가져온 판의 정보가 맞다. */
    fun isIntact(currentTitle: CharSequence, currentAuthor: CharSequence): Boolean =
        currentTitle.toString().trim() == title && currentAuthor.toString().trim() == author

    /** 표지와 책 소개를 다시 찾을 때 쓰는 값만 담는다. */
    fun toSearchResult() = BookSearchResult(
        title = title,
        author = author,
        publisher = publisher,
        publishYear = publishYear,
        isbn13 = isbn13,
        description = description,
        coverUrl = coverUrl,
    )

    /** 검색에서 채운 표지와 책 소개를 담는다. 나머지는 도서관 값 그대로다. */
    fun supplementedWith(result: BookSearchResult): FilledBook =
        copy(description = result.description, coverUrl = result.coverUrl)

    fun saveTo(savedStateHandle: SavedStateHandle) {
        savedStateHandle[KEY_TITLE] = title
        savedStateHandle[KEY_AUTHOR] = author
        savedStateHandle[KEY_PUBLISH_YEAR] = publishYear
        savedStateHandle[KEY_ISBN] = isbn13
        savedStateHandle[KEY_DESCRIPTION] = description
        savedStateHandle[KEY_COVER_URL] = coverUrl
        savedStateHandle[KEY_PUBLISHER] = publisher
    }

    companion object {
        private const val KEY_TITLE = "filledTitle"
        private const val KEY_AUTHOR = "filledAuthor"
        private const val KEY_PUBLISH_YEAR = "filledPublishYear"
        private const val KEY_ISBN = "filledIsbn"
        private const val KEY_DESCRIPTION = "filledDescription"
        private const val KEY_COVER_URL = "filledCoverUrl"
        private const val KEY_PUBLISHER = "filledPublisher"

        fun from(result: BookSearchResult) = FilledBook(
            title = result.title.trim(),
            author = result.author.trim(),
            publishYear = result.publishYear,
            isbn13 = result.isbn13,
            description = result.description,
            coverUrl = result.coverUrl,
            publisher = result.publisher,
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
                publisher = savedStateHandle.get<String>(KEY_PUBLISHER),
            )
        }
    }
}
