package com.project.inkling.domain

/**
 * 책 문장에 쓰는 글꼴. 앱 전체에 하나만 고른다.
 *
 * @property id 기기에 저장하는 값. 이미 저장한 기기가 있으므로 이름이나 순서를 바꿔도 그대로 둔다.
 */
enum class QuoteFont(val id: String) {
    /** 본명조 */
    NOTO_SERIF("noto_serif"),

    /** 본고딕 */
    NOTO_SANS("noto_sans"),

    /** 나눔명조 */
    NANUM_MYEONGJO("nanum_myeongjo"),

    /** 고운바탕 */
    GOWUN_BATANG("gowun_batang"),

    /** 고운돋움 */
    GOWUN_DODUM("gowun_dodum"),

    /** 나눔손글씨 펜 */
    NANUM_PEN("nanum_pen"),
    ;

    companion object {
        val DEFAULT = NOTO_SERIF

        /** 모르는 값이면 null이다. */
        fun fromId(id: String): QuoteFont? = entries.find { it.id == id }
    }
}
