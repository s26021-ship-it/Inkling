package com.project.inkling.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import java.time.LocalDate

/** ReadingSummary에 넣는 읽은 기간. 일수는 domain의 `readingDays`로 구한다. */
@Composable
fun readingPeriodText(startDate: LocalDate?, endDate: LocalDate?): String {
    val start = startDate?.let(PeriodDateFormatter::format)
    val end = endDate?.let(PeriodDateFormatter::format)
    return when {
        start != null && end != null -> stringResource(R.string.reading_period_range, start, end)
        start != null -> stringResource(R.string.reading_period_from, start)
        end != null -> stringResource(R.string.reading_period_until, end)
        else -> stringResource(R.string.reading_period_none)
    }
}

private val PeriodDateFormatter = koreanDateFormatter("yyyy.M.d")
