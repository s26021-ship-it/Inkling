package com.project.inkling.ui.capture

import com.project.inkling.ui.capture.LineJoiner.PARAGRAPH
import com.project.inkling.ui.capture.LineJoiner.WITHIN_WORD

/** Figma의 견본 페이지를 돌려준다. 실제로 찍거나 읽지 않는다. */
class SampleCaptureSource : CaptureSource {
    override val viewfinderLineWidths: List<Int> = SampleViewfinderLineWidths

    override suspend fun recognizedPage(): BookPage = SamplePage
}

internal val SampleViewfinderLineWidths =
    listOf(228, 228, 221, 221, 128, 221, 217, 228, 228, 128, 221, 219, 214, 137)

internal val SamplePage = BookPage(
    lines = listOf(
        PageLine("그는 오래도록 창밖을 바라보았다. 바람이"),
        PageLine("불 때마다 나뭇잎은 서로 다른 방향으로"),
        PageLine("흔들렸고, 그 모습이 꼭 그의 마음 같았다."),
        PageLine("네 장미를 그토록 소중하게 만든 건 네가"),
        PageLine("장미에게 들인 시간이야.", PARAGRAPH),
        PageLine("그 문장을 읽은 날, 그는 처음으로 무언가를"),
        PageLine("오래 돌보고 싶다고 생각했다. 그것이 무엇", WITHIN_WORD),
        PageLine("인지는 아직 알 수 없었지만, 분명 오래전", WITHIN_WORD),
        PageLine("부터 그를 감싸고 있던 것이었다."),
    ),
    pageNumber = 92,
)
