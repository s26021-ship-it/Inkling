package com.project.inkling.ui.capture

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.InklingBottomActionBar
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingDialog
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingTopBar
import com.project.inkling.ui.component.InklingTopBarText
import com.project.inkling.ui.component.isLargeFontScale
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

@Immutable
data class UnderlineActions(
    val onBack: () -> Unit = {},
    val onRetake: () -> Unit = {},
    val onToolSelected: (UnderlineTool) -> Unit = {},
    val onTextTapped: (offset: Int) -> Unit = {},
    val onTextDragged: (TextSpan) -> Unit = {},
    val onHandleDragged: (id: Int, span: TextSpan) -> Unit = { _, _ -> },
    val onSentenceToggled: (TextSpan) -> Unit = {},
    val onUndo: () -> Unit = {},
    val onQuoteClick: (id: Int) -> Unit = {},
    val onQuoteRemoved: (id: Int) -> Unit = {},
    val onSave: () -> Unit = {},
    val onLeaveDismissed: () -> Unit = {},
    val onLeaveConfirmed: () -> Unit = {},
)

@Composable
fun UnderlineScreen(
    uiState: UnderlineUiState,
    actions: UnderlineActions,
    modifier: Modifier = Modifier,
) {
    // 같은 행을 다시 눌러도 그 문장으로 가도록 누른 횟수를 함께 둔다.
    var scrollRequest by remember { mutableStateOf<ScrollRequest?>(null) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(InklingTheme.colors.bg.page),
    ) {
        InklingTopBar(
            title = stringResource(R.string.capture_underline_title),
            navigationIcon = {
                InklingIconButton(
                    icon = InklingIcons.Back,
                    contentDescription = stringResource(R.string.capture_back),
                    onClick = actions.onBack,
                )
            },
            trailing = {
                InklingTopBarText(
                    text = stringResource(R.string.capture_retake),
                    onClick = actions.onRetake,
                )
            },
        )
        // 글꼴을 키우면 책에 보이는 줄이 줄지 않게 최소 높이도 함께 키운다.
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val stageMinHeight = StageMinHeight * fontScale
        val screenScrollState = rememberScrollState()
        FillRemainingColumn(
            minFillingHeight = stageMinHeight,
            // 글자가 크면 낮추지 않는다. 낮추면 책에 한 줄도 온전히 보이지 않는다.
            floorFillingHeight = if (isLargeFontScale()) stageMinHeight else StageFloorHeight,
            scrollState = screenScrollState,
            modifier = Modifier.weight(1f),
            filling = {
                BookStage(
                    uiState = uiState,
                    actions = actions,
                    scrollRequest = scrollRequest,
                    canScrollScreen = { screenScrollState.maxValue > 0 },
                )
            },
            rest = {
                UnderlineToolRow(
                    tool = uiState.tool,
                    canUndo = uiState.canUndo,
                    onToolSelected = actions.onToolSelected,
                    onUndo = actions.onUndo,
                    modifier = Modifier.horizontalSafeDrawingPadding(),
                )
                PickedQuoteSection(
                    quotes = uiState.quotes,
                    onQuoteClick = { id ->
                        scrollRequest = ScrollRequest(id, (scrollRequest?.count ?: 0) + 1)
                        actions.onQuoteClick(id)
                    },
                    onQuoteRemoved = actions.onQuoteRemoved,
                    modifier = Modifier.horizontalSafeDrawingPadding(),
                )
            },
        )
        InklingBottomActionBar(
            primaryAction = InklingButtonAction(
                text = stringResource(R.string.capture_save),
                onClick = actions.onSave,
                enabled = uiState.board.highlights.isNotEmpty(),
            ),
        )
    }
    if (uiState.isLeaveDialogVisible) {
        LeaveDialog(actions)
    }
}

/** 가로 화면의 컷아웃과 내비게이션 바를 피한다. 바탕색을 칠한 뒤에 붙인다. */
@Composable
internal fun Modifier.horizontalSafeDrawingPadding(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))

@Composable
private fun LeaveDialog(actions: UnderlineActions) {
    InklingDialog(
        title = stringResource(R.string.capture_leave_title),
        description = stringResource(R.string.capture_leave_description),
        confirmAction = InklingButtonAction(
            text = stringResource(R.string.capture_leave_confirm),
            onClick = actions.onLeaveConfirmed,
        ),
        dismissAction = InklingButtonAction(
            text = stringResource(R.string.capture_leave_dismiss),
            onClick = actions.onLeaveDismissed,
        ),
        onDismissRequest = actions.onLeaveDismissed,
    )
}

/** 담은 문장 행을 눌러 그 칠로 가려는 요청. */
@Immutable
internal data class ScrollRequest(val highlightId: Int, val count: Int)

// 이보다 낮으면 책이 몇 줄 보이지 않아 화면 전체를 스크롤한다.
private val StageMinHeight = 280.dp

// 글자가 크지 않을 때 도구 줄을 첫 화면에 보이려고 낮추더라도 책 영역은 이 높이를 지킨다.
private val StageFloorHeight = 240.dp
