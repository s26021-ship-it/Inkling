package com.project.inkling.ui.capture

/**
 * 줄이 바뀐 곳을 이어 붙이는 방법. 한글 책은 낱말 중간에서도 줄이 바뀐다.
 *
 * 다음 줄의 첫 어절 전체가 조사나 어미일 때만 붙이고 나머지는 띄운다.
 * "나뭇/잎"처럼 낱말 자체가 갈린 곳은 알 수 없어 띄어진다.
 */
internal fun textJoiner(line: String, next: String): LineJoiner {
    val text = line.trimEnd()
    if (endsSentence(text)) return LineJoiner.SPACE
    if (isLatinHyphenation(text, next.trimStart())) return LineJoiner.WITHIN_WORD
    if (text.trimEnd { it in CLOSING_MARKS }.lastOrNull()?.isHangul() != true) {
        return LineJoiner.SPACE
    }
    val rawWord = next.trimStart().takeWhile { !it.isWhitespace() }
    val firstWord = rawWord.trimEnd { !it.isLetterOrDigit() }
    // "생각했/다."처럼 문장을 맺는 끝소리만 넘어온 곳. 부호가 없는 "다"는 "모두"의 뜻일 수 있다.
    val isSplitFinalEnding =
        firstWord in SplitFinalEndings && rawWord.any { it in SENTENCE_TERMINATORS }
    return if (isSplitFinalEnding || isSuffixWord(firstWord)) {
        LineJoiner.WITHIN_WORD
    } else {
        LineJoiner.SPACE
    }
}

// 닫는 따옴표나 괄호는 그 앞에 문장 부호가 있어야 문장 끝이다.
internal fun endsSentence(text: String): Boolean =
    text.trimEnd().trimEnd { it in CLOSING_MARKS }.lastOrNull()
        ?.let { it in SENTENCE_TERMINATORS } == true

/** 낱말 중간의 라틴 문자 줄바꿈이면 붙임표를 뺀 글. */
internal fun lineText(line: String, joiner: LineJoiner): String {
    val text = line.trim()
    val isHyphenated = joiner == LineJoiner.WITHIN_WORD && text.endsWith('-')
    return if (isHyphenated) text.dropLast(1) else text
}

private fun isLatinHyphenation(line: String, next: String): Boolean =
    line.length >= 2 && line.last() == '-' && line[line.length - 2].isLatinLetter() &&
        next.firstOrNull()?.let { it.isLatinLetter() && it.isLowerCase() } == true

private fun Char.isLatinLetter(): Boolean = this in 'a'..'z' || this in 'A'..'Z'

private fun Char.isHangul(): Boolean = this in '가'..'힣'

private fun isSuffixWord(word: String): Boolean {
    if (word in Particles || word in Endings) return word !in StandaloneWords
    // "에서는", "으로부터"처럼 조사 뒤에 조사가 더 붙은 어절. 아무 조사나 앞에 두면 "의도"도 걸린다.
    return (1 until word.length).any { split ->
        val head = word.substring(0, split)
        head in ExtendableHeads && word.substring(split) in TrailingParticles
    }
}

private const val SENTENCE_TERMINATORS = ".?!…"
private const val CLOSING_MARKS = "\"'”’」』)"

// 혼자서도 낱말로 쓰여, 줄 첫머리에 오면 새 낱말일 수 있는 말.
private val StandaloneWords = setOf("이", "그", "한", "수", "다", "만", "더", "지", "나", "가", "여", "야")

private val Particles = setOf(
    "은", "는", "이", "가", "을", "를", "의", "에", "에서", "에게", "에게서", "께", "께서", "한테",
    "한테서", "으로", "로", "으로서", "로서", "으로써", "로써", "와", "과", "와의", "과의", "와는", "과는",
    "랑", "이랑", "도", "만", "까지", "부터", "마저", "조차", "처럼", "만큼", "마다", "이나", "나", "이라도", "라도",
    "이야", "야", "요", "여", "이여", "든", "이든", "든지", "이든지", "커녕", "은커녕",
)

private val Endings = setOf(
    "이다", "였다", "이었다", "였던", "이었던", "였고", "이었고", "였지만", "이었지만", "이지만",
    "지만", "이며", "며", "이던", "이에요", "예요", "이야", "입니다", "습니다", "이라", "라", "이라고",
    "라고", "이라는", "라는", "이라면", "라면", "인지", "인데", "인가", "일까", "었다", "았다",
    "겠다", "었던", "았던", "었고", "았고", "었지만", "았지만", "는데", "면서", "니까", "러운",
)

private val SplitFinalEndings = setOf("다", "니다")

// 뒤에 조사가 더 붙을 수 있는 부사격 조사와 어미.
private val ExtendableHeads = setOf(
    "에", "에서", "에게", "에게서", "께", "께서", "한테", "한테서", "으로", "로", "으로서", "로서",
    "으로써", "로써", "까지", "부터", "처럼", "만큼", "마다", "조차", "마저",
    "인지", "인가", "일까", "라고", "이라고", "면서", "는데", "지만", "이지만",
)

private val TrailingParticles =
    setOf("은", "는", "이", "가", "을", "를", "도", "만", "의", "까지", "부터", "요")
