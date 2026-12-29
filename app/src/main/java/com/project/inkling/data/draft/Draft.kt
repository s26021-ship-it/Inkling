package com.project.inkling.data.draft

import com.project.inkling.domain.Book
import com.project.inkling.domain.ReadingStatus
import java.time.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable

/**
 * 저장하지 않은 작성 중인 내용. JSON으로 저장한다.
 *
 * 글, 생각, 감상이 로그에 남지 않도록 toString에는 내용을 넣지 않는다.
 * 나중에 추가하는 필드에는 기본값을 둔다. 없으면 이미 저장된 내용이 손상된 것으로 처리돼 지워진다.
 */
sealed interface Draft {
    /** 책장에서 지워지면 이 내용도 함께 지울 책. */
    val requiredBookId: String?

    /** false면 손상된 것으로 보고 지운다. */
    val isIntact: Boolean
}

/** 화면 종류마다 하나이고, 감상만 책마다 하나다. */
class DraftKey<T : Draft> private constructor(
    internal val value: String,
    internal val serializer: KSerializer<T>,
) {
    companion object {
        val QuoteSave = DraftKey("quote_save", QuoteSaveDraft.serializer())
        val DirectInput = DraftKey("direct_input", QuoteSaveDraft.serializer())
        val BookRegister = DraftKey("book_register", BookRegisterDraft.serializer())

        fun review(bookId: String) = DraftKey("review:$bookId", ReviewDraft.serializer())
    }
}

/** 문장 저장과 직접 입력. [source]는 화면에 들어올 때 받은 값이다. */
@Serializable
data class QuoteSaveDraft(
    val source: QuoteSaveSource,
    val quotes: List<QuoteEntryDraft>,
    val page: String,
    val bookId: String?,
) : Draft {
    override val requiredBookId: String? get() = bookId
    override val isIntact: Boolean get() = quotes.isNotEmpty()

    override fun toString() = "QuoteSaveDraft"
}

@Serializable
data class QuoteSaveSource(val quotes: List<String>, val bookId: String?, val page: Int?) {
    override fun toString() = "QuoteSaveSource"
}

@Serializable
data class QuoteEntryDraft(val id: String, val text: String, val thought: String) {
    override fun toString() = "QuoteEntryDraft"
}

/** 직접 등록. [newBookId]는 아직 책장에 없는 책의 미리 정한 id다. */
@Serializable
data class BookRegisterDraft(
    val newBookId: String,
    val title: String,
    val author: String,
    val publisher: String,
    val pageCount: String,
    val pickedColorRgb: Int?,
    val filledBook: FilledBookDraft?,
) : Draft {
    override val requiredBookId: String? get() = null
    override val isIntact: Boolean
        get() = newBookId.isNotEmpty() && (pickedColorRgb == null || pickedColorRgb in 0..0xFFFFFF)

    override fun toString() = "BookRegisterDraft"
}

/** 검색으로 채운 책 정보. */
@Serializable
data class FilledBookDraft(
    val title: String,
    val author: String,
    val publishYear: Int?,
    val isbn13: String?,
    val description: String?,
    val coverUrl: String?,
    // 앞서 저장한 초안에는 없다.
    val publisher: String? = null,
) {
    override fun toString() = "FilledBookDraft"
}

private val EPOCH_DAY_RANGE = LocalDate.MIN.toEpochDay()..LocalDate.MAX.toEpochDay()

/** 감상 기록. [original]은 쓰기 시작할 때 책에 저장돼 있던 값이다. */
@Serializable
data class ReviewDraft(
    val bookId: String,
    val original: ReviewValues,
    val written: ReviewValues,
    val isEndDateAutoFilled: Boolean,
) : Draft {
    override val requiredBookId: String get() = bookId
    override val isIntact: Boolean
        get() = (written.rating == null || written.rating in Book.RATING_RANGE) &&
            listOfNotNull(written.startDay, written.endDay).all { day -> day in EPOCH_DAY_RANGE }

    /** 사용자가 바꾸지 않은 칸은 [current]의 값을 쓴다. */
    fun writtenOver(current: ReviewValues) = ReviewValues(
        status = pick(current) { it.status },
        rating = pick(current) { it.rating },
        startDay = pick(current) { it.startDay },
        endDay = pick(current) { it.endDay },
        review = pick(current) { it.review },
    )

    private fun <V> pick(current: ReviewValues, field: (ReviewValues) -> V): V =
        field(if (field(written) == field(original)) current else written)

    override fun toString() = "ReviewDraft"
}

/** 날짜는 1970-01-01부터 센 날 수다. */
@Serializable
data class ReviewValues(
    val status: ReadingStatus,
    val rating: Int?,
    val startDay: Long?,
    val endDay: Long?,
    val review: String?,
) {
    override fun toString() = "ReviewValues"
}
