package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import com.project.inkling.domain.CoverColor
import com.project.inkling.ui.component.ColorPalette
import com.project.inkling.ui.component.ColorPickerSheet
import com.project.inkling.ui.component.InklingBottomActionBar
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingDialog
import com.project.inkling.ui.component.InklingFieldLabel
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingSearchField
import com.project.inkling.ui.component.InklingTopBar
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.format.toCoverColor
import com.project.inkling.ui.format.toInklingCoverColor
import com.project.inkling.ui.quote.save.DraftRestoreDialog
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

@Composable
fun BookRegisterScreen(
    uiState: BookRegisterUiState,
    onEvent: (BookRegisterEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = InklingTheme.colors.bg.page,
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
        topBar = {
            InklingTopBar(
                title = stringResource(R.string.book_add_register_title),
                navigationIcon = {
                    InklingIconButton(
                        icon = InklingIcons.Back,
                        contentDescription = stringResource(R.string.book_add_back),
                        onClick = { onEvent(BookRegisterEvent.Back) },
                    )
                },
            )
        },
        // 검색 결과를 보는 동안에는 가려진 이전 선택이 담기지 않게 버튼을 숨긴다.
        bottomBar = {
            if (uiState.search == BookSearchState.Idle) BookRegisterBottomBar(uiState, onEvent)
        },
    ) { innerPadding ->
        BookRegisterForm(
            uiState = uiState,
            onEvent = onEvent,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
        )
    }
    BookRegisterOverlays(uiState, onEvent)
}

@Composable
private fun BookRegisterForm(
    uiState: BookRegisterUiState,
    onEvent: (BookRegisterEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    val focusManager = LocalFocusManager.current
    // 검색창은 목록이 바뀌어도 같은 자리에 있어야 입력 포커스와 키보드가 유지된다.
    Column(
        modifier = modifier
            .fillMaxSize()
            .inklingContentWidth()
            .padding(start = spacing.space20, top = spacing.space8, end = spacing.space20),
    ) {
        InklingSearchField(
            state = uiState.searchQuery,
            placeholder = stringResource(R.string.book_add_register_search_placeholder),
            onKeyboardAction = { onEvent(BookRegisterEvent.Search) },
        )

        // 검색어가 있으면 같은 자리에 결과 목록을 보이고, 결과를 고르면 입력 폼으로 돌아간다.
        if (uiState.search == BookSearchState.Idle) {
            Spacer(Modifier.height(spacing.space24))
            BookRegisterFields(uiState, onEvent, Modifier.weight(1f))
        } else {
            BookSearchResults(
                search = uiState.search,
                onSelect = { foundBookId ->
                    // 고른 책의 폼이 키보드에 가리지 않게 검색창 입력을 끝낸다.
                    focusManager.clearFocus()
                    onEvent(BookRegisterEvent.ResultSelect(foundBookId))
                },
                onResultShow = { foundBookId ->
                    onEvent(BookRegisterEvent.ResultShow(foundBookId))
                },
                onRetry = { onEvent(BookRegisterEvent.RetrySearch) },
                onResultsEndReach = { onEvent(BookRegisterEvent.ResultsEndReach) },
            )
        }
    }
}

@Composable
private fun BookRegisterFields(
    uiState: BookRegisterUiState,
    onEvent: (BookRegisterEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = spacing.space24),
        verticalArrangement = Arrangement.spacedBy(spacing.space24),
    ) {
        BookAddCoverPreview(
            title = uiState.fields.title.text.toString(),
            author = uiState.fields.author.text.toString(),
            coverColor = uiState.coverColor,
            coverImage = uiState.coverImage,
        )

        if (uiState.isCoverFetched) {
            FetchedCoverNotice(
                hasImage = uiState.coverImage != null,
                isSearching = uiState.isCoverSearching,
                onUseColorClick = { onEvent(BookRegisterEvent.UseColorCover) },
            )
        }

        RequiredFields(uiState)

        if (!uiState.isCoverFetched) {
            CoverColorSection(coverColor = uiState.coverColor, onEvent = onEvent)
        }

        OptionalFields(uiState.fields)
    }
}

