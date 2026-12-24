package com.project.inkling.ui.capture

/** 인식한 책 한 쪽. [lines]는 책에 보이는 줄 그대로다. */
data class BookPage(
    val lines: List<PageLine>,
    val pageNumber: Int? = null,
) {
    /** 문장을 고르는 기준이 되는 글. 줄이 낱말 중간에서 바뀌면 그대로 이어 붙인다. */
    val text: String = buildString {
        lines.forEachIndexed { index, line ->
            append(line.text)
            if (index < lines.lastIndex) append(line.joiner.separator)
        }
    }

    companion object {
        // 줄 위치를 모르는 글로 만든다. 줄바꿈 문자는 문단으로 보고 나머지는 화면 폭에서 줄을 바꾼다.
        fun fromText(text: String, pageNumber: Int? = null): BookPage = BookPage(
            lines = text.split('\n').map { PageLine(it, LineJoiner.PARAGRAPH) },
            pageNumber = pageNumber,
        )
    }
}

/** [joiner]는 다음 줄과 이어 붙이는 방법이다. */
data class PageLine(
    val text: String,
    val joiner: LineJoiner = LineJoiner.SPACE,
)

enum class LineJoiner(val separator: String) {
    SPACE(" "),
    WITHIN_WORD(""),
    PARAGRAPH("\n"),
}
