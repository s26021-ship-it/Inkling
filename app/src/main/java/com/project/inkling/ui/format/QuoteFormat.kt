package com.project.inkling.ui.format

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.project.inkling.R

/** "98쪽" */
@Composable
fun pageText(page: Int): String = pageText(LocalResources.current, page)

/** 위젯처럼 Compose UI 밖에서 쓰는 "98쪽" */
fun pageText(resources: Resources, page: Int): String =
    resources.getString(R.string.book_info_page_count_value, page.toString())

/** "헤르만 헤세, 『데미안』". 저자가 없으면 책 제목만 쓴다. */
@Composable
fun quoteSourceText(title: String, author: String): String =
    quoteSourceText(LocalResources.current, title, author)

/** 위젯처럼 Compose UI 밖에서 쓰는 "헤르만 헤세, 『데미안』" */
fun quoteSourceText(resources: Resources, title: String, author: String): String =
    if (author.isBlank()) {
        resources.getString(R.string.quote_source_title, title)
    } else {
        resources.getString(R.string.quote_source, author, title)
    }

/** 공유 카드의 출처 "헤르만 헤세, 『데미안』 98쪽" */
@Composable
fun shareSourceText(title: String, author: String, page: Int?): String {
    val source = quoteSourceText(title, author)
    return if (page == null) {
        source
    } else {
        stringResource(R.string.quote_source_with_page, source, pageText(page))
    }
}
