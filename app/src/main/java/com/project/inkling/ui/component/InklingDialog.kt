package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.project.inkling.ui.theme.InklingTheme

/** 되돌리기 어려운 동작 전에 묻는 다이얼로그. 글이 길면 제목과 설명만 스크롤하고 버튼은 항상 보인다. */
@Composable
fun InklingDialog(
    title: String,
    description: String,
    confirmAction: InklingButtonAction,
    dismissAction: InklingButtonAction,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false,
) {
    val currentOnDismissRequest by rememberUpdatedState(onDismissRequest)
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            // 창의 기본 가림은 검정이라 끄고, Figma의 네이비 가림을 직접 그린다.
            scrimAlpha = 0f,
        ),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        // 가림까지 창 안에 있어 기본 확대 효과를 켜 두면 가림의 가장자리가 보인다.
        SideEffect { window?.setWindowAnimations(0) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OverlayScrimColor)
                .pointerInput(Unit) { detectTapGestures { currentOnDismissRequest() } }
                .padding(symmetricSafePadding())
                .padding(InklingTheme.spacing.space16),
            contentAlignment = Alignment.Center,
        ) {
            DialogCard(
                title = title,
                description = description,
                confirmAction = confirmAction,
                dismissAction = dismissAction,
                isDestructive = isDestructive,
                modifier = modifier,
            )
        }
    }
}

/**
 * 상태바와 내비게이션 영역의 높이가 달라도 카드가 화면 한가운데에 오도록 양쪽을 같은 값으로 비운다.
 *
 * 입력 칸이 없는 다이얼로그라 키보드는 넣지 않는다. 넣으면 양쪽을 비우는 값이 커져 카드가 찌그러진다.
 */
@Composable
private fun symmetricSafePadding(): PaddingValues {
    val safePadding = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val layoutDirection = LocalLayoutDirection.current
    return PaddingValues(
        horizontal = maxOf(
            safePadding.calculateStartPadding(layoutDirection),
            safePadding.calculateEndPadding(layoutDirection),
        ),
        vertical = maxOf(
            safePadding.calculateTopPadding(),
            safePadding.calculateBottomPadding(),
        ),
    )
}

@Composable
private fun DialogCard(
    title: String,
    description: String,
    confirmAction: InklingButtonAction,
    dismissAction: InklingButtonAction,
    isDestructive: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val shape = InklingTheme.shapes.lg
    Column(
        modifier = modifier
            .widthIn(max = DialogMaxWidth)
            .fillMaxWidth()
            .semantics { paneTitle = title }
            .floatingSurface(colors.surface.card, shape, InklingTheme.shadows.floating)
            .blockOutsideTap()
            .padding(spacing.space24),
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                color = colors.text.primary,
                style = InklingTheme.typography.titleSection.breakingAtSpaces(),
            )

            Spacer(Modifier.height(spacing.space8))

            Text(
                text = description,
                color = colors.text.secondary,
                style = InklingTheme.typography.bodyMd.breakingAtSpaces(),
            )
        }

        Spacer(Modifier.height(spacing.space24))

        ButtonPair(
            style = ButtonPairStyle.EqualWidth,
            start = { SecondaryActionButton(dismissAction, size = InklingButtonSize.Medium) },
            end = { DialogConfirmButton(action = confirmAction, isDestructive = isDestructive) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DialogConfirmButton(action: InklingButtonAction, isDestructive: Boolean) {
    if (isDestructive) {
        InklingDangerButton(
            text = action.text,
            onClick = action.onClick,
            enabled = action.enabled,
            icon = action.icon,
        )
    } else {
        PrimaryActionButton(action, size = InklingButtonSize.Medium)
    }
}

private val DialogMaxWidth = 310.dp
