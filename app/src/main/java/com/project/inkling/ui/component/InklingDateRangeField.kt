package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingTheme

/** 읽기 시작한 날과 다 읽은 날을 한 칸 안에 나란히 두는 묶음. 날짜는 화면이 정한 형식의 글자다. */
@Composable
fun InklingDateRangeField(
    startDate: String,
    endDate: String,
    onStartDateClick: () -> Unit,
    onEndDateClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(InklingTheme.shapes.md)
            .fieldContainer()
            .padding(FieldBorderWidth),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DateFieldCell(
            label = stringResource(R.string.date_range_start),
            date = startDate,
            onClick = onStartDateClick,
            horizontalPadding = spacing.space16,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .size(width = DateRangeDividerWidth, height = spacing.space32)
                .background(InklingTheme.colors.border.default),
        )
        DateFieldCell(
            label = stringResource(R.string.date_range_end),
            date = endDate,
            onClick = onEndDateClick,
            horizontalPadding = spacing.space16,
            modifier = Modifier.weight(1f),
        )
    }
}

private val DateRangeDividerWidth = 1.dp
