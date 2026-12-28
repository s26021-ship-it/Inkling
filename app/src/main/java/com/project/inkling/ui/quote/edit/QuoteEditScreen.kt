package com.project.inkling.ui.quote.edit

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import com.project.inkling.ui.component.BookBand
import com.project.inkling.ui.component.InklingBottomActionBar
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingDialog
import com.project.inkling.ui.component.InklingFieldLabel
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingTopBar
import com.project.inkling.ui.component.QuoteWithBookCard
import com.project.inkling.ui.component.ThoughtMemo
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.format.toInklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

@Composable
fun QuoteEditScreen(
    uiState: QuoteEditUiState,
    onBack: () -> Unit,
    onEditQuoteRequest: () -> Unit,
    onChooseBook: (currentBookId: String) -> Unit,
    onSave: () -> Unit,
    onKeepEditing: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content = uiState.content as? QuoteEditContent.Content
    val focusManager = LocalFocusManager.current
    Scaffold(
        modifier = modifier,
        containerColor = InklingTheme.colors.bg.page,
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
        topBar = {
            InklingTopBar(
                title = stringResource(R.string.quote_edit_action),
                navigationIcon = {
                    InklingIconButton(
                        icon = InklingIcons.Back,
                        contentDescription = stringResource(R.string.quote_back),
                        onClick = onBack,
                    )
                },
            )
        },
        bottomBar = {
            if (content != null) {
                InklingBottomActionBar(
                    InklingButtonAction(
                        text = stringResource(R.string.quote_edit_save),
                        onClick = onSave,
                        enabled = content.canSave,
                    ),
                )
            }
        },
    ) { innerPadding ->
        if (content != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
                    .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } }
                    .verticalScroll(rememberScrollState())
                    .inklingContentWidth()
                    .padding(
                        start = InklingTheme.spacing.space20,
                        top = InklingTheme.spacing.space8,
                        end = InklingTheme.spacing.space20,
                        bottom = InklingTheme.spacing.space24,
                    ),
                verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space24),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8)) {
                    InklingFieldLabel(stringResource(R.string.quote_edit_quote_label))
                    QuoteWithBookCard(
                        quoteState = content.textState,
                        isEditing = content.isEditingQuote,
                        onEditRequest = onEditQuoteRequest,
                        placeholder = stringResource(R.string.quote_edit_placeholder),
                    ) {
                        BookBand(
                            title = content.bookTitle,
                            author = content.author,
                            coverColor = content.coverColor.toInklingCoverColor(),
                            coverImage = content.coverImage,
                            pageState = content.pageState,
                            onBookClick = {
                                focusManager.clearFocus()
                                onChooseBook(content.bookId)
                            },
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8)) {
                    InklingFieldLabel(
                        text = stringResource(R.string.quote_detail_thought_title),
                        isOptional = true,
                    )
                    ThoughtMemo(state = content.thoughtState)
                }
            }
        }
    }
    if (uiState.isLeaveDialogShown) {
        InklingDialog(
            title = stringResource(R.string.quote_edit_leave_title),
            description = stringResource(R.string.quote_edit_leave_description),
            confirmAction = InklingButtonAction(
                text = stringResource(R.string.quote_edit_keep),
                onClick = onKeepEditing,
            ),
            dismissAction = InklingButtonAction(
                text = stringResource(R.string.quote_edit_leave),
                onClick = onLeave,
            ),
            onDismissRequest = onKeepEditing,
        )
    }
}
