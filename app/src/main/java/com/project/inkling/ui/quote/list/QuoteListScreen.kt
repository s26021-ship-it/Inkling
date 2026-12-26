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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

@Composable
fun QuoteListScreen(
    uiState: QuoteListUiState,
    onBack: () -> Unit,
    onSortSelect: (QuoteSort) -> Unit,
    onExpandGroup: (groupKey: String) -> Unit,
    onClearQuery: () -> Unit,
    onQuoteClick: (quoteId: String) -> Unit,
    onCaptureClick: () -> Unit,
    onToastAction: (toastId: Long) -> Unit,
    onToastDismiss: (toastId: Long) -> Unit,
    modifier: Modifier = Modifier,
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
                LazyColumn(
                    modifier = bodyModifier.testTag(QUOTE_LIST_TAG),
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
        // 마지막 문장을 지워 빈 상태가 되어도 되돌리기가 남도록 본문 분기 밖에 둔다.
        InklingToastHost(
            toast = uiState.toast?.toMessage(),
            onAction = { onToastAction(it.id) },
            onDismiss = { onToastDismiss(it.id) },
            contentPadding = innerPadding,
        )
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
    if (group.hiddenCount > 0) {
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

@Composable
private fun QuoteListToast.toMessage(): InklingToastMessage {
    return when (kind) {
        QuoteListToast.Kind.DELETED -> InklingToastMessage(
            id = id,
            text = stringResource(R.string.quote_toast_deleted),
            actionLabel = stringResource(R.string.quote_toast_undo),
        )

        QuoteListToast.Kind.EDITED -> InklingToastMessage(
            id = id,
            text = stringResource(R.string.quote_toast_edited),
        )
    }
}

internal const val QUOTE_LIST_TAG = "quoteList"
private val MoreButtonHeight = 44.dp
private val MoreIconSize = 16.dp
