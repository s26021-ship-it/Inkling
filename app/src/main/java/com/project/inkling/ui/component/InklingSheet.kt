package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 화면 아래에서 올라오는 시트. 머리는 고정하고 본문만 스크롤한다.
 *
 * [onDismissRequest]는 시트가 다 내려간 뒤에 불린다. 본문에서 닫을 때도 상태를 바로 지우지 말고
 * [content]가 받는 `close`를 부른다.
 *
 * @param contentSpacing 머리와 본문 사이. Figma의 시트마다 8, 12, 16, 24dp로 다르다.
 * @param isContentScrollable 본문에 `LazyColumn`을 넣을 때는 `false`로 둔다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InklingSheet(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    contentSpacing: Dp = InklingTheme.spacing.space12,
    isContentScrollable: Boolean = true,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val colors = InklingTheme.colors
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val currentOnDismissRequest by rememberUpdatedState(onDismissRequest)
    val closer = remember(sheetState, coroutineScope) {
        SheetCloser(sheetState, coroutineScope, onHidden = { currentOnDismissRequest() })
    }
    val close: () -> Unit = closer::close

    ModalBottomSheet(
        // 뒤로 가기, 바깥 누름, 끌어내림도 같은 길로 닫아 알림이 한 번만 가게 한다.
        onDismissRequest = close,
        modifier = modifier.semantics { paneTitle = title },
        sheetState = sheetState,
        // Material은 좌우 시스템 영역을 이 폭 안에서 빼고 내용도 자른다. 둘과 그림자 자리를 더한다.
        sheetMaxWidth = SheetMaxWidth + SheetShadowMargin * 2 + horizontalSafeWidth(),
        shape = RectangleShape,
        containerColor = Color.Transparent,
        contentColor = colors.text.primary,
        scrimColor = OverlayScrimColor,
        dragHandle = null,
        contentWindowInsets = {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        },
    ) {
        // 낮은 창에서 키보드가 올라오면 손잡이와 그림자 자리를 본문에 내준다. 제목과 닫기는 남긴다.
        val isCompact = isShortWindow() && isKeyboardVisible()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // 그림자 자리는 투명해서 뒤 화면처럼 보이므로 눌러도 닫히게 한다.
                .pointerInput(Unit) { detectTapGestures { close() } }
                .padding(top = if (isCompact) 0.dp else SheetShadowMargin),
            contentAlignment = Alignment.TopCenter,
        ) {
            SheetSurface(
                title = title,
                onCloseClick = close,
                showsHandle = !isCompact,
                contentSpacing = contentSpacing,
                isContentScrollable = isContentScrollable,
                content = { content(close) },
            )
        }
    }
}

/** 닫기를 여러 번 불러도 시트가 다 내려간 뒤 [onHidden]을 한 번만 부른다. */
@OptIn(ExperimentalMaterial3Api::class)
private class SheetCloser(
    private val sheetState: SheetState,
    private val coroutineScope: CoroutineScope,
    private val onHidden: () -> Unit,
) {
    private var hideJob: Job? = null
    private var isClosed = false

    fun close() {
        if (isClosed || hideJob?.isActive == true) return
        hideJob = coroutineScope.launch {
            // 내려가는 중에 다시 끌어올리면 여기서 취소되어, 다음 닫기를 새로 받는다.
            sheetState.hide()
            isClosed = true
            onHidden()
        }
    }
}

/** 키보드가 움직이는 매 프레임이 아니라 보임 여부가 바뀔 때만 다시 그린다. */
@Composable
private fun isKeyboardVisible(): Boolean {
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    val isVisible by remember(keyboard, density) {
        derivedStateOf { keyboard.getBottom(density) > 0 }
    }
    return isVisible
}

@Composable
private fun horizontalSafeWidth(): Dp {
    val safePadding = WindowInsets.safeDrawing.asPaddingValues()
    val layoutDirection = LocalLayoutDirection.current
    return safePadding.calculateStartPadding(layoutDirection) +
        safePadding.calculateEndPadding(layoutDirection)
}

@Composable
private fun SheetSurface(
    title: String,
    onCloseClick: () -> Unit,
    showsHandle: Boolean,
    contentSpacing: Dp,
    isContentScrollable: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = InklingTheme.spacing
    val shape = InklingTheme.shapes.xl.copy(bottomStart = CornerSize(0), bottomEnd = CornerSize(0))
    Column(
        modifier = Modifier
            .widthIn(max = SheetMaxWidth)
            .fillMaxWidth()
            .floatingSurface(InklingTheme.colors.surface.card, shape, InklingTheme.shadows.sheet)
            .blockOutsideTap()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
    ) {
        SheetHeader(title = title, onCloseClick = onCloseClick, showsHandle = showsHandle)

        Spacer(Modifier.height(contentSpacing))

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .then(
                    if (isContentScrollable) {
                        Modifier.verticalScroll(rememberScrollState())
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = spacing.space20)
                .padding(bottom = spacing.space16),
            content = content,
        )
    }
}

@Composable
private fun SheetHeader(title: String, onCloseClick: () -> Unit, showsHandle: Boolean) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    Column(modifier = Modifier.fillMaxWidth()) {
        if (showsHandle) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth()
                    .padding(vertical = spacing.space12)
                    .size(width = SheetHandleWidth, height = SheetHandleHeight)
                    .background(colors.border.default, InklingTheme.shapes.cover),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SheetTitleRowHeight)
                // 닫기 아이콘의 보이는 오른쪽 여백은 20dp다. 48dp 버튼 안쪽의 12dp를 뺀다.
                .padding(start = spacing.space20, end = spacing.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
                color = colors.text.primary,
                style = InklingTheme.typography.titleSection.breakingAtSpaces(),
            )
            InklingIconButton(
                icon = InklingIcons.Close,
                contentDescription = stringResource(R.string.close),
                onClick = onCloseClick,
                modifier = Modifier.reportHeight(SheetTitleRowHeight),
            )
        }
    }
}

/** 48dp 버튼이 44dp인 제목 줄을 늘리지 않도록 배치 높이만 줄이고, 넘친 만큼 위아래로 나눈다. */
private fun Modifier.reportHeight(height: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0))
    val reportedHeight = height.roundToPx()
    layout(placeable.width, reportedHeight) {
        placeable.place(0, (reportedHeight - placeable.height) / 2)
    }
}

private val SheetMaxWidth = 520.dp

// shadows.sheet의 번짐 24dp와 위로 4dp 이동을 더한 값
private val SheetShadowMargin = 28.dp
private val SheetHandleWidth = 36.dp
private val SheetHandleHeight = 4.dp
private val SheetTitleRowHeight = 44.dp

/** 시트는 별도 창에서 숨은 상태로 시작해 멈춘 Preview에 나오지 않는다. 창 안의 면만 그린다. */
@Preview(name = "시트", widthDp = 390)
@Composable
private fun SheetSurfacePreview() {
    InklingTheme {
        Box(
            Modifier
                .background(OverlayScrimColor)
                .padding(top = SheetShadowMargin),
        ) {
            SheetSurface(
                title = "문장 더보기",
                onCloseClick = {},
                showsHandle = true,
                contentSpacing = InklingTheme.spacing.space12,
                isContentScrollable = true,
            ) {
                InklingMenuRow(InklingIcons.Pen, "문장 고치기", onClick = {})
                InklingMenuRow(InklingIcons.Trash, "문장 삭제", onClick = {}, isDestructive = true)
            }
        }
    }
}
