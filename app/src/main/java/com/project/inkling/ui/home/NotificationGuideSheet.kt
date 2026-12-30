package com.project.inkling.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.inkling.R
import com.project.inkling.ui.component.ButtonPair
import com.project.inkling.ui.component.ButtonPairStyle
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingSheet
import com.project.inkling.ui.component.LargeFontSheetPreview
import com.project.inkling.ui.component.PrimaryActionButton
import com.project.inkling.ui.component.SecondaryActionButton
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.permission.NotificationPermission
import com.project.inkling.ui.permission.rememberNotificationPermission
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 첫 문장을 저장한 화면 위에 한 번 띄우는 알림 안내. 언제 띄울지는 부르는 화면이 정한다.
 *
 * 닫히고 설정 저장이 끝나면 [onClosed]를 한 번 부른다.
 */
@Composable
fun NotificationGuideRoute(
    onClosed: () -> Unit,
    viewModel: NotificationGuideViewModel = koinViewModel(),
    permission: NotificationPermission? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnClosed by rememberUpdatedState(onClosed)
    LaunchedEffect(uiState.isFinished) {
        if (uiState.isFinished) {
            viewModel.onFinishHandled()
            currentOnClosed()
        }
    }
    // 권한을 허용하든 거절하든 답을 받은 뒤에 닫는다.
    var closeAfterRequest by remember { mutableStateOf<(() -> Unit)?>(null) }
    val devicePermission = rememberNotificationPermission(
        onResult = { isGranted ->
            viewModel.onPermissionAnswered(isGranted)
            closeAfterRequest?.invoke() ?: viewModel.onSheetDismissed()
        },
    )
    val notificationPermission = permission ?: devicePermission
    NotificationGuideSheet(
        notificationTime = uiState.notificationTime,
        onAcceptClick = { close ->
            if (notificationPermission.isGranted) {
                viewModel.onPermissionAnswered(isGranted = true)
                close()
            } else {
                closeAfterRequest = close
                notificationPermission.request()
            }
        },
        onDismissRequest = viewModel::onSheetDismissed,
    )
}

@Composable
fun NotificationGuideSheet(
    notificationTime: LocalTime,
    onAcceptClick: (close: () -> Unit) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InklingSheet(
        title = stringResource(R.string.notification_guide_title),
        onDismissRequest = onDismissRequest,
        modifier = modifier,
    ) { close ->
        NotificationGuideContent(
            notificationTime = notificationTime,
            onLaterClick = close,
            onAcceptClick = { onAcceptClick(close) },
        )
    }
}

@Composable
internal fun NotificationGuideContent(
    notificationTime: LocalTime,
    onLaterClick: () -> Unit,
    onAcceptClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val typography = InklingTheme.typography
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.space12),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.space16),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(BellBackgroundSize)
                    .background(colors.surface.tint, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(InklingIcons.Bell),
                    contentDescription = null,
                    modifier = Modifier.size(BellIconSize),
                    tint = colors.text.accent,
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(spacing.space8),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.notification_guide_question),
                    color = colors.text.primary,
                    style = typography.labelLg.breakingAtSpaces(),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(
                        R.string.notification_guide_description,
                        notificationTimeText(notificationTime),
                    ),
                    color = colors.text.secondary,
                    style = typography.bodyMd.breakingAtSpaces(),
                    textAlign = TextAlign.Center,
                )
            }
        }
        ButtonPair(
            style = ButtonPairStyle.EqualWidth,
            start = {
                SecondaryActionButton(
                    InklingButtonAction(
                        text = stringResource(R.string.notification_guide_later),
                        onClick = onLaterClick,
                    ),
                )
            },
            end = {
                PrimaryActionButton(
                    InklingButtonAction(
                        text = stringResource(R.string.notification_guide_accept),
                        onClick = onAcceptClick,
                    ),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = spacing.space8),
        )
    }
}

/** "오전 8:00" */
internal fun notificationTimeText(time: LocalTime): String = NotificationTimeFormatter.format(time)

private val NotificationTimeFormatter = DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN)
private val BellBackgroundSize = 72.dp
private val BellIconSize = 32.dp

/** 시트는 별도 창에서 숨은 상태로 시작해 멈춘 Preview에 나오지 않아 본문만 그린다. */
@Preview(name = "66-2954 알림 받기 안내", widthDp = 390, showBackground = true)
@LargeFontSheetPreview
@Composable
private fun NotificationGuideContentPreview() {
    InklingTheme {
        NotificationGuideContent(
            notificationTime = LocalTime.of(8, 0),
            onLaterClick = {},
            onAcceptClick = {},
            modifier = Modifier.padding(horizontal = InklingTheme.spacing.space20),
        )
    }
}
