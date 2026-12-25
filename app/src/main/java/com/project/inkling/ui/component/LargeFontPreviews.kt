package com.project.inkling.ui.component

import androidx.compose.ui.tooling.preview.Preview

/** 긴 제목에서 잘림을 보는 Preview의 책 제목. */
internal const val LongPreviewTitle = "아주 긴 제목을 가진 책의 이야기와 그 뒤에 이어지는 부제"

/** 좁은 화면과 글꼴 200%에서 잘림을 보는 Preview. 화면 상태마다 기본 Preview에 함께 붙인다. */
@Preview(name = "320dp 글꼴 200%", widthDp = 320, heightDp = 640, fontScale = 2f)
internal annotation class LargeFontPreview

/** 시트나 다이얼로그 본문처럼 높이를 내용에 맞추는 Preview에 붙인다. */
@Preview(name = "글꼴 200% 본문", widthDp = 320, fontScale = 2f)
internal annotation class LargeFontSheetPreview
