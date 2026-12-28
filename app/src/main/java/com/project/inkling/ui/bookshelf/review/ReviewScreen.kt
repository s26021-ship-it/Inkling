package com.project.inkling.ui.bookshelf.review

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.inkling.R
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.bookshelf.detail.BookSummaryCard
import com.project.inkling.ui.component.InklingBottomActionBar
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingChip
import com.project.inkling.ui.component.InklingChipGroup
import com.project.inkling.ui.component.InklingDateRangeField
import com.project.inkling.ui.component.InklingFieldLabel
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingTextArea
import com.project.inkling.ui.component.InklingTextAreaStyle
import com.project.inkling.ui.component.InklingTopBar
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.LongPreviewTitle
import com.project.inkling.ui.component.RatingInput
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.component.ratingText
import com.project.inkling.ui.format.fullDateText
import com.project.inkling.ui.format.labelRes
import com.project.inkling.ui.format.toInklingCoverColor
import com.project.inkling.ui.quote.save.DraftRestoreDialog
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import java.time.LocalDate

/** @param onClose 저장했거나 그만둘 때. 책 상세로 돌아간다. */
@Composable
fun ReviewRoute(
    bookId: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReviewViewModel = koinViewModel { parametersOf(bookId) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnClose by rememberUpdatedState(onClose)
    val shouldClose = uiState.let { it is ReviewUiState.Closed && !it.isHandled }
    LaunchedEffect(shouldClose) {
        if (shouldClose) {
            viewModel.onClosed()
            currentOnClose()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.saveDraftNow() }
    ReviewScreen(
        uiState = uiState,
        onCloseRequest = viewModel::onCloseRequest,
        onStatusSelected = viewModel::onStatusSelected,
        onStarsChange = viewModel::onStarsChange,
        onDateClick = viewModel::onDateClick,
        onDateSelected = viewModel::onDateSelected,
        onDialogDismissed = viewModel::onDialogDismissed,
        onExitConfirmed = viewModel::onExitConfirmed,
        onSaveClick = viewModel::onSaveClick,
        modifier = modifier,
    )
    if ((uiState as? ReviewUiState.Content)?.dialog == ReviewDialog.DraftRestore) {
        DraftRestoreDialog(
            onContinue = viewModel::continueDraft,
            onStartNew = viewModel::startNewDraft,
        )
    }
}

@Composable
fun ReviewScreen(
    uiState: ReviewUiState,
    onCloseRequest: () -> Unit,
    onStatusSelected: (ReadingStatus) -> Unit,
    onStarsChange: (Int) -> Unit,
    onDateClick: (DateTarget) -> Unit,
    onDateSelected: (DateTarget, LocalDate?) -> Unit,
    onDialogDismissed: () -> Unit,
    onExitConfirmed: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content = uiState as? ReviewUiState.Content
    // 바꾼 것이 없으면 뒤로 가기를 그대로 둔다.
    BackHandler(
        enabled = content != null && (content.hasChanges || content.isSaving),
        onBack = onCloseRequest,
    )
    Scaffold(
        modifier = modifier,
        containerColor = InklingTheme.colors.bg.page,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            InklingTopBar(
                title = stringResource(R.string.bookshelf_review_title),
                navigationIcon = {
                    InklingIconButton(
                        icon = InklingIcons.Close,
                        contentDescription = stringResource(R.string.close),
                        onClick = onCloseRequest,
                    )
                },
            )
        },
        bottomBar = {
            if (content != null) {
                InklingBottomActionBar(
                    primaryAction = InklingButtonAction(
                        text = stringResource(R.string.bookshelf_review_save),
                        onClick = onSaveClick,
                        enabled = !content.isSaving,
                    ),
                )
            }
        },
    ) { innerPadding ->
        if (content != null) {
            val spacing = InklingTheme.spacing
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    // 낮은 창에서는 하단 바가 키보드 아래에 남으므로 본문만 키보드 위로 줄인다.
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .inklingContentWidth()
                    .padding(
                        start = spacing.space20,
                        top = spacing.space8,
                        end = spacing.space20,
                        bottom = spacing.space24,
                    ),
                verticalArrangement = Arrangement.spacedBy(spacing.space24),
            ) {
                ReviewBookCard(content.book)
                StatusSection(content.status, onStatusSelected)
                RatingSection(content.stars, onStarsChange)
                PeriodSection(content, onDateClick)
                ReviewTextSection(content.review)
            }
        }
    }
    if (content != null) {
        when (val dialog = content.dialog) {
            // 이어서 쓸지 묻는 창은 ReviewRoute가 띄운다.
            null, ReviewDialog.DraftRestore -> Unit
            ReviewDialog.ExitConfirm -> ExitConfirmDialog(
                onExit = onExitConfirmed,
                onKeepWriting = onDialogDismissed,
            )

            is ReviewDialog.DatePicker -> DatePickerSheet(
                target = dialog.target,
                startDate = content.startDate,
                endDate = content.endDate,
                today = dialog.today,
                onDateSelected = { onDateSelected(dialog.target, it) },
                onDismissRequest = onDialogDismissed,
            )
        }
    }
}

