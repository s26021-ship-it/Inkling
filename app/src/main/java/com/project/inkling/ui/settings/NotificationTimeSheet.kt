package com.project.inkling.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.InklingChip
import com.project.inkling.ui.component.InklingChipGroup
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingPrimaryButton
import com.project.inkling.ui.component.InklingSheet
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import java.time.LocalTime

/** 알림 시간을 고르는 시트. 확인 버튼 말고 다른 방법으로 닫으면 고른 값을 버린다. */
@Composable
internal fun NotificationTimeSheet(
    time: LocalTime,
    onTimeChange: (LocalTime) -> Unit,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    InklingSheet(
        title = stringResource(R.string.settings_notification_time),
        onDismissRequest = onDismissRequest,
        contentSpacing = InklingTheme.spacing.space16,
        // 낮은 창에서도 확인 버튼이 보이도록 스크롤은 본문이 선택 영역에만 건다.
        isContentScrollable = false,
    ) { close ->
        NotificationTimeContent(
            time = time,
            onTimeChange = onTimeChange,
            onConfirm = {
                onConfirm()
                close()
            },
        )
    }
}

@Composable
internal fun NotificationTimeContent(
    time: LocalTime,
    onTimeChange: (LocalTime) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TimeSelection(time, onTimeChange)
        }

        Spacer(Modifier.height(spacing.space24))

        InklingPrimaryButton(
            text = stringResource(R.string.settings_time_confirm),
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TimeSelection(time: LocalTime, onTimeChange: (LocalTime) -> Unit) {
    val spacing = InklingTheme.spacing
    InklingChipGroup(Modifier.heightIn(min = MinTouchHeight)) {
        InklingChip(
            text = stringResource(R.string.settings_time_am),
            selected = !time.isAfternoon,
            onClick = { onTimeChange(time.withAfternoon(false)) },
        )
        InklingChip(
            text = stringResource(R.string.settings_time_pm),
            selected = time.isAfternoon,
            onClick = { onTimeChange(time.withAfternoon(true)) },
        )
    }

    Spacer(Modifier.height(spacing.space16))

    Row(horizontalArrangement = Arrangement.spacedBy(spacing.space24)) {
        TimeStepper(
            value = stringResource(R.string.settings_time_hour, time.hour12.toString()),
            upDescription = stringResource(R.string.settings_time_hour_up),
            downDescription = stringResource(R.string.settings_time_hour_down),
            onUpClick = { onTimeChange(time.stepHour(1)) },
            onDownClick = { onTimeChange(time.stepHour(-1)) },
            modifier = Modifier.weight(1f),
        )
        TimeStepper(
            value = stringResource(R.string.settings_time_minute, time.minuteText),
            upDescription = stringResource(R.string.settings_time_minute_up),
            downDescription = stringResource(R.string.settings_time_minute_down),
            onUpClick = { onTimeChange(time.stepMinute(1)) },
            onDownClick = { onTimeChange(time.stepMinute(-1)) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TimeStepper(
    value: String,
    upDescription: String,
    downDescription: String,
    onUpClick: () -> Unit,
    onDownClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    Column(
        modifier = modifier.semantics { isTraversalGroup = true },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        InklingIconButton(InklingIcons.Up, upDescription, onUpClick)
        Box(
            modifier = Modifier
                .widthIn(min = ValueBoxMinWidth)
                .heightIn(min = MinTouchHeight)
                .background(InklingTheme.colors.surface.tint, InklingTheme.shapes.md)
                .padding(horizontal = spacing.space16, vertical = spacing.space8),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = value,
                modifier = Modifier
                    .snapToLineHeight(InklingTheme.typography.numberRating)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = InklingTheme.colors.text.primary,
                style = InklingTheme.typography.numberRating,
                maxLines = 1,
            )
        }
        InklingIconButton(InklingIcons.Down, downDescription, onDownClick)
    }
}

private val MinTouchHeight = 48.dp
private val ValueBoxMinWidth = 96.dp
