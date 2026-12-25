package com.project.inkling.ui.capture

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.LargeFontSheetPreview
import com.project.inkling.ui.theme.InklingTheme

private val sampleBook = SelectedBook(id = "sample", title = "어린 왕자", author = "생텍쥐페리")

private val cameraState = CaptureUiState(
    book = sampleBook,
    cameraPermission = CameraPermission.GRANTED,
    cameraStatus = CameraStatus.READY,
    hasFlash = true,
)

private fun underlineState(vararg sentenceIndexes: Int): UnderlineUiState {
    val sentences = sentenceRanges(SamplePage.text)
    val board = sentenceIndexes.fold(HighlightBoard()) { current, index ->
        current.paint(sentences[index])
    }
    return UnderlineUiState(page = SamplePage, board = board, canUndo = sentenceIndexes.isNotEmpty())
}

@Composable
private fun CapturePreview(uiState: CaptureUiState) {
    InklingTheme {
        CaptureScreen(uiState, CaptureActions()) {
            if (uiState.cameraPermission == CameraPermission.GRANTED) SampleViewfinderPage()
        }
    }
}

/** 시트는 별도 창이라 멈춘 Preview에 나오지 않는다. 시트 본문만 따로 그린다. */
@Composable
private fun SheetContentPreview(type: CaptureSheetType) {
    InklingTheme {
        Column(
            Modifier
                .background(InklingTheme.colors.surface.card)
                .padding(InklingTheme.spacing.space20),
        ) {
            CaptureSheetContent(type, onPrimaryClick = {}, onManualInputClick = {})
        }
    }
}

@Preview(name = "7-434 촬영", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun CaptureScreenPreview() = CapturePreview(cameraState)

@Preview(name = "읽는 중", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun ReadingCapturePreview() = CapturePreview(cameraState.copy(isRecognizing = true))

@Preview(name = "카메라 열기 실패", widthDp = 320, heightDp = 360, fontScale = 2f)
@Composable
private fun FailedCameraPreview() =
    CapturePreview(cameraState.copy(cameraStatus = CameraStatus.FAILED))

@Preview(name = "책 없음, 빈 뷰파인더", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun EmptyCapturePreview() = CapturePreview(CaptureUiState())

@Preview(name = "긴 제목, 320dp 글꼴 200%", widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun LargeFontCapturePreview() = CapturePreview(
    cameraState.copy(
        book = sampleBook.copy(title = "아주 긴 제목의 책은 한 줄에서 말줄임해요", author = ""),
    ),
)

@Preview(name = "107-3704 권한 없음 시트 본문", widthDp = 390)
@LargeFontSheetPreview
@Composable
private fun NoPermissionSheetPreview() = SheetContentPreview(CaptureSheetType.NO_PERMISSION)

@Preview(name = "8-1677 인식 실패 시트 본문", widthDp = 390)
@LargeFontSheetPreview
@Composable
private fun FailedSheetPreview() = SheetContentPreview(CaptureSheetType.RECOGNITION_FAILED)

@Composable
private fun UnderlinePreview(uiState: UnderlineUiState) {
    InklingTheme { UnderlineScreen(uiState, UnderlineActions()) }
}

@Preview(name = "7-554 밑줄 긋기", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun UnderlineScreenPreview() = UnderlinePreview(underlineState(0, 2))

@Preview(name = "93-3088 칠하기 전", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun EmptyUnderlinePreview() = UnderlinePreview(underlineState())

@Preview(name = "담은 문장이 많고 지우개", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun ManyQuotesPreview() =
    UnderlinePreview(underlineState(0, 1, 2, 3, 4).copy(tool = UnderlineTool.ERASER))

@Preview(name = "320dp 글꼴 200%", widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun LargeFontUnderlinePreview() = UnderlinePreview(underlineState(0))

@Preview(name = "나가기 확인", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun LeaveDialogPreview() =
    UnderlinePreview(underlineState(0).copy(isLeaveDialogVisible = true))
