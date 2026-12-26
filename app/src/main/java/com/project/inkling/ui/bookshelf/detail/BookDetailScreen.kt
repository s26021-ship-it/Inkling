package com.project.inkling.ui.bookshelf.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.inkling.R
import com.project.inkling.domain.BookQuoteSort
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.component.BookCoverSize
import com.project.inkling.ui.component.FieldContentInset
import com.project.inkling.ui.component.InklingButtonSize
import com.project.inkling.ui.component.InklingChip
import com.project.inkling.ui.component.InklingChipGroup
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingPrimaryButton
import com.project.inkling.ui.component.InklingSecondaryButton
import com.project.inkling.ui.component.InklingSectionHeader
import com.project.inkling.ui.component.InklingToastHost
import com.project.inkling.ui.component.InklingToastMessage
import com.project.inkling.ui.component.InklingTopBar
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.LongPreviewTitle
import com.project.inkling.ui.component.QuoteRow
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.fieldContainer
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.format.dateText
import com.project.inkling.ui.format.pageText
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import java.time.LocalDate

/** 책 상세에서 다른 화면으로 가는 동작. */
data class BookDetailNavigation(
    val onBack: () -> Unit,
    val onBookDeleted: () -> Unit,
    val onEditReviewClick: (bookId: String) -> Unit,
    val onEditInfoClick: (bookId: String) -> Unit,
    val onAddQuoteClick: (bookId: String) -> Unit,
    val onQuoteClick: (quoteId: String) -> Unit,
    val onQuoteMoreClick: (quoteId: String) -> Unit,
    val onAddThoughtClick: (quoteId: String) -> Unit,
    val onShareClick: (quoteId: String) -> Unit,
)

/** 책 상세에서 [BookDetailViewModel]에 전하는 동작. */
data class BookDetailActions(
    val onQuoteSortSelected: (BookQuoteSort) -> Unit = {},
    val onInfoExpandedChange: (Boolean) -> Unit = {},
    val onOverlayChange: (BookDetailOverlay) -> Unit = {},
    val onStatusSelected: (ReadingStatus) -> Unit = {},
    val onLeaveToEdit: () -> Unit = {},
    val onToastAction: (Long) -> Unit = {},
    val onToastDismissed: (Long) -> Unit = {},
    val onDeleteConfirmed: () -> Unit = {},
    val onSavedUnderlineStarted: () -> Unit = {},
)

/**
 * @param savedQuoteIds 방금 저장한 문장. 비어 있지 않으면 문장 목록까지 내린 저장 완료 상태로 연다.
 * @param onBeforeStatusChange 지금과 다른 상태를 골라 토스트를 띄우기 직전에 부른다.
 * @param isToastHidden 문장 삭제의 되돌리기 토스트가 보여 이 화면의 토스트를 바로 치울지.
 * @param isCovered 시트가 이 화면을 덮었거나 덮을지 아직 모르는지. 그동안 저장한 문장의 밑줄을 긋지 않는다.
 */
