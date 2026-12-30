package com.project.inkling.ui.navigation

import androidx.compose.runtime.getValue
import androidx.navigation3.runtime.EntryProviderScope
import com.project.inkling.ui.home.HomeRoute
import com.project.inkling.ui.permission.rememberNotificationPermission
import com.project.inkling.ui.settings.SettingsRoute
import com.project.inkling.ui.settings.SettingsViewModel
import com.project.inkling.ui.share.ShareRoute
import org.koin.compose.viewmodel.koinViewModel

/** 홈, 설정, 공유 카드. */
internal fun EntryProviderScope<AppKey>.mainEntries(
    navigator: AppNavigator,
    deletedQuotes: DeletedQuoteViewModel,
) {
    screen<AppKey.Home> { key ->
        HomeRoute(
            onQuoteClick = { navigator.push(key, AppKey.QuoteDetail(it)) },
            onShareClick = { navigator.push(key, AppKey.Share(it)) },
            onProfileClick = { navigator.push(key, AppKey.Settings()) },
            onBooksClick = { navigator.selectTab(key, AppTab.BOOKS) },
            onAllQuotesClick = { navigator.push(key, AppKey.QuoteList()) },
            onCaptureClick = { navigator.push(key, AppKey.Capture(bookId = null)) },
            bodyOverlay = { DeletedQuoteToast(deletedQuotes, it) },
        )
    }
    screen<AppKey.Settings> { key ->
        val viewModel = koinViewModel<SettingsViewModel>()
        val permission = rememberNotificationPermission(
            onResult = viewModel::setNotificationEnabled,
            opensSettingsWhenBlocked = true,
        )
        SettingsRoute(
            onBackClick = { navigator.close(key) },
            onOpenNotificationSettings = permission::openSettings,
            onRecordsCleared = {
                // 지울 문장이 함께 사라져 되돌리기가 동작하지 않으므로 토스트를 닫는다.
                deletedQuotes.confirmPending()
                navigator.reset()
            },
            isNotificationPermitted = permission.isGranted,
            onRequestNotificationPermission = permission::request,
            onRecordsImported = deletedQuotes::confirmPending,
            viewModel = viewModel,
        )
    }
    screen<AppKey.Share> { key ->
        ShareRoute(quoteId = key.quoteId, onBackClick = { navigator.close(key) })
    }
}
