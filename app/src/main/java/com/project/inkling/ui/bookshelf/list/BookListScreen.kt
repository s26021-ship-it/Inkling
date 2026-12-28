package com.project.inkling.ui.bookshelf.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.inkling.R
import com.project.inkling.domain.BookSort
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.component.BookCard
import com.project.inkling.ui.component.EmptyStateActionStyle
import com.project.inkling.ui.component.InklingBottomTabBar
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingChip
import com.project.inkling.ui.component.InklingChipGroup
import com.project.inkling.ui.component.InklingEmptyState
import com.project.inkling.ui.component.InklingLargeTopBar
import com.project.inkling.ui.component.InklingSearchField
import com.project.inkling.ui.component.InklingSheet
import com.project.inkling.ui.component.InklingTab
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.LongPreviewTitle
import com.project.inkling.ui.component.StatusRow
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.darkSurfaceClick
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.component.isLargeFontScale
import com.project.inkling.ui.format.labelRes
import com.project.inkling.ui.format.toInklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import org.koin.androidx.compose.koinViewModel

@Composable
fun BookListRoute(
    onAddBookClick: () -> Unit,
    onBookClick: (bookId: String) -> Unit,
    onTabSelected: (InklingTab) -> Unit,
    modifier: Modifier = Modifier,
    bodyOverlay: @Composable (PaddingValues) -> Unit = {},
    viewModel: BookListViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    BookListScreen(
        uiState = uiState,
        onAddBookClick = onAddBookClick,
        onBookClick = onBookClick,
        onTabSelected = onTabSelected,
        onStatusFilterSelected = viewModel::onStatusFilterSelected,
        onShowAllClick = viewModel::onShowAllClick,
        onSortClick = viewModel::onSortClick,
        onSortSelected = viewModel::onSortSelected,
        onSortSheetDismissed = viewModel::onSortSheetDismissed,
        modifier = modifier,
        bodyOverlay = bodyOverlay,
    )
}

@Composable
fun BookListScreen(
    uiState: BookListUiState,
    onAddBookClick: () -> Unit,
    onBookClick: (bookId: String) -> Unit,
    onTabSelected: (InklingTab) -> Unit,
    onStatusFilterSelected: (ReadingStatus?) -> Unit,
    onShowAllClick: () -> Unit,
    onSortClick: () -> Unit,
    onSortSelected: (BookSort) -> Unit,
    onSortSheetDismissed: () -> Unit,
    modifier: Modifier = Modifier,
    bodyOverlay: @Composable (PaddingValues) -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        containerColor = InklingTheme.colors.bg.page,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            when (uiState) {
                BookListUiState.Loading -> BookListTopBar(bookCount = null, onAddClick = null)
                BookListUiState.Empty -> BookListTopBar(bookCount = 0, onAddClick = null)
                is BookListUiState.Content -> BookListTopBar(uiState.bookCount, onAddBookClick)
            }
        },
        bottomBar = {
            InklingBottomTabBar(selectedTab = InklingTab.Books, onTabSelected = onTabSelected)
        },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                // 검색 중 키보드가 격자 아래를 가리지 않게 줄인다.
                .imePadding()
                .inklingContentWidth(),
        ) {
            when (uiState) {
                BookListUiState.Loading -> Unit
                BookListUiState.Empty -> EmptyShelf(onAddBookClick)
                is BookListUiState.Content -> BookGrid(
                    content = uiState,
                    onBookClick = onBookClick,
                    onStatusFilterSelected = onStatusFilterSelected,
                    onShowAllClick = onShowAllClick,
                    onSortClick = onSortClick,
                )
            }
        }
        bodyOverlay(innerPadding)
    }
    if (uiState is BookListUiState.Content && uiState.isSortSheetVisible) {
        SortSheet(
            selectedSort = uiState.sort,
            onSortSelected = onSortSelected,
            onDismissRequest = onSortSheetDismissed,
        )
    }
}

/**
 * 큰 제목 옆에 권수를 붙인다. 공통 상단바는 제목 옆 글을 받지 않아, 오른쪽 영역이 제목 뒤의 폭을 모두
 * 쓰게 하고 권수는 제목과 기준선을 맞춘다.
 */
