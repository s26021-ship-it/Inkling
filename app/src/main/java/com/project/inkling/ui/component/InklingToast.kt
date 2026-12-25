package com.project.inkling.ui.component

import android.os.SystemClock
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingMotion
import com.project.inkling.ui.theme.InklingTheme
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** [id]가 다르면 같은 문구라도 새 토스트로 보고 시간을 처음부터 센다. */
@Immutable
data class InklingToastMessage(
    val id: Long,
    val text: String,
    val actionLabel: String? = null,
)

/**
 * 본문 위에 겹쳐 [toast]를 보여 주고, 시간이 지나면 [onDismiss]를 부른다.
 *
 * `Scaffold`의 본문에서 화면 내용 다음에 두고 [contentPadding]에 `innerPadding`을 넘긴다.
 * 표시 상태는 화면이 가진다. [onAction]과 [onDismiss]를 받으면 넘어온 토스트를 상태에서 지운다.
 * 사라지는 움직임이 나오도록 토스트가 없을 때도 null을 넘겨 늘 부른다.
 *
 * @param risenToastId 이미 올라온 토스트의 id. 같은 토스트를 여러 화면이 이어서 보여 주면 값을 함께 써서,
 * 화면을 옮길 때 다시 올라오지 않게 한다.
 */
@Composable
fun InklingToastHost(
    toast: InklingToastMessage?,
    onAction: (InklingToastMessage) -> Unit,
    onDismiss: (InklingToastMessage) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    risenToastId: MutableState<Long?> = rememberSaveable { mutableStateOf(null) },
) {
    var lastToast by remember { mutableStateOf<InklingToastMessage?>(null) }
    SideEffect { if (toast != null) lastToast = toast }
    // 토스트가 사라지면 id도 지워, 같은 id를 다시 쓰는 다음 토스트가 올라오게 한다.
    LaunchedEffect(toast == null) { if (toast == null) risenToastId.value = null }

    val shownToast = toast ?: lastToast ?: return
    // 앞 토스트를 누르던 손이 새 토스트의 동작으로 이어지지 않도록 통째로 새로 만든다.
    key(shownToast.id) {
        if (toast != null) ToastTimeoutEffect(toast = toast, onDismiss = onDismiss)
        MovingToast(
            toast = shownToast,
            isLeaving = toast == null,
            startsRisen = risenToastId.value == shownToast.id,
            onRisen = { risenToastId.value = shownToast.id },
            onLeft = { lastToast = null },
            onAction = { onAction(shownToast) },
            onDismiss = { onDismiss(shownToast) },
            contentPadding = contentPadding,
            modifier = modifier,
        )
    }
}

private enum class ToastPhase { Below, Shown, Left }

@Composable
private fun MovingToast(
    toast: InklingToastMessage,
    isLeaving: Boolean,
    startsRisen: Boolean,
    onRisen: () -> Unit,
    onLeft: () -> Unit,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    // 멈춘 그림인 Preview에서는 첫 모습이 곧 마지막 모습이다.
    val isStill = LocalInspectionMode.current
    val phase = remember {
        MutableTransitionState(if (startsRisen || isStill) ToastPhase.Shown else ToastPhase.Below)
    }
    phase.targetState = if (isLeaving) ToastPhase.Left else ToastPhase.Shown
    if (phase.currentState == ToastPhase.Left) SideEffect(onLeft)
    // 다 올라온 뒤에 알린다. 시작할 때 알리면 곧 닫힐 화면이 먼저 알려, 다음 화면에서 올라오지 않는다.
    if (phase.currentState == ToastPhase.Shown && !isLeaving) SideEffect(onRisen)

    val transition = rememberTransition(phase, label = "toast")
    val toastAlpha by transition.animateFloat(
        transitionSpec = { toastMotion(targetState) },
        label = "toastAlpha",
    ) { if (it == ToastPhase.Shown) 1f else HIDDEN_ALPHA }
    val spacing = InklingTheme.spacing
    val drop by transition.animateDp(
        transitionSpec = { toastMotion(targetState) },
        label = "toastDrop",
    ) {
        when (it) {
            ToastPhase.Below -> spacing.space16
            ToastPhase.Shown -> 0.dp
            ToastPhase.Left -> spacing.space8
        }
    }

    // 낮은 창에서 키보드까지 올라오면 자리가 모자라 글이 잘린다. 이때 상단바 위로는 겹쳐도 되게 한다.
    val layoutDirection = LocalLayoutDirection.current
    val bottomAndSides = PaddingValues(
        start = contentPadding.calculateStartPadding(layoutDirection),
        end = contentPadding.calculateEndPadding(layoutDirection),
        bottom = contentPadding.calculateBottomPadding(),
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            // 투명한 레이어는 자기 크기로 잘린다. 토스트에 걸면 그림자가 잘리므로 화면 크기에 건다.
            .graphicsLayer {
                alpha = toastAlpha
                translationY = drop.toPx()
            }
            .padding(bottomAndSides)
            .consumeWindowInsets(bottomAndSides)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .imePadding()
            .inklingContentWidth()
            .padding(horizontal = InklingTheme.spacing.space20)
            .padding(bottom = InklingTheme.spacing.space16),
        contentAlignment = Alignment.BottomCenter,
    ) {
        InklingToast(
            toast = toast,
            isLeaving = isLeaving,
            onAction = onAction,
            onDismiss = onDismiss,
        )
    }
}

