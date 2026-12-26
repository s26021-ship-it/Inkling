package com.project.inkling.ui.quote.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.project.inkling.R
import com.project.inkling.domain.QuoteSort
import com.project.inkling.ui.component.InklingToastHost
import com.project.inkling.ui.component.InklingToastMessage
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.theme.InklingTheme
import java.time.YearMonth

// Figma 8-1153, 66-2697과 같은 내용의 견본이다.
internal object QuoteListSamples {
    private const val PRINCE = "어린 왕자"
    private const val PRINCE_AUTHOR = "생텍쥐페리"
    private const val DEMIAN = "데미안"
    private const val DEMIAN_AUTHOR = "헤르만 헤세"

    private val december = QuoteGroup(
        key = "month-2026-12",
        title = QuoteGroupTitle.Month(YearMonth.of(2026, 12)),
        totalCount = 14,
        quotes = listOf(
            prince("p1", "가장 중요한 것은 눈에 보이지 않아."),
            prince("p2", "그는 오래도록 창밖을 바라보았다."),
            prince("p3", "네 장미를 그토록 소중하게 만든 건\n네가 장미에게 들인 시간이야."),
        ),
        hiddenCount = 11,
    )
    private val bornFrom =
        demian("d1", "태어나려는 자는 하나의 세계를\n깨뜨려야 한다.", 98)
    private val egg = demian("d2", "새는 알에서 나오려고 투쟁한다.\n알은 세계이다.", 98)
    private val inside = demian(
        "d3",
        "나는 내 속에서 저절로 솟아나는 것,\n바로 그것을 살아보려 했다.",
        9,
    )

    val list = content(totalCount = 48, listOf(december, november(listOf(bornFrom, egg, inside))))

    val afterDelete = content(
        totalCount = 47,
        listOf(december, november(listOf(bornFrom, inside))),
    )

    val byBook = content(
        totalCount = 48,
        listOf(
            QuoteGroup(
                key = "book-demian",
                title = QuoteGroupTitle.Book(DEMIAN),
                totalCount = 5,
                quotes = listOf(inside, bornFrom, egg),
                hiddenCount = 2,
            ),
        ),
        sort = QuoteSort.BOOK,
    )

    val noResult = content(totalCount = 48, emptyList(), query = "바다")

    val empty = QuoteListUiState(QuoteListContent.Empty)

    val longText = content(
        totalCount = 1,
        listOf(
            QuoteGroup(
                key = "book-long",
                title = QuoteGroupTitle.Book(
                    "아주 긴 제목을 가진 책이라서 머리글이 두 줄을 넘어가는 경우를 확인하는 책",
                ),
                totalCount = 1,
                quotes = listOf(
                    QuoteListItem(
                        id = "long",
                        text = "길게 이어지는 문장이에요. ".repeat(12).trim(),
                        bookTitle = "아주 긴 제목을 가진 책이라서 머리글이 두 줄을 넘어가는 경우",
                        author = "",
                        page = null,
                    ),
                ),
                hiddenCount = 0,
            ),
        ),
        sort = QuoteSort.BOOK,
    )

    private fun content(
        totalCount: Int,
        groups: List<QuoteGroup>,
        sort: QuoteSort = QuoteSort.LATEST,
        query: String = "",
    ) = QuoteListUiState(
        QuoteListContent.Content(totalCount, sort, TextFieldState(query), groups),
    )

    private fun november(quotes: List<QuoteListItem>) = QuoteGroup(
        key = "month-2026-11",
        title = QuoteGroupTitle.Month(YearMonth.of(2026, 11)),
        totalCount = quotes.size,
        quotes = quotes,
        hiddenCount = 0,
    )

    private fun prince(id: String, text: String) =
        QuoteListItem(id, text, PRINCE, PRINCE_AUTHOR, 92)

    private fun demian(id: String, text: String, page: Int) =
        QuoteListItem(id, text, DEMIAN, DEMIAN_AUTHOR, page)
}

@Composable
internal fun QuoteListSample(uiState: QuoteListUiState) {
    InklingTheme {
        QuoteListScreen(uiState, {}, {}, {}, {}, {}, {}, {})
    }
}

/** 문장을 지운 뒤의 목록. 앱처럼 되돌리기 토스트를 화면 밖에서 겹친다. */
@Composable
internal fun QuoteListDeletedSample() {
    InklingTheme {
        Box {
            QuoteListSample(QuoteListSamples.afterDelete)
            InklingToastHost(
                toast = InklingToastMessage(
                    id = 1,
                    text = stringResource(R.string.quote_toast_deleted),
                    actionLabel = stringResource(R.string.quote_toast_undo),
                ),
                onAction = {},
                onDismiss = {},
                contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
            )
        }
    }
}

@Preview(name = "목록", widthDp = 390, heightDp = 844)
@Preview(name = "목록 320, 글꼴 200%", widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun QuoteListPreview() = QuoteListSample(QuoteListSamples.list)

@Preview(name = "지운 뒤", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteListDeletedPreview() = QuoteListDeletedSample()

@Preview(name = "책별", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteListByBookPreview() = QuoteListSample(QuoteListSamples.byBook)

@Preview(name = "검색 결과 없음", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteListNoResultPreview() = QuoteListSample(QuoteListSamples.noResult)

@Preview(name = "빈 목록", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteListEmptyPreview() = QuoteListSample(QuoteListSamples.empty)

@Preview(name = "긴 글과 저자 없음", widthDp = 320, heightDp = 640)
@LargeFontPreview
@Composable
private fun QuoteListLongPreview() = QuoteListSample(QuoteListSamples.longText)

@Preview(name = "불러오는 중", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteListLoadingPreview() = QuoteListSample(QuoteListUiState())
