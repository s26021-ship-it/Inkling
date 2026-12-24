package com.project.inkling.ui.capture

/**
 * 촬영과 글자 인식을 끼우는 자리. 카메라, 사진 선택기, 글자 인식은 아직 없다.
 *
 * debug는 견본 페이지를 돌려주고, 출시 빌드는 아무것도 돌려주지 않는다.
 * 실제 구현은 [captureVariantModule]의 연결만 바꾸면 화면이 그대로 쓴다.
 */
interface CaptureSource {
    // 뷰파인더에 그릴 견본 페이지의 줄 폭(dp). 비어 있으면 뷰파인더를 비운다.
    val viewfinderLineWidths: List<Int>

    // 마지막으로 찍거나 고른 페이지의 글을 읽는다. 읽지 못하면 null이다.
    suspend fun recognizedPage(): BookPage?
}
