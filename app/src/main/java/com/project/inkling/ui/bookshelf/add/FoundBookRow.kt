package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.ui.component.BookRow
import com.project.inkling.ui.component.BookRowState
import com.project.inkling.ui.component.InklingDivider
import com.project.inkling.ui.format.publicationText
import com.project.inkling.ui.theme.InklingTheme

/** 책 추가 화면의 검색 결과 한 줄. 색을 고른 책이 아니므로 표지는 검색에서 받은 이미지나 회색이다. */
@Composable
internal fun FoundBookRow(
    found: FoundBook,
    hasDivider: Boolean,
    isSelecting: Boolean,
    onActionClick: () -> Unit,
    onShelfBookClick: (bookId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val result = found.result
    val publication = publicationText(result.publisher, result.publishYear)
    val shelfBookId = found.shelfBookId
    val state = when {
        isSelecting -> BookRowState.Action(
            label = stringResource(R.string.book_add_action_select),
            onActionClick = onActionClick,
        )

        shelfBookId != null -> BookRowState.OnShelf(onClick = { onShelfBookClick(shelfBookId) })

        else -> BookRowState.Action(
            label = stringResource(R.string.book_add_action_add),
            onActionClick = onActionClick,
        )
    }
    // 고르는 중에는 버튼이 모두 "선택"이라 책장에 있는지를 출판 줄에 알린다.
    val detail = if (isSelecting && shelfBookId != null) {
        publication?.let { stringResource(R.string.book_add_publication_on_shelf, it) }
            ?: stringResource(R.string.book_on_shelf)
    } else {
        publication
    }

    Column(modifier = modifier) {
        if (hasDivider) {
            Spacer(Modifier.height(InklingTheme.spacing.space16))

            InklingDivider()

            Spacer(Modifier.height(InklingTheme.spacing.space16))
        }
        BookRow(
            title = result.title,
            author = result.author,
            coverColor = null,
            coverImage = result.coverUrl?.let(BookCoverImage::Library),
            state = state,
            publication = detail,
        )
    }
}
