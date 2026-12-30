package com.project.inkling.ui.component

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.project.inkling.ui.theme.InklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import com.project.inkling.ui.theme.inklingCoverColorOf

/** 색이 null이면 회색 표지다. 표지를 받는 컴포넌트는 두 표지를 모두 확인한다. */
@Composable
private fun previewCoverColors(): List<InklingCoverColor?> =
    listOf(null, InklingTheme.colors.cover.navy)

@Preview(name = "책 표지", widthDp = 390)
@Composable
private fun BookCoverPreviews() {
    PreviewPage {
        val coverColors = with(InklingTheme.colors.cover) {
            listOf(navy, ivory, red, green, gray, tan, null)
        }
        coverColors.forEach { color ->
            Row(horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space24)) {
                BookCoverSize.entries.forEach { size ->
                    BookCover("데미안", "저자", color, size)
                }
            }
        }
    }
}

@Preview(name = "책 표지 긴 제목", widthDp = 390)
@Preview(name = "책 표지 긴 제목, 글꼴 200%", widthDp = 390, fontScale = 2f)
@Composable
private fun LongTitleCoverPreview() {
    PreviewPage {
        Row(horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space24)) {
            BookCoverSize.entries.forEach { size ->
                BookCover(LONG_TITLE, LONG_AUTHOR, InklingTheme.colors.cover.ivory, size)
            }
        }
    }
}

@Preview(name = "표지 미리보기", widthDp = 390)
@Composable
private fun LargeCoverPreview() {
    PreviewPage {
        BookCoverPreview("달빛 서재", "홍길동", InklingTheme.colors.cover.navy)
        BookCoverPreview("달빛 서재", "홍길동", color = null)
        BookCoverPreview("달빛 서재", "", inklingCoverColorOf(InklingTheme.colors.card.mist.background))
    }
}

@Preview(name = "책 카드", widthDp = 390)
@Preview(name = "책 카드 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun BookCardPreview() {
    PreviewPage {
        Row(horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space20)) {
            previewCoverColors().forEach { color ->
                BookCard("달빛 서재", "홍길동", color, 9, "완독", 3, {}, Modifier.weight(1f))
            }
            BookCard(LONG_TITLE, "", null, 0, "읽고 싶은", 0, {}, Modifier.weight(1f))
        }
    }
}

@Preview(name = "책 행", widthDp = 390)
@Preview(name = "책 행 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun BookRowPreview() {
    PreviewPage {
        val states = listOf(
            BookRowState.Action("추가", onActionClick = {}, onBookClick = {}),
            BookRowState.OnShelf(onClick = {}),
            BookRowState.Selectable(isSelected = true, onClick = {}),
            BookRowState.Selectable(isSelected = false, onClick = {}),
            BookRowState.Navigate(onClick = {}),
        )
        states.forEach { state ->
            previewCoverColors().forEach { color ->
                BookRow("데미안", "헤르만 헤세", color, state, publication = "민음사, 2000")
            }
        }
        BookRow(LONG_TITLE, "", null, states.first())
    }
}

@Preview(name = "책 선택 칸", widthDp = 390)
@Preview(name = "책 선택 칸 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun BookSelectFieldPreview() {
    PreviewPage {
        previewCoverColors().forEach { color ->
            BookSelectField("데미안", "헤르만 헤세", color, onClick = {}, page = "98쪽")
        }
        BookSelectField(LONG_TITLE, LONG_AUTHOR, null, onClick = {})
        BookSelectField(title = null, author = "", coverColor = null, onClick = {})
    }
}

@Preview(name = "별점", widthDp = 390)
@Composable
private fun RatingPreview() {
    PreviewPage {
        listOf(0, 1, 5, 9, 10).forEach { rating ->
            RatingStars(rating)
            RatingInput(rating, onRatingChange = {})
        }
    }
}

@Preview(name = "별점 입력, 누르기와 밀기", widthDp = 390)
@Composable
private fun RatingInputPreview() {
    var rating by remember { mutableIntStateOf(7) }
    PreviewPage {
        RatingInput(rating = rating, onRatingChange = { rating = it })
        RatingStars(rating)
    }
}

