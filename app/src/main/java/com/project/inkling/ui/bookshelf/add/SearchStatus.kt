package com.project.inkling.ui.bookshelf.add

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.project.inkling.R
import com.project.inkling.domain.BookSearchFailure
import com.project.inkling.ui.component.InklingTextButton
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.theme.InklingTheme

/** 첫 답을 기다리는 동안의 한 줄. 나타나면 화면 읽기로도 알린다. */
@Composable
internal fun SearchingText(modifier: Modifier = Modifier) {
    SearchCaption(
        text = stringResource(R.string.book_add_searching),
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** 책 정보, 표지, 소개의 출처. 도서관 약관이 요구한다. */
@Composable
internal fun SearchAttribution(modifier: Modifier = Modifier) {
    SearchCaption(text = stringResource(R.string.book_add_attribution), modifier = modifier)
}

/** 결과의 일부나 다음 쪽을 받지 못했다고 목록 끝에서 알린다. */
@Composable
internal fun SearchFailureNotice(
    failure: BookSearchFailure,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SearchCaption(text = stringResource(failure.titleRes))
        // 키가 없거나 잘못된 것이면 다시 시도해도 받을 수 없다.
        if (failure != BookSearchFailure.UNAVAILABLE) SearchRetryButton(onRetryClick)
    }
}

@Composable
internal fun SearchRetryButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    InklingTextButton(
        text = stringResource(R.string.book_add_retry),
        onClick = onClick,
        modifier = modifier,
    )
}

@get:StringRes
internal val BookSearchFailure.titleRes: Int
    get() = when (this) {
        BookSearchFailure.UNAVAILABLE -> R.string.book_add_unavailable_title
        BookSearchFailure.OFFLINE -> R.string.book_add_offline_title
        BookSearchFailure.OTHER -> R.string.book_add_failed_title
    }

/** 더 받을 쪽이 있을 때, 목록의 끝에 가까운 동안 스크롤하거나 결과가 바뀔 때마다 [onReach]를 부른다. */
@Composable
internal fun ResultsEndEffect(
    search: BookSearchState,
    listState: LazyListState,
    onReach: () -> Unit,
) {
    if (search !is BookSearchState.Results) return
    // 실패한 쪽은 "다시 시도"로만 받는다.
    if (search.isComplete || search.failure != null) return

    val currentOnReach by rememberUpdatedState(onReach)
    LaunchedEffect(search, listState) {
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisibleIndex to layoutInfo.totalItemsCount
        }.collect { (lastVisibleIndex, itemCount) ->
            // 새 결과를 아직 배치하지 않아 줄 수가 앞 화면의 것이면 넘긴다.
            val isLaidOut = itemCount > search.books.size
            if (isLaidOut && lastVisibleIndex >= itemCount - END_DISTANCE) currentOnReach()
        }
    }
}

@Composable
private fun SearchCaption(text: String, modifier: Modifier = Modifier) {
    val captionStyle = InklingTheme.typography.captionMd.breakingAtSpaces()
    Text(
        text = text,
        modifier = modifier.snapToLineHeight(captionStyle),
        color = InklingTheme.colors.text.secondary,
        style = captionStyle,
    )
}

private const val END_DISTANCE = 8
