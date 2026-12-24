package com.project.inkling.ui.share

import java.io.OutputStream

/** 화면이 뜬 카드 그림. PNG로 쓰지 못하면 false다. */
fun interface ShareCardImage {
    fun writePng(output: OutputStream): Boolean
}

interface ShareImageExporter {
    // 사진 보관함에 저장한다. 실패하면 남은 파일을 지우고 false를 돌려준다.
    suspend fun saveToGallery(image: ShareCardImage): Boolean

    // 공유 창에 넘길 content 주소를 만든다. 실패하면 null이다.
    suspend fun createShareUri(image: ShareCardImage): String?
}
