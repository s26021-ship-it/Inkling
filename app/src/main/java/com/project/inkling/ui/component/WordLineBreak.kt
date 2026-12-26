package com.project.inkling.ui.component

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak

/**
 * 제목, 라벨, 안내 글과 읽기만 하는 책 문장의 줄을 띄어쓰기 자리에서만 바꾼다. 한 단어가 폭보다 길면 글자 단위로 넘긴다.
 *
 * 입력하는 글에는 쓰지 않는다. 읽던 자리에서 고치는 문장도 줄 위치가 바뀌지 않도록 쓰지 않는다.
 */
internal fun TextStyle.breakingAtSpaces(): TextStyle = copy(
    lineBreak = WordLineBreak,
    // 기기 언어가 한국어가 아니면 단어 설정이 한글에 적용되지 않는다.
    localeList = KoreanLocale,
    // 한국어로 지정하면 글꼴이 마침표를 다른 모양으로 바꿔 Figma보다 위로 올라간다.
    fontFeatureSettings = LOCALIZED_GLYPHS_OFF,
)

// 전략이 HighQuality면 줄 길이를 고르게 하려고 단어 중간에서도 끊는다.
private val WordLineBreak = LineBreak(
    strategy = LineBreak.Strategy.Simple,
    strictness = LineBreak.Strictness.Normal,
    wordBreak = LineBreak.WordBreak.Phrase,
)
private val KoreanLocale = LocaleList("ko")
private const val LOCALIZED_GLYPHS_OFF = "'locl' 0"
