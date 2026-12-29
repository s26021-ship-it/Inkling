package com.project.inkling.ui.format

import androidx.annotation.StringRes
import com.project.inkling.R
import com.project.inkling.domain.QuoteFont
import com.project.inkling.ui.theme.GowunBatangFontFamily
import com.project.inkling.ui.theme.GowunDodumFontFamily
import com.project.inkling.ui.theme.InklingQuoteTypeface
import com.project.inkling.ui.theme.NANUM_PEN_SIZE_SCALE
import com.project.inkling.ui.theme.NanumMyeongjoFontFamily
import com.project.inkling.ui.theme.NanumPenFontFamily
import com.project.inkling.ui.theme.NotoSansKrFontFamily
import com.project.inkling.ui.theme.NotoSerifKrFontFamily

val QuoteFont.labelRes: Int
    @StringRes get() = when (this) {
        QuoteFont.NOTO_SERIF -> R.string.quote_font_noto_serif
        QuoteFont.NOTO_SANS -> R.string.quote_font_noto_sans
        QuoteFont.NANUM_MYEONGJO -> R.string.quote_font_nanum_myeongjo
        QuoteFont.GOWUN_BATANG -> R.string.quote_font_gowun_batang
        QuoteFont.GOWUN_DODUM -> R.string.quote_font_gowun_dodum
        QuoteFont.NANUM_PEN -> R.string.quote_font_nanum_pen
    }

/** 저장한 문장 글꼴을 화면에 그릴 글꼴로 바꾼다. */
internal fun QuoteFont.toInklingQuoteTypeface(): InklingQuoteTypeface = when (this) {
    QuoteFont.NOTO_SERIF -> InklingQuoteTypeface(NotoSerifKrFontFamily)
    QuoteFont.NOTO_SANS -> InklingQuoteTypeface(NotoSansKrFontFamily)
    QuoteFont.NANUM_MYEONGJO -> InklingQuoteTypeface(NanumMyeongjoFontFamily)
    QuoteFont.GOWUN_BATANG -> InklingQuoteTypeface(GowunBatangFontFamily)
    QuoteFont.GOWUN_DODUM -> InklingQuoteTypeface(GowunDodumFontFamily)
    QuoteFont.NANUM_PEN -> InklingQuoteTypeface(NanumPenFontFamily, sizeScale = NANUM_PEN_SIZE_SCALE)
}
