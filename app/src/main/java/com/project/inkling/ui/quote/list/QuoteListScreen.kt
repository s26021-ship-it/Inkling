package com.project.inkling.ui.quote.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.domain.QuoteSort
import com.project.inkling.ui.component.EmptyStateActionStyle
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingChip
import com.project.inkling.ui.component.InklingChipGroup
import com.project.inkling.ui.component.InklingEmptyState
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingSearchField
import com.project.inkling.ui.component.InklingToastHost
import com.project.inkling.ui.component.InklingToastMessage
import com.project.inkling.ui.component.InklingTopBar
import com.project.inkling.ui.component.InklingTopBarText
import com.project.inkling.ui.component.QuoteRow
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.format.pageText
import com.project.inkling.ui.format.quoteSourceText
import com.project.inkling.ui.format.yearMonthText
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import kotlinx.coroutines.flow.filter

@Composable
fun QuoteListScreen(
    uiState: QuoteListUiState,
    onBack: () -> Unit,
    onSortSelect: (QuoteSort) -> Unit,
    onExpandGroup: (groupKey: String) -> Unit,
    onClearQuery: () -> Unit,
    onQuoteClick: (quoteId: String) -> Unit,
    onCaptureClick: () -> Unit,
    onToastDismiss: (toastId: Long) -> Unit,
    modifier: Modifier = Modifier,
    onLoadMore: () -> Unit = {},
) {
    val content = uiState.content
    Scaffold(
        modifier = modifier,
        containerColor = InklingTheme.colors.bg.page,
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
        topBar = {
            InklingTopBar(
                title = stringResource(R.string.collected_quotes),
                navigationIcon = {
                    InklingIconButton(
                        icon = InklingIcons.Back,
                        contentDescription = stringResource(R.string.quote_back),
                        onClick = onBack,
                    )
                },
                trailing = {
                    val totalCount = when (content) {
                        QuoteListContent.Loading -> null
                        QuoteListContent.Empty -> 0
                        is QuoteListContent.Content -> content.totalCount
                    }
                    if (totalCount != null) {
                        InklingTopBarText(
                            stringResource(R.string.collected_quote_count, totalCount.toString()),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        val bodyModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .imePadding()
            .inklingContentWidth()
        val contentPadding = PaddingValues(
            start = InklingTheme.spacing.space20,
            top = InklingTheme.spacing.space8,
            end = InklingTheme.spacing.space20,
            bottom = InklingTheme.spacing.space24,
        )
        when (content) {
            QuoteListContent.Loading -> Box(bodyModifier)
            // 큰 글꼴이나 낮은 창에서는 가운데 배치 대신 스크롤된다.
            QuoteListContent.Empty -> Column(
                modifier = bodyModifier
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                InklingEmptyState(
                    icon = InklingIcons.Quote,
                    title = stringResource(R.string.quote_list_empty_title),
                    description = stringResource(R.string.quote_list_empty_description),
                    action = InklingButtonAction(
                        text = stringResource(R.string.quote_list_empty_action),
                        onClick = onCaptureClick,
                    ),
                )
            }

            is QuoteListContent.Content -> {
                val focusManager = LocalFocusManager.current
                val listState = rememberLazyListState()
                LoadMoreEffect(listState, content, onLoadMore)
                LazyColumn(
                    modifier = bodyModifier.testTag(QUOTE_LIST_TAG),
                    state = listState,
                    contentPadding = contentPadding,
                ) {
                    item(key = "search") {
                        InklingSearchField(
                            state = content.queryState,
                            placeholder = stringResource(R.string.quote_list_search_placeholder),
                            onKeyboardAction = { focusManager.clearFocus() },
                        )
                    }
                    item(key = "sort") {
                        SortChips(content.sort, onSortSelect)
                    }
                    if (content.groups.isEmpty()) {
                        noResultItem(onClearQuery)
                    } else {
                        content.groups.forEach { group ->
                            quoteGroupItems(group, onQuoteClick, onExpandGroup)
                        }
                    }
                }
            }
        }
        InklingToastHost(
            toast = uiState.editedToastId?.let {
                InklingToastMessage(it, stringResource(R.string.quote_toast_edited))
            },
            onAction = {},
            onDismiss = { onToastDismiss(it.id) },
            contentPadding = innerPadding,
        )
    }
}

// 끝에 가까워지면 더 읽는다. 읽어도 여전히 끝에 가까우면 [content]가 바뀔 때 다시 확인한다.
@Composable
private fun LoadMoreEffect(
    listState: LazyListState,
    content: QuoteListContent.Content,
    onLoadMore: () -> Unit,
) {
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(listState, content) {
        if (!content.hasMore) return@LaunchedEffect
        // 새 내용이 배치된 뒤에 재야 지난 배치의 끝을 새 끝으로 잘못 보지 않는다.
        withFrameNanos {}
        snapshotFlow {
            val layout = listState.layoutInfo
            val lastVisibleIndex = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisibleIndex >= layout.totalItemsCount - LOAD_MORE_DISTANCE
        }
            .filter { isNearEnd -> isNearEnd }
            .collect { currentOnLoadMore() }
    }
}

@Composable
private fun SortChips(sort: QuoteSort, onSortSelect: (QuoteSort) -> Unit) {
    InklingChipGroup(modifier = Modifier.padding(top = InklingTheme.spacing.space16)) {
        InklingChip(
            text = stringResource(R.string.quote_list_sort_latest),
            selected = sort == QuoteSort.LATEST,
            onClick = { onSortSelect(QuoteSort.LATEST) },
        )
        InklingChip(
            text = stringResource(R.string.quote_list_sort_book),
            selected = sort == QuoteSort.BOOK,
            onClick = { onSortSelect(QuoteSort.BOOK) },
        )
    }
}

private fun LazyListScope.noResultItem(onClearQuery: () -> Unit) {
    item(key = "no-result") {
        InklingEmptyState(
            icon = InklingIcons.Search,
            title = stringResource(R.string.quote_list_no_result_title),
            description = stringResource(R.string.quote_list_no_result_description),
            action = InklingButtonAction(
                text = stringResource(R.string.quote_list_no_result_action),
                onClick = onClearQuery,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = InklingTheme.spacing.space32),
            actionStyle = EmptyStateActionStyle.Secondary,
        )
    }
}

private fun LazyListScope.quoteGroupItems(
    group: QuoteGroup,
    onQuoteClick: (String) -> Unit,
    onExpandGroup: (String) -> Unit,
) {
    item(key = "group-${group.key}") {
        GroupHeader(group)
    }
    items(group.quotes, key = { "quote-${it.id}" }) { quote ->
        QuoteRow(
            quote = quote.text,
            source = quoteSourceText(quote.bookTitle, quote.author),
            page = quote.page?.let { pageText(it) },
            onClick = { onQuoteClick(quote.id) },
            modifier = Modifier.padding(top = InklingTheme.spacing.space12),
        )
    }
    // 접지 않은 문장을 다 읽기 전에는 "더 보기"가 문장 사이에 끼므로 기다린다.
    if (group.hiddenCount > 0 && !group.hasMore) {
        item(key = "more-${group.key}") {
            MoreButton(
                text = when (val title = group.title) {
                    is QuoteGroupTitle.Month -> stringResource(
                        R.string.quote_list_more_month,
                        title.month.monthValue.toString(),
                        group.hiddenCount.toString(),
                    )

                    is QuoteGroupTitle.Book -> stringResource(
                        R.string.quote_list_more_book,
                        group.hiddenCount.toString(),
                    )
                },
                onClick = { onExpandGroup(group.key) },
            )
        }
    }
}

@Composable
private fun GroupHeader(group: QuoteGroup) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = InklingTheme.spacing.space32),
        horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space12),
    ) {
        Text(
            text = when (val title = group.title) {
                is QuoteGroupTitle.Month -> yearMonthText(title.month.atDay(1))
                is QuoteGroupTitle.Book -> title.title
            },
            modifier = Modifier
                .weight(1f)
                .alignByBaseline()
                .semantics { heading() },
            color = InklingTheme.colors.text.primary,
            style = InklingTheme.typography.titleSection.breakingAtSpaces(),
        )
        Text(
            text = stringResource(R.string.collected_quote_count, group.totalCount.toString()),
            modifier = Modifier.alignByBaseline(),
            color = InklingTheme.colors.text.secondary,
            style = InklingTheme.typography.captionMd,
        )
    }
}

// Figma의 "더 보기"는 높이 44에 모서리 12라 InklingTintButton(36, 8)과 달라 여기에 둔다.
// 누르는 영역은 Compose가 48dp로 넓힌다.
@Composable
private fun MoreButton(text: String, onClick: () -> Unit) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    Row(
        modifier = Modifier
            .padding(top = spacing.space12)
            .fillMaxWidth()
            .clip(InklingTheme.shapes.md)
            .background(colors.surface.tint)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = MoreButtonHeight)
            .padding(horizontal = spacing.space16, vertical = spacing.space4),
        horizontalArrangement = Arrangement.spacedBy(spacing.space4, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f, fill = false),
            color = colors.text.brand,
            style = InklingTheme.typography.labelSm.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )
        Icon(
            painter = painterResource(InklingIcons.Down),
            contentDescription = null,
            modifier = Modifier.size(MoreIconSize),
            tint = colors.text.brand,
        )
    }
}

internal const val QUOTE_LIST_TAG = "quoteList"

// 끝에서 이만큼 남았을 때 미리 읽어 스크롤이 멈추지 않게 한다.
private const val LOAD_MORE_DISTANCE = 15
private val MoreButtonHeight = 44.dp
private val MoreIconSize = 16.dp
