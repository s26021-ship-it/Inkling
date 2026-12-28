package com.project.inkling.ui.format

import com.project.inkling.domain.QuoteFont
import com.project.inkling.ui.theme.GowunBatangFontFamily
import com.project.inkling.ui.theme.GowunDodumFontFamily
import com.project.inkling.ui.theme.InklingQuoteTypeface
import com.project.inkling.ui.theme.NanumMyeongjoFontFamily
import com.project.inkling.ui.theme.NanumPenFontFamily
import com.project.inkling.ui.theme.NotoSansKrFontFamily
import com.project.inkling.ui.theme.NotoSerifKrFontFamily

/** 저장한 문장 글꼴을 화면에 그릴 글꼴로 바꾼다. */
internal fun QuoteFont.toInklingQuoteTypeface(): InklingQuoteTypeface = when (this) {
    QuoteFont.NOTO_SERIF -> InklingQuoteTypeface(NotoSerifKrFontFamily)
    QuoteFont.NOTO_SANS -> InklingQuoteTypeface(NotoSansKrFontFamily)
    QuoteFont.NANUM_MYEONGJO -> InklingQuoteTypeface(NanumMyeongjoFontFamily)
    QuoteFont.GOWUN_BATANG -> InklingQuoteTypeface(GowunBatangFontFamily)
    QuoteFont.GOWUN_DODUM -> InklingQuoteTypeface(GowunDodumFontFamily)
    QuoteFont.NANUM_PEN -> InklingQuoteTypeface(NanumPenFontFamily, sizeScale = PEN_SIZE_SCALE)
}

// 손글씨는 같은 크기에서 다른 글꼴보다 작아 보인다.
private const val PEN_SIZE_SCALE = 1.4f
