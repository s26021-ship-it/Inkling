package com.project.inkling.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import com.project.inkling.R
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.domain.CurrentTime
import kotlinx.coroutines.flow.first
import org.koin.mp.KoinPlatform

/** 이번 달 모은 문장 수 2x1 위젯. */
class QuoteCountWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val koin = KoinPlatform.getKoin()
        val counts = observeMonthQuoteCount(
            quoteRepository = koin.get<QuoteRepository>(),
            currentTime = koin.get<CurrentTime>(),
        )
        val initialCount = counts.first()
        provideContent {
            val count by counts.collectAsState(initialCount)
            QuoteCountWidgetContent(count)
        }
    }
}

class QuoteCountWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuoteCountWidget()
}

@Composable
private fun QuoteCountWidgetContent(count: Int) {
    val context = LocalContext.current
    val isLargeFont = isLargeWidgetFont(context.resources.configuration.fontScale)
    val availableHeight = LocalSize.current.height - WidgetSpacing.space8 * 2
    val logoLine = systemLineHeight(context, WidgetTypography.logoSm)
    val titleLine = systemLineHeight(context, WidgetTypography.captionMd)
    val showsLogo = !isLargeFont && availableHeight >= logoLine + titleLine
    val titleMaxLines = wholeLines(
        height = availableHeight,
        reserved = if (showsLogo) logoLine else 0.dp,
        lineHeight = titleLine,
    ).coerceIn(1, TITLE_MAX_LINES)
    // 낮은 칸에서는 숫자가 잘리지 않게 한 단계 작은 숫자 글자를 쓴다.
    val numberStyle =
        if (availableHeight >= systemLineHeight(context, WidgetTypography.numberLg)) {
            WidgetTypography.numberLg
        } else {
            WidgetTypography.numberRating
        }
    Row(
        modifier = GlanceModifier.widgetSurface(
            background = WidgetColors.surface.tint,
            onClick = openAppAction(),
            verticalPadding = WidgetSpacing.space8,
            horizontalPadding = WidgetSpacing.space12,
            cornerRadius = CountCornerRadius,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            if (showsLogo) WidgetLogo(WidgetColors.text.brand)
            WidgetText(
                text = context.getString(R.string.widget_count_title),
                style = WidgetTypography.captionMd,
                color = WidgetColors.text.secondary,
                maxLines = titleMaxLines,
            )
        }
        Spacer(GlanceModifier.width(WidgetSpacing.space8))
        WidgetText(
            text = count.toString(),
            // 워드마크와 같은 글꼴(시스템 serif, 굵은 기울임)로 쓴다.
            style = numberStyle.copy(fontStyle = FontStyle.Italic),
            fontFamily = FontFamily.Serif,
            color = WidgetColors.text.brand,
            maxLines = 1,
        )
    }
}

private const val TITLE_MAX_LINES = 2

// Glance는 Shape 대신 Dp를 받는다. 낮은 위젯이라 radius-lg 값을 쓴다.
private val CountCornerRadius = 16.dp
