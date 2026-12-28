package com.project.inkling.ui.quote.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.DarkBookBand
import com.project.inkling.ui.component.InklingBottomActionBar
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingSectionHeader
import com.project.inkling.ui.component.InklingToastHost
import com.project.inkling.ui.component.InklingToastMessage
import com.project.inkling.ui.component.InklingTopBar
import com.project.inkling.ui.component.QuoteRow
import com.project.inkling.ui.component.ThoughtMemo
import com.project.inkling.ui.component.UnderlinedQuote
import com.project.inkling.ui.component.UnderlinedQuoteStyle
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.format.dateText
import com.project.inkling.ui.format.pageText
import com.project.inkling.ui.format.toInklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

@Composable
fun QuoteDetailScreen(
    uiState: QuoteDetailUiState,
    onBack: () -> Unit,
    onMoreClick: () -> Unit,
    onMoreDismiss: () -> Unit,
    onEditClick: () -> Unit,
    onShareClick: () -> Unit,
    onCopyClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onBookClick: (bookId: String) -> Unit,
    onQuoteClick: (quoteId: String) -> Unit,
    onThoughtFocusLost: () -> Unit,
    onToastDismiss: (toastId: Long) -> Unit,
    modifier: Modifier = Modifier,
    isToastHidden: Boolean = false,
    bodyOverlay: @Composable (PaddingValues) -> Unit = {},
) {
    val content = uiState.content as? QuoteDetailContent.Content
    val focusManager = LocalFocusManager.current
    Scaffold(
        modifier = modifier,
        containerColor = InklingTheme.colors.bg.page,
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
        topBar = {
            InklingTopBar(
                title = "",
                navigationIcon = {
                    InklingIconButton(
                        icon = InklingIcons.Back,
                        contentDescription = stringResource(R.string.quote_back),
                        onClick = onBack,
                    )
                },
                trailing = {
                    if (content != null) {
                        InklingIconButton(
                            icon = InklingIcons.More,
                            contentDescription = stringResource(R.string.quote_more),
                            onClick = {
                                focusManager.clearFocus()
                                onMoreClick()
                            },
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (content != null) {
                InklingBottomActionBar(
                    InklingButtonAction(
                        text = stringResource(R.string.quote_detail_share),
                        onClick = onShareClick,
                    ),
                )
            }
        },
    ) { innerPadding ->
        if (content != null) {
            ClearFocusWhenKeyboardCloses()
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
                verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space32),
            ) {
                QuoteCard(content, onBookClick)
                ThoughtSection(content.thought, onEditClick, onThoughtFocusLost)
                if (content.otherQuotes.isNotEmpty()) {
                    OtherQuotes(content.otherQuotes, onQuoteClick)
                }
            }
        }
        // 사라지는 움직임이 새 토스트와 겹치지 않게 통째로 뺀다.
        if (!isToastHidden) {
            InklingToastHost(
                toast = uiState.editedToastId?.let {
                    InklingToastMessage(it, stringResource(R.string.quote_toast_edited))
                },
                onAction = {},
                onDismiss = { onToastDismiss(it.id) },
                contentPadding = innerPadding,
            )
        }
        bodyOverlay(innerPadding)
    }
    if (uiState.isMoreOpen && content != null) {
        QuoteMoreSheet(
            quote = content.text,
            onDismiss = onMoreDismiss,
            onAction = { action ->
                when (action) {
                    QuoteMoreAction.EDIT -> onEditClick()
                    QuoteMoreAction.SHARE -> onShareClick()
                    QuoteMoreAction.COPY -> onCopyClick()
                    QuoteMoreAction.DELETE -> onDeleteClick()
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClearFocusWhenKeyboardCloses() {
    val focusManager = LocalFocusManager.current
    val isKeyboardVisible = WindowInsets.isImeVisible
    var wasKeyboardVisible by remember { mutableStateOf(false) }
    LaunchedEffect(isKeyboardVisible) {
        if (wasKeyboardVisible && !isKeyboardVisible) focusManager.clearFocus()
        wasKeyboardVisible = isKeyboardVisible
    }
}

@Composable
private fun QuoteCard(content: QuoteDetailContent.Content, onBookClick: (String) -> Unit) {
    val spacing = InklingTheme.spacing
    val date = dateText(content.underlinedDate)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InklingTheme.shapes.lg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(InklingTheme.colors.bg.brand)
                .padding(
                    start = spacing.space20,
                    top = spacing.space20,
                    end = spacing.space20,
                    bottom = spacing.space24,
                ),
            verticalArrangement = Arrangement.spacedBy(spacing.space8),
        ) {
            QuoteMark()
            UnderlinedQuote(text = content.text, style = UnderlinedQuoteStyle.OnDark)
            QuoteMark(
                Modifier
                    .align(Alignment.End)
                    .rotate(CLOSING_MARK_DEGREES),
            )
        }
        DarkBookBand(
            title = content.bookTitle,
            author = content.author,
            coverColor = content.coverColor.toInklingCoverColor(),
            coverImage = content.coverImage,
            detail = content.page?.let {
                stringResource(R.string.quote_detail_page_underlined_date, pageText(it), date)
            } ?: stringResource(R.string.quote_detail_underlined_date, date),
            onClick = { onBookClick(content.bookId) },
        )
    }
}

@Composable
private fun QuoteMark(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(InklingIcons.Quote),
        contentDescription = null,
        modifier = modifier.size(QuoteMarkSize),
        tint = InklingTheme.colors.text.inverseSecondary,
    )
}

@Composable
private fun ThoughtSection(
    thought: QuoteThoughtState,
    onEditClick: () -> Unit,
    onFocusLost: () -> Unit,
) {
    val spacing = InklingTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.space12)) {
        val isRead = thought is QuoteThoughtState.Read
        InklingSectionHeader(
            title = stringResource(R.string.quote_detail_thought_title),
            actionText = if (isRead) stringResource(R.string.quote_detail_thought_edit) else null,
            onActionClick = if (isRead) onEditClick else null,
        )
        when (thought) {
            is QuoteThoughtState.Read -> ThoughtBox(thought)
            is QuoteThoughtState.Write -> {
                var hadFocus by remember { mutableStateOf(false) }
                ThoughtMemo(
                    state = thought.state,
                    // 처음 붙을 때의 "포커스 없음"은 끝낸 것이 아니라서, 있다가 잃을 때만 알린다.
                    modifier = Modifier.onFocusChanged {
                        if (it.isFocused) {
                            hadFocus = true
                        } else if (hadFocus) {
                            hadFocus = false
                            onFocusLost()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ThoughtBox(thought: QuoteThoughtState.Read) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface.tint, InklingTheme.shapes.lg)
            .padding(spacing.space16),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.space12)) {
            Text(
                text = thought.text,
                color = colors.text.primary,
                style = InklingTheme.typography.bodyMd,
            )
            if (thought.date != null) {
                Text(
                    text = stringResource(
                        R.string.quote_detail_thought_date,
                        dateText(thought.date),
                    ),
                    color = colors.text.secondary,
                    style = InklingTheme.typography.captionMd.breakingAtSpaces(),
                )
            }
        }
    }
}

@Composable
private fun OtherQuotes(quotes: List<OtherQuote>, onQuoteClick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space12)) {
        InklingSectionHeader(stringResource(R.string.quote_detail_other_quotes))
        quotes.forEach { quote ->
            QuoteRow(
                quote = quote.text,
                page = quote.page?.let { pageText(it) },
                onClick = { onQuoteClick(quote.id) },
            )
        }
    }
}

private val QuoteMarkSize = 24.dp
private const val CLOSING_MARK_DEGREES = 180f
