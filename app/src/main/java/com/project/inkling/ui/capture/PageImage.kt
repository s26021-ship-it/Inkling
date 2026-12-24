package com.project.inkling.ui.capture

/** 메모리에만 있는 페이지 사진. 파일로 남기지 않는다. */
interface PageImage {
    /** 참조를 놓는다. 인식기가 아직 읽고 있을 수 있어 픽셀을 지우지는 않는다. */
    fun release()
}

interface PageRecognizer {
    // 글을 읽지 못하면 null이다.
    suspend fun recognize(image: PageImage): BookPage?
}

/** 고른 사진을 읽어 오는 일. */
fun interface PhotoLoader {
    suspend fun load(): PageImage
}
