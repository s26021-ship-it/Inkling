package com.project.inkling.domain

import java.util.Locale

@JvmInline
value class CoverColor(val rgb: Int) {
    init {
        require(rgb in 0..MAX_RGB) { "표지 색은 투명도 없는 RGB 값이어야 합니다." }
    }

    // 저장 형식 `#RRGGBB`로 바꾼다.
    fun toHex(): String = String.format(Locale.ROOT, "#%06X", rgb)

    companion object {
        private const val MAX_RGB = 0xFFFFFF
        private val HEX_PATTERN = Regex("#[0-9A-Fa-f]{6}")

        // 직접 등록 화면에 들어왔을 때 처음 골라져 있는 색이다.
        val DEFAULT_MANUAL = CoverColor(0x1F2A44)

        // `#RRGGBB`를 읽고 형식이 다르면 null을 돌려준다.
        fun fromHexOrNull(hex: String): CoverColor? {
            if (!HEX_PATTERN.matches(hex)) return null
            return CoverColor(hex.drop(1).toInt(radix = 16))
        }
    }
}
