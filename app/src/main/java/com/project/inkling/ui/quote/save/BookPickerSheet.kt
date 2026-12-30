package com.project.inkling.ui.quote.save

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.inkling.R
import com.project.inkling.ui.component.InklingSheet
import com.project.inkling.ui.component.isShortWindow
import com.project.inkling.ui.theme.InklingTheme
import org.koin.compose.viewmodel.koinViewModel

/**
 * 문장을 담을 책을 고르는 시트. 촬영과 문장 고치기에서도 부른다.
 *
 * 책을 고르면 [onBookSelected]를 부르고 닫힌다. 어떻게 닫히든 다 내려간 뒤 [onDismissRequest]를
 * 부르므로 호출부는 이때 시트를 지운다. "새 책 추가하기"는 [onDismissRequest] 다음에
 * [onAddBookClick]을 부른다. 추가한 책은 호출부가 [selectedBookId]로 다시 넘긴다.
 */
@Composable
fun BookPickerSheet(
    selectedBookId: String?,
    onBookSelected: (String) -> Unit,
    onAddBookClick: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val viewModel = koinViewModel<BookPickerViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var isAddBookRequested by remember { mutableStateOf(false) }

    InklingSheet(
        title = stringResource(R.string.book_picker_title),
        onDismissRequest = {
            viewModel.clearQuery()
            onDismissRequest()
            if (isAddBookRequested) onAddBookClick()
        },
        // 낮은 창에서 키보드가 올라오면 검색창 아래가 잘려 간격을 줄인다.
        contentSpacing = if (isShortWindow()) {
            InklingTheme.spacing.space8
        } else {
            InklingTheme.spacing.space12
        },
        isContentScrollable = false,
        // "책 선택"을 두 번 누르면 두 번째 탭이 막 올라온 시트의 책을 고른다.
        ignoresTapsAfterOpening = true,
    ) { close ->
        BookPickerContent(
            uiState = uiState,
            selectedBookId = selectedBookId,
            onBookClick = { bookId ->
                onBookSelected(bookId)
                close()
            },
            onAddBookClick = {
                isAddBookRequested = true
                close()
            },
        )
    }
}