@Composable
fun BookDetailRoute(
    bookId: String,
    navigation: BookDetailNavigation,
    modifier: Modifier = Modifier,
    savedQuoteIds: List<String> = emptyList(),
    onBeforeStatusChange: () -> Unit = {},
    isToastHidden: Boolean = false,
    isCovered: Boolean = false,
    viewModel: BookDetailViewModel = koinViewModel {
        parametersOf(bookId, SavedQuoteIds(savedQuoteIds))
    },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnBeforeStatusChange by rememberUpdatedState(onBeforeStatusChange)
    val exit = when (val state = uiState) {
        BookDetailUiState.Loading -> null
        is BookDetailUiState.Content -> state.exit
        is BookDetailUiState.Closed -> state.exit
    }
    val currentNavigation by rememberUpdatedState(navigation)
    LaunchedEffect(exit) {
        when (exit) {
            null -> return@LaunchedEffect
            BookDetailExit.DELETED -> currentNavigation.onBookDeleted()
            BookDetailExit.GONE -> currentNavigation.onBack()
        }
        viewModel.onExitHandled()
    }
    BookDetailScreen(
        uiState = uiState,
        navigation = navigation,
        actions = remember(viewModel) {
            BookDetailActions(
                onQuoteSortSelected = viewModel::onQuoteSortSelected,
                onInfoExpandedChange = viewModel::onInfoExpandedChange,
                onOverlayChange = viewModel::onOverlayChange,
                onStatusSelected = { status ->
                    val content = viewModel.uiState.value as? BookDetailUiState.Content
                    if (status != content?.book?.status) currentOnBeforeStatusChange()
                    viewModel.onStatusSelected(status)
                },
                onLeaveToEdit = viewModel::discardStatusUndo,
                onToastAction = viewModel::onToastAction,
                onToastDismissed = viewModel::onToastDismissed,
                onDeleteConfirmed = viewModel::onDeleteConfirmed,
                onSavedUnderlineStarted = viewModel::onSavedUnderlineStarted,
            )
        },
        modifier = modifier,
        isCovered = isCovered,
        isToastHidden = isToastHidden,
    )
}

