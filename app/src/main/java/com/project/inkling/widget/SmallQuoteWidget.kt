package com.project.inkling.widget

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import com.project.inkling.R
import com.project.inkling.data.repository.QuoteRepository
import kotlinx.coroutines.flow.first
import org.koin.mp.KoinPlatform

/** 오늘의 문장 2x2 위젯. */
class SmallQuoteWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val contents = observeDailyWidgetContent(KoinPlatform.getKoin().get<QuoteRepository>())
        val initialContent = contents.first()
        provideContent {
            val content by contents.collectAsState(initialContent)
            QuoteCardContent(
                content = content,
                frameResId = R.drawable.widget_quote_frame,
                underlineResId = R.drawable.widget_underline,
                markSize = SmallQuoteMarkSize,
                quoteStyle = WidgetTypography.coverTitle,
                sourceStyle = WidgetTypography.captionSm,
            )
        }
    }
}

class SmallQuoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmallQuoteWidget()
}

private val SmallQuoteMarkSize = 16.dp
