package com.project.inkling.ui.navigation

import androidx.navigation3.runtime.NavKey
import java.util.UUID
import kotlinx.serialization.Serializable

/**
 * 뒤로 가기 목록의 한 화면. [id]가 화면의 ViewModel과 저장 상태, 결과를 가리킨다.
 *
 * 직렬화는 기본값을 적지 않으므로 [id]에는 기본값을 두지 않는다. 두면 복원할 때 새 id가 생긴다.
 */
@Serializable
sealed interface AppKey : NavKey {
    val id: String

    @Serializable
    data object Home : AppKey {
        override val id: String get() = "home"
    }

    @Serializable
    data object BookList : AppKey {
        override val id: String get() = "books"
    }

    @Serializable
    data class Settings(override val id: String) : AppKey {
        constructor() : this(newKeyId())
    }

    @Serializable
    data class QuoteList(override val id: String) : AppKey {
        constructor() : this(newKeyId())
    }

    @Serializable
    data class QuoteDetail(val quoteId: String, override val id: String) : AppKey {
        constructor(quoteId: String) : this(quoteId, newKeyId())
    }

    @Serializable
    data class QuoteEdit(val quoteId: String, override val id: String) : AppKey {
        constructor(quoteId: String) : this(quoteId, newKeyId())
    }

    @Serializable
    data class Share(val quoteId: String, override val id: String) : AppKey {
        constructor(quoteId: String) : this(quoteId, newKeyId())
    }

    @Serializable
    data class BookDetail(
        val bookId: String,
        val savedQuoteIds: List<String>,
        override val id: String,
    ) : AppKey {
        constructor(bookId: String, savedQuoteIds: List<String>) :
            this(bookId, savedQuoteIds, newKeyId())
    }

    @Serializable
    data class Review(val bookId: String, override val id: String) : AppKey {
        constructor(bookId: String) : this(bookId, newKeyId())
    }

    @Serializable
    data class EditBook(val bookId: String, override val id: String) : AppKey {
        constructor(bookId: String) : this(bookId, newKeyId())
    }

    @Serializable
    data class BookAdd(val isSelecting: Boolean, override val id: String) : AppKey {
        constructor(isSelecting: Boolean) : this(isSelecting, newKeyId())
    }

    @Serializable
    data class BookRegister(
        val initialTitle: String,
        val isSelecting: Boolean,
        override val id: String,
    ) : AppKey {
        constructor(initialTitle: String, isSelecting: Boolean) :
            this(initialTitle, isSelecting, newKeyId())
    }

    @Serializable
    data class Capture(val bookId: String?, override val id: String) : AppKey {
        constructor(bookId: String?) : this(bookId, newKeyId())
    }

    @Serializable
    data class Underline(val bookId: String?, override val id: String) : AppKey {
        constructor(bookId: String?) : this(bookId, newKeyId())
    }

    @Serializable
    data class QuoteSave(
        val quotes: List<String>,
        val bookId: String?,
        val page: Int?,
        override val id: String,
    ) : AppKey {
        constructor(quotes: List<String>, bookId: String?, page: Int?) :
            this(quotes, bookId, page, newKeyId())

        // 문장 본문은 로그에 남을 수 있는 문자열에 넣지 않는다.
        override fun toString() = "QuoteSave(id=$id, bookId=$bookId, page=$page)"
    }

    @Serializable
    data class DirectInput(val bookId: String?, override val id: String) : AppKey {
        constructor(bookId: String?) : this(bookId, newKeyId())
    }
}

private fun newKeyId(): String = UUID.randomUUID().toString()