@Preview(name = "독서 요약과 책 정보", widthDp = 390)
@Preview(name = "독서 요약과 책 정보 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun ReadingSummaryPreview() {
    PreviewPage {
        ReadingSummary("없음", quoteCount = 0)
        listOf(false, true).forEach { isExpanded ->
            ReadingSummary(
                period = "2026.11.2–2026.11.20",
                quoteCount = 3,
                periodDays = 19,
                bookInfo = {
                    BookInfoSection(
                        isExpanded = isExpanded,
                        onExpandedChange = {},
                        description = "한 소년이 두 세계 사이에서 흔들리며\n" +
                            "자기 자신에게 이르는 길을 찾아가는 이야기예요.",
                        publisher = "민음사",
                        publishYear = 2000,
                        pageCount = 240,
                        isbn = "000-00-000-0000-0",
                    )
                },
            )
        }
        BookInfoSection(isExpanded = true, onExpandedChange = {}, publisher = "민음사")
    }
}

@Preview(name = "상태 행과 기록 칸", widthDp = 390)
@Preview(name = "상태 행과 기록 칸 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun StatusAndRecordPreview() {
    PreviewPage {
        Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4)) {
            listOf("읽고 싶은", "읽는 중", "완독", "중단").forEach { label ->
                StatusRow(
                    label = label,
                    selected = label == "완독",
                    onClick = {},
                    description = "다 읽은 날이 비어 있으면 오늘로 채워져요".takeIf { label == "완독" },
                )
            }
        }
        ReadingStatusChip("완독", onClick = {})
        Row(horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space12)) {
            RecordTile(InklingIcons.Books, "12권", "올해 읽은 책", {}, Modifier.weight(1f))
            RecordTile(InklingIcons.Quote, "48개", "모은 문장", {}, Modifier.weight(1f))
        }
    }
}

@Preview(name = "책 띠", widthDp = 390)
@Preview(name = "책 띠 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun BookBandPreview() {
    PreviewPage {
        val shape = InklingTheme.shapes.lg
        val pageState = remember { TextFieldState("92") }
        previewCoverColors().forEach { color ->
            BookBand("어린 왕자", "앙투안 드 생텍쥐페리", color, pageState, {}, shape = shape)
        }
        BookBand(null, "", null, remember { TextFieldState() }, {}, shape = shape)
        PreviewInteraction(FocusInteraction.Focus()) {
            BookBand("데미안", "헤르만 헤세", null, pageState, {}, shape = shape)
        }
        BookBand(LONG_TITLE, LONG_AUTHOR, null, pageState, {}, shape = shape)
        previewCoverColors().forEach { color ->
            DarkBookBand(
                title = "데미안",
                author = "헤르만 헤세",
                coverColor = color,
                detail = "98쪽 · 2026년 11월 12일에 밑줄",
                onClick = {},
                modifier = Modifier.padding(top = InklingTheme.spacing.space16),
            )
        }
    }
}

@Preview(name = "색 고르기", widthDp = 390)
@Preview(name = "색 고르기 320", widthDp = 320)
@Preview(name = "색 고르기 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun ColorPalettePreview() {
    PreviewPage {
        val colors = InklingTheme.colors
        val selections = listOf(
            null,
            colors.card.navy.background,
            colors.card.white.background,
            colors.action.danger.copy(green = 0.5f),
        )
        selections.forEach { selected ->
            ColorPalette(selected, onColorSelected = {}, onCustomClick = {})
        }
    }
}

@Preview(name = "색 직접 고르기", widthDp = 390)
@Preview(name = "색 직접 고르기 320, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun ColorPickerPreview() {
    PreviewPage {
        ColorPickerContent(
            state = rememberColorPickerState(InklingTheme.colors.card.blue.background),
            guide = "글자색은 배경에 맞춰 읽기 쉽게 바뀌어요.",
            onConfirmClick = {},
        )
    }
}

@Preview(name = "색 직접 고르기 잘못된 코드", widthDp = 390)
@Composable
private fun InvalidColorCodePreview() {
    PreviewPage {
        val hsvState = remember { mutableStateOf(HsvColor(222f, 0.49f, 0.47f)) }
        ColorPickerContent(
            state = remember { ColorPickerState(hsvState, TextFieldState("#3D4")) },
            guide = "글자색은 표지에 맞춰 읽기 쉽게 바뀌어요.",
            onConfirmClick = {},
        )
    }
}

private const val LONG_TITLE = "참을 수 없는 존재의 가벼움과 무거움에 대한 아주 긴 이야기"
private const val LONG_AUTHOR = "앙투안 마리 장바티스트 로제 드 생텍쥐페리"
