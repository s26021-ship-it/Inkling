package com.project.inkling.ui.quote.save

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.project.inkling.R
import com.project.inkling.ui.component.BookBand
import com.project.inkling.ui.component.InklingBottomActionBar
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingDialog
import com.project.inkling.ui.component.InklingFieldLabel
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingToastHost
import com.project.inkling.ui.component.InklingToastMessage
import com.project.inkling.ui.component.InklingTopBar
import com.project.inkling.ui.component.QuoteWithBookCard
import com.project.inkling.ui.component.ThoughtMemo
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.component.isShortWindow
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 인식한 문장을 저장하는 화면. 문장이 하나면 큰 카드, 여럿이면 책 띠 아래에 문장 목록을 보인다. */
@Composable
fun QuoteSaveScreen(
    uiState: QuoteSaveUiState,
    onEvent: (QuoteSaveEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSingle = uiState.quotes.size == 1
    QuoteSaveScaffold(
        uiState = uiState,
        onEvent = onEvent,
        navigationIcon = InklingIcons.Back,
        navigationDescription = stringResource(R.string.quote_save_back),
        saveText = if (isSingle) {
            stringResource(R.string.quote_save_action)
        } else {
            stringResource(R.string.quote_save_action_count, uiState.quotes.size.toString())
        },
        contentSpacing = InklingTheme.spacing.space24,
        modifier = modifier,
    ) {
        if (isSingle) {
            SingleQuote(uiState = uiState, onEvent = onEvent)
        } else {
            MultipleQuotes(uiState = uiState, onEvent = onEvent)
        }
    }
}

@Composable
private fun SingleQuote(uiState: QuoteSaveUiState, onEvent: (QuoteSaveEvent) -> Unit) {
    val quote = uiState.quotes.single()
    val focusRequester = remember(quote.id) { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val spacing = InklingTheme.spacing

    Column(verticalArrangement = Arrangement.spacedBy(spacing.space8)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InklingFieldLabel(
                text = stringResource(R.string.quote_save_recognized_quote),
                modifier = Modifier.weight(1f),
            )
            EditQuoteAction(
                onClick = {
                    // 처음 고치기는 카드가 커서를 두고, 이미 고치기면 여기서 다시 둔다.
                    if (quote.isEditing) {
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    }
                    onEvent(QuoteSaveEvent.EditClick(quote.id))
                },
            )
        }
        GuideText(stringResource(R.string.quote_save_recognized_guide))
        key(quote.id) {
            QuoteCard(
                uiState = uiState,
                quote = quote,
                onEvent = onEvent,
                modifier = Modifier.focusRequester(focusRequester),
            )
        }
    }
    key(quote.id) { ThoughtSection(quote) }
}

@Composable
private fun MultipleQuotes(uiState: QuoteSaveUiState, onEvent: (QuoteSaveEvent) -> Unit) {
    val focusManager = LocalFocusManager.current
    val spacing = InklingTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.space8)) {
        BookBand(
            title = uiState.selectedBook?.title,
            author = uiState.selectedBook?.author.orEmpty(),
            coverColor = uiState.selectedBook?.coverColor,
            coverImage = uiState.selectedBook?.coverImage,
            pageState = uiState.pageState,
            onBookClick = { onEvent(QuoteSaveEvent.BookClick) },
            shape = InklingTheme.shapes.lg,
        )
        GuideText(stringResource(R.string.quote_save_apply_all))
    }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.space12)) {
        InklingFieldLabel(
            text = stringResource(R.string.quote_save_picked_quotes),
            count = uiState.quotes.size,
        )
        GuideText(stringResource(R.string.quote_save_picked_guide))
        uiState.quotes.forEachIndexed { index, quote ->
            key(quote.id) {
                SaveQuoteCard(
                    number = index + 1,
                    quote = quote,
                    onEditClick = { onEvent(QuoteSaveEvent.EditClick(quote.id)) },
                    onRemoveClick = {
                        // 화면 밖 입력 칸에 포커스가 남으면 카드가 빠질 때 창이 통째로 밀린다.
                        focusManager.clearFocus()
                        onEvent(QuoteSaveEvent.RemoveClick(quote.id))
                    },
                    onAddThoughtClick = { onEvent(QuoteSaveEvent.AddThoughtClick(quote.id)) },
                )
            }
        }
    }
}

/** 문장 하나와 담을 책을 함께 보이는 카드. 인식 결과 확인과 직접 입력이 함께 쓴다. */
@Composable
internal fun QuoteCard(
    uiState: QuoteSaveUiState,
    quote: QuoteDraftUiState,
    onEvent: (QuoteSaveEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    QuoteWithBookCard(
        quoteState = quote.textState,
        isEditing = quote.isEditing,
        onEditRequest = { onEvent(QuoteSaveEvent.EditClick(quote.id)) },
        placeholder = stringResource(R.string.quote_save_quote_placeholder),
        modifier = modifier,
    ) {
        BookBand(
            title = uiState.selectedBook?.title,
            author = uiState.selectedBook?.author.orEmpty(),
            coverColor = uiState.selectedBook?.coverColor,
            coverImage = uiState.selectedBook?.coverImage,
            pageState = uiState.pageState,
            onBookClick = { onEvent(QuoteSaveEvent.BookClick) },
        )
    }
}

@Composable
internal fun ThoughtSection(quote: QuoteDraftUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8)) {
        InklingFieldLabel(
            text = stringResource(R.string.quote_save_thought),
            isOptional = true,
        )
        ThoughtMemo(state = quote.thoughtState)
    }
}

