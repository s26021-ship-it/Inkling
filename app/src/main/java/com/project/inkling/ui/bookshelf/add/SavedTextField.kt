package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** 화면이 다시 만들어져도 남는 입력 칸. 입력한 글을 [savedStateHandle]에 적어 두기만 한다. */
internal fun savedTextFieldState(
    savedStateHandle: SavedStateHandle,
    key: String,
    coroutineScope: CoroutineScope,
    initialText: String = "",
): TextFieldState {
    val textFieldState = TextFieldState(savedStateHandle.get<String>(key) ?: initialText)
    coroutineScope.launch {
        snapshotFlow { textFieldState.text.toString() }.collect { savedStateHandle[key] = it }
    }
    return textFieldState
}
