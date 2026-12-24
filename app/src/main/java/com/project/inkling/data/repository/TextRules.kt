package com.project.inkling.data.repository

// 검색어를 정규식이나 LIKE 기호로 풀지 않고 글자 그대로 찾는다. 빈 검색어는 모두와 맞는다.
internal fun matchesQuery(query: String, vararg searchedTexts: String?): Boolean {
    val trimmedQuery = query.trim()
    return trimmedQuery.isEmpty() || searchedTexts.any { searchedText ->
        searchedText?.contains(trimmedQuery, ignoreCase = true) == true
    }
}

internal fun String?.blankToNull(): String? = takeUnless { text -> text.isNullOrBlank() }