@Composable
private fun GuideText(text: String) {
    Text(
        text = text,
        color = InklingTheme.colors.text.secondary,
        style = InklingTheme.typography.captionMd.breakingAtSpaces(),
    )
}

/** 상단바, 스크롤 본문, 하단 저장 바, 토스트, 나가기 확인 창. 문장 저장과 직접 입력이 함께 쓴다. */
@Composable
internal fun QuoteSaveScaffold(
    uiState: QuoteSaveUiState,
    onEvent: (QuoteSaveEvent) -> Unit,
    navigationIcon: Int,
    navigationDescription: String,
    saveText: String,
    contentSpacing: Dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = InklingTheme.spacing
    // 휴대폰 가로에서 키보드가 올라오면 상단바가 있을 자리가 없어 창이 통째로 밀린다.
    val hidesTopBar = isShortWindow() && isKeyboardVisible()
    Scaffold(
        modifier = modifier,
        containerColor = InklingTheme.colors.bg.page,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            if (hidesTopBar) {
                Spacer(Modifier.windowInsetsTopHeight(WindowInsets.safeDrawing))
            } else {
                InklingTopBar(
                    title = stringResource(R.string.quote_save_title),
                    navigationIcon = {
                        InklingIconButton(
                            icon = navigationIcon,
                            contentDescription = navigationDescription,
                            onClick = { onEvent(QuoteSaveEvent.CloseClick) },
                        )
                    },
                )
            }
        },
        bottomBar = {
            InklingBottomActionBar(
                primaryAction = InklingButtonAction(
                    text = saveText,
                    onClick = { onEvent(QuoteSaveEvent.SaveClick) },
                    enabled = uiState.isSaveEnabled,
                ),
            )
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .inklingContentWidth()
                    .padding(
                        start = spacing.space20,
                        top = spacing.space8,
                        end = spacing.space20,
                        bottom = spacing.space24,
                    ),
                verticalArrangement = Arrangement.spacedBy(contentSpacing),
                content = content,
            )
            QuoteSaveToastHost(
                toast = uiState.toast,
                onEvent = onEvent,
                contentPadding = innerPadding,
            )
        }
    }
    if (uiState.leaveTarget != null) {
        LeaveDialog(onEvent)
    }
}

/** 키보드가 움직이는 매 프레임이 아니라 보임 여부가 바뀔 때만 다시 그린다. */
@Composable
private fun isKeyboardVisible(): Boolean {
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    val isVisible by remember(keyboard, density) {
        derivedStateOf { keyboard.getBottom(density) > 0 }
    }
    return isVisible
}

@Composable
private fun QuoteSaveToastHost(
    toast: QuoteSaveToast?,
    onEvent: (QuoteSaveEvent) -> Unit,
    contentPadding: PaddingValues,
) {
    val message = toast?.let {
        when (it.type) {
            QuoteSaveToastType.QUOTE_REMOVED -> InklingToastMessage(
                id = it.id,
                text = stringResource(R.string.quote_save_quote_removed),
                actionLabel = stringResource(R.string.quote_save_undo),
            )

            QuoteSaveToastType.BOOK_MISSING -> InklingToastMessage(
                id = it.id,
                text = stringResource(R.string.quote_save_book_missing),
            )
        }
    }
    InklingToastHost(
        toast = message,
        onAction = { onEvent(QuoteSaveEvent.UndoClick) },
        onDismiss = { onEvent(QuoteSaveEvent.ToastDismiss(it.id)) },
        contentPadding = contentPadding,
    )
}

@Composable
private fun LeaveDialog(onEvent: (QuoteSaveEvent) -> Unit) {
    InklingDialog(
        title = stringResource(R.string.quote_save_leave_title),
        description = stringResource(R.string.quote_save_leave_description),
        confirmAction = InklingButtonAction(
            text = stringResource(R.string.quote_save_leave_keep),
            onClick = { onEvent(QuoteSaveEvent.LeaveCancel) },
        ),
        dismissAction = InklingButtonAction(
            text = stringResource(R.string.quote_save_leave_confirm),
            onClick = { onEvent(QuoteSaveEvent.LeaveConfirm) },
        ),
        // 바깥을 누르거나 뒤로 가면 쓰던 화면에 남는다.
        onDismissRequest = { onEvent(QuoteSaveEvent.LeaveCancel) },
    )
}