@Composable
fun BookDetailScreen(
    uiState: BookDetailUiState,
    navigation: BookDetailNavigation,
    actions: BookDetailActions,
    modifier: Modifier = Modifier,
    isCovered: Boolean = false,
    isToastHidden: Boolean = false,
) {
    val content = uiState as? BookDetailUiState.Content
    val sectionGapPx = with(LocalDensity.current) { InklingTheme.spacing.space32.roundToPx() }
    val listState = content?.let {
        // 저장 완료 상태는 문장 섹션 제목에서 시작한다. 섹션 위 간격은 건너뛴다.
        val isSavedState = it.savedQuoteCount > 0
        rememberLazyListState(
            initialFirstVisibleItemIndex = if (isSavedState) it.quoteSectionIndex else 0,
            initialFirstVisibleItemScrollOffset = if (isSavedState) sectionGapPx else 0,
        )
    }
    // 책 머리의 제목이 스크롤로 가려지면 상단바에 제목을 보여 준다.
    val titleHiddenOffset = with(LocalDensity.current) { BookCoverSize.Large.height.roundToPx() }
    val showsTitle by remember(listState, titleHiddenOffset) {
        derivedStateOf {
            listState != null &&
                (listState.firstVisibleItemIndex > 0 ||
                    listState.firstVisibleItemScrollOffset >= titleHiddenOffset)
        }
    }
    Scaffold(
        modifier = modifier,
        containerColor = InklingTheme.colors.bg.page,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            InklingTopBar(
                title = if (showsTitle) content?.book?.title.orEmpty() else "",
                navigationIcon = {
                    InklingIconButton(
                        icon = InklingIcons.Back,
                        contentDescription = stringResource(R.string.bookshelf_back),
                        onClick = { if (uiState !is BookDetailUiState.Closed) navigation.onBack() },
                    )
                },
                trailing = {
                    if (content != null) {
                        InklingIconButton(
                            icon = InklingIcons.More,
                            contentDescription = stringResource(R.string.bookshelf_more),
                            onClick = { actions.onOverlayChange(BookDetailOverlay.MORE) },
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            if (content != null && listState != null) {
                val layoutDirection = LocalLayoutDirection.current
                BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .padding(
                            start = innerPadding.calculateStartPadding(layoutDirection),
                            top = innerPadding.calculateTopPadding(),
                            end = innerPadding.calculateEndPadding(layoutDirection),
                        )
                        .inklingContentWidth(),
                ) {
                    val spacing = InklingTheme.spacing
                    val isSavedState = content.savedQuoteCount > 0
                    val bottomPadding = innerPadding.calculateBottomPadding() +
                        if (isSavedState) spacing.space24 else spacing.space40
                    BookDetailList(
                        content = content,
                        navigation = navigation,
                        actions = actions,
                        listState = listState,
                        isCovered = isCovered,
                        contentPadding = PaddingValues(
                            start = spacing.space20,
                            top = spacing.space8,
                            end = spacing.space20,
                            bottom = bottomPadding,
                        ),
                        // 문장이 적어도 문장 섹션이 맨 위에 오도록 남는 높이를 채운다.
                        quoteSectionMinHeight = if (isSavedState) {
                            (maxHeight - spacing.space8 - bottomPadding).coerceAtLeast(0.dp)
                        } else {
                            0.dp
                        },
                    )
                }
            }
            // 사라지는 움직임이 새 토스트와 겹치지 않게 통째로 뺀다.
            if (!isToastHidden) {
                InklingToastHost(
                    toast = content?.toast?.toMessage(),
                    onAction = { actions.onToastAction(it.id) },
                    onDismiss = { actions.onToastDismissed(it.id) },
                    contentPadding = innerPadding,
                )
            }
        }
    }
    if (content != null) {
        BookDetailOverlayHost(content, navigation, actions)
    }
}

private val BookDetailUiState.Content.isQuotesFirst: Boolean
    get() = quotes.isEmpty() && book.review == null

// 책 머리 다음이 문장 섹션이거나 감상 섹션이다.
private val BookDetailUiState.Content.quoteSectionIndex: Int
    get() = if (isQuotesFirst) 1 else 2

@Composable
private fun BookDetailList(
    content: BookDetailUiState.Content,
    navigation: BookDetailNavigation,
    actions: BookDetailActions,
    listState: LazyListState,
    isCovered: Boolean,
    contentPadding: PaddingValues,
    quoteSectionMinHeight: Dp,
) {
    val spacing = InklingTheme.spacing
    val book = content.book
    val header: @Composable () -> Unit = {
        BookHeader(
            book = book,
            quoteCount = content.quotes.size,
            isInfoExpanded = content.isInfoExpanded,
            onInfoExpandedChange = actions.onInfoExpandedChange,
            onStatusClick = { actions.onOverlayChange(BookDetailOverlay.STATUS) },
        )
    }
    val review: @Composable () -> Unit = {
        ReviewSection(
            book = book,
            onEditClick = {
                actions.onLeaveToEdit()
                navigation.onEditReviewClick(book.id)
            },
            modifier = Modifier.padding(top = spacing.space32),
        )
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "header") { header() }
        if (!content.isQuotesFirst) {
            item(key = "review") { review() }
        }
        if (content.savedQuoteCount > 0 && content.quotes.size <= MAX_FILLED_QUOTES) {
            // 문장이 적으면 한 덩어리로 그려 남는 높이를 채운다.
            item(key = "quotes") {
                Column(
                    Modifier
                        .padding(top = spacing.space32)
                        .heightIn(min = quoteSectionMinHeight),
                ) {
                    QuoteSectionHead(content, navigation, actions)
                    content.quotes.forEach { quote ->
                        BookQuote(content, quote, navigation, actions, isCovered)
                    }
                }
            }
        } else {
            item(key = "quotes") {
                Column(Modifier.padding(top = spacing.space32)) {
                    QuoteSectionHead(content, navigation, actions)
                }
            }
            items(content.quotes, key = { "quote-${it.id}" }) { quote ->
                BookQuote(content, quote, navigation, actions, isCovered)
            }
        }
        if (content.isQuotesFirst) {
            item(key = "review") { review() }
        }
    }
}

@Composable
private fun QuoteSectionHead(
    content: BookDetailUiState.Content,
    navigation: BookDetailNavigation,
    actions: BookDetailActions,
) {
    val spacing = InklingTheme.spacing
    val hasQuotes = content.quotes.isNotEmpty()
    val addQuote = { navigation.onAddQuoteClick(content.book.id) }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.space12)) {
        InklingSectionHeader(
            title = stringResource(R.string.bookshelf_quote_section),
            actionText = if (hasQuotes) stringResource(R.string.bookshelf_quote_add) else null,
            onActionClick = addQuote,
            actionIcon = InklingIcons.Plus,
            // 동작 글이 없으면 제목을 줄 높이에 맞춘다. 그대로 두면 아래 내용이 밀린다.
            modifier = if (hasQuotes) {
                Modifier
            } else {
                Modifier.snapToLineHeight(InklingTheme.typography.titleSection)
            },
        )
        if (hasQuotes) {
            InklingChipGroup {
                InklingChip(
                    text = stringResource(R.string.bookshelf_quote_sort_page),
                    selected = content.quoteSort == BookQuoteSort.PAGE,
                    onClick = { actions.onQuoteSortSelected(BookQuoteSort.PAGE) },
                )
                InklingChip(
                    text = stringResource(R.string.bookshelf_quote_sort_latest),
                    selected = content.quoteSort == BookQuoteSort.LATEST,
                    onClick = { actions.onQuoteSortSelected(BookQuoteSort.LATEST) },
                )
            }
        } else {
            EmptySectionText(stringResource(R.string.bookshelf_quote_empty))
            InklingPrimaryButton(
                text = stringResource(R.string.bookshelf_quote_first),
                onClick = addQuote,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.space8),
                size = InklingButtonSize.Medium,
            )
        }
    }
}