@Composable
private fun CoverColorSection(coverColor: CoverColor?, onEvent: (BookRegisterEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8)) {
        InklingFieldLabel(text = stringResource(R.string.book_add_cover_color))

        ColorPalette(
            selectedColor = coverColor.toInklingCoverColor()?.background,
            onColorSelected = { color ->
                onEvent(BookRegisterEvent.ColorPick(color.toCoverColor()))
            },
            onCustomClick = { onEvent(BookRegisterEvent.OpenColorSheet) },
        )
    }
}

@Composable
private fun BookRegisterBottomBar(
    uiState: BookRegisterUiState,
    onEvent: (BookRegisterEvent) -> Unit,
) {
    val sameBook = uiState.sameBook
    val isAddEnabled = uiState.canSave && !uiState.isSaving
    if (sameBook == null) {
        InklingBottomActionBar(
            primaryAction = InklingButtonAction(
                text = stringResource(R.string.book_add_submit),
                onClick = { onEvent(BookRegisterEvent.Add) },
                enabled = isAddEnabled,
            ),
        )
    } else {
        InklingBottomActionBar(
            primaryAction = InklingButtonAction(
                text = stringResource(R.string.book_add_view_existing),
                onClick = { onEvent(BookRegisterEvent.OpenSameBook(sameBook.bookId)) },
            ),
            secondaryAction = InklingButtonAction(
                text = stringResource(R.string.book_add_submit_new),
                onClick = { onEvent(BookRegisterEvent.Add) },
                enabled = isAddEnabled,
            ),
        )
    }
}

@Composable
private fun BookRegisterOverlays(
    uiState: BookRegisterUiState,
    onEvent: (BookRegisterEvent) -> Unit,
) {
    when (uiState.sheet) {
        BookRegisterSheet.Search -> BookSearchSheet(
            query = uiState.searchQuery,
            search = uiState.search,
            onSearch = { onEvent(BookRegisterEvent.Search) },
            onSelect = { foundBookId -> onEvent(BookRegisterEvent.ResultSelect(foundBookId)) },
            onResultShow = { foundBookId -> onEvent(BookRegisterEvent.ResultShow(foundBookId)) },
            onRetry = { onEvent(BookRegisterEvent.RetrySearch) },
            onResultsEndReach = { onEvent(BookRegisterEvent.ResultsEndReach) },
            onDismissRequest = { onEvent(BookRegisterEvent.DismissSheet) },
        )

        BookRegisterSheet.Color -> {
            val initialColor = uiState.coverColor ?: CoverColor.DEFAULT_MANUAL
            ColorPickerSheet(
                initialColor = checkNotNull(initialColor.toInklingCoverColor()).background,
                guide = stringResource(R.string.book_add_color_guide),
                onColorConfirmed = { color ->
                    onEvent(BookRegisterEvent.ColorPick(color.toCoverColor()))
                },
                onDismissRequest = { onEvent(BookRegisterEvent.DismissSheet) },
            )
        }

        null -> Unit
    }
    if (uiState.isLeaveDialogShown) {
        InklingDialog(
            title = stringResource(R.string.book_add_leave_title),
            description = stringResource(R.string.book_add_leave_description),
            confirmAction = InklingButtonAction(
                text = stringResource(R.string.book_add_keep_writing),
                onClick = { onEvent(BookRegisterEvent.KeepWriting) },
            ),
            dismissAction = InklingButtonAction(
                text = stringResource(R.string.book_add_leave),
                onClick = { onEvent(BookRegisterEvent.Leave) },
            ),
            onDismissRequest = { onEvent(BookRegisterEvent.KeepWriting) },
        )
    }
    if (uiState.isDraftDialogShown) {
        DraftRestoreDialog(
            onContinue = { onEvent(BookRegisterEvent.ContinueDraft) },
            onStartNew = { onEvent(BookRegisterEvent.StartNewDraft) },
        )
    }
}
