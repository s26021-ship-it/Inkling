package com.project.inkling.ui.capture

// 줄 위치를 모르는 글로 만든다. 줄바꿈 문자는 문단으로 보고 나머지는 화면 폭에서 줄을 바꾼다.
internal fun bookPageOf(text: String, pageNumber: Int? = null): BookPage = BookPage(
    lines = text.split('\n').map { PageLine(it, LineJoiner.PARAGRAPH) },
    pageNumber = pageNumber,
)