@Composable
private fun BookQuote(
    content: BookDetailUiState.Content,
    quote: BookDetailQuote,
    navigation: BookDetailNavigation,
    actions: BookDetailActions,
    isCovered: Boolean,
) {
    val modifier = Modifier.padding(top = InklingTheme.spacing.space12)
    val page = quote.page?.let { pageText(it) }
    if (quote.isJustSaved) {
        val date = if (quote.isSavedToday) {
            stringResource(R.string.bookshelf_today)
        } else {
            dateText(quote.savedOn)
        }
        // 한 문장만 저장했을 때만 바로 이어 할 동작을 보여 준다.
        val showsActions = content.savedQuoteCount == 1
        JustSavedQuoteCard(
            text = quote.text,
            detail = if (page == null) {
                date
            } else {
                stringResource(R.string.bookshelf_page_and_date, page, date)
            },
            onClick = { navigation.onQuoteClick(quote.id) },
            onMoreClick = { navigation.onQuoteMoreClick(quote.id) },
            modifier = modifier,
            onAddThoughtClick = if (showsActions) {
                { navigation.onAddThoughtClick(quote.id) }
            } else {
                null
            },
            onShareClick = if (showsActions) {
                { navigation.onShareClick(quote.id) }
            } else {
                null
            },
            isUnderlinePending = content.isSavedUnderlinePending,
            isCovered = isCovered,
            onUnderlineStarted = actions.onSavedUnderlineStarted,
        )
    } else {
        QuoteRow(
            quote = quote.text,
            modifier = modifier,
            page = page,
            date = dateText(quote.savedOn),
            thought = quote.thought,
            onClick = { navigation.onQuoteClick(quote.id) },
            onMoreClick = { navigation.onQuoteMoreClick(quote.id) },
        )
    }
}

