package com.project.inkling.ui.capture

import android.content.ContentResolver
import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 고른 사진을 복사하지 않고 바로 읽는다. 회전 정보는 [ImageDecoder]가 반영한다.
 *
 * 열 수 없거나 너무 작으면 예외를 던진다.
 */
internal fun photoLoader(context: Context, uri: Uri): PhotoLoader {
    val contentResolver = context.applicationContext.contentResolver
    val appPackage = context.packageName
    return PhotoLoader {
        withContext(Dispatchers.IO) { decodePhoto(contentResolver, uri, appPackage) }
    }
}

/** 선택기가 주는 다른 앱의 content 주소만 읽는다. 앱의 파일이나 앱이 내놓은 주소는 읽지 않는다. */
internal fun isReadablePhotoSource(scheme: String?, authority: String?, appPackage: String): Boolean {
    // "0@authority"처럼 사용자 번호가 붙을 수 있다.
    val provider = authority?.substringAfterLast('@') ?: return false
    return scheme == ContentResolver.SCHEME_CONTENT &&
        provider != appPackage && !provider.startsWith("$appPackage.")
}

private fun decodePhoto(contentResolver: ContentResolver, uri: Uri, appPackage: String): PageImage {
    if (!isReadablePhotoSource(uri.scheme, uri.authority, appPackage)) {
        throw IOException("unsupported source")
    }
    val source = ImageDecoder.createSource(contentResolver, uri)
    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val size = decodeSize(info.size.width, info.size.height, MAX_IMAGE_PIXELS, MIN_IMAGE_SIDE)
            ?: throw IOException("unsupported size")
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setTargetSize(size.width, size.height)
    }
    return BitmapPageImage(bitmap)
}
