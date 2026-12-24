package com.project.inkling.ui.capture

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** 인식기가 돌려준 줄 하나. 좌표는 기울기를 편 뒤의 값이다. */
data class OcrLine(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val height: Float get() = bottom - top
    val width: Float get() = right - left
    val centerY: Float get() = (top + bottom) / 2
}

data class OcrPoint(val x: Float, val y: Float)

/** 기울어진 채로의 줄. [corners]는 줄의 네 꼭짓점이다. */
data class OcrQuad(val text: String, val corners: List<OcrPoint>, val angleDegrees: Float)

/** 줄 각도의 중앙값만큼 되돌려, 기운 사진에서도 위아래 순서가 겹치지 않게 한다. */
internal fun straightened(quads: List<OcrQuad>): List<OcrLine> {
    if (quads.isEmpty()) return emptyList()
    val radians = Math.toRadians(quads.map { it.angleDegrees }.median().toDouble())
    val cosine = cos(radians).toFloat()
    val sine = sin(radians).toFloat()
    return quads.map { quad ->
        val xs = quad.corners.map { it.x * cosine + it.y * sine }
        val ys = quad.corners.map { it.y * cosine - it.x * sine }
        OcrLine(quad.text, xs.min(), ys.min(), xs.max(), ys.max())
    }
}

/**
 * 인식한 줄을 읽는 순서의 한 쪽으로 만든다. 글자나 숫자가 있는 본문이 없으면 null이다.
 *
 * 두 쪽을 펼친 사진은 왼쪽 쪽을 먼저 읽고, 위아래 끝의 숫자만 있는 줄은 쪽수로 옮긴다.
 */
internal fun arrangePage(lines: List<OcrLine>): BookPage? {
    val columns = splitColumns(lines.filter { it.text.isNotBlank() })
        .map { column -> mergeRows(column) }
    var pageNumber: Int? = null
    val bodies = columns.map { rows ->
        val numbers = listOf(rows.lastOrNull(), rows.firstOrNull())
            .mapNotNull { row -> row?.let { pageNumberOf(it.text) }?.let { row to it } }
        if (pageNumber == null) pageNumber = numbers.firstOrNull()?.second
        rows.filterNot { row -> numbers.any { it.first === row } }
    }.filter { it.isNotEmpty() }

    val hasContent = bodies.any { rows -> rows.any { row -> row.text.any(Char::isLetterOrDigit) } }
    if (!hasContent) return null

    val pageLines = bodies.flatMapIndexed { columnIndex, rows ->
        val shape = ColumnShape.of(rows)
        rows.mapIndexed { index, row ->
            val next = rows.getOrNull(index + 1)
            // 다음 쪽으로 이어지는 문장은 위치로 알 수 없어 글만 본다.
            val following = next ?: bodies.getOrNull(columnIndex + 1)?.first()
            val joiner = when {
                following == null -> LineJoiner.SPACE
                next != null && shape.startsParagraph(row, next) -> LineJoiner.PARAGRAPH
                else -> textJoiner(row.text, following.text)
            }
            PageLine(lineText(row.text, joiner), joiner)
        }
    }
    return BookPage(pageLines, pageNumber)
}

/** 어느 줄도 지나지 않는 넓은 세로 틈 양쪽에 본문 줄이 있으면 두 쪽으로 본다. */
private fun splitColumns(lines: List<OcrLine>): List<List<OcrLine>> {
    if (lines.size < MIN_COLUMN_LINES * 2) return listOf(lines)
    val height = lines.map { it.height }.median()
    var coveredRight = Float.NEGATIVE_INFINITY
    for (line in lines.sortedBy { it.left }) {
        if (line.left - coveredRight >= height * GUTTER_HEIGHTS) {
            val (leftSide, rightSide) = lines.partition { it.right <= coveredRight }
            val isSpread = listOf(leftSide, rightSide).all { side ->
                side.size >= MIN_COLUMN_LINES &&
                    side.map { it.width }.median() >= height * MIN_COLUMN_WIDTH_HEIGHTS
            }
            if (isSpread) return listOf(leftSide, rightSide)
        }
        coveredRight = maxOf(coveredRight, line.right)
    }
    return listOf(lines)
}

/** 같은 높이의 조각을 왼쪽부터 이어 한 줄로 만들고 위에서 아래로 늘어놓는다. */
private fun mergeRows(lines: List<OcrLine>): List<OcrLine> {
    val rows = mutableListOf<MutableList<OcrLine>>()
    lines.sortedBy { it.centerY }.forEach { line ->
        val row = rows.lastOrNull()
        val isSameRow = row != null && row.last().let { previous ->
            abs(line.centerY - previous.centerY) < minOf(line.height, previous.height) / 2
        }
        if (isSameRow) row.add(line) else rows.add(mutableListOf(line))
    }
    return rows.map { fragments ->
        val ordered = fragments.sortedBy { it.left }
        OcrLine(
            text = ordered.joinToString(" ") { it.text.trim() },
            left = ordered.minOf { it.left },
            top = ordered.minOf { it.top },
            right = ordered.maxOf { it.right },
            bottom = ordered.maxOf { it.bottom },
        )
    }
}

private fun pageNumberOf(text: String): Int? =
    PageNumberLine.matchEntire(text)?.groupValues?.get(1)?.toInt()

/** 한 단의 보통 왼쪽 끝, 오른쪽 끝, 줄 높이, 줄 간격. */
private class ColumnShape(
    private val left: Float,
    private val right: Float,
    private val height: Float,
    private val gap: Float,
) {
    // 잘못 나눈 문단은 문장을 끊으므로 위치 근거가 뚜렷할 때만 문단으로 본다.
    fun startsParagraph(row: OcrLine, next: OcrLine): Boolean {
        // 기운 사진은 왼쪽 끝이 조금씩 밀리므로 바로 앞 줄보다도 들어가야 들여쓰기다.
        val isIndented = minOf(next.left - left, next.left - row.left) > height * INDENT_HEIGHTS
        val isSeparated = next.top - row.bottom > gap + height * PARAGRAPH_GAP_HEIGHTS
        val isShortLastLine =
            right - row.right > height * SHORT_LINE_HEIGHTS && endsSentence(row.text)
        return isIndented || isSeparated || isShortLastLine
    }

    companion object {
        fun of(rows: List<OcrLine>) = ColumnShape(
            left = rows.map { it.left }.median(),
            right = rows.map { it.right }.sorted()[(rows.size - 1) * 3 / 4],
            height = rows.map { it.height }.median(),
            gap = rows.zipWithNext { row, next -> next.top - row.bottom }
                .ifEmpty { listOf(0f) }
                .median(),
        )
    }
}

private fun List<Float>.median(): Float = sorted()[size / 2]

private val PageNumberLine = Regex("""[-–—·|\s]*(\d{1,4})[-–—·|\s]*""")

private const val MIN_COLUMN_LINES = 3
private const val GUTTER_HEIGHTS = 1.5f
private const val MIN_COLUMN_WIDTH_HEIGHTS = 4f
private const val INDENT_HEIGHTS = 0.8f
private const val PARAGRAPH_GAP_HEIGHTS = 0.8f
private const val SHORT_LINE_HEIGHTS = 2f
