package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.project.inkling.ui.theme.InklingCoverColor
import com.project.inkling.ui.theme.InklingTheme

@Preview(name = "밑줄 문장", widthDp = 390)
@Preview(name = "밑줄 문장 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun UnderlinedQuotePreview() {
    PreviewPage {
        UnderlinedQuote("새는 알에서 나오려고", UnderlinedQuoteStyle.Hero)
        Box(
            Modifier
                .background(InklingTheme.colors.bg.brand, InklingTheme.shapes.md)
                .padding(InklingTheme.spacing.space16),
        ) {
            UnderlinedQuote(QUOTE, UnderlinedQuoteStyle.OnDark)
        }
        UnderlinedQuote("첫 줄이에요.\n\n빈 줄 다음이에요.", UnderlinedQuoteStyle.Card)
        UnderlinedQuote("$QUOTE $QUOTE", UnderlinedQuoteStyle.Card, maxLines = 2)
    }
}

@Preview(name = "문장 행", widthDp = 390)
@Preview(name = "문장 행 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun QuoteRowPreview() {
    PreviewPage {
        QuoteRow(
            quote = QUOTE,
            source = "헤르만 헤세, 『데미안』",
            page = "98쪽",
            date = "2026년 11월 12일",
            thought = "나를 가두던 껍질을 깨야 새로운 내가 된다는 말. 지금 나한테 필요한 문장.",
            onClick = {},
            onMoreClick = {},
        )
        QuoteRow(
            quote = "눈에 보이지 않아.",
            source = "아주 긴 이름의 저자, 『아주 긴 제목을 가진 책의 이름』",
            page = "98쪽",
            date = "2026년 11월 12일",
        )
        QuoteRow(quote = "눈에 보이지 않아.", page = "9쪽", onMoreClick = {})
        QuoteRow(quote = "눈에 보이지 않아.")
    }
}

@Preview(name = "최근 문장 행", widthDp = 390)
@Preview(name = "최근 문장 행 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun RecentQuoteRowPreview() {
    PreviewPage {
        listOf(null, InklingTheme.colors.cover.tan).forEach { color ->
            RecentQuoteRow(
                quote = "가장 중요한 것은\n눈에 보이지 않아.",
                bookTitle = "어린 왕자",
                author = "",
                coverColor = color,
                date = "2026년 12월 18일",
                onClick = {},
            )
        }
        RecentQuoteRow("$QUOTE $QUOTE", "아주 긴 제목을 가진 책의 이름", "", null, "2026년 12월 18일", {})
    }
}

@Preview(name = "담은 문장 행", widthDp = 390)
@Preview(name = "담은 문장 행 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun PickedQuoteRowPreview() {
    PreviewPage {
        Column {
            PickedQuoteRow(1, "그는 오래도록 창밖을 바라보았다.", {}, {})
            PickedQuoteRow(12, LITTLE_PRINCE_QUOTE, {}, {})
        }
    }
}

@Preview(name = "공유 카드", widthDp = 390)
@Composable
private fun ShareCardPreview() {
    PreviewPage {
        val backgrounds = with(InklingTheme.colors.card) {
            listOf(navy, blue, blueGray, mist, white, paper, ivory, tan, green, red, night)
        }.map { it.background }
        (backgrounds + InklingTheme.colors.text.secondary).forEach { background ->
            ShareCard(SHARED_QUOTE, SOURCE, background)
        }
    }
}

@Preview(name = "공유 카드 생각과 긴 문장", widthDp = 390)
@Preview(name = "공유 카드 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun LongShareCardPreview() {
    PreviewPage {
        val background = InklingTheme.colors.card.navy.background
        ShareCard(
            quote = SHARED_QUOTE,
            source = SOURCE,
            background = background,
            thought = "나를 가두던 껍질을 깨야 새로운 내가 된다는 말.",
        )
        listOf(3, 5, 20).forEach { count ->
            ShareCard("$QUOTE ".repeat(count).trim(), SOURCE, background)
        }
    }
}

@Preview(name = "문장과 책 카드", widthDp = 390)
@Preview(name = "문장과 책 카드 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun QuoteWithBookCardPreview() {
    PreviewPage {
        QuoteCardSample(isEditing = false)
        QuoteCardSample(isEditing = true)
        PreviewInteraction(FocusInteraction.Focus()) { QuoteCardSample(isEditing = true) }
        QuoteCardSample(isEditing = true, quote = "", coverColor = InklingTheme.colors.cover.red)
    }
}

@Composable
private fun QuoteCardSample(
    isEditing: Boolean,
    quote: String = LITTLE_PRINCE_QUOTE,
    coverColor: InklingCoverColor? = null,
) {
    val pageState = remember { TextFieldState("92") }
    QuoteWithBookCard(
        quoteState = remember { TextFieldState(quote) },
        isEditing = isEditing,
        onEditRequest = {},
        placeholder = "마음에 남은 문장을 적어주세요",
    ) {
        BookBand("어린 왕자", "앙투안 드 생텍쥐페리", coverColor, pageState, onBookClick = {})
    }
}

@Preview(name = "생각 메모", widthDp = 390)
@Preview(name = "생각 메모 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun ThoughtMemoPreview() {
    PreviewPage {
        val thought = "나를 가두던 껍질을 깨야 새로운 내가 된다는 말. 지금 나한테 필요한 문장."
        ThoughtMemo(remember { TextFieldState() })
        ThoughtMemo(remember { TextFieldState(thought) })
        ThoughtMemo(remember { TextFieldState("$thought ".repeat(3)) })
        PreviewInteraction(FocusInteraction.Focus()) { ThoughtMemo(remember { TextFieldState() }) }
    }
}

private const val QUOTE = "새는 알에서 나오려고 투쟁한다. 알은 세계이다."
private const val SHARED_QUOTE = "새는 알에서\n나오려고 투쟁한다.\n알은 세계이다."
private const val LITTLE_PRINCE_QUOTE = "네 장미를 그토록 소중하게 만든 건 네가 장미에게 들인 시간이야."
private const val SOURCE = "헤르만 헤세, 『데미안』 98쪽"
