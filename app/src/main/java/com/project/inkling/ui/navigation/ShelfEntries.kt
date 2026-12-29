package com.project.inkling.ui.navigation

import android.content.ClipData
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import com.project.inkling.R
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.ui.bookshelf.add.BookAddRoute
import com.project.inkling.ui.bookshelf.add.BookRegisterRoute
import com.project.inkling.ui.bookshelf.detail.BookDetailNavigation
import com.project.inkling.ui.bookshelf.detail.BookDetailRoute
import com.project.inkling.ui.bookshelf.detail.BookDetailUiState
import com.project.inkling.ui.bookshelf.detail.BookDetailViewModel
import com.project.inkling.ui.bookshelf.detail.EditBookRoute
import com.project.inkling.ui.bookshelf.detail.SavedQuoteIds
import com.project.inkling.ui.bookshelf.list.BookListRoute
import com.project.inkling.ui.bookshelf.review.ReviewRoute
import com.project.inkling.ui.component.InklingTab
import com.project.inkling.ui.component.InklingToastHost
import com.project.inkling.ui.component.InklingToastMessage
import com.project.inkling.ui.component.rememberToastDuration
import com.project.inkling.ui.home.NotificationGuideRoute
import com.project.inkling.ui.quote.detail.QuoteMoreAction
import com.project.inkling.ui.quote.detail.QuoteMoreSheet
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** 책장, 책 상세, 감상, 책 정보, 책 추가. */
internal fun EntryProviderScope<AppKey>.shelfEntries(
    navigator: AppNavigator,
    deletedQuotes: DeletedQuoteViewModel,
) {
    screen<AppKey.BookList> { key ->
        BookListRoute(
            // 책장의 + 는 검색 시트를 거치지 않고 검색창이 있는 직접 등록 화면을 바로 연다.
            onAddBookClick = {
                navigator.push(key, AppKey.BookRegister(initialTitle = "", isSelecting = false))
            },
            onBookClick = { navigator.push(key, AppKey.BookDetail(it, emptyList())) },
            onTabSelected = { tab ->
                when (tab) {
                    InklingTab.Today -> navigator.selectTab(key, AppTab.HOME)
                    InklingTab.Capture -> navigator.push(key, AppKey.Capture(bookId = null))
                    InklingTab.Books -> Unit
                }
            },
            bodyOverlay = { DeletedQuoteToast(deletedQuotes, it) },
        )
    }
    screen<AppKey.BookDetail> { key -> BookDetailEntry(key, navigator, deletedQuotes) }
    screen<AppKey.Review> { key ->
        ReviewRoute(bookId = key.bookId, onClose = { navigator.close(key) })
    }
    screen<AppKey.EditBook> { key ->
        EditBookRoute(bookId = key.bookId, onClose = { navigator.close(key) })
    }
    screen<AppKey.BookAdd> { key ->
        BookAddRoute(
            isSelecting = key.isSelecting,
            onBack = { navigator.close(key) },
            onOpenBook = { navigator.push(key, AppKey.BookDetail(it, emptyList())) },
            onBookSelected = { navigator.returnPickedBook(key, it) },
            onRegisterClick = {
                navigator.push(key, AppKey.BookRegister(it, key.isSelecting))
            },
        )
    }
    screen<AppKey.BookRegister> { key ->
        BookRegisterRoute(
            initialTitle = key.initialTitle,
            onBack = { navigator.close(key) },
            // 문장을 저장하던 중이면 있는 책을 고른 채 돌아가 쓰던 내용을 잇는다.
            onOpenBook = {
                if (key.isSelecting) {
                    navigator.returnPickedBook(key, it)
                } else {
                    navigator.push(key, AppKey.BookDetail(it, emptyList()))
                }
            },
            onBookAdded = {
                if (key.isSelecting) {
                    navigator.returnPickedBook(key, it)
                } else {
                    navigator.openRegisteredBook(key, it)
                }
            },
        )
    }
}

