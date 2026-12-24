package com.project.inkling.ui.capture

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingTheme
import kotlin.math.roundToInt

/** 누르면 한 문장, 문지르면 지나간 글자를 고르는 책의 본문. 손잡이를 끌면 범위를 바꾼다. */
@Composable
internal fun HighlightablePage(
    page: BookPage,
    board: HighlightBoard,
    tool: UnderlineTool,
    actions: UnderlineActions,
    scrollState: ScrollState,
    viewportHeight: Int,
    scrollRequest: ScrollRequest?,
    canScrollScreen: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val textStyle = InklingTheme.typography.quotePage.copy(
        color = colors.text.primary,
        // 기기 언어와 상관없이 같은 모양이 되게 한국어로 정하고, 마침표가 올라가지 않게 locl을 끈다.
        localeList = LocaleList("ko-KR"),
        fontFeatureSettings = "'locl' 0",
        // 글자 폭을 정수 픽셀로 맞추면 줄 끝이 Figma보다 2dp 안팎 짧아진다.
        textMotion = TextMotion.Animated,
    )
    val badgeStyle = InklingTheme.typography.tabSelected.copy(color = colors.text.inverse)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val textStart = InklingTheme.spacing.space32 + InklingTheme.spacing.space4
    val textEnd = InklingTheme.spacing.space4

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val availableWidth = constraints.maxWidth - with(density) { (textStart + textEnd).roundToPx() }
        // 책의 줄이 모두 한 줄에 들어갈 때만 그 줄 위치를 따른다.
        val displayText = remember(page, availableWidth, textStyle, density) {
            val fits = page.lines.all { line ->
                textMeasurer.measure(line.text, textStyle).size.width <= availableWidth
            }
            if (fits) page.toLinedText() else DisplayText(page.text)
        }
        var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
        var drag by remember { mutableStateOf<PageDrag?>(null) }
        val currentActions by rememberUpdatedState(actions)
        val currentBoard by rememberUpdatedState(board)

        // 문지르거나 손잡이를 끄는 동안에는 손을 떼면 생길 모습을 미리 보여 준다.
        val preview = drag?.applyTo(board, tool, page.text) ?: board

        LaunchedEffect(scrollRequest) {
            val textLayout = layout ?: return@LaunchedEffect
            val target = scrollRequest ?: return@LaunchedEffect
            val highlight = board.highlights.firstOrNull { it.id == target.highlightId }
                ?: return@LaunchedEffect
            val line = textLayout.getLineForOffset(displayText.toDisplay(highlight.span.start))
            val lineTop = textLayout.getLineTop(line).roundToInt()
            val lineBottom = textLayout.getLineBottom(line).roundToInt()
            // 글은 위 여백만큼 내려가 그려진다. 스크롤한 뒤에는 그 여백이 줄 위에 남는다.
            val padding = with(density) { PageTopPadding.roundToPx() }
            val isHidden = lineTop + padding < scrollState.value ||
                lineBottom + padding > scrollState.value + viewportHeight
            if (isHidden) scrollState.scrollTo(lineTop)
        }

        val sentences = remember(page) { sentenceRanges(page.text) }
        val addLabel = stringResource(R.string.capture_action_add_sentence)
        val removeLabel = stringResource(R.string.capture_action_remove_sentence)
        val pickedState = stringResource(R.string.capture_picked_state, board.highlights.size.toString())
        BasicText(
            text = displayText.text,
            style = textStyle,
            onTextLayout = { layout = it },
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    stateDescription = pickedState
                    customActions = sentences.map { span ->
                        val isPicked = board.highlights.any { it.span.overlaps(span) }
                        val label = if (isPicked) removeLabel else addLabel
                        CustomAccessibilityAction(label.format(quoteText(page.text, span))) {
                            currentActions.onSentenceToggled(span)
                            true
                        }
                    }
                }
                // 손잡이가 글 바깥에도 있어 여백까지 손가락을 받는다.
                .pointerInput(page, displayText) {
                    detectPageGestures(
                        layout = { layout },
                        board = { currentBoard },
                        displayText = displayText,
                        textOrigin = Offset(textStart.toPx(), PageTopPadding.toPx()),
                        canScroll = { scrollState.maxValue > 0 || canScrollScreen() },
                        onTap = { offset -> currentActions.onTextTapped(offset) },
                        onDrag = { drag = it },
                        onDragEnd = { ended ->
                            drag = null
                            when (ended) {
                                is PageDrag.Rub -> currentActions.onTextDragged(ended.span)
                                is PageDrag.Handle ->
                                    currentActions.onHandleDragged(ended.id, ended.span)
                                null -> Unit
                            }
                        },
                    )
                }
                .drawWithContent {
                    val textLayout = layout
                    if (textLayout == null) {
                        drawContent()
                        return@drawWithContent
                    }
                    val segments = preview.highlights.map { highlight ->
                        textLayout.segmentsOf(
                            highlight.span,
                            displayText,
                            FollowingTextClearance.toPx(),
                        )
                    }
                    val handles = preview.highlights
                        .firstOrNull { it.id == preview.latestId }
                        ?.let { handleCenters(textLayout, it.span, displayText) }
                    val origin = Offset(textStart.toPx(), PageTopPadding.toPx())
                    drawHighlightFills(preview, segments, origin, colors)
                    drawContent()
                    drawHighlightMarks(
                        board = preview,
                        segments = segments,
                        origin = origin,
                        handles = handles,
                        colors = colors,
                        textMeasurer = textMeasurer,
                        badgeStyle = badgeStyle,
                    )
                }
                // 그리기와 손가락 위치가 같은 좌표를 쓰도록 여백은 마지막에 둔다.
                .padding(
                    start = textStart,
                    top = PageTopPadding,
                    end = textEnd,
                    bottom = PageBottomPadding,
                ),
        )
    }
}

private val PageTopPadding = 18.dp

// 마지막 줄의 손잡이가 스크롤 영역에 잘리지 않는 여백
private val PageBottomPadding = 8.dp