@Composable
private fun BookListTopBar(bookCount: Int?, onAddClick: (() -> Unit)?) {
    val spacing = InklingTheme.spacing
    val title = stringResource(R.string.bookshelf_title)
    val titleStyle = InklingTheme.typography.titleScreen
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val titleLayout = textMeasurer.measure(title, titleStyle.breakingAtSpaces())
    BoxWithConstraints(Modifier.background(InklingTheme.colors.bg.page)) {
        val barWidth = minOf(maxWidth, TopBarMaxWidth)
        val titleWidth = with(density) { titleLayout.size.width.toDp() }
        val trailingWidth = (barWidth - spacing.space20 - TopBarEndPadding - titleWidth)
            .coerceAtLeast(0.dp)
        // 공통 상단바는 제목 위에 space8을 두고 오른쪽 영역의 첫 기준선을 제목에 맞춘다.
        val titleBaseline = with(density) { spacing.space8.roundToPx() } +
            titleLayout.firstBaseline.toInt()
        val buttonBaseline = titleBaseline - with(density) { AddButtonTop.roundToPx() }
        InklingLargeTopBar(title = title) {
            Row(Modifier.width(trailingWidth)) {
                if (bookCount != null) {
                    Text(
                        text = stringResource(R.string.bookshelf_book_count, bookCount.toString()),
                        modifier = Modifier
                            .padding(start = spacing.space8)
                            .alignBy(FirstBaseline),
                        color = InklingTheme.colors.text.secondary,
                        style = InklingTheme.typography.labelSm,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (onAddClick != null) {
                    AddBookButton(onAddClick, Modifier.alignBy { buttonBaseline })
                }
            }
        }
    }
}

@Composable
private fun AddBookButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(end = InklingTheme.spacing.space8)
            .size(AddButtonTouchSize)
            .clip(CircleShape)
            .darkSurfaceClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(AddButtonSize)
                .background(InklingTheme.colors.action.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(InklingIcons.Plus),
                contentDescription = stringResource(R.string.bookshelf_add_book),
                modifier = Modifier.size(AddIconSize),
                tint = InklingTheme.colors.text.inverse,
            )
        }
    }
}

@Composable
private fun EmptyShelf(onAddBookClick: () -> Unit) {
    val spacing = InklingTheme.spacing
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(
                    start = spacing.space20,
                    top = spacing.space8,
                    end = spacing.space20,
                    bottom = spacing.space24,
                ),
            contentAlignment = Alignment.Center,
        ) {
            InklingEmptyState(
                icon = InklingIcons.Books,
                title = stringResource(R.string.bookshelf_empty_title),
                description = stringResource(R.string.bookshelf_empty_description),
                action = InklingButtonAction(
                    text = stringResource(R.string.bookshelf_empty_action),
                    onClick = onAddBookClick,
                ),
            )
        }
    }
}

@Composable
private fun BookGrid(
    content: BookListUiState.Content,
    onBookClick: (bookId: String) -> Unit,
    onStatusFilterSelected: (ReadingStatus?) -> Unit,
    onShowAllClick: () -> Unit,
    onSortClick: () -> Unit,
) {
    val spacing = InklingTheme.spacing
    val focusManager = LocalFocusManager.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (isLargeFontScale()) LARGE_FONT_COLUMNS else COLUMNS),
        state = rememberLazyGridState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = spacing.space20,
            top = spacing.space8,
            end = spacing.space20,
            bottom = spacing.space24,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing.space20),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = HEADER_KEY) {
            Column(
                modifier = Modifier.padding(bottom = spacing.space48),
                verticalArrangement = Arrangement.spacedBy(spacing.space8),
            ) {
                InklingSearchField(
                    state = content.query,
                    placeholder = stringResource(R.string.bookshelf_search_placeholder),
                    onKeyboardAction = { focusManager.clearFocus() },
                )
                FilterRow(
                    statusFilter = content.statusFilter,
                    sort = content.sort,
                    onStatusFilterSelected = onStatusFilterSelected,
                    onSortClick = onSortClick,
                )
            }
        }
        if (content.books.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = NO_RESULT_KEY) {
                InklingEmptyState(
                    icon = InklingIcons.Search,
                    title = stringResource(R.string.bookshelf_no_result),
                    description = stringResource(R.string.bookshelf_no_result_description),
                    action = InklingButtonAction(
                        text = stringResource(R.string.bookshelf_no_result_action),
                        onClick = {
                            // 키보드가 남으면 돌아온 목록을 가린다.
                            focusManager.clearFocus()
                            onShowAllClick()
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    actionStyle = EmptyStateActionStyle.Secondary,
                )
            }
        }
        items(content.books, key = BookListItem::id) { book ->
            BookCard(
                title = book.title,
                author = book.author,
                coverColor = book.coverColor.toInklingCoverColor(),
                coverImage = book.coverImage,
                rating = book.rating ?: 0,
                statusLabel = stringResource(book.status.labelRes),
                quoteCount = book.quoteCount,
                onClick = { onBookClick(book.id) },
                modifier = Modifier.padding(bottom = spacing.space32),
            )
        }
    }
}

