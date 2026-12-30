package com.project.inkling.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.inkling.data.proxy.proxyEndpoints
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.ui.format.toInklingQuoteTypeface
import com.project.inkling.ui.quote.save.UnsavedQuoteDialog
import com.project.inkling.ui.quote.save.UnsavedQuoteViewModel
import com.project.inkling.ui.settings.openDocument
import com.project.inkling.ui.start.StartScreen
import com.project.inkling.ui.start.StartViewModel
import com.project.inkling.ui.theme.InklingQuoteTheme
import com.project.inkling.ui.theme.InklingTheme
import kotlinx.coroutines.flow.first
import okhttp3.HttpUrl
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * 앱 화면 전체. 시작 화면을 본 적이 없으면 뒤로 가기 목록 밖에서 시작 화면을 보인다.
 *
 * @param widgetQuoteId 위젯에서 누른 문장. 처리하면 [onWidgetQuoteHandled]를 부른다.
 */
@Composable
fun InklingApp(widgetQuoteId: String?, onWidgetQuoteHandled: () -> Unit) {
    val stacks = rememberAppStacks()
    val startViewModel = koinViewModel<StartViewModel>()
    val isStartScreenSeen by startViewModel.isStartScreenSeen.collectAsStateWithLifecycle()
    val quoteFont by startViewModel.quoteFont.collectAsStateWithLifecycle()
    val unsavedQuoteViewModel = koinViewModel<UnsavedQuoteViewModel>()
    val unsavedQuote by unsavedQuoteViewModel.unsavedQuote.collectAsStateWithLifecycle()
    val quoteRepository = koinInject<QuoteRepository>()

    LaunchedEffect(widgetQuoteId, isStartScreenSeen) {
        val isSeen = isStartScreenSeen ?: return@LaunchedEffect
        val quoteId = widgetQuoteId ?: return@LaunchedEffect
        // 다른 앱도 보낼 수 있는 값이라 있는 문장만 연다.
        if (isSeen && quoteRepository.observeQuote(quoteId).first() != null) {
            stacks.navigator.pushOnTop(AppKey.QuoteDetail(quoteId))
        }
        onWidgetQuoteHandled()
    }

    val isSeen = isStartScreenSeen
    val loadedFont = quoteFont
    if (isSeen == null || loadedFont == null) {
        // 읽기 전에는 어느 화면도, 다른 글꼴의 문장도 잠깐 보이지 않게 비운다.
        Box(
            Modifier
                .fillMaxSize()
                .background(InklingTheme.colors.bg.page),
        )
        return
    }

    // 글꼴에 따라 감싸는 구조가 달라지면 글꼴을 바꿀 때 화면의 상태가 사라진다.
    InklingQuoteTheme(loadedFont.toInklingQuoteTypeface()) {
        if (isSeen) {
            InklingNavDisplay(stacks)
            // 위젯에서 누른 문장을 먼저 연다.
            if (unsavedQuote != null && widgetQuoteId == null) {
                UnsavedQuoteDialog(
                    onContinue = {
                        unsavedQuoteViewModel.continueWriting()?.let { args ->
                            stacks.navigator.pushOnTop(
                                AppKey.QuoteSave(
                                    quotes = args.recognizedQuotes,
                                    bookId = args.initialBookId,
                                    page = args.initialPage,
                                ),
                            )
                        }
                    },
                    onDiscard = unsavedQuoteViewModel::discard,
                )
            }
        } else {
            val toast by startViewModel.toast.collectAsStateWithLifecycle()
            val context = LocalContext.current
            // 문서를 읽는 것은 시작한 것이 아니라 시작 화면을 본 것으로 기록하지 않는다.
            val openDocument = { url: HttpUrl? ->
                when {
                    url == null -> startViewModel.showPreparingToast()
                    !context.openDocument(url.toString()) -> startViewModel.showNoBrowserToast()
                }
            }
            StartScreen(
                toast = toast,
                onStartClick = startViewModel::start,
                onTermsClick = { openDocument(proxyEndpoints?.terms) },
                onPrivacyPolicyClick = { openDocument(proxyEndpoints?.privacy) },
                onToastDismiss = startViewModel::dismissToast,
            )
        }
    }
}
