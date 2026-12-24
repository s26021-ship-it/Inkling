package com.project.inkling.ui.capture

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** 손가락을 떼기 전의 끌기. */
internal sealed interface PageDrag {
    /** 형광펜이나 지우개로 문지르는 중. */
    data class Rub(val span: TextSpan) : PageDrag

    /** 선택 손잡이를 끄는 중. */
    data class Handle(val id: Int, val span: TextSpan) : PageDrag

    fun applyTo(board: HighlightBoard, tool: UnderlineTool, text: String): HighlightBoard =
        when (this) {
            is Rub -> trimmedSpan(text, span.start, span.end)?.let {
                if (tool == UnderlineTool.PEN) board.paint(it) else board.erase(it, text)
            }

            is Handle -> trimmedSpan(text, span.start, span.end)?.let { board.resize(id, it) }
        } ?: board
}

private class GrabbedHandle(
    val highlight: Highlight,
    val edge: HandleEdge,
    // 끌기 시작한 쪽 글자의 줄 가운데. 손가락이 움직인 만큼 여기서 옮긴다.
    val anchor: Offset,
)

/**
 * 누르기, 문지르기, 손잡이 끌기를 가른다.
 *
 * 손잡이가 아닌 곳에서 시작했는데 글 바깥이면 무시한다. 취소된 제스처는 반영하지 않는다.
 *
 * @param textOrigin 이 영역에서 글이 시작하는 위치.
 */
internal suspend fun PointerInputScope.detectPageGestures(
    layout: () -> TextLayoutResult?,
    board: () -> HighlightBoard,
    displayText: DisplayText,
    textOrigin: Offset,
    canScroll: () -> Boolean,
    onTap: (offset: Int) -> Unit,
    onDrag: (PageDrag?) -> Unit,
    onDragEnd: (PageDrag?) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val textLayout = layout() ?: return@awaitEachGesture
        val start = down.position - textOrigin
        val handle = grabbedHandle(textLayout, board(), displayText, start)
        val isOnText = textLayout.isOnText(start, TextHitSlop.toPx())
        if (handle == null && !isOnText) return@awaitEachGesture
        var isDragging = false
        var drag: PageDrag? = null
        var finished = false
        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                // 스크롤이 가져갔거나 손가락이 더 닿으면 그만둔다.
                if (change.isConsumed || event.changes.count { it.pressed } > 1) break
                if (!change.pressed) {
                    change.consume()
                    finished = true
                    if (isDragging) {
                        onDragEnd(drag)
                    } else if (isOnText) {
                        textLayout.characterAt(start)?.let { onTap(displayText.toLogical(it)) }
                    }
                    break
                }
                val moved = change.position - down.position
                if (!isDragging && moved.getDistance() > viewConfiguration.touchSlop) {
                    // 스크롤할 것이 있으면 세로로 문지른 손가락은 스크롤에 넘긴다.
                    if (handle == null && canScroll() && abs(moved.y) > abs(moved.x)) break
                    isDragging = true
                }
                if (isDragging) {
                    drag = if (handle == null) {
                        val from = displayText.toLogical(textLayout.getOffsetForPosition(start))
                        val to = displayText.toLogical(
                            textLayout.getOffsetForPosition(change.position - textOrigin),
                        )
                        PageDrag.Rub(TextSpan(minOf(from, to), maxOf(from, to)))
                    } else {
                        val offset = displayText.toLogical(
                            textLayout.getOffsetForPosition(handle.anchor + moved),
                        )
                        PageDrag.Handle(
                            handle.highlight.id,
                            handle.highlight.span.movedEdge(handle.edge, offset),
                        )
                    }
                    onDrag(drag)
                    change.consume()
                } else if (handle != null) {
                    // 손잡이를 잡은 손가락은 끌기 전에도 스크롤에 넘기지 않는다.
                    change.consume()
                }
            }
        } finally {
            if (!finished) onDragEnd(null)
        }
    }
}

/**
 * 손가락에서 48dp 영역 안에 있는 손잡이 가운데 더 가까운 것.
 * 칠 밖의 글자 위라면 손잡이 가운데에서 12dp 안이어야 한다.
 */
private fun PointerInputScope.grabbedHandle(
    textLayout: TextLayoutResult,
    board: HighlightBoard,
    displayText: DisplayText,
    position: Offset,
): GrabbedHandle? {
    val highlight = board.highlights.firstOrNull { it.id == board.latestId } ?: return null
    // 칠 밖의 글자에서 시작하면 옆 문장을 문지르려는 것일 수 있어 손잡이 가까이에서만 잡는다.
    val isOnOtherText = textLayout.isOnText(position, TextHitSlop.toPx()) &&
        textLayout.characterAt(position)
            ?.let { displayText.toLogical(it) !in highlight.span } == true
    val segments = textLayout.segmentsOf(highlight.span, displayText)
    val centers = handleCenters(textLayout, highlight.span, displayText) ?: return null
    val reach = HandleTouchSize.toPx() / 2
    val first = segments.first()
    val last = segments.last()
    return listOf(
        Triple(HandleEdge.START, centers.first, Offset(first.left, first.center.y)),
        Triple(HandleEdge.END, centers.second, Offset(last.right, last.center.y)),
    )
        .filter { (_, center, _) ->
            abs(center.x - position.x) <= reach && abs(center.y - position.y) <= reach &&
                (!isOnOtherText || (center - position).getDistance() <= HandleNearRadius.toPx())
        }
        .minByOrNull { (_, center, _) -> (center - position).getDistance() }
        ?.let { (edge, _, anchor) -> GrabbedHandle(highlight, edge, anchor) }
}

private fun TextLayoutResult.isOnText(position: Offset, slop: Float): Boolean {
    if (position.y < 0f || position.y >= size.height) return false
    val line = getLineForVerticalPosition(position.y)
    return position.x >= getLineLeft(line) - slop && position.x <= getLineRight(line) + slop
}

/** 손가락 아래의 글자. 커서 자리가 글자 뒤로 잡히면 한 칸 당긴다. */
private fun TextLayoutResult.characterAt(position: Offset): Int? {
    val length = layoutInput.text.length
    if (length == 0) return null
    val line = getLineForVerticalPosition(position.y)
    val lineStart = getLineStart(line)
    val lineEnd = getLineEnd(line, visibleEnd = true)
    var offset = getOffsetForPosition(position).coerceIn(lineStart, lineEnd)
    if (offset > lineStart && (offset == lineEnd || position.x < getBoundingBox(offset).left)) {
        offset--
    }
    return offset.coerceIn(0, length - 1)
}

private val TextHitSlop = 8.dp
private val HandleTouchSize = 48.dp
private val HandleNearRadius = 12.dp