@Composable
private fun FilterRow(
    statusFilter: ReadingStatus?,
    sort: BookSort,
    onStatusFilterSelected: (ReadingStatus?) -> Unit,
    onSortClick: () -> Unit,
) {
    val chips: @Composable (Modifier) -> Unit = { modifier ->
        InklingChipGroup(modifier) {
            InklingChip(
                text = stringResource(R.string.bookshelf_filter_all),
                selected = statusFilter == null,
                onClick = { onStatusFilterSelected(null) },
            )
            // 중단한 책은 전체에서만 보인다.
            listOf(ReadingStatus.READING, ReadingStatus.FINISHED, ReadingStatus.WANT)
                .forEach { status ->
                    InklingChip(
                        text = stringResource(status.labelRes),
                        selected = statusFilter == status,
                        onClick = { onStatusFilterSelected(status) },
                    )
                }
        }
    }
    ChipsWithSort(
        chips = { chips(Modifier) },
        sort = { SortButton(sort, onSortClick) },
        // 글꼴이 크면 정렬 글이 칩 자리를 거의 다 차지하므로 늘 다음 줄로 내린다.
        isAlwaysStacked = isLargeFontScale(),
    )
}

/** 칩과 정렬 글이 한 줄에 다 들어가지 않으면 정렬 글을 다음 줄 오른쪽에 둔다. */
@Composable
private fun ChipsWithSort(
    chips: @Composable () -> Unit,
    sort: @Composable () -> Unit,
    isAlwaysStacked: Boolean,
) {
    val gap = InklingTheme.spacing.space8
    Layout(contents = listOf(chips, sort)) { (chipMeasurables, sortMeasurables), constraints ->
        val width = constraints.maxWidth
        val gapPx = gap.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val sortPlaceable = sortMeasurables.first().measure(loose)
        val chipMeasurable = chipMeasurables.first()
        val chipsWidth = chipMeasurable.maxIntrinsicWidth(constraints.maxHeight)
        // dp를 px로 바꾸며 생기는 반올림 오차는 넘친 것으로 치지 않는다.
        val isStacked = isAlwaysStacked ||
            chipsWidth + gapPx + sortPlaceable.width > width + 1.dp.roundToPx()
        val chipSpace = if (isStacked) width else width - gapPx - sortPlaceable.width
        val chipPlaceable = chipMeasurable.measure(
            loose.copy(minWidth = chipSpace, maxWidth = chipSpace),
        )
        val height = if (isStacked) {
            chipPlaceable.height + sortPlaceable.height
        } else {
            maxOf(chipPlaceable.height, sortPlaceable.height)
        }
        layout(width, height) {
            if (isStacked) {
                chipPlaceable.placeRelative(0, 0)
                sortPlaceable.placeRelative(width - sortPlaceable.width, chipPlaceable.height)
            } else {
                chipPlaceable.placeRelative(0, (height - chipPlaceable.height) / 2)
                sortPlaceable.placeRelative(
                    width - sortPlaceable.width,
                    (height - sortPlaceable.height) / 2,
                )
            }
        }
    }
}

