package com.project.inkling.ui.quote.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.LargeFontSheetPreview
import com.project.inkling.ui.component.LongPreviewTitle
import com.project.inkling.ui.theme.InklingTheme
import java.time.LocalDate

// Figma 8-1010, 107-3485, 8-1881과 같은 내용의 견본이다.
internal object QuoteDetailSamples {
    private val withThoughtContent = QuoteDetailContent.Content(
        text = "새는 알에서 나오려고 투쟁한다.\n알은 세계이다.",
        page = 98,
        underlinedDate = LocalDate.of(2026, 11, 12),
        bookId = "demian",
        bookTitle = "데미안",
        author = "헤르만 헤세",
        coverColor = null,
        thought = QuoteThoughtState.Read(
            "나를 가두던 껍질을 깨야 새로운 내가 된다는 말.\n지금 나한테 필요한 문장.",
            LocalDate.of(2026, 11, 12),
        ),
        otherQuotes = listOf(
            OtherQuote("d3", "나는 내 속에서 저절로 솟아나는 것,\n바로 그것을 살아보려 했다.", 9),
            OtherQuote("d1", "태어나려는 자는 하나의 세계를\n깨뜨려야 한다.", 98),
        ),
    )

    val withThought = QuoteDetailUiState(withThoughtContent)

    val more = withThought.copy(isMoreOpen = true)

    val edited = withThought.copy(editedToastId = 1)

    val withoutThought = QuoteDetailUiState(
        QuoteDetailContent.Content(
            text = "가장 중요한 것은\n눈에 보이지 않아.",
            page = 92,
            underlinedDate = LocalDate.of(2026, 12, 18),
            bookId = "prince",
            bookTitle = "어린 왕자",
            author = "앙투안 드 생텍쥐페리",
            coverColor = null,
            thought = QuoteThoughtState.Write(TextFieldState()),
            otherQuotes = listOf(
                OtherQuote("p2", "그는 오래도록 창밖을 바라보았다.", 92),
                OtherQuote(
                    "p3",
                    "네 장미를 그토록 소중하게 만든 건\n네가 장미에게 들인 시간이야.",
                    92,
                ),
            ),
        ),
    )

    val alone = QuoteDetailUiState(
        withThoughtContent.copy(page = null, author = "", otherQuotes = emptyList()),
    )
}

@Composable
internal fun QuoteDetailSample(uiState: QuoteDetailUiState) {
    InklingTheme {
        QuoteDetailScreen(uiState, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(name = "상세", widthDp = 390, heightDp = 1030)
@Preview(name = "상세 320, 글꼴 200%", widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun QuoteDetailPreview() = QuoteDetailSample(QuoteDetailSamples.withThought)

@Preview(name = "생각 없음", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteDetailNoThoughtPreview() = QuoteDetailSample(QuoteDetailSamples.withoutThought)

@Preview(name = "쪽수·저자·다른 문장 없음", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteDetailAlonePreview() = QuoteDetailSample(QuoteDetailSamples.alone)

@Preview(name = "고친 뒤", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteDetailEditedPreview() = QuoteDetailSample(QuoteDetailSamples.edited)

@Preview(name = "불러오는 중", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteDetailLoadingPreview() = QuoteDetailSample(QuoteDetailUiState())

// 시트는 정지 Preview에 나오지 않아 본문만 그린다.
@Preview(name = "더보기 메뉴", widthDp = 390)
@LargeFontSheetPreview
@Composable
private fun QuoteMoreContentPreview() {
    InklingTheme {
        Box(
            Modifier
                .background(InklingTheme.colors.surface.card)
                .padding(InklingTheme.spacing.space20),
        ) {
            QuoteMoreContent(quote = "새는 알에서 나오려고 투쟁한다.\n알은 세계이다.", onSelect = {})
        }
    }
}

@LargeFontPreview
@Composable
private fun QuoteDetailLongTitlePreview() {
    val content = QuoteDetailSamples.withThought.content as QuoteDetailContent.Content
    QuoteDetailSample(
        QuoteDetailSamples.withThought.copy(content = content.copy(bookTitle = LongPreviewTitle)),
    )
}

// 시트는 별도 창이라 대화형 Preview나 에뮬레이터에서 본다.
@LargeFontPreview
@Composable
private fun QuoteDetailMoreSheetPreview() = QuoteDetailSample(QuoteDetailSamples.more)