@Composable
private fun ReviewBookCard(book: ReviewBook) {
    val author = book.author.ifBlank { stringResource(R.string.unknown_author) }
    BookSummaryCard(
        coverTitle = book.title,
        coverAuthor = book.author,
        coverColor = book.coverColor.toInklingCoverColor(),
        coverImage = book.coverImage,
        title = book.title,
        description = listOfNotNull(author, book.publisher?.takeIf(String::isNotBlank))
            .joinToString(),
    )
}

@Composable
private fun StatusSection(status: ReadingStatus, onStatusSelected: (ReadingStatus) -> Unit) {
    // 칩 위아래의 누르는 여백 4dp를 더해 보이는 간격이 8dp다.
    Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4)) {
        InklingFieldLabel(stringResource(R.string.reading_status))
        InklingChipGroup {
            ReadingStatus.entries.forEach { option ->
                InklingChip(
                    text = stringResource(option.labelRes),
                    selected = option == status,
                    onClick = { onStatusSelected(option) },
                )
            }
        }
    }
}

@Composable
private fun RatingSection(stars: Int, onStarsChange: (Int) -> Unit) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val typography = InklingTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(spacing.space8)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InklingFieldLabel(
                text = stringResource(R.string.rating_label),
                modifier = Modifier.weight(1f),
            )
            if (stars > 0) {
                Text(
                    text = ratingText(stars),
                    color = colors.text.primary,
                    style = typography.numberMd,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface.tint, InklingTheme.shapes.md)
                .padding(spacing.space16),
            verticalArrangement = Arrangement.spacedBy(spacing.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RatingInput(rating = stars, onRatingChange = onStarsChange)
            Text(
                text = stringResource(R.string.bookshelf_rating_guide),
                color = colors.text.secondary,
                style = typography.captionMd.breakingAtSpaces(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PeriodSection(content: ReviewUiState.Content, onDateClick: (DateTarget) -> Unit) {
    val none = stringResource(R.string.bookshelf_date_none)
    val focusManager = LocalFocusManager.current
    // 키보드가 열린 채 시트가 뜨지 않게 입력을 먼저 끝낸다.
    val openPicker = { target: DateTarget ->
        focusManager.clearFocus()
        onDateClick(target)
    }
    Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8)) {
        InklingFieldLabel(stringResource(R.string.reading_period))
        InklingDateRangeField(
            startDate = content.startDate?.let(::fullDateText) ?: none,
            endDate = content.endDate?.let(::fullDateText) ?: none,
            onStartDateClick = { openPicker(DateTarget.START) },
            onEndDateClick = { openPicker(DateTarget.END) },
        )
        content.error?.let { error ->
            Text(
                text = stringResource(
                    when (error) {
                        ReviewError.INVALID_PERIOD -> R.string.bookshelf_period_error
                        ReviewError.SAVE_FAILED -> R.string.bookshelf_save_error
                    },
                ),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = InklingTheme.colors.text.primary,
                style = InklingTheme.typography.captionMd.breakingAtSpaces(),
            )
        }
    }
}

@Composable
private fun ReviewTextSection(review: TextFieldState) {
    Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8)) {
        InklingFieldLabel(stringResource(R.string.bookshelf_review_section))
        InklingTextArea(
            state = review,
            placeholder = stringResource(R.string.bookshelf_review_placeholder),
            style = InklingTextAreaStyle.Review,
            inputTransformation = InputTransformation.maxLength(REVIEW_MAX_LENGTH),
        )
        Text(
            text = stringResource(
                R.string.bookshelf_review_count,
                review.text.length.toString(),
                REVIEW_MAX_LENGTH.toString(),
            ),
            modifier = Modifier.fillMaxWidth(),
            color = InklingTheme.colors.text.secondary,
            style = InklingTheme.typography.captionMd,
            textAlign = TextAlign.End,
        )
    }
}

