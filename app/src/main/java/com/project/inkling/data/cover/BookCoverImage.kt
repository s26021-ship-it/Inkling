package com.project.inkling.data.cover

import com.project.inkling.domain.Book
import java.io.File

/** 화면에 그릴 표지 이미지. 이미지가 없는 책은 null로 둔다. */
sealed interface BookCoverImage {
    /** 검색에서 받은 표지 주소. 도서관이나 카카오의 것이다. */
    val libraryUrl: String?

    /** 기기에 저장한 파일. 복원한 뒤처럼 파일이 없거나 읽지 못하면 [libraryUrl]에서 받아 보여 준다. */
    data class Stored(val fileName: String, override val libraryUrl: String?) : BookCoverImage

    /** 아직 저장하지 않은 표지. 주소에서 바로 받아 보여 준다. */
    data class Library(override val libraryUrl: String) : BookCoverImage
}

val Book.coverImage: BookCoverImage?
    get() = coverFile?.let { fileName -> BookCoverImage.Stored(fileName, coverUrl) }
        ?: coverUrl?.let(BookCoverImage::Library)

// 앞에서부터 차례로 읽어 볼 파일과 주소. 허용하지 않은 이름과 주소는 뺀다.
internal fun BookCoverImage.sourcesIn(directory: File): List<Any> {
    val file = (this as? BookCoverImage.Stored)?.let { coverFileIn(directory, it.fileName) }
    val url = libraryUrl?.let(::coverUrlOrNull)?.toString()
    return listOfNotNull(file, url)
}
