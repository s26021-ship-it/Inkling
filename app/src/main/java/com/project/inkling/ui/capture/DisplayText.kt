package com.project.inkling.ui.capture

/**
 * 화면에 그리는 글. 책의 줄 위치를 따를 때는 줄 끝에 줄바꿈이 들어가 원래 글과 자리가 어긋날 수 있다.
 *
 * @param insertedAt 원래 글에 없는 줄바꿈을 넣은 화면 글의 자리(오름차순).
 */
internal class DisplayText(
    val text: String,
    private val insertedAt: List<Int> = emptyList(),
) {
    fun toDisplay(offset: Int): Int {
        var displayOffset = offset
        for (position in insertedAt) {
            if (position > displayOffset) break
            displayOffset++
        }
        return displayOffset
    }

    fun toLogical(displayOffset: Int): Int =
        displayOffset - insertedAt.count { position -> position < displayOffset }
}

/** 책의 줄 위치를 그대로 살린 글. */
internal fun BookPage.toLinedText(): DisplayText {
    val insertedAt = mutableListOf<Int>()
    val linedText = buildString {
        lines.forEachIndexed { index, line ->
            append(line.text)
            if (index < lines.lastIndex) {
                if (line.joiner == LineJoiner.WITHIN_WORD) insertedAt += length
                append('\n')
            }
        }
    }
    return DisplayText(linedText, insertedAt)
}