private const val REVIEW_MAX_LENGTH = 2000

private val previewContent = ReviewUiState.Content(
    book = ReviewBook("데미안", "헤르만 헤세", "민음사", null),
    review = TextFieldState("내 이야기처럼 느껴졌다"),
    status = ReadingStatus.FINISHED,
    stars = 9,
    startDate = LocalDate.of(2026, 11, 2),
    endDate = LocalDate.of(2026, 11, 20),
    hasChanges = false,
    isSaving = false,
    dialog = null,
    error = null,
)

@Preview(widthDp = 390, heightDp = 938)
@LargeFontPreview
@Composable
private fun ReviewPreview() {
    InklingTheme {
        ReviewScreen(previewContent, {}, {}, {}, {}, { _, _ -> }, {}, {}, {})
    }
}

@Preview(widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun ReviewEmptyPreview() {
    InklingTheme {
        ReviewScreen(
            previewContent.copy(
                review = TextFieldState(),
                status = ReadingStatus.WANT,
                stars = 0,
                startDate = null,
                endDate = null,
            ),
            {}, {}, {}, {}, { _, _ -> }, {}, {}, {},
        )
    }
}

@Composable
private fun ReviewPreviewContent(uiState: ReviewUiState) {
    InklingTheme {
        ReviewScreen(uiState, {}, {}, {}, {}, { _, _ -> }, {}, {}, {})
    }
}

@LargeFontPreview
@Composable
private fun ReviewLongTitlePreview() =
    ReviewPreviewContent(
        previewContent.copy(book = previewContent.book.copy(title = LongPreviewTitle)),
    )

@LargeFontPreview
@Composable
private fun ReviewLoadingPreview() =
    ReviewPreviewContent(ReviewUiState.Loading)

@LargeFontPreview
@Composable
private fun ReviewErrorPreview() =
    ReviewPreviewContent(previewContent.copy(error = ReviewError.INVALID_PERIOD))

@LargeFontPreview
@Composable
private fun ReviewSaveFailedPreview() =
    ReviewPreviewContent(previewContent.copy(error = ReviewError.SAVE_FAILED))

@LargeFontPreview
@Composable
private fun ReviewExitPreview() =
    ReviewPreviewContent(previewContent.copy(dialog = ReviewDialog.ExitConfirm))

@LargeFontPreview
@Composable
private fun ReviewDatePickerPreview() =
    ReviewPreviewContent(
        previewContent.copy(
            dialog = ReviewDialog.DatePicker(DateTarget.END, LocalDate.of(2026, 11, 24)),
        ),
    )

@LargeFontPreview
@Composable
private fun ReviewSavingPreview() =
    ReviewPreviewContent(previewContent.copy(isSaving = true))
