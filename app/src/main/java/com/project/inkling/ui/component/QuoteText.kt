package com.project.inkling.ui.component

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.em
import com.project.inkling.ui.theme.NANUM_PEN_SIZE_SCALE
import com.project.inkling.ui.theme.NanumPenFontFamily
import com.project.inkling.ui.theme.NotoSerifKrFontFamily

/**
 * 책 문장을 [style]의 글꼴로 그릴 글. 글자는 바꾸지 않는다.
 *
 * 나눔손글씨 펜에 없는 부호는 기기 글꼴로 크게 그려지므로 본명조의 원래 크기로 그린다.
 */
internal fun quoteText(text: String, style: TextStyle): AnnotatedString {
    if (!style.usesPenFont()) return AnnotatedString(text)
    return AnnotatedString(
        text = text,
        spanStyles = missingPenMarkRanges(text).map {
            AnnotatedString.Range(MissingPenMarkStyle, it.first, it.last + 1)
        },
    )
}

/** 고치는 문장을 [quoteText]와 똑같이 그린다. 입력한 글은 그대로이고, 바꿀 것이 없는 글꼴이면 null이다. */
internal fun quoteOutputTransformation(style: TextStyle): OutputTransformation? =
    PenOutputTransformation.takeIf { style.usesPenFont() }

private val PenOutputTransformation = OutputTransformation {
    missingPenMarkRanges(asCharSequence()).forEach {
        addStyle(MissingPenMarkStyle, it.first, it.last + 1)
    }
}

/** 나눔손글씨 펜에 없는 부호의 자리. 이어진 부호는 하나로 묶는다. */
internal fun missingPenMarkRanges(text: CharSequence): List<IntRange> = buildList {
    text.forEachIndexed { index, char ->
        if (!char.isMissingPenMark() || text.isEmojiPart(index)) return@forEachIndexed
        val previous = lastOrNull()
        if (previous?.last == index - 1) {
            this[lastIndex] = previous.first..index
        } else {
            add(index..index)
        }
    }
}

private fun TextStyle.usesPenFont(): Boolean = fontFamily == NanumPenFontFamily

private fun Char.isMissingPenMark(): Boolean =
    code > LAST_ASCII && this !in PEN_MARKS &&
        (category in PunctuationCategories || SymbolRanges.any { this in it })

// "♀️"처럼 뒤에 붙는 글자와 함께 이모지가 되는 부호는 스타일을 나누면 모양이 깨진다.
private fun CharSequence.isEmojiPart(index: Int): Boolean {
    val next = getOrNull(index + 1)
    val isSkinToneNext =
        next == SKIN_TONE_LEAD && getOrNull(index + 2)?.let { it in SkinToneTrails } == true
    return isSkinToneNext || next in EmojiSuffixes || getOrNull(index - 1) == EMOJI_JOINER
}

private val MissingPenMarkStyle = SpanStyle(
    fontSize = (1 / NANUM_PEN_SIZE_SCALE).em,
    fontFamily = NotoSerifKrFontFamily,
)

private val PunctuationCategories = setOf(
    CharCategory.CONNECTOR_PUNCTUATION,
    CharCategory.DASH_PUNCTUATION,
    CharCategory.START_PUNCTUATION,
    CharCategory.END_PUNCTUATION,
    CharCategory.INITIAL_QUOTE_PUNCTUATION,
    CharCategory.FINAL_QUOTE_PUNCTUATION,
    CharCategory.OTHER_PUNCTUATION,
)

// 화살표와 수학 기호, 도형과 그림 기호(○, ★, ♥). 글꼴 파일에는 ≠만 있다.
private val SymbolRanges = listOf('\u2190'..'\u22FF', '\u25A0'..'\u27BF')

// 글꼴 파일에 들어 있는, 위 범위의 ASCII 밖 부호 전부
private const val PEN_MARKS = "≠§¶‘’“”†‡‰！＂＃％＆＇（）＊，－．／：；？＠［＼］＿｛｝"

private const val EMOJI_JOINER = '\u200D'

// 글자 모양과 이모지 모양을 고르는 글자, 이모지를 잇는 글자
private val EmojiSuffixes = setOf('\uFE0E', '\uFE0F', EMOJI_JOINER)

// 피부색 다섯 가지는 두 char로 되어 있다.
private const val SKIN_TONE_LEAD = '\uD83C'
private val SkinToneTrails = '\uDFFB'..'\uDFFF'
private const val LAST_ASCII = 0x7F
