package com.project.inkling.ui.bookshelf.add

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * 책 직접 등록 화면. 이동은 콜백으로만 한다.
 *
 * 화면 이동 연결(#18): [viewModel]은 화면 항목(back stack entry)마다 새로 만들어야 한다.
 * 다시 쓰면 [initialTitle]이 무시되고, 책을 담은 뒤의 저장 중 상태가 남아 버튼이 눌리지 않는다.
 * [onBookAdded]를 받으면 이 화면 항목을 back stack에서 뺀다.
 *
 * @param initialTitle 검색 결과가 없어 넘어온 검색어. 없으면 빈 문자열이다.
 * @param onBookAdded 담은 책 id. 문장 저장 중이면 호출한 쪽이 문장 저장으로 돌아간다.
 */
@Composable
fun BookRegisterRoute(
    initialTitle: String,
    onBack: () -> Unit,
    onOpenBook: (bookId: String) -> Unit,
    onBookAdded: (bookId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BookRegisterViewModel = koinViewModel { parametersOf(initialTitle) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnBookAdded by rememberUpdatedState(onBookAdded)

    LaunchedEffect(uiState.addedBookId) {
        val addedBookId = uiState.addedBookId ?: return@LaunchedEffect
        viewModel.onAddedBookConsumed()
        currentOnBookAdded(addedBookId)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.saveDraftNow() }

    // 쓰던 내용이 없으면 뒤로 가기를 앱의 이동 처리에 맡긴다.
    BackHandler(enabled = uiState.isDirty) { if (viewModel.onBackClick()) onBack() }

    BookRegisterScreen(
        uiState = uiState,
        onEvent = { event ->
            when (event) {
                BookRegisterEvent.Back -> if (viewModel.onBackClick()) onBack()
                BookRegisterEvent.Leave -> if (viewModel.confirmLeave()) onBack()
                BookRegisterEvent.ContinueDraft -> viewModel.continueDraft()
                BookRegisterEvent.StartNewDraft -> viewModel.startNewDraft()

                BookRegisterEvent.KeepWriting -> viewModel.dismissLeaveDialog()
                BookRegisterEvent.OpenSearchSheet -> viewModel.openSearchSheet()
                BookRegisterEvent.OpenColorSheet -> viewModel.openColorSheet()
                BookRegisterEvent.DismissSheet -> viewModel.dismissSheet()
                BookRegisterEvent.Search -> viewModel.submitSearch()
                BookRegisterEvent.RetrySearch -> viewModel.retrySearch()
                BookRegisterEvent.ResultsEndReach -> viewModel.loadMoreResults()
                is BookRegisterEvent.ResultShow -> viewModel.onResultShown(event.foundBookId)
                is BookRegisterEvent.ResultSelect ->
                    viewModel.onSearchResultSelected(event.foundBookId)

                is BookRegisterEvent.ColorPick -> viewModel.pickCoverColor(event.color)
                BookRegisterEvent.UseColorCover -> viewModel.useColorCover()
                BookRegisterEvent.Add -> viewModel.onAddClick()
                is BookRegisterEvent.OpenSameBook -> onOpenBook(event.bookId)
            }
        },
        modifier = modifier,
    )
}
