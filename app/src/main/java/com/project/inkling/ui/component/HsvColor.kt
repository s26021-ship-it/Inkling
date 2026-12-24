package com.project.inkling.ui.component

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.roundToInt

/** [hue]는 0~360, [saturation]과 [value]는 0~1이다. */
@Immutable
internal data class HsvColor(
    val hue: Float,
    val saturation: Float,
    val value: Float,
) {
    fun toColor(): Color {
        val chroma = value * saturation
        val sector = (hue % FULL_HUE) / HUE_SECTOR
        val second = chroma * (1 - abs(sector % 2 - 1))
        val (red, green, blue) = when (sector.toInt()) {
            0 -> Triple(chroma, second, 0f)
            1 -> Triple(second, chroma, 0f)
            2 -> Triple(0f, chroma, second)
            3 -> Triple(0f, second, chroma)
            4 -> Triple(second, 0f, chroma)
            else -> Triple(chroma, 0f, second)
        }
        val base = value - chroma
        return Color(
            red = channel(red + base),
            green = channel(green + base),
            blue = channel(blue + base),
        )
    }

    private fun channel(ratio: Float): Int =
        (ratio * MAX_CHANNEL).roundToInt().coerceIn(0, MAX_CHANNEL)
}

/** 회색은 색상이 없고 검정은 채도도 없으므로, 그때는 [fallback]의 값을 이어 쓴다. */
internal fun Color.toHsv(fallback: HsvColor = HsvColor(0f, 0f, 0f)): HsvColor {
    val strongest = maxOf(red, green, blue)
    val chroma = strongest - minOf(red, green, blue)
    if (strongest == 0f) return fallback.copy(value = 0f)
    if (chroma == 0f) return HsvColor(fallback.hue, saturation = 0f, value = strongest)
    val sector = when (strongest) {
        red -> ((green - blue) / chroma + HUE_SECTOR_COUNT) % HUE_SECTOR_COUNT
        green -> (blue - red) / chroma + 2
        else -> (red - green) / chroma + 4
    }
    return HsvColor(
        hue = sector * HUE_SECTOR,
        saturation = chroma / strongest,
        value = strongest,
    )
}

/** "#3D4F78"처럼 쓴다. */
internal fun Color.toHexCode(): String = listOf(red, green, blue).joinToString(
    separator = "",
    prefix = "#",
) { channel ->
    (channel * MAX_CHANNEL).roundToInt().toString(HEX_RADIX).padStart(2, '0').uppercase()
}

/** 6자리 16진수가 아니면 null이다. 앞의 #은 없어도 된다. */
internal fun parseHexCode(code: CharSequence): Color? {
    val digits = code.trim().removePrefix("#")
    if (digits.length != HEX_CODE_LENGTH) return null
    if (digits.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) return null
    val rgb = digits.toString().toInt(HEX_RADIX)
    return Color(
        red = rgb shr 16 and MAX_CHANNEL,
        green = rgb shr 8 and MAX_CHANNEL,
        blue = rgb and MAX_CHANNEL,
    )
}

internal const val FULL_HUE = 360f
private const val HUE_SECTOR = 60f
private const val HUE_SECTOR_COUNT = 6f
private const val MAX_CHANNEL = 255
private const val HEX_RADIX = 16
private const val HEX_CODE_LENGTH = 6
