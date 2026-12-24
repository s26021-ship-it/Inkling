package com.project.inkling.ui.capture

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingColors

/**
 * 칠 하나가 줄마다 차지하는 글자 폭과 줄의 위아래.
 *
 * @param clearance 띄어 쓴 다음 글자가 같은 줄에 있으면 그 글자에서 이만큼 앞에서 끝낸다.
 */
internal fun TextLayoutResult.segmentsOf(
    span: TextSpan,
    displayText: DisplayText,
    clearance: Float = 0f,
): List<Rect> {
    val text = layoutInput.text
    val start = displayText.toDisplay(span.start)
    val end = displayText.toDisplay(span.end - 1) + 1
    if (start >= end || end > text.length) return emptyList()
    return (getLineForOffset(start)..getLineForOffset(end - 1)).mapNotNull { line ->
        var first = maxOf(start, getLineStart(line))
        var last = minOf(end, getLineEnd(line)) - 1
        while (first <= last && text[first].isWhitespace()) first++
        while (last >= first && text[last].isWhitespace()) last--
        if (first > last) {
            null
        } else {
            var next = last + 1
            while (next < getLineEnd(line) && text[next].isWhitespace()) next++
            val right = getBoundingBox(last).right
            val isFollowedByWord = next > last + 1 && next < getLineEnd(line)
            Rect(
                left = getBoundingBox(first).left,
                top = getLineTop(line),
                right = if (isFollowedByWord) {
                    minOf(right, getBoundingBox(next).left - clearance)
                } else {
                    right
                },
                bottom = getLineBottom(line),
            )
        }
    }
}

/**
 * 시작 손잡이와 끝 손잡이의 가운데. 칠할 글자가 없으면 null이다.
 *
 * 줄 중간에서 시작해 시작 손잡이가 앞 글자를 가리면 줄 아래로 내린다.
 */
internal fun Density.handleCenters(
    layout: TextLayoutResult,
    span: TextSpan,
    displayText: DisplayText,
): Pair<Offset, Offset>? {
    val segments = layout.segmentsOf(span, displayText, FollowingTextClearance.toPx())
    if (segments.isEmpty()) return null
    val first = segments.first()
    val last = segments.last()
    val radius = HandleSize.toPx() / 2
    val startX = first.left - HandleStartOutset.toPx()
    val precedingRight = layout.textRightBefore(displayText.toDisplay(span.start))
    val coversText = precedingRight != null && precedingRight > startX - radius
    val startTop = if (coversText) END_HANDLE_TOP else START_HANDLE_TOP
    return Pair(
        Offset(startX, first.top + first.height * startTop + radius),
        Offset(last.right + HandleEndOutset.toPx(), last.top + last.height * END_HANDLE_TOP + radius),
    )
}

/** [offset]의 글자 앞, 같은 줄에 있는 마지막 글자의 오른쪽 끝. 줄 첫머리면 null이다. */
private fun TextLayoutResult.textRightBefore(offset: Int): Float? {
    val lineStart = getLineStart(getLineForOffset(offset))
    var previous = offset - 1
    while (previous >= lineStart && layoutInput.text[previous].isWhitespace()) previous--
    return if (previous >= lineStart) getBoundingBox(previous).right else null
}