private fun <T> toastMotion(target: ToastPhase): FiniteAnimationSpec<T> =
    if (target == ToastPhase.Left) {
        tween(InklingMotion.SHORT, easing = InklingMotion.exit)
    } else {
        tween(InklingMotion.MEDIUM, easing = InklingMotion.enter)
    }

@Composable
private fun InklingToast(
    toast: InklingToastMessage,
    isLeaving: Boolean,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val shape = InklingTheme.shapes.md
    val paneName = stringResource(R.string.toast_pane_title)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isLeaving) {
                    Modifier.clearAndSetSemantics {}
                } else {
                    Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                        paneTitle = paneName
                        dismiss {
                            onDismiss()
                            true
                        }
                    }
                },
            )
            .floatingSurface(colors.bg.camera, shape, InklingTheme.shadows.floating)
            .heightIn(min = ToastMinHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = toast.text,
            modifier = Modifier
                .weight(1f)
                .padding(
                    start = spacing.space16,
                    top = spacing.space12,
                    end = if (toast.actionLabel == null) spacing.space16 else 0.dp,
                    bottom = spacing.space12,
                ),
            color = colors.text.inverse,
            style = InklingTheme.typography.bodyMd.breakingAtSpaces(),
        )
        if (toast.actionLabel != null) {
            // 글자의 보이는 오른쪽 여백까지 누르는 영역에 넣는다.
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = ToastActionMinSize, minHeight = ToastActionMinSize)
                    .clip(shape)
                    .then(
                        if (isLeaving) Modifier else Modifier.darkSurfaceClick(onClick = onAction),
                    )
                    .padding(start = spacing.space12, end = spacing.space16),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = toast.actionLabel,
                    color = colors.text.inverse,
                    style = InklingTheme.typography.labelSmBold,
                )
            }
        }
    }
}

/**
 * 토스트가 떠 있는 시간. 되돌리기를 기다리는 화면이 토스트와 같은 시간을 쓰게 한다.
 *
 * 접근성 설정이 "제한 없음"이면 [Duration.INFINITE]다.
 */
@Composable
fun rememberToastDuration(hasAction: Boolean): Duration =
    toastDuration(rememberToastTimeoutMillis(hasAction))

@Composable
private fun rememberToastTimeoutMillis(hasAction: Boolean): Long {
    val accessibilityManager = LocalAccessibilityManager.current
    return remember(accessibilityManager, hasAction) {
        accessibilityManager?.calculateRecommendedTimeoutMillis(
            originalTimeoutMillis = TOAST_TIMEOUT_MILLIS,
            containsIcons = false,
            containsText = true,
            containsControls = hasAction,
        ) ?: TOAST_TIMEOUT_MILLIS
    }
}

@Composable
private fun ToastTimeoutEffect(
    toast: InklingToastMessage,
    onDismiss: (InklingToastMessage) -> Unit,
) {
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val timeoutMillis = rememberToastTimeoutMillis(hasAction = toast.actionLabel != null)
    // 화면이 회전해 다시 만들어져도 처음 정한 시각에 사라지도록 끝나는 시각을 저장한다.
    val deadlineMillis = rememberSaveable {
        toastDeadlineMillis(SystemClock.elapsedRealtime(), timeoutMillis)
    }
    LaunchedEffect(Unit) {
        delay(remainingToastMillis(deadlineMillis, SystemClock.elapsedRealtime()))
        currentOnDismiss(toast)
    }
}

/** 접근성 설정이 "제한 없음"이면 권장 시간이 [Long.MAX_VALUE]라서 더할 때 넘치지 않게 한다. */
internal fun toastDeadlineMillis(nowMillis: Long, timeoutMillis: Long): Long =
    if (timeoutMillis > Long.MAX_VALUE - nowMillis) Long.MAX_VALUE else nowMillis + timeoutMillis

internal fun toastDuration(timeoutMillis: Long): Duration =
    if (timeoutMillis == Long.MAX_VALUE) Duration.INFINITE else timeoutMillis.milliseconds

internal fun remainingToastMillis(deadlineMillis: Long, nowMillis: Long): Long =
    (deadlineMillis - nowMillis).coerceAtLeast(0L)

private const val TOAST_TIMEOUT_MILLIS = 5_000L

// 0이면 접근성 서비스가 보이지 않는 것으로 보고 토스트가 나타난 것을 알리지 않을 수 있다.
private const val HIDDEN_ALPHA = 0.01f
private val ToastMinHeight = 52.dp
private val ToastActionMinSize = 48.dp
