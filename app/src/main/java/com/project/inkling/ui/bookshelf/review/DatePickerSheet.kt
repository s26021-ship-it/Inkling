package com.project.inkling.ui.bookshelf.review

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.bookshelf.detail.rememberSheetChoice
import com.project.inkling.ui.component.InklingButtonSize
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingSecondaryButton
import com.project.inkling.ui.component.InklingSheet
import com.project.inkling.ui.component.LargeFontSheetPreview
import com.project.inkling.ui.format.dateText
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import java.time.LocalDate
import java.time.YearMonth

// 날짜 지우기(null)도 고른 것으로 친다.
private data class DateChoice(val date: LocalDate?)

/** 날짜를 고르는 시트. 날짜를 누르면 바로 고르고 닫는다. */
@Composable
internal fun DatePickerSheet(
    target: DateTarget,
    startDate: LocalDate?,
    endDate: LocalDate?,
    today: LocalDate,
    onDateSelected: (LocalDate?) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val choice = rememberSheetChoice<DateChoice>()
    InklingSheet(
        title = stringResource(
            if (target == DateTarget.START) R.string.date_range_start else R.string.date_range_end,
        ),
        onDismissRequest = onDismissRequest,
    ) { close ->
        DatePickerContent(
            target = target,
            startDate = startDate,
            endDate = endDate,
            today = today,
            onDateSelected = { date ->
                if (choice.choose(DateChoice(date))) {
                    onDateSelected(date)
                    close()
                }
            },
            modifier = choice.tracker,
        )
    }
}

@Composable
internal fun DatePickerContent(
    target: DateTarget,
    startDate: LocalDate?,
    endDate: LocalDate?,
    today: LocalDate,
    onDateSelected: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedDate = if (target == DateTarget.START) startDate else endDate
    // 고른 날짜가 없으면 다른 쪽 날짜의 달, 그것도 없으면 이번 달에서 시작한다.
    var monthIndex by rememberSaveable {
        val initial = selectedDate ?: startDate ?: endDate ?: today
        mutableIntStateOf(initial.year * MONTHS_IN_YEAR + initial.monthValue - 1)
    }
    val month = YearMonth.of(
        Math.floorDiv(monthIndex, MONTHS_IN_YEAR),
        Math.floorMod(monthIndex, MONTHS_IN_YEAR) + 1,
    )
    val spacing = InklingTheme.spacing
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.space12),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Stepper(
                label = stringResource(R.string.bookshelf_date_year, month.year.toString()),
                previousDescription = stringResource(R.string.bookshelf_date_previous_year),
                nextDescription = stringResource(R.string.bookshelf_date_next_year),
                onPrevious = { monthIndex -= MONTHS_IN_YEAR },
                onNext = { monthIndex += MONTHS_IN_YEAR },
            )
            Stepper(
                label = stringResource(R.string.bookshelf_date_month, month.monthValue.toString()),
                previousDescription = stringResource(R.string.bookshelf_date_previous_month),
                nextDescription = stringResource(R.string.bookshelf_date_next_month),
                onPrevious = { monthIndex -= 1 },
                onNext = { monthIndex += 1 },
            )
        }
        // 좁은 화면에서도 날짜 칸이 넓도록 시트 여백 안쪽까지 넓힌다.
        Column(Modifier.bleedHorizontally(spacing.space16)) {
            Row {
                stringArrayResource(R.array.bookshelf_weekdays).forEach { weekday ->
                    Text(
                        text = weekday,
                        // 날짜의 설명에 요일 대신 날짜를 읽으므로 요일 줄은 읽지 않는다.
                        modifier = Modifier
                            .weight(1f)
                            .clearAndSetSemantics {},
                        color = InklingTheme.colors.text.secondary,
                        style = InklingTheme.typography.captionMd,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            calendarCells(month).chunked(DAYS_IN_ROW).forEach { week ->
                Row {
                    week.forEach { date ->
                        if (date == null) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = DayCellHeight),
                            )
                        } else {
                            DayCell(
                                date = date,
                                isSelected = date == selectedDate,
                                isToday = date == today,
                                isEnabled = isSelectableDate(date, target, startDate, endDate),
                                onClick = { onDateSelected(date) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        InklingSecondaryButton(
            text = stringResource(R.string.bookshelf_date_clear),
            onClick = { onDateSelected(null) },
            modifier = Modifier.fillMaxWidth(),
            size = InklingButtonSize.Medium,
            enabled = selectedDate != null,
        )
    }
}

@Composable
private fun Stepper(
    label: String,
    previousDescription: String,
    nextDescription: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        InklingIconButton(InklingIcons.Back, previousDescription, onPrevious)
        Text(
            text = label,
            modifier = Modifier.semantics { heading() },
            color = InklingTheme.colors.text.primary,
            style = InklingTheme.typography.labelLg,
        )
        InklingIconButton(InklingIcons.Forward, nextDescription, onNext)
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    isEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val description = if (isToday) {
        stringResource(R.string.bookshelf_date_today_suffix, dateText(date))
    } else {
        dateText(date)
    }
    Box(
        modifier = modifier
            .heightIn(min = DayCellHeight)
            .selectable(
                selected = isSelected,
                enabled = isEnabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = description
                selected = isSelected
                if (!isEnabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(DayCircleSize)
                .then(
                    when {
                        isSelected -> Modifier.background(colors.action.primary, CircleShape)
                        isToday -> Modifier.border(TodayBorderWidth, colors.border.control, CircleShape)
                        else -> Modifier
                    },
                ),
        )
        Text(
            text = date.dayOfMonth.toString(),
            modifier = Modifier.clearAndSetSemantics {},
            color = when {
                isSelected -> colors.text.inverse
                isEnabled -> colors.text.primary
                // 고를 수 없는 날짜는 옅게 둔다.
                else -> colors.text.disabled
            },
            style = if (isSelected) {
                InklingTheme.typography.labelMd
            } else {
                InklingTheme.typography.bodyMd
            },
            maxLines = 1,
        )
    }
}

/** 부모의 좌우 여백 [amount]만큼 양쪽으로 넓게 그린다. */
private fun Modifier.bleedHorizontally(amount: Dp): Modifier = layout { measurable, constraints ->
    val extra = amount.roundToPx()
    val width = constraints.maxWidth + extra * 2
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) {
        placeable.place(-extra, 0)
    }
}

private const val MONTHS_IN_YEAR = 12
private const val DAYS_IN_ROW = 7
private val DayCellHeight = 48.dp
private val DayCircleSize = 40.dp
private val TodayBorderWidth = 1.dp

@Preview(widthDp = 390)
@LargeFontSheetPreview
@Composable
private fun DatePickerContentPreview() {
    InklingTheme {
        DatePickerContent(
            target = DateTarget.END,
            startDate = LocalDate.of(2026, 11, 2),
            endDate = LocalDate.of(2026, 11, 20),
            today = LocalDate.of(2026, 11, 24),
            onDateSelected = {},
            // 시트의 좌우 여백과 같게 두어야 7칸이 잘리지 않는다.
            modifier = Modifier.padding(horizontal = InklingTheme.spacing.space20),
        )
    }
}
