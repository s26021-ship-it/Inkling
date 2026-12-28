package com.project.inkling.data.cover

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/** 받은 이미지를 앱에서 쓸 크기로 줄인다. 표지로 쓸 수 없는 이미지면 null을 돌려준다. */
internal fun interface CoverShrinker {
    fun shrink(image: ByteArray): ByteArray?
}

/** 확장자와 알려 온 형식을 믿지 않고 실제로 읽어 형식을 확인한다. */
internal class JpegCoverShrinker(private val maxPixels: Long = MAX_PIXELS) : CoverShrinker {
    override fun shrink(image: ByteArray): ByteArray? {
        val bitmap = try {
            decode(image)
        } catch (_: IOException) {
            return null
        }
        val opaqueBitmap = bitmap.onWhite()
        val output = ByteArrayOutputStream()
        val isWritten = opaqueBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
        bitmap.recycle()
        opaqueBitmap.recycle()
        return if (isWritten) output.toByteArray() else null
    }

    private fun decode(image: ByteArray): Bitmap {
        val source = ImageDecoder.createSource(ByteBuffer.wrap(image))
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val width = info.size.width
            val height = info.size.height
            if (info.mimeType !in ALLOWED_TYPES) throw IOException("unsupported type")
            if (!isCoverSizeAllowed(width, height, maxPixels)) {
                throw IOException("unsupported size")
            }
            val scale = minOf(1f, MAX_WIDTH / width, MAX_HEIGHT / height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSize(
                (width * scale).roundToInt().coerceAtLeast(1),
                (height * scale).roundToInt().coerceAtLeast(1),
            )
        }
    }

    // JPEG에는 투명이 없어 그대로 저장하면 검게 바뀐다.
    private fun Bitmap.onWhite(): Bitmap {
        if (!hasAlpha()) return this
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { whiteBitmap ->
            Canvas(whiteBitmap).apply {
                drawColor(Color.WHITE)
                drawBitmap(this@onWhite, 0f, 0f, null)
            }
        }
    }

    private companion object {
        val ALLOWED_TYPES = setOf("image/jpeg", "image/png", "image/webp")

        // 가장 큰 표지(132 x 199dp)를 선명한 화면에서도 채우는 크기다.
        const val MAX_WIDTH = 600f
        const val MAX_HEIGHT = 900f
        const val JPEG_QUALITY = 85
    }
}

internal fun isCoverSizeAllowed(width: Int, height: Int, maxPixels: Long = MAX_PIXELS): Boolean =
    minOf(width, height) >= MIN_SIDE && width.toLong() * height <= maxPixels

private const val MIN_SIDE = 16

// 도서관에 4879 x 7016(약 3,400만 화소)인 표지가 실제로 있다.
private const val MAX_PIXELS = 50_000_000L