@Composable
private fun ReviewSection(
    book: BookDetailBook,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val typography = InklingTheme.typography
    val review = book.review
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.space12),
    ) {
        InklingSectionHeader(
            title = stringResource(R.string.bookshelf_review_section),
            actionText = if (review != null) {
                stringResource(R.string.bookshelf_review_edit)
            } else {
                null
            },
            onActionClick = onEditClick,
            // 동작 글이 없으면 제목을 줄 높이에 맞춘다. 그대로 두면 아래 내용이 밀린다.
            modifier = if (review != null) {
                Modifier
            } else {
                Modifier.snapToLineHeight(InklingTheme.typography.titleSection)
            },
        )
        if (review != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fieldContainer(shape = InklingTheme.shapes.lg)
                    .padding(FieldContentInset),
                verticalArrangement = Arrangement.spacedBy(spacing.space12),
            ) {
                Text(
                    text = review,
                    color = colors.text.primary,
                    style = typography.bodyMd.breakingAtSpaces(),
                )
                book.reviewedOn?.let { date ->
                    Text(
                        text = stringResource(R.string.bookshelf_reviewed_on, dateText(date)),
                        color = colors.text.secondary,
                        style = typography.captionMd.breakingAtSpaces(),
                    )
                }
            }
        } else {
            EmptySectionText(stringResource(R.string.bookshelf_review_empty))
            InklingSecondaryButton(
                text = stringResource(R.string.bookshelf_review_write),
                onClick = onEditClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.space8),
                size = InklingButtonSize.Medium,
            )
        }
    }
}

@Composable
private fun EmptySectionText(text: String) {
    val style = InklingTheme.typography.bodySm
    Text(
        text = text,
        modifier = Modifier.snapToLineHeight(style),
        color = InklingTheme.colors.text.secondary,
        style = style.breakingAtSpaces(),
    )
}

@Composable
private fun BookDetailToast.toMessage(): InklingToastMessage {
    val undo = stringResource(R.string.bookshelf_undo)
    return when (this) {
        is BookDetailToast.StatusChanged -> InklingToastMessage(
            id = id,
            text = stringResource(
                when (status) {
                    ReadingStatus.WANT -> R.string.bookshelf_status_changed_want
                    ReadingStatus.READING -> R.string.bookshelf_status_changed_reading
                    ReadingStatus.FINISHED -> R.string.bookshelf_status_changed_finished
                    ReadingStatus.STOPPED -> R.string.bookshelf_status_changed_stopped
                },
            ),
            actionLabel = undo,
        )

        is BookDetailToast.QuotesSaved -> InklingToastMessage(
            id = id,
            text = if (count == 1) {
                stringResource(R.string.bookshelf_quote_saved)
            } else {
                stringResource(R.string.bookshelf_quotes_saved, count.toString())
            },
        )
    }
}

@Composable
private fun BookDetailOverlayHost(
    content: BookDetailUiState.Content,
    navigation: BookDetailNavigation,
    actions: BookDetailActions,
) {
    val close = { actions.onOverlayChange(BookDetailOverlay.NONE) }
    when (content.overlay) {
        BookDetailOverlay.NONE -> Unit
        BookDetailOverlay.MORE -> BookMoreSheet(content.book) { chosen ->
            when (chosen) {
                null -> close()
                MoreMenuAction.DELETE ->
                    actions.onOverlayChange(BookDetailOverlay.DELETE_CONFIRM)

                MoreMenuAction.EDIT_REVIEW -> {
                    close()
                    actions.onLeaveToEdit()
                    navigation.onEditReviewClick(content.book.id)
                }

                MoreMenuAction.EDIT_INFO -> {
                    close()
                    actions.onLeaveToEdit()
                    navigation.onEditInfoClick(content.book.id)
                }
            }
        }

        BookDetailOverlay.STATUS -> ReadingStatusSheet(
            selectedStatus = content.book.status,
            onStatusSelected = actions.onStatusSelected,
            onDismissRequest = close,
        )

        BookDetailOverlay.DELETE_CONFIRM -> DeleteBookDialog(
            title = content.book.title,
            quoteCount = content.quotes.size,
            hasReview = content.book.review != null,
            onConfirm = actions.onDeleteConfirmed,
            onDismiss = close,
        )
    }
}

// 저장 완료 상태에서 한 번에 그려도 되는 문장 수.
private const val MAX_FILLED_QUOTES = 8

