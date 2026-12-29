package com.project.inkling.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.domain.QuoteFont
import com.project.inkling.ui.component.InklingDivider
import com.project.inkling.ui.component.InklingMenuRow
import com.project.inkling.ui.component.InklingToggleMenuRow
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.format.labelRes
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

@Composable
internal fun NotificationSection(content: SettingsUiState.Content, actions: SettingsActions) {
    Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8)) {
        SettingsSection(stringResource(R.string.settings_section_notification)) {
            InklingToggleMenuRow(
                icon = InklingIcons.Bell,
                label = stringResource(R.string.settings_daily_quote_notification),
                checked = content.isNotificationOn,
                onCheckedChange = { isChecked ->
                    if (content.isNotificationPermitted) {
                        actions.onNotificationToggle(isChecked)
                    } else {
                        actions.onRequestNotificationPermission()
                    }
                },
            )
            if (content.isNotificationPermitted) {
                InklingDivider()
                InklingMenuRow(
                    icon = InklingIcons.Clock,
                    label = stringResource(R.string.settings_notification_time),
                    onClick = actions.onNotificationTimeClick,
                    value = notificationTimeText(content),
                    showsForwardIcon = true,
                )
            }
        }
        if (!content.isNotificationPermitted) {
            PermissionOffNotice(onClick = actions.onOpenNotificationSettings)
        }
    }
}

@Composable
private fun notificationTimeText(content: SettingsUiState.Content): String {
    val time = content.notificationTime
    val meridiem = stringResource(
        if (time.isAfternoon) R.string.settings_time_pm else R.string.settings_time_am,
    )
    return stringResource(R.string.settings_time_value, meridiem, time.clockText())
}

@Composable
internal fun DisplaySection(quoteFont: QuoteFont, actions: SettingsActions) {
    SettingsSection(stringResource(R.string.settings_section_display)) {
        InklingMenuRow(
            icon = InklingIcons.Quote,
            label = stringResource(R.string.quote_font),
            onClick = actions.onQuoteFontClick,
            value = stringResource(quoteFont.labelRes),
            showsForwardIcon = true,
        )
    }
}

@Composable
internal fun AppInfoSection(appVersion: String, actions: SettingsActions) {
    SettingsSection(stringResource(R.string.settings_section_app)) {
        InklingMenuRow(
            icon = InklingIcons.Document,
            label = stringResource(R.string.settings_terms),
            onClick = actions.onTermsClick,
            showsForwardIcon = true,
        )
        InklingDivider()
        InklingMenuRow(
            icon = InklingIcons.Lock,
            label = stringResource(R.string.settings_privacy_policy),
            onClick = actions.onPrivacyPolicyClick,
            showsForwardIcon = true,
        )
        InklingDivider()
        InklingMenuRow(
            icon = InklingIcons.Info,
            label = stringResource(R.string.settings_app_version),
            onClick = null,
            value = appVersion,
        )
    }
}

@Composable
internal fun RecordsSection(quoteCount: Int, actions: SettingsActions) {
    SettingsSection(stringResource(R.string.settings_section_records)) {
        InklingMenuRow(
            icon = InklingIcons.Download,
            label = stringResource(R.string.settings_create_backup),
            onClick = actions.onCreateBackup,
        )
        InklingDivider()
        InklingMenuRow(
            icon = InklingIcons.Refresh,
            label = stringResource(R.string.settings_import_backup),
            onClick = actions.onImportBackup,
        )
        InklingDivider()
        InklingMenuRow(
            icon = InklingIcons.Trash,
            label = stringResource(R.string.settings_delete_records),
            onClick = { actions.onDeleteRecordsClick(quoteCount) },
            isDestructive = true,
        )
    }
}

@Composable
private fun SettingsSection(title: String, rows: @Composable ColumnScope.() -> Unit) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val shape = InklingTheme.shapes.lg
    Column(verticalArrangement = Arrangement.spacedBy(spacing.space8)) {
        Text(
            text = title,
            modifier = Modifier
                .snapToLineHeight(InklingTheme.typography.labelSm)
                .semantics { heading() },
            color = colors.text.accent,
            style = InklingTheme.typography.labelSm,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface.card, shape)
                .border(CardBorderWidth, colors.border.default, shape)
                // 테두리는 자리를 차지하지 않으므로 그 두께를 여백에 더한다.
                .padding(horizontal = spacing.space16 + CardBorderWidth, vertical = CardBorderWidth),
            content = rows,
        )
    }
}

/** 보이는 높이는 44dp다. 누르는 영역은 Compose가 배치를 바꾸지 않고 48dp로 넓힌다. */
@Composable
private fun PermissionOffNotice(onClick: () -> Unit) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val shape = InklingTheme.shapes.md
    Layout(
        contents = listOf(
            {
                Text(
                    text = stringResource(R.string.settings_permission_off),
                    modifier = Modifier.snapToLineHeight(InklingTheme.typography.captionMd),
                    color = colors.text.primary,
                    style = InklingTheme.typography.captionMd.breakingAtSpaces(),
                )
            },
            {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.space8),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings_open_notification_settings),
                        modifier = Modifier.snapToLineHeight(InklingTheme.typography.labelSmBold),
                        color = colors.text.accent,
                        style = InklingTheme.typography.labelSmBold,
                    )
                    Icon(
                        painter = painterResource(InklingIcons.Forward),
                        contentDescription = null,
                        modifier = Modifier.size(NoticeIconSize),
                        tint = colors.text.accent,
                    )
                }
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface.tint)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(spacing.space12),
    ) { (messageMeasurables, actionMeasurables), constraints ->
        val message = messageMeasurables.single()
        val actionPlaceable = actionMeasurables.single().measure(Constraints())
        val width = constraints.maxWidth
        val gap = spacing.space8.roundToPx()
        // 한 줄에 다 들어가지 않으면 "설정 열기"를 아래 줄 오른쪽에 둔다.
        val fitsOnOneLine =
            message.maxIntrinsicWidth(Constraints.Infinity) + gap + actionPlaceable.width <= width
        val messageWidth = if (fitsOnOneLine) width - gap - actionPlaceable.width else width
        val messagePlaceable = message.measure(Constraints(maxWidth = messageWidth))
        val height = if (fitsOnOneLine) {
            maxOf(messagePlaceable.height, actionPlaceable.height)
        } else {
            messagePlaceable.height + gap + actionPlaceable.height
        }
        layout(width, height) {
            if (fitsOnOneLine) {
                messagePlaceable.placeRelative(0, (height - messagePlaceable.height) / 2)
                actionPlaceable.placeRelative(
                    x = width - actionPlaceable.width,
                    y = (height - actionPlaceable.height) / 2,
                )
            } else {
                messagePlaceable.placeRelative(0, 0)
                actionPlaceable.placeRelative(
                    x = width - actionPlaceable.width,
                    y = messagePlaceable.height + gap,
                )
            }
        }
    }
}

private val CardBorderWidth = 1.dp
private val NoticeIconSize = 16.dp
