package com.project.inkling.ui.quote.save

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import com.project.inkling.ui.component.InklingFieldLabel
import com.project.inkling.ui.component.InklingOption
import com.project.inkling.ui.component.InklingSegmentedControl
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 문장을 손으로 적어 저장하는 화면. */
@Composable
fun DirectInputScreen(
    uiState: QuoteSaveUiState,
    onEvent: (QuoteSaveEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val quote = uiState.quotes.single()
    val quoteFocusRequester = remember { FocusRequester() }
    // 처음 들어올 때만 문장 칸에 커서를 둔다. 화면을 다시 만들 때는 가져오지 않는다.
    var needsInitialFocus by rememberSaveable { mutableStateOf(true) }
    // 이어서 쓸지 묻는 창이 뜨면 키보드가 창을 가리므로 답한 뒤에 둔다.
    LaunchedEffect(uiState.isDraftDecided) {
        if (needsInitialFocus && uiState.isDraftDecided) {
            needsInitialFocus = false
            quoteFocusRequester.requestFocus()
        }
    }
    QuoteSaveScaffold(
        uiState = uiState,
        onEvent = onEvent,
        navigationIcon = InklingIcons.Close,
        navigationDescription = stringResource(R.string.close),
        saveText = stringResource(R.string.quote_save_action),
        contentSpacing = InklingTheme.spacing.space16,
        modifier = modifier,
    ) {
        InklingSegmentedControl(
            options = listOf(
                InklingOption(
                    label = stringResource(R.string.quote_save_mode_camera),
                    icon = InklingIcons.Camera,
                ),
                InklingOption(
                    label = stringResource(R.string.quote_save_mode_direct),
                    icon = InklingIcons.Pen,
                ),
            ),
            selectedIndex = DIRECT_INPUT_INDEX,
            onOptionSelected = { index ->
                if (index != DIRECT_INPUT_INDEX) onEvent(QuoteSaveEvent.CameraClick)
            },
        )
        Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8)) {
            InklingFieldLabel(text = stringResource(R.string.quote_save_quote_label))
            QuoteCard(
                uiState = uiState,
                quote = quote,
                onEvent = onEvent,
                modifier = Modifier.focusRequester(quoteFocusRequester),
            )
        }
        ThoughtSection(quote)
    }
}

private const val DIRECT_INPUT_INDEX = 1
