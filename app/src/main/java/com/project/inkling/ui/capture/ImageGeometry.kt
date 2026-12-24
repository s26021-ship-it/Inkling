package com.project.inkling.ui.capture

import kotlin.math.sqrt

data class PixelRegion(val left: Int, val top: Int, val width: Int, val height: Int)

data class PixelSize(val width: Int, val height: Int)

/**
 * 사진 가운데에서 [viewWidth]:[viewHeight] 비율로 보이는 영역.
 * 뷰파인더가 미리보기를 가운데 잘라 채우는 것과 같다. 뷰 크기를 모르면 전체다.
 */
internal fun visibleRegion(
    imageWidth: Int,
    imageHeight: Int,
    viewWidth: Int,
    viewHeight: Int,
): PixelRegion {
    if (viewWidth <= 0 || viewHeight <= 0) return PixelRegion(0, 0, imageWidth, imageHeight)
    val isImageWider = imageWidth.toLong() * viewHeight > imageHeight.toLong() * viewWidth
    val width = if (isImageWider) {
        (imageHeight.toLong() * viewWidth / viewHeight).toInt()
    } else {
        imageWidth
    }
    val height = if (isImageWider) {
        imageHeight
    } else {
        (imageWidth.toLong() * viewHeight / viewWidth).toInt()
    }
    return PixelRegion((imageWidth - width) / 2, (imageHeight - height) / 2, width, height)
}

/** 총 화소 수가 [maxPixels]를 넘지 않게 하는 배율. 키우지는 않는다. */
internal fun scaleWithin(width: Int, height: Int, maxPixels: Int): Float {
    val pixels = width.toLong() * height
    return if (pixels <= maxPixels) 1f else sqrt(maxPixels.toDouble() / pixels).toFloat()
}

/**
 * 사진을 읽어 올 크기. 비율을 지키며 [maxPixels] 안에 두 변이 [minSide] 이상일 수 없으면 null이다.
 */
internal fun decodeSize(width: Int, height: Int, maxPixels: Int, minSide: Int): PixelSize? {
    if (minOf(width, height) < minSide) return null
    val scale = sqrt(maxPixels.toDouble() / (width.toLong() * height)).coerceAtMost(1.0)
    // 반올림하면 상한을 넘을 수 있어 버린다.
    val size = PixelSize(
        (width * scale).toInt().coerceAtLeast(minSide),
        (height * scale).toInt().coerceAtLeast(minSide),
    )
    return size.takeIf { it.width.toLong() * it.height <= maxPixels }
}

/** 글자 인식에 넘기는 사진의 화소 상한. */
internal const val MAX_IMAGE_PIXELS = 5_000_000

/** ML Kit이 받는 가장 작은 변. */
internal const val MIN_IMAGE_SIDE = 32
