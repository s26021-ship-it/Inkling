package com.project.inkling.ui.share

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 공유 카드만 여는 provider. 다른 기능의 FileProvider와 manifest에서 겹치지 않게 따로 둔다. */
class ShareCardFileProvider : FileProvider()

/** 파일 이름에는 만든 시각만 넣고 문장은 넣지 않는다. */
class AndroidShareImageExporter(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ShareImageExporter {
    private val appContext = context.applicationContext

    override suspend fun saveToGallery(image: ShareCardImage): Boolean =
        withContext(ioDispatcher) {
            val resolver = appContext.contentResolver
            var imageUri: Uri? = null
            var isSaved = false
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, newFileName())
                    put(MediaStore.Images.Media.MIME_TYPE, MIME_TYPE_PNG)
                    put(MediaStore.Images.Media.RELATIVE_PATH, GALLERY_PATH)
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val inserted = resolver.insert(
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                    values,
                )
                imageUri = inserted
                if (inserted != null) {
                    val isWritten = resolver.openOutputStream(inserted)
                        ?.use(image::writePng) == true
                    if (isWritten) {
                        val published = ContentValues().apply {
                            put(MediaStore.Images.Media.IS_PENDING, 0)
                        }
                        isSaved = resolver.update(inserted, published, null, null) > 0
                    }
                }
            } catch (_: IOException) {
                isSaved = false
            } catch (_: RuntimeException) {
                // MediaStore는 저장 공간과 보관함 상태에 따라 여러 런타임 예외를 던진다.
                isSaved = false
            } finally {
                if (!isSaved) {
                    // 지우기까지 실패해도 저장 실패로 알릴 수 있게 예외를 삼킨다.
                    imageUri?.let { runCatching { resolver.delete(it, null, null) } }
                }
            }
            isSaved
        }

    override suspend fun createShareUri(image: ShareCardImage): String? =
        withContext(ioDispatcher) {
            val directory = File(appContext.cacheDir, SHARE_DIRECTORY)
            val file = File(directory, newFileName())
            try {
                if (!directory.isDirectory && !directory.mkdirs()) return@withContext null
                deleteOldFiles(directory)
                val isWritten = file.outputStream().use(image::writePng)
                if (isWritten) {
                    FileProvider.getUriForFile(appContext, authority(appContext), file).toString()
                } else {
                    file.delete()
                    null
                }
            } catch (_: IOException) {
                file.delete()
                null
            } catch (_: RuntimeException) {
                file.delete()
                null
            }
        }

    // 받는 앱이 늦게 읽을 수 있어 하루가 지난 것만 지운다.
    private fun deleteOldFiles(directory: File) {
        val oldestKept = System.currentTimeMillis() - KEEP_MILLIS
        directory.listFiles()
            ?.filter { it.lastModified() < oldestKept }
            ?.forEach { it.delete() }
    }

    private fun newFileName(): String =
        "Inkling_${FileNameTime.format(LocalDateTime.now())}.png"

    companion object {
        const val SHARE_DIRECTORY = "share_cards"
        const val MIME_TYPE_PNG = "image/png"
        private val GALLERY_PATH = "${Environment.DIRECTORY_PICTURES}/Inkling"
        private const val KEEP_MILLIS = 24 * 60 * 60 * 1000L
        private val FileNameTime =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS", Locale.US)

        fun authority(context: Context): String = "${context.packageName}.sharecards"
    }
}
