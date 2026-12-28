package com.project.inkling.ui.bookshelf.detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.inkling.R
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.CoverColor
import com.project.inkling.ui.bookshelf.review.ExitConfirmDialog
import com.project.inkling.ui.component.ColorPalette
import com.project.inkling.ui.component.ColorPickerSheet
import com.project.inkling.ui.component.InklingBottomActionBar
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingFieldLabel
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingTextField
import com.project.inkling.ui.component.InklingTopBar
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.LongPreviewTitle
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.component.isLargeFontScale
import com.project.inkling.ui.format.toCoverColor
import com.project.inkling.ui.format.toInklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onClose 저장했거나 그만둘 때. 책 상세로 돌아간다. */
@Composable
fun EditBookRoute(
    bookId: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditBookViewModel = koinViewModel { parametersOf(bookId) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnClose by rememberUpdatedState(onClose)
    val shouldClose = uiState.let { it is EditBookUiState.Closed && !it.isHandled }
    LaunchedEffect(shouldClose) {
        if (shouldClose) {
            viewModel.onClosed()
            currentOnClose()
        }
    }
    EditBookScreen(
        uiState = uiState,
        onCloseRequest = viewModel::onCloseRequest,
        onColorSelected = viewModel::onColorSelected,
        onCustomColorClick = viewModel::onCustomColorClick,
        onDialogDismissed = viewModel::onDialogDismissed,
        onExitConfirmed = viewModel::onExitConfirmed,
        onSaveClick = viewModel::onSaveClick,
        modifier = modifier,
    )
}

@Composable
fun EditBookScreen(
    uiState: EditBookUiState,
    onCloseRequest: () -> Unit,
    onColorSelected: (CoverColor) -> Unit,
    onCustomColorClick: () -> Unit,
    onDialogDismissed: () -> Unit,
    onExitConfirmed: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content = uiState as? EditBookUiState.Content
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
                title = stringResource(R.string.bookshelf_edit_title),
                navigationIcon = {
                    InklingIconButton(
                        icon = InklingIcons.Back,
                        contentDescription = stringResource(R.string.bookshelf_back),
                        onClick = onCloseRequest,
                    )
                },
            )
        },
        bottomBar = {
            if (content != null) {
                InklingBottomActionBar(
                    primaryAction = InklingButtonAction(
                        text = stringResource(R.string.bookshelf_edit_save),
                        onClick = onSaveClick,
                        enabled = content.canSave && !content.isSaving,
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
                CoverCard(content)
                if (content.source == BookSource.MANUAL) {
                    CoverColorSection(content.coverColor, onColorSelected, onCustomColorClick)
                }
                BookFields(content.fields)
            }
        }
    }
    when (content?.dialog) {
        null -> Unit
        EditBookDialog.EXIT_CONFIRM -> ExitConfirmDialog(
            onExit = onExitConfirmed,
            onKeepWriting = onDialogDismissed,
        )

        EditBookDialog.COLOR_PICKER -> ColorPickerSheet(
            initialColor = content.coverColor.toInklingCoverColor()?.background
                ?: InklingTheme.colors.cover.navy.background,
            guide = stringResource(R.string.bookshelf_cover_color_picker_guide),
            onColorConfirmed = { onColorSelected(it.toCoverColor()) },
            onDismissRequest = onDialogDismissed,
        )
    }
}

@Composable
private fun CoverCard(content: EditBookUiState.Content) {
    val title = content.fields.title.text.toString()
    val author = content.fields.author.text.toString()
    BookSummaryCard(
        coverTitle = title,
        coverAuthor = author,
        coverColor = content.coverColor.toInklingCoverColor(),
        coverImage = content.coverImage,
        title = stringResource(R.string.bookshelf_cover),
        description = stringResource(
            when {
                content.source == BookSource.MANUAL || content.coverColor != null ->
                    R.string.bookshelf_cover_color_guide

                content.hasLibraryCover -> R.string.bookshelf_cover_from_search
                else -> R.string.bookshelf_cover_not_in_library
            },
        ),
    )
}

@Composable
private fun CoverColorSection(
    coverColor: CoverColor?,
    onColorSelected: (CoverColor) -> Unit,
    onCustomColorClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8)) {
        InklingFieldLabel(stringResource(R.string.bookshelf_cover_color))
        ColorPalette(
            selectedColor = coverColor.toInklingCoverColor()?.background,
            onColorSelected = { onColorSelected(it.toCoverColor()) },
            onCustomClick = onCustomColorClick,
        )
    }
}

