package com.project.inkling.ui.bookshelf

import androidx.compose.foundation.text.input.TextFieldState
import com.project.inkling.domain.BookQuoteSort
import com.project.inkling.domain.BookSort
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.bookshelf.detail.BookDetailBook
import com.project.inkling.ui.bookshelf.detail.BookDetailNavigation
import com.project.inkling.ui.bookshelf.detail.BookDetailOverlay
import com.project.inkling.ui.bookshelf.detail.BookDetailQuote
import com.project.inkling.ui.bookshelf.detail.BookDetailUiState
import com.project.inkling.ui.bookshelf.detail.EditBookFields
import com.project.inkling.ui.bookshelf.detail.EditBookUiState
import com.project.inkling.ui.bookshelf.list.BookListItem
import com.project.inkling.ui.bookshelf.list.BookListUiState
import com.project.inkling.ui.bookshelf.review.ReviewBook
import com.project.inkling.ui.bookshelf.review.ReviewUiState
import java.time.LocalDate

// Figma 화면과 같은 견본 내용.

internal fun listItem(
    title: String,
    rating: Int?,
    quoteCount: Int,
    status: ReadingStatus = ReadingStatus.FINISHED,
    author: String = "저자",
    coverColor: CoverColor? = null,
) = BookListItem(
    id = title,
    title = title,
    author = author,
    coverColor = coverColor,
    rating = rating,
    status = status,
    quoteCount = quoteCount,
)

internal fun listContent() = BookListUiState.Content(
    bookCount = 15,
    query = TextFieldState(),
    statusFilter = null,
    sort = BookSort.RATING_HIGH,
    isSortSheetVisible = false,
    books = listOf(
        listItem("어린 왕자", 10, 3),
        listItem("데미안", 9, 3),
        listItem("1984", 8, 5),
        listItem("노인과 바다", 8, 4),
        listItem("변신", 7, 2),
        listItem("동물농장", null, 1, ReadingStatus.READING),
        listItem(
            title = "달빛 서재",
            rating = null,
            quoteCount = 0,
            status = ReadingStatus.WANT,
            author = "홍길동",
            coverColor = CoverColor.DEFAULT_MANUAL,
        ),
    ),
)

internal val demian = BookDetailBook(
    id = "demian",
    title = "데미안",
    author = "헤르만 헤세",
    publisher = "민음사",
    publishYear = 2000,
    pageCount = 240,
    isbn = "000-00-000-0000-0",
    description = "한 소년이 두 세계 사이에서 흔들리며\n자기 자신에게 이르는 길을 찾아가는 이야기예요.",
    source = BookSource.LIBRARY,
    coverColor = null,
    status = ReadingStatus.FINISHED,
    rating = 9,
    startDate = LocalDate.of(2026, 11, 2),
    endDate = LocalDate.of(2026, 11, 20),
    review = "자기 자신에게로 가는 길이 얼마나 외롭고 또\n용기가 필요한 일인지 생각하게 됐다.\n" +
        "싱클레어가 데미안을 만나며 조금씩 껍질을\n깨는 과정이 내 이야기처럼 느껴졌다.",
    reviewedOn = LocalDate.of(2026, 11, 20),
)

private fun quote(
    id: String,
    text: String,
    page: Int,
    savedOn: LocalDate,
    thought: String? = null,
    isJustSaved: Boolean = false,
) = BookDetailQuote(
    id = id,
    text = text,
    page = page,
    thought = thought,
    savedOn = savedOn,
    isJustSaved = isJustSaved,
    isSavedToday = isJustSaved,
)

internal val demianQuotes = listOf(
    quote("1", "나는 내 속에서 저절로 솟아나는 것,\n바로 그것을 살아보려 했다.", 9, LocalDate.of(2026, 11, 4)),
    quote(
        "2",
        "새는 알에서 나오려고 투쟁한다.\n알은 세계이다.",
        98,
        LocalDate.of(2026, 11, 12),
        thought = "나를 가두던 껍질을 깨야 새로운 내가\n된다는 말. 지금 나한테 필요한 문장.",
    ),
    quote("3", "태어나려는 자는 하나의 세계를\n깨뜨려야 한다.", 98, LocalDate.of(2026, 11, 13)),
)

internal fun detail(
    book: BookDetailBook = demian,
    quotes: List<BookDetailQuote> = demianQuotes,
    overlay: BookDetailOverlay = BookDetailOverlay.NONE,
) = BookDetailUiState.Content(
    book = book,
    quotes = quotes,
    quoteSort = BookQuoteSort.PAGE,
    savedQuoteCount = 0,
    isInfoExpanded = false,
    overlay = overlay,
    toast = null,
)

internal val noRecordBook = demian.copy(
    title = "달빛 서재",
    author = "홍길동",
    publisher = null,
    publishYear = null,
    pageCount = null,
    isbn = null,
    description = null,
    source = BookSource.MANUAL,
    coverColor = CoverColor.DEFAULT_MANUAL,
    status = ReadingStatus.WANT,
    rating = null,
    startDate = null,
    endDate = null,
    review = null,
    reviewedOn = null,
)

private val rose = quote(
    "rose",
    "네 장미를 그토록 소중하게 만든 건\n네가 장미에게 들인 시간이야.",
    92,
    LocalDate.of(2026, 12, 23),
    isJustSaved = true,
)
private val window = quote(
    "window",
    "그는 오래도록 창밖을 바라보았다.",
    92,
    LocalDate.of(2026, 12, 23),
    isJustSaved = true,
)
private val unseen = quote(
    "unseen",
    "가장 중요한 것은 눈에 보이지 않아.",
    92,
    LocalDate.of(2026, 12, 18),
)

internal fun savedDetail(isSeveral: Boolean): BookDetailUiState.Content {
    val quotes = if (isSeveral) listOf(window, rose, unseen) else listOf(rose, unseen)
    return detail(
        book = demian.copy(title = "어린 왕자", author = "앙투안 드 생텍쥐페리"),
        quotes = quotes,
    ).copy(
        quoteSort = BookQuoteSort.LATEST,
        savedQuoteCount = if (isSeveral) 2 else 1,
    )
}

internal fun reviewContent() = ReviewUiState.Content(
    book = ReviewBook("데미안", "헤르만 헤세", "민음사", null),
    review = TextFieldState(
        "자기 자신에게로 가는 길이 얼마나 외롭고\n또 용기가 필요한 일인지 생각하게 됐다.\n" +
            "싱클레어가 데미안을 만나며 조금씩 껍질을\n깨는 과정이 내 이야기처럼 느껴졌다",
    ),
    status = ReadingStatus.FINISHED,
    stars = 9,
    startDate = LocalDate.of(2026, 11, 2),
    endDate = LocalDate.of(2026, 11, 20),
    hasChanges = false,
    isSaving = false,
    dialog = null,
    error = null,
)

internal fun editContent(
    title: String = "데미안",
    author: String = "헤르만 헤세",
    source: BookSource = BookSource.LIBRARY,
) = EditBookUiState.Content(
    source = source,
    fields = EditBookFields(
        TextFieldState(title),
        TextFieldState(author),
        TextFieldState("민음사"),
        TextFieldState("2000"),
        TextFieldState("240"),
    ),
    coverColor = CoverColor.DEFAULT_MANUAL.takeIf { source == BookSource.MANUAL },
    canSave = true,
    hasChanges = false,
    isSaving = false,
    dialog = null,
)

internal val noNavigation = BookDetailNavigation({}, {}, {}, {}, {}, {}, {}, {}, {})