private val previewContent = BookDetailUiState.Content(
    book = BookDetailBook(
        id = "preview",
        title = "데미안",
        author = "헤르만 헤세",
        publisher = "민음사",
        publishYear = 2000,
        pageCount = 240,
        isbn = null,
        description = null,
        source = BookSource.LIBRARY,
        coverColor = null,
        status = ReadingStatus.FINISHED,
        rating = 9,
        startDate = LocalDate.of(2026, 11, 2),
        endDate = LocalDate.of(2026, 11, 20),
        review = "내 이야기처럼 느껴졌다.",
        reviewedOn = LocalDate.of(2026, 11, 20),
    ),
    quotes = listOf(
        BookDetailQuote(
            id = "quote",
            text = "새는 알에서 나오려고 투쟁한다.",
            page = 98,
            thought = null,
            savedOn = LocalDate.of(2026, 11, 12),
            isJustSaved = false,
            isSavedToday = false,
        ),
    ),
    quoteSort = BookQuoteSort.PAGE,
    savedQuoteCount = 0,
    isInfoExpanded = false,
    overlay = BookDetailOverlay.NONE,
    toast = null,
)

private val previewNavigation = BookDetailNavigation({}, {}, {}, {}, {}, {}, {}, {}, {})

@Composable
private fun BookDetailPreviewContent(content: BookDetailUiState.Content) {
    InklingTheme {
        BookDetailScreen(content, previewNavigation, BookDetailActions())
    }
}

@Preview(widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookDetailPreview() {
    BookDetailPreviewContent(previewContent)
}

@Preview(widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookDetailNoRecordPreview() {
    BookDetailPreviewContent(
        previewContent.copy(
            book = previewContent.book.copy(review = null, rating = null),
            quotes = emptyList(),
        ),
    )
}

@Preview(widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookDetailSavedPreview() {
    BookDetailPreviewContent(
        previewContent.copy(
            quotes = previewContent.quotes.map { it.copy(isJustSaved = true) },
            savedQuoteCount = 1,
        ),
    )
}

@LargeFontPreview
@Composable
private fun BookDetailLongTitlePreview() {
    BookDetailPreviewContent(
        previewContent.copy(book = previewContent.book.copy(title = LongPreviewTitle)),
    )
}

@LargeFontPreview
@Composable
private fun BookDetailLoadingPreview() {
    InklingTheme {
        BookDetailScreen(BookDetailUiState.Loading, previewNavigation, BookDetailActions())
    }
}

// 시트와 다이얼로그는 별도 창이라 대화형 Preview나 에뮬레이터에서 본다.
@LargeFontPreview
@Composable
private fun BookDetailMorePreview() {
    BookDetailPreviewContent(
        previewContent.copy(
            book = previewContent.book.copy(title = LongPreviewTitle),
            overlay = BookDetailOverlay.MORE,
        ),
    )
}

@LargeFontPreview
@Composable
private fun BookDetailStatusSheetPreview() {
    BookDetailPreviewContent(previewContent.copy(overlay = BookDetailOverlay.STATUS))
}

@LargeFontPreview
@Composable
private fun BookDetailDeleteDialogPreview() {
    BookDetailPreviewContent(
        previewContent.copy(
            book = previewContent.book.copy(title = LongPreviewTitle),
            overlay = BookDetailOverlay.DELETE_CONFIRM,
        ),
    )
}

@LargeFontPreview
@Composable
private fun BookDetailToastPreview() {
    BookDetailPreviewContent(
        previewContent.copy(toast = BookDetailToast.StatusChanged(1, ReadingStatus.FINISHED)),
    )
}

@LargeFontPreview
@Composable
private fun BookDetailInfoExpandedPreview() {
    BookDetailPreviewContent(
        previewContent.copy(
            book = previewContent.book.copy(
                title = LongPreviewTitle,
                isbn = "9788937460449",
                description = "한 소년이 자기 자신에게 이르는 길을 그린 소설이에요. ".repeat(4).trim(),
            ),
            isInfoExpanded = true,
        ),
    )
}
