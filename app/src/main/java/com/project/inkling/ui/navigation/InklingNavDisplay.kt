package com.project.inkling.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.serialization.NavBackStackSerializer
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import com.project.inkling.R
import com.project.inkling.ui.capture.RecognizedPageStore
import com.project.inkling.ui.component.InklingToastHost
import com.project.inkling.ui.component.InklingToastMessage
import com.project.inkling.ui.theme.InklingTheme
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** 뒤로 가기 목록. 시작 화면을 가르기 전에 만들어야 복원한 값이 그대로 남는다. */
@Composable
internal fun rememberAppStacks(): AppStacks {
    val home = rememberSerializable(serializer = NavBackStackSerializer(AppKey.serializer())) {
        NavBackStack<AppKey>(AppKey.Home)
    }
    val books = rememberSerializable(serializer = NavBackStackSerializer(AppKey.serializer())) {
        NavBackStack<AppKey>(AppKey.BookList)
    }
    val tab = rememberSaveable { mutableStateOf(AppTab.HOME) }
    val results = rememberSerializable(
        stateSerializer = MapSerializer(String.serializer(), EntryResult.serializer()),
    ) {
        mutableStateOf(emptyMap<String, EntryResult>())
    }
    val navigator = remember(home, books, tab, results) {
        AppNavigator(home, books, tab, results)
    }
    val deletedQuotes = koinViewModel<DeletedQuoteViewModel>()
    val entryProvider = remember(navigator, deletedQuotes) {
        entryProvider<AppKey> {
            shelfEntries(navigator, deletedQuotes)
            captureEntries(navigator)
            quoteEntries(navigator, deletedQuotes)
            mainEntries(navigator, deletedQuotes)
        }
    }
    // 탭을 바꿔도 다른 목록의 스크롤과 ViewModel이 남도록 두 목록을 늘 함께 꾸민다.
    val homeEntries = rememberStackEntries(home, entryProvider)
    val bookEntries = rememberStackEntries(books, entryProvider)
    val hasCapture = (home + books).any { it is AppKey.Capture || it is AppKey.Underline }
    val pageStore = koinInject<RecognizedPageStore>()
    LaunchedEffect(hasCapture) {
        if (!hasCapture) pageStore.clear()
    }
    return AppStacks(navigator, deletedQuotes, homeEntries, bookEntries)
}

internal class AppStacks(
    val navigator: AppNavigator,
    val deletedQuotes: DeletedQuoteViewModel,
    private val homeEntries: List<NavEntry<AppKey>>,
    private val bookEntries: List<NavEntry<AppKey>>,
) {
    val shownEntries: List<NavEntry<AppKey>>
        get() = if (navigator.tab == AppTab.HOME) homeEntries else homeEntries + bookEntries
}

@Composable
private fun rememberStackEntries(
    stack: List<AppKey>,
    entryProvider: (AppKey) -> NavEntry<AppKey>,
): List<NavEntry<AppKey>> = rememberDecoratedNavEntries(
    backStack = stack,
    entryDecorators = listOf(
        rememberSaveableStateHolderNavEntryDecorator(),
        rememberViewModelStoreNavEntryDecorator(),
    ),
    entryProvider = entryProvider,
)

/** 화면의 저장 상태와 ViewModel이 [AppKey.id]를 따르게 등록한다. */
internal inline fun <reified K : AppKey> EntryProviderScope<AppKey>.screen(
    noinline content: @Composable (K) -> Unit,
) {
    entry<K>(clazzContentKey = { it.id }) { content(it) }
}

/** 화면 전환은 모두 움직임 없이 바로 바꾼다. 시트와 다이얼로그의 움직임은 그대로다. */
@Composable
internal fun InklingNavDisplay(stacks: AppStacks, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(InklingTheme.colors.bg.page),
    ) {
        NavDisplay(
            entries = stacks.shownEntries,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { noTransition() },
            popTransitionSpec = { noTransition() },
            predictivePopTransitionSpec = { _ -> noTransition() },
            onBack = stacks.navigator::back,
        )
        // 홈, 책장, 문장 상세는 하단 바를 피하도록 화면 안에서 그린다.
        val top = stacks.navigator.top
        if (top != AppKey.Home && top != AppKey.BookList && top !is AppKey.QuoteDetail) {
            DeletedQuoteToast(
                deletedQuotes = stacks.deletedQuotes,
                contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
            )
        }
    }
}

private fun AnimatedContentTransitionScope<Scene<AppKey>>.noTransition(): ContentTransform =
    EnterTransition.None togetherWith ExitTransition.None

/** 지운 문장의 되돌리기. 화면을 옮겨도 이어서 보인다. */
@Composable
internal fun DeletedQuoteToast(
    deletedQuotes: DeletedQuoteViewModel,
    contentPadding: PaddingValues,
) {
    val notice by deletedQuotes.notice.collectAsStateWithLifecycle()
    val skipsExit by deletedQuotes.skipsToastExit.collectAsStateWithLifecycle()
    if (notice == null && skipsExit) return

    val text = stringResource(R.string.quote_toast_deleted)
    val actionLabel = stringResource(R.string.quote_toast_undo)
    InklingToastHost(
        toast = notice?.let { InklingToastMessage(id = it.deletionId, text, actionLabel) },
        onAction = { deletedQuotes.undo(it.id) },
        onDismiss = { deletedQuotes.dismiss(it.id) },
        contentPadding = contentPadding,
        risenToastId = deletedQuotes.risenToastId,
    )
}
