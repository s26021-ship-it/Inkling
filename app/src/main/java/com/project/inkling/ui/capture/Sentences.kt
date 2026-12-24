package com.project.inkling.ui.capture

/** [text]를 문장 단위로 나눈다. 문장 부호 뒤나 문단 끝에서 끊고 앞뒤 공백은 뺀다. */
internal fun sentenceRanges(text: String): List<TextSpan> {
    val spans = mutableListOf<TextSpan>()
    var sentenceStart = 0
    var index = 0
    while (index < text.length) {
        val character = text[index]
        val isTerminator = character in SENTENCE_TERMINATORS
        if (isTerminator) {
            // "?!"나 닫는 따옴표는 같은 문장에 붙인다.
            while (index + 1 < text.length && text[index + 1] in SENTENCE_TAIL) index++
        }
        // 소수점처럼 뒤에 글자가 바로 오는 부호에서는 끊지 않는다.
        val endsSentence = isTerminator &&
            (index + 1 == text.length || text[index + 1].isWhitespace())
        if (endsSentence || character == '\n' || index == text.lastIndex) {
            trimmedSpan(text, sentenceStart, index + 1)?.let(spans::add)
            sentenceStart = index + 1
        }
        index++
    }
    return spans
}

/** [offset]의 글자가 든 문장. 문장 사이의 공백이면 null이다. */
internal fun sentenceAt(text: String, offset: Int): TextSpan? =
    sentenceRanges(text).firstOrNull { span -> offset in span }

/** 앞뒤 공백을 뺀 범위. 글자나 숫자가 하나도 남지 않으면 null이다. */
internal fun trimmedSpan(text: String, start: Int, end: Int): TextSpan? {
    var trimmedStart = start.coerceIn(0, text.length)
    var trimmedEnd = end.coerceIn(0, text.length)
    while (trimmedStart < trimmedEnd && text[trimmedStart].isWhitespace()) trimmedStart++
    while (trimmedEnd > trimmedStart && text[trimmedEnd - 1].isWhitespace()) trimmedEnd--
    val hasContent = (trimmedStart until trimmedEnd).any { text[it].isLetterOrDigit() }
    return if (hasContent) TextSpan(trimmedStart, trimmedEnd) else null
}

/** 담은 문장으로 보여 주고 저장할 글. 문단이 걸치면 한 줄로 잇는다. */
internal fun quoteText(text: String, span: TextSpan): String =
    text.substring(span.start, span.end).replace('\n', ' ')

private const val SENTENCE_TERMINATORS = ".?!…"
private const val SENTENCE_TAIL = ".?!…\"'”’」』)"