@Composable
private fun BookFields(fields: EditBookFields) {
    val spacing = InklingTheme.spacing
    val textOptions = KeyboardOptions(imeAction = ImeAction.Next)
    Column(verticalArrangement = Arrangement.spacedBy(spacing.space24)) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.space16)) {
            InklingTextField(
                state = fields.title,
                label = stringResource(R.string.bookshelf_field_title),
                placeholder = stringResource(R.string.bookshelf_field_title_hint),
                keyboardOptions = textOptions,
            )
            InklingTextField(
                state = fields.author,
                label = stringResource(R.string.bookshelf_field_author),
                placeholder = stringResource(R.string.bookshelf_field_author_hint),
                keyboardOptions = textOptions,
            )
        }
        OptionalFields(fields)
    }
}

/** 출판사, 발행 연도, 총 쪽수. 글꼴이 크면 세로로 쌓는다. */
@Composable
private fun OptionalFields(fields: EditBookFields) {
    val spacing = InklingTheme.spacing
    val publisher: @Composable (Modifier) -> Unit = { modifier ->
        InklingTextField(
            state = fields.publisher,
            label = stringResource(R.string.bookshelf_field_publisher),
            placeholder = stringResource(R.string.bookshelf_field_empty_hint),
            modifier = modifier,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
    }
    val year: @Composable (Modifier) -> Unit = { modifier ->
        NumberField(
            state = fields.publishYear,
            label = stringResource(R.string.bookshelf_field_publish_year),
            maxLength = YEAR_MAX_LENGTH,
            imeAction = ImeAction.Next,
            modifier = modifier,
        )
    }
    val pages: @Composable (Modifier) -> Unit = { modifier ->
        NumberField(
            state = fields.pageCount,
            label = stringResource(R.string.bookshelf_field_page_count),
            maxLength = PAGE_MAX_LENGTH,
            imeAction = ImeAction.Done,
            modifier = modifier,
        )
    }
    if (isLargeFontScale()) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.space16)) {
            publisher(Modifier)
            year(Modifier)
            pages(Modifier)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.space12)) {
            publisher(Modifier.weight(1f))
            year(Modifier.weight(1f))
            pages(Modifier.weight(1f))
        }
    }
}

@Composable
private fun NumberField(
    state: TextFieldState,
    label: String,
    maxLength: Int,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
) {
    InklingTextField(
        state = state,
        label = label,
        placeholder = stringResource(R.string.bookshelf_field_empty_hint),
        modifier = modifier,
        inputTransformation = DigitsOnly.then(InputTransformation.maxLength(maxLength)),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = imeAction,
        ),
    )
}

private val DigitsOnly = InputTransformation {
    if (!asCharSequence().all { it in '0'..'9' }) revertAllChanges()
}

private const val YEAR_MAX_LENGTH = 4
private const val PAGE_MAX_LENGTH = 5

private fun previewState(title: String = "달빛 서재", dialog: EditBookDialog? = null) =
    EditBookUiState.Content(
        source = BookSource.MANUAL,
        fields = EditBookFields(
            TextFieldState(title),
            TextFieldState("홍길동"),
            TextFieldState(),
            TextFieldState(),
            TextFieldState(),
        ),
        coverColor = CoverColor.DEFAULT_MANUAL,
        canSave = true,
        hasChanges = false,
        isSaving = false,
        dialog = dialog,
    )

@Composable
private fun EditBookPreviewContent(uiState: EditBookUiState) {
    InklingTheme {
        EditBookScreen(uiState, {}, {}, {}, {}, {}, {})
    }
}

@Preview(widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun EditBookPreview() = EditBookPreviewContent(previewState())

@LargeFontPreview
@Composable
private fun EditBookLongTitlePreview() =
    EditBookPreviewContent(previewState(LongPreviewTitle))

@LargeFontPreview
@Composable
private fun EditBookLoadingPreview() =
    EditBookPreviewContent(EditBookUiState.Loading)

@LargeFontPreview
@Composable
private fun EditBookExitPreview() =
    EditBookPreviewContent(previewState(dialog = EditBookDialog.EXIT_CONFIRM))

@LargeFontPreview
@Composable
private fun EditBookColorPreview() =
    EditBookPreviewContent(previewState(dialog = EditBookDialog.COLOR_PICKER))

@LargeFontPreview
@Composable
private fun EditBookSavingPreview() =
    EditBookPreviewContent(previewState(LongPreviewTitle).copy(isSaving = true))