@Composable
private fun BookDetailEntry(
    key: AppKey.BookDetail,
    navigator: AppNavigator,
    deletedQuotes: DeletedQuoteViewModel,
) {
    val result = navigator.result(key)
    val moreViewModel = koinViewModel<QuoteMoreViewModel>()
    val moreQuote by moreViewModel.shownQuote.collectAsStateWithLifecycle()
    val notice by deletedQuotes.notice.collectAsStateWithLifecycle()
    val isDeletionPending = notice != null
    val undoWindow = rememberToastDuration(hasAction = true)
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    // 아래의 BookDetailRoute와 같은 인스턴스다. 이 화면의 토스트가 있는지 본다.
    val detailViewModel = koinViewModel<BookDetailViewModel> {
        parametersOf(key.bookId, SavedQuoteIds(key.savedQuoteIds))
    }
    val detailState by detailViewModel.uiState.collectAsStateWithLifecycle()

    // 삭제 토스트가 이 화면의 토스트를 대신한다. 상태 되돌리기도 버려야 나중에 다시 나타나지 않는다.
    val detailToast = (detailState as? BookDetailUiState.Content)?.toast
    LaunchedEffect(notice, detailToast) {
        // 상태를 바꾸면 삭제를 먼저 확정하므로, 그사이 끝난 삭제 때문에 새 토스트를 버리지 않게 다시 읽는다.
        if (detailToast != null && deletedQuotes.notice.value != null) {
            detailViewModel.discardToast()
        }
    }
    // 문장을 저장한 직후, 안내를 본 적이 없으면 한 번 띄운다. 시트가 다 내려가야 본 것으로 남는다.
    val isGuideSeen = if (key.savedQuoteIds.isEmpty()) true else rememberNotificationGuideSeen()

    BookDetailRoute(
        bookId = key.bookId,
        navigation = BookDetailNavigation(
            onBack = { navigator.close(key) },
            onBookDeleted = {
                // 책의 문장도 함께 사라져 되돌리기가 동작하지 않으므로 토스트를 닫는다.
                deletedQuotes.confirmPending()
                navigator.closeDeletedBook(key)
            },
            onEditReviewClick = { navigator.push(key, AppKey.Review(it)) },
            onEditInfoClick = { navigator.push(key, AppKey.EditBook(it)) },
            onAddQuoteClick = { navigator.push(key, AppKey.Capture(it)) },
            onQuoteClick = { navigator.push(key, AppKey.QuoteDetail(it)) },
            onQuoteMoreClick = moreViewModel::open,
            onAddThoughtClick = { navigator.push(key, AppKey.QuoteDetail(it)) },
            onShareClick = { navigator.push(key, AppKey.Share(it)) },
        ),
        savedQuoteIds = key.savedQuoteIds,
        onBeforeStatusChange = deletedQuotes::confirmPending,
        isToastHidden = isDeletionPending,
    )

    moreQuote?.let { quote ->
        QuoteMoreSheet(
            quote = quote.text,
            onDismiss = moreViewModel::close,
            onAction = { action ->
                when (action) {
                    QuoteMoreAction.EDIT ->
                        navigator.push(key, AppKey.QuoteEdit(quote.quoteId))

                    QuoteMoreAction.SHARE ->
                        navigator.push(key, AppKey.Share(quote.quoteId))

                    QuoteMoreAction.COPY -> coroutineScope.launch {
                        clipboard.setClipEntry(
                            ClipData.newPlainText("", quote.text).toClipEntry(),
                        )
                    }

                    QuoteMoreAction.DELETE ->
                        deletedQuotes.delete(quote.quoteId, undoWindow)
                }
            },
        )
    }
    // "고쳤어요"가 되돌리기 토스트를 가리지 않게, 삭제를 기다리는 동안에는 알리지 않는다.
    LaunchedEffect(result.isEdited, isDeletionPending) {
        if (result.isEdited && isDeletionPending) navigator.consumeEdited(key)
    }
    // 삭제 토스트가 뜨면 사라지는 움직임과 겹치지 않게 바로 치운다.
    if (!isDeletionPending) {
        val editedText = stringResource(R.string.quote_toast_edited)
        InklingToastHost(
            toast = if (result.isEdited) InklingToastMessage(EDITED_TOAST_ID, editedText) else null,
            onAction = {},
            onDismiss = { navigator.consumeEdited(key) },
            contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
        )
    }
    if (isGuideSeen == false) NotificationGuideRoute(onClosed = {})
}

/** 알림 안내를 봤는지. 설정을 아직 읽지 못했으면 null이다. */
@Composable
private fun rememberNotificationGuideSeen(): Boolean? {
    val settingsRepository = koinInject<SettingsRepository>()
    val isSeen by remember(settingsRepository) {
        settingsRepository.observeSettings().map { it.isNotificationGuideSeen }
    }.collectAsStateWithLifecycle(initialValue = null)
    return isSeen
}

private const val EDITED_TOAST_ID = 1L