@Composable
private fun SortButton(sort: BookSort, onClick: () -> Unit) {
    val color = InklingTheme.colors.text.accent
    val pressStart = InklingTheme.spacing.space4
    Row(
        modifier = Modifier
            // 글자와 화살표 자리는 그대로 두고 눌림 표시만 양옆으로 넓힌다.
            .layout { measurable, constraints ->
                val start = pressStart.roundToPx()
                val extraWidth = start + SortPressEnd.roundToPx()
                val placeable = measurable.measure(constraints.offset(horizontal = extraWidth))
                layout(placeable.width - extraWidth, placeable.height) {
                    placeable.placeRelative(-start, 0)
                }
            }
            .clip(InklingTheme.shapes.sm)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = SortButtonHeight)
            .padding(start = pressStart, end = SortPressEnd),
        horizontalArrangement = Arrangement.spacedBy(SortIconSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(
                if (sort == BookSort.RATING_HIGH) {
                    R.string.bookshelf_sort_rating_label
                } else {
                    sort.optionRes
                },
            ),
            color = color,
            style = InklingTheme.typography.labelSmBold,
        )
        Icon(
            painter = painterResource(InklingIcons.Down),
            contentDescription = null,
            modifier = Modifier.size(SortIconSize),
            tint = color,
        )
    }
}

@Composable
private fun SortSheet(
    selectedSort: BookSort,
    onSortSelected: (BookSort) -> Unit,
    onDismissRequest: () -> Unit,
) {
    InklingSheet(
        title = stringResource(R.string.bookshelf_sort_title),
        onDismissRequest = onDismissRequest,
    ) { close ->
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4),
        ) {
            BookSort.entries.forEach { sort ->
                StatusRow(
                    label = stringResource(sort.optionRes),
                    selected = sort == selectedSort,
                    onClick = {
                        onSortSelected(sort)
                        close()
                    },
                )
            }
        }
    }
}

private val BookSort.optionRes: Int
    get() = when (this) {
        BookSort.RECENTLY_ADDED -> R.string.bookshelf_sort_recent
        BookSort.RATING_HIGH -> R.string.bookshelf_sort_rating_high
        BookSort.RATING_LOW -> R.string.bookshelf_sort_rating_low
        BookSort.TITLE -> R.string.bookshelf_sort_title_order
    }

private const val COLUMNS = 3
private const val LARGE_FONT_COLUMNS = 2
private const val HEADER_KEY = "header"
private const val NO_RESULT_KEY = "noResult"

// InklingContentWidth의 최대 폭과 같다.
private val TopBarMaxWidth = 480.dp
private val TopBarEndPadding = 6.dp
private val AddButtonTouchSize = 48.dp
private val AddButtonSize = 36.dp
private val AddButtonTop = 4.dp
private val AddIconSize = 20.dp
private val SortButtonHeight = 44.dp
private val SortIconSize = 16.dp
private val SortIconSpacing = 2.dp

// 화살표 그림 안에 빈 곳이 있어, 보이는 여백이 글자 앞과 같아지려면 이만큼이면 된다.
private val SortPressEnd = 1.5.dp

private val previewBooks = listOf(
    BookListItem("1", "데미안", "헤르만 헤세", null, 9, ReadingStatus.FINISHED, 3),
    BookListItem("2", "동물농장", "조지 오웰", null, null, ReadingStatus.READING, 1),
)

@Composable
private fun BookListPreviewContent(uiState: BookListUiState) {
    InklingTheme {
        BookListScreen(uiState, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookListPreview() {
    BookListPreviewContent(
        BookListUiState.Content(
            bookCount = 2,
            query = TextFieldState(),
            statusFilter = null,
            sort = BookSort.RATING_HIGH,
            isSortSheetVisible = false,
            books = previewBooks,
        ),
    )
}

@Preview(widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookListEmptyPreview() {
    BookListPreviewContent(BookListUiState.Empty)
}

private fun previewContent(
    books: List<BookListItem> = previewBooks,
    isSortSheetVisible: Boolean = false,
) = BookListUiState.Content(
    bookCount = 2,
    query = TextFieldState(),
    statusFilter = null,
    sort = BookSort.RATING_HIGH,
    isSortSheetVisible = isSortSheetVisible,
    books = books,
)

@LargeFontPreview
@Composable
private fun BookListLongTitlePreview() =
    BookListPreviewContent(
        previewContent(previewBooks.map { it.copy(title = LongPreviewTitle) }),
    )

@LargeFontPreview
@Composable
private fun BookListNoResultPreview() =
    BookListPreviewContent(previewContent(emptyList()))

@LargeFontPreview
@Composable
private fun BookListLoadingPreview() =
    BookListPreviewContent(BookListUiState.Loading)

@LargeFontPreview
@Composable
private fun BookListSortSheetPreview() =
    BookListPreviewContent(previewContent(isSortSheetVisible = true))