/** 글 아래에 깔리는 칠과 밑줄. 세로 위치는 글꼴 배율을 따라가도록 줄 높이의 비율로 정한다. */
internal fun DrawScope.drawHighlightFills(
    board: HighlightBoard,
    segments: List<List<Rect>>,
    origin: Offset,
    colors: InklingColors,
) {
    board.highlights.forEachIndexed { index, highlight ->
        val fill = if (highlight.id == board.latestId) {
            colors.surface.highlight
        } else {
            colors.surface.selected
        }
        segments[index].forEach { segment ->
            val rect = segment.translate(origin)
            drawRoundRect(
                color = fill,
                topLeft = Offset(rect.left - FillOverhang.toPx(), rect.top + rect.height * FILL_TOP),
                size = Size(rect.width + FillOverhang.toPx() * 2, rect.height * FILL_HEIGHT),
                cornerRadius = CornerRadius(FillCorner.toPx()),
            )
            drawRoundRect(
                color = colors.decoration.underline,
                topLeft = Offset(
                    rect.left - UnderlineOverhang.toPx(),
                    rect.top + rect.height * UNDERLINE_TOP,
                ),
                size = Size(rect.width + UnderlineOverhang.toPx() * 2, UnderlineHeight.toPx()),
                cornerRadius = CornerRadius(UnderlineHeight.toPx() / 2),
            )
        }
    }
}

/** 글 위에 얹는 번호 배지와, 가장 최근 칠의 양 끝 손잡이. */
internal fun DrawScope.drawHighlightMarks(
    board: HighlightBoard,
    segments: List<List<Rect>>,
    origin: Offset,
    handles: Pair<Offset, Offset>?,
    colors: InklingColors,
    textMeasurer: TextMeasurer,
    badgeStyle: TextStyle,
) {
    board.highlights.forEachIndexed { index, highlight ->
        val rects = segments[index].map { it.translate(origin) }
        if (rects.isEmpty()) return@forEachIndexed
        val first = rects.first()
        val number = textMeasurer.measure((index + 1).toString(), badgeStyle)
        // Figma의 흰 테두리는 18dp 원 바깥에 있다. 숫자가 커지면 배지도 함께 커진다.
        val badgeSize = maxOf(BadgeSize.toPx(), number.size.height.toFloat()) +
            BadgeBorder.toPx() * 2
        val badgeCenter = Offset(
            x = first.left - BadgeStartOutset.toPx() + BadgeSize.toPx() / 2,
            y = first.top - BadgeTopOutset.toPx() + BadgeSize.toPx() / 2,
        )
        drawRingedCircle(badgeCenter, badgeSize, colors.action.primary, colors.surface.card)
        drawText(
            textLayoutResult = number,
            topLeft = badgeCenter - Offset(number.size.width / 2f, number.size.height / 2f),
        )
        if (highlight.id == board.latestId) {
            handles?.toList()?.forEach { center ->
                drawRingedCircle(
                    center + origin,
                    HandleSize.toPx(),
                    colors.surface.onDark,
                    colors.surface.card,
                )
            }
        }
    }
}

private fun DrawScope.drawRingedCircle(center: Offset, diameter: Float, fill: Color, ring: Color) {
    val radius = diameter / 2 - BadgeBorder.toPx() / 2
    drawCircle(fill, radius, center)
    drawCircle(ring, radius, center, style = Stroke(BadgeBorder.toPx()))
}

// Figma의 배지는 칠(글자보다 4dp 넓다)에서 12dp 왼쪽이다.
// Figma의 32dp 줄에서 칠은 3dp 아래 26dp 높이, 밑줄은 28dp 아래, 손잡이는 21dp와 24dp 아래다.
private const val FILL_TOP = 3f / 32f
private const val FILL_HEIGHT = 26f / 32f
private const val UNDERLINE_TOP = 28f / 32f
private const val START_HANDLE_TOP = 21f / 32f
private const val END_HANDLE_TOP = 24f / 32f
private val FillOverhang = 4.dp
private val FillCorner = 4.dp

// 칠(글자보다 4dp 넓다)이 다음 낱말에서 3dp 떨어지게 한다.
internal val FollowingTextClearance = 7.dp
private val UnderlineOverhang = 2.dp
private val UnderlineHeight = 2.dp
private val BadgeSize = 18.dp
private val BadgeBorder = 2.dp
private val BadgeStartOutset = 16.dp
private val BadgeTopOutset = 7.dp
private val HandleSize = 16.dp
private val HandleStartOutset = 7.dp
private val HandleEndOutset = 4.dp
