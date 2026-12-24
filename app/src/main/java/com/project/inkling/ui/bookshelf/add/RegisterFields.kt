package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.project.inkling.R
import com.project.inkling.ui.component.InklingTextField
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.isLargeFontScale
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.theme.InklingTheme
import kotlinx.coroutines.flow.collectLatest

/** 제목과 저자, 그 아래의 안내(빈 값 또는 같은 책). */
@Composable
internal fun RequiredFields(uiState: BookRegisterUiState, modifier: Modifier = Modifier) {
    // 제목이나 저자를 쓰는 중에 뜬 같은 책 안내가 하단 바에 가리지 않도록 위치를 기억한다.
    val notice = remember { Ref<LayoutCoordinates>() }
    val noticeKey = uiState.sameBook?.bookId

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space16),
    ) {
        RegisterTextField(
            state = uiState.fields.title,
            label = stringResource(R.string.book_add_field_title),
            placeholder = stringResource(R.string.book_add_field_title_example),
            noticeKey = noticeKey,
            noticeCoordinates = { notice.value },
        )
        RegisterTextField(
            state = uiState.fields.author,
            label = stringResource(R.string.book_add_field_author),
            placeholder = stringResource(R.string.book_add_field_author_example),
            noticeKey = noticeKey,
            noticeCoordinates = { notice.value },
        )
        val sameBook = uiState.sameBook
        if (!uiState.canSave) {
            val guideStyle = InklingTheme.typography.captionMd.breakingAtSpaces()
            Text(
                text = stringResource(R.string.book_add_required_guide),
                modifier = Modifier.snapToLineHeight(guideStyle),
                color = InklingTheme.colors.text.secondary,
                style = guideStyle,
            )
        } else if (sameBook != null) {
            SameBookNotice(
                sameBook = sameBook,
                modifier = Modifier
                    .onGloballyPositioned { notice.value = it }
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** 선택 입력 두 칸. 글꼴이 크면 위아래로 놓는다. */
@Composable
internal fun OptionalFields(fields: BookRegisterFields, modifier: Modifier = Modifier) {
    val spacing = InklingTheme.spacing
    val publisher: @Composable (Modifier) -> Unit = { fieldModifier ->
        RegisterTextField(
            state = fields.publisher,
            label = stringResource(R.string.book_add_field_publisher),
            placeholder = stringResource(R.string.book_add_field_publisher_example),
            modifier = fieldModifier,
            isOptional = true,
        )
    }
    val pageCount: @Composable (Modifier) -> Unit = { fieldModifier ->
        RegisterTextField(
            state = fields.pageCount,
            label = stringResource(R.string.book_add_field_page_count),
            placeholder = stringResource(R.string.book_add_field_page_count_example),
            modifier = fieldModifier,
            isOptional = true,
            inputTransformation = PageCountTransformation,
            // 마지막 칸이라 완료로 키보드를 닫아 저장 버튼에 닿게 한다.
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
        )
    }
    if (isLargeFontScale()) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.space16)) {
            publisher(Modifier)
            pageCount(Modifier)
        }
    } else {
        // 라벨이 한쪽만 두 줄이 돼도 입력 칸의 높이가 맞도록 아래를 맞춘다.
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(spacing.space12),
            verticalAlignment = Alignment.Bottom,
        ) {
            publisher(Modifier.weight(1f))
            pageCount(Modifier.weight(1f))
        }
    }
}

/** 지우기 X는 입력한 칸에 포커스가 있을 때만 보인다. */
@Composable
private fun RegisterTextField(
    state: TextFieldState,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    isOptional: Boolean = false,
    inputTransformation: InputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
    noticeKey: String? = null,
    noticeCoordinates: () -> LayoutCoordinates? = { null },
) {
    var hasFocus by remember { mutableStateOf(false) }
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    val bottomGap = with(density) { InklingTheme.spacing.space12.toPx() }
    val field = remember { Ref<LayoutCoordinates>() }
    // 입력 칸은 커서 줄만 보이게 스크롤되어 테두리가 하단 바에 가린다.
    // 키보드 높이나 아래 안내가 바뀔 때마다 칸 전체와 안내를 올린다.
    LaunchedEffect(hasFocus, noticeKey) {
        if (!hasFocus) return@LaunchedEffect
        snapshotFlow { keyboard.getBottom(density) }.collectLatest {
            // 바뀐 높이로 다시 배치한 뒤에 올린다.
            withFrameNanos {}
            withFrameNanos {}
            val fieldBounds = field.value?.takeIf { it.isAttached } ?: return@collectLatest
            val shownNotice = noticeCoordinates()?.takeIf { noticeKey != null && it.isAttached }
            val contentBottom = shownNotice
                ?.let { fieldBounds.localBoundingBoxOf(it, clipBounds = false).bottom }
                ?: fieldBounds.size.height.toFloat()
            // 하단 바에 붙지 않게 아래 여백까지 함께 올린다.
            bringIntoViewRequester.bringIntoView(
                Rect(0f, 0f, fieldBounds.size.width.toFloat(), contentBottom + bottomGap),
            )
        }
    }

    InklingTextField(
        state = state,
        label = label,
        placeholder = placeholder,
        modifier = modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .onGloballyPositioned { field.value = it }
            .onFocusChanged { focusState -> hasFocus = focusState.hasFocus },
        isOptional = isOptional,
        showsClearButton = hasFocus,
        inputTransformation = inputTransformation,
        keyboardOptions = keyboardOptions,
    )
}

private val PageCountTransformation = InputTransformation {
    val text = asCharSequence()
    if (text.length > PAGE_COUNT_MAX_DIGITS || text.any { it !in '0'..'9' }) revertAllChanges()
}

private const val PAGE_COUNT_MAX_DIGITS = 5
