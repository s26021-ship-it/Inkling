package com.project.inkling.data.search

/**
 * "저자 : 헤르만 헤세;역자 : 유영미;"처럼 역할이 섞인 글에서 지은이만 남긴다.
 * 누가 지은이인지 분명하지 않으면 받은 글을 그대로 돌려준다.
 */
internal fun writerNamesOf(rawAuthor: String): String {
    val writers = mutableListOf<String>()
    // 역할이 적히지 않은 이름. "헤르만 헤세 ; 송영택 [공]지음"처럼 뒤에 역할이 함께 올 수 있다.
    val undecided = mutableListOf<String>()
    rawAuthor.split(';').map(String::trim).filter(String::isNotEmpty).forEach { segment ->
        val credit = creditOf(segment)
        // "전영애 옮김, 헤르만 헤세 지음"처럼 한 조각에 역할이 더 있으면 이름을 나눌 수 없다.
        if (EXTRA_ROLE.containsMatchIn(credit?.name ?: segment)) return rawAuthor
        when {
            credit == null -> undecided += segment

            credit.isShared -> {
                if (credit.isWriter) writers += undecided + credit.name
                undecided.clear()
            }

            // 앞의 이름도 지은이인지 알 수 없다.
            credit.isWriter && undecided.isNotEmpty() -> return rawAuthor

            else -> {
                if (credit.isWriter) writers += credit.name
                undecided.clear()
            }
        }
    }
    return writers
        .filter(String::isNotEmpty)
        .distinct()
        .ifEmpty { return rawAuthor }
        .joinToString()
}

private data class Credit(val name: String, val isWriter: Boolean, val isShared: Boolean = false)

private fun creditOf(segment: String): Credit? {
    LABELED_NAME.matchEntire(segment)?.let { match ->
        val (label, name) = match.destructured
        return Credit(name.trim(), isWriter = label.filterNot(Char::isWhitespace) in WRITER_LABELS)
    }
    WRITER_SUFFIX.matchEntire(segment)?.let { match ->
        val (name, shared) = match.destructured
        return Credit(name.trim(), isWriter = true, isShared = shared.isNotEmpty())
    }
    OTHER_SUFFIX.matchEntire(segment)?.let { match ->
        val (name, shared) = match.destructured
        return Credit(name.trim(), isWriter = false, isShared = shared.isNotEmpty())
    }
    return null
}

private val WRITER_LABELS = setOf("저자", "지은이", "글쓴이", "공저자", "저", "글", "공저", "글·그림")

// "지은이: 헤르만 헤세"
private val LABELED_NAME = Regex("""([^:]{1,12}?)\s*:\s*(.*)""")

// "헤르만 헤세 지음", "송영택 [공]지음". 이름의 끝 글자를 역할로 읽지 않도록 앞에 빈칸이나 [공]이 있어야 한다.
private const val SHARED_MARK = """(?:\s+|(?=\[))(\[공]\s*|공)?"""
private const val WRITER_ROLES = """지음|지은이|저|글|씀|글\s*[·,]\s*그림"""
private const val OTHER_ROLES =
    "옮김|옮긴이|번역|역|그림|사진|해설|감수|엮음|편|편역|편저|낭독"
private val WRITER_SUFFIX = Regex("""(.+?)$SHARED_MARK(?:$WRITER_ROLES)""")
private val OTHER_SUFFIX = Regex("""(.+?)$SHARED_MARK(?:$OTHER_ROLES)""")

// 이름에 남은 역할 표기. 이름의 일부를 역할로 읽지 않도록 앞뒤가 떨어진 것만 찾는다.
private val EXTRA_ROLE = Regex(
    """:|(?:^|[\s,/\]])(?:$WRITER_ROLES|$OTHER_ROLES|저자|글쓴이|역자)(?=$|[\s,/])""",
)
