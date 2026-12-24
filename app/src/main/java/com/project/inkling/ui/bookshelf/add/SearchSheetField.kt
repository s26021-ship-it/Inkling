package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.project.inkling.R
import com.project.inkling.ui.component.InklingSearchField
import com.project.inkling.ui.theme.InklingTheme

/**
 * 누르면 책 검색 시트를 여는, 검색창 모양의 버튼. 안쪽 입력 칸은 포커스와 화면 읽기에서 빼고
 * 덮개가 누름을 받아 키보드가 뜨지 않는다.
 */
@Composable
internal fun SearchSheetField(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.book_add_register_search_placeholder)
    Box(modifier = modifier) {
        InklingSearchField(
            state = rememberTextFieldState(),
            placeholder = label,
            modifier = Modifier
                .focusProperties { canFocus = false }
                .clearAndSetSemantics {},
        )
        Box(
            Modifier
                .matchParentSize()
                .clip(InklingTheme.shapes.md)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
        )
    }
}
