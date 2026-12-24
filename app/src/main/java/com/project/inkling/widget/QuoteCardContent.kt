package com.project.inkling.widget

import android.content.Context
import android.graphics.Paint
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.TextAlign
import androidx.glance.unit.ColorProvider
import com.project.inkling.R
import com.project.inkling.ui.format.pageText
import com.project.inkling.ui.format.quoteSourceText
import com.project.inkling.ui.theme.InklingIcons

/** @param markSize null이면 테두리, 따옴표, 밑줄을 빼고 문장에 자리를 준다. */
internal data class QuoteCardLayout(
    val markSize: Dp?,
    val showsSource: Boolean,
    val quoteMaxLines: Int,
)

/** 문장이 두 줄 이상 들어가는 가장 큰 따옴표를 고르고, 그래도 모자라면 장식을 뺀다. */
internal fun quoteCardLayout(
    height: Dp,
    isLargeFont: Boolean,
    markSize: Dp,
    headerLine: Dp,
    quoteLine: Dp,
    sourceLine: Dp,
): QuoteCardLayout {
    if (!isLargeFont) {
        // 위젯 여백과 테두리 안쪽 위아래 여백
        val frame = WidgetSpacing.space8 * 2 + WidgetSpacing.space4 + WidgetSpacing.space8
        val underline = UnderlineHeight + WidgetSpacing.space4
        listOf(markSize, SmallMarkSize).forEach { size ->
            val reserved = frame + headerLine + size * 2 + underline + sourceLine
            val lines = wholeLines(height, reserved, quoteLine)
            if (lines >= MIN_LINES) return QuoteCardLayout(size, true, lines)
        }
    }
    val padding = WidgetSpacing.space12 * 2
    val linesWithSource = wholeLines(height, padding + sourceLine, quoteLine)
    return if (linesWithSource >= MIN_LINES) {
        QuoteCardLayout(null, true, linesWithSource)
    } else {
        QuoteCardLayout(null, false, wholeLines(height, padding, quoteLine).coerceAtLeast(1))
    }
}

/**
 * 공유 카드(ShareCard)와 같은 구성의 문장 위젯.
 */
@Composable
internal fun QuoteCardContent(
    content: DailyWidgetContent,
    frameResId: Int,
    underlineResId: Int,
    markSize: Dp,
    quoteStyle: TextStyle,
    sourceStyle: TextStyle,
) {
    val context = LocalContext.current
    val colors = WidgetColors.text
    val shown = content as? DailyWidgetContent.Shown
    val size = LocalSize.current
    val layout = quoteCardLayout(
        height = size.height,
        isLargeFont = isLargeWidgetFont(context.resources.configuration.fontScale),
        markSize = markSize,
        headerLine = systemLineHeight(context, WidgetTypography.logoSm),
        quoteLine = systemLineHeight(context, quoteStyle),
        sourceLine = systemLineHeight(context, sourceStyle),
    )
    val isDecorated = layout.markSize != null
    val horizontalPadding = if (isDecorated) WidgetSpacing.space8 else WidgetSpacing.space16
    Column(
        modifier = GlanceModifier.widgetSurface(
            background = WidgetColors.card.navy.background,
            onClick = openAppAction(shown?.quoteId),
            verticalPadding = if (isDecorated) WidgetSpacing.space8 else WidgetSpacing.space12,
            horizontalPadding = horizontalPadding,
        ),
    ) {
        val frameModifier = if (isDecorated) {
            GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(frameResId))
                .padding(
                    start = WidgetSpacing.space12,
                    top = WidgetSpacing.space4,
                    end = WidgetSpacing.space12,
                    bottom = WidgetSpacing.space8,
                )
        } else {
            GlanceModifier.fillMaxSize()
        }
        val textWidth = size.width - horizontalPadding * 2 -
            if (isDecorated) WidgetSpacing.space12 * 2 else 0.dp
        Column(
            modifier = frameModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isDecorated) WidgetLogo(colors.inverse)
            Spacer(GlanceModifier.defaultWeight())
            when (content) {
                is DailyWidgetContent.Shown -> {
                    layout.markSize?.let { QuoteMark(it, isClosing = false) }
                    CenteredText(
                        text = content.text,
                        style = quoteStyle,
                        color = colors.inverse,
                        maxLines = layout.quoteMaxLines,
                        fontFamily = FontFamily.Serif,
                    )
                    layout.markSize?.let { QuoteMark(it, isClosing = true) }
                }

                DailyWidgetContent.Empty -> CenteredText(
                    text = context.getString(R.string.widget_empty),
                    style = WidgetTypography.bodySm,
                    color = colors.inverse,
                )

                DailyWidgetContent.Hidden -> Unit
            }
            Spacer(GlanceModifier.defaultWeight())
            if (shown != null && layout.showsSource) {
                if (isDecorated) {
                    Image(
                        provider = ImageProvider(underlineResId),
                        contentDescription = null,
                        modifier = GlanceModifier.width(UnderlineWidth).height(UnderlineHeight),
                        colorFilter = ColorFilter.tint(ColorProvider(colors.inverse)),
                    )
                    Spacer(GlanceModifier.height(WidgetSpacing.space4))
                }
                CenteredText(
                    text = sourceThatFits(context, shown, sourceStyle, textWidth),
                    style = sourceStyle,
                    color = colors.inverseSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

// 여는 따옴표는 왼쪽, 닫는 따옴표는 오른쪽에 두어 문장을 감싼다. 장식이라 읽어 주지 않는다.
@Composable
private fun QuoteMark(size: Dp, isClosing: Boolean) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        horizontalAlignment = if (isClosing) Alignment.End else Alignment.Start,
    ) {
        Image(
            provider = ImageProvider(
                if (isClosing) R.drawable.widget_quote_close else InklingIcons.Quote,
            ),
            contentDescription = null,
            modifier = GlanceModifier.size(size),
            colorFilter = ColorFilter.tint(ColorProvider(WidgetColors.text.inverse)),
        )
    }
}

@Composable
private fun CenteredText(
    text: String,
    style: TextStyle,
    color: Color,
    maxLines: Int = Int.MAX_VALUE,
    fontFamily: FontFamily? = null,
) {
    WidgetText(
        text = text,
        style = style,
        color = color,
        modifier = GlanceModifier.fillMaxWidth(),
        fontFamily = fontFamily,
        maxLines = maxLines,
        textAlign = TextAlign.Center,
    )
}

// 공유 카드와 같은 "저자, 『제목』 쪽"이 한 줄에 안 들어가면 책 제목만 쓴다.
private fun sourceThatFits(
    context: Context,
    content: DailyWidgetContent.Shown,
    style: TextStyle,
    width: Dp,
): String {
    val resources = context.resources
    val source = quoteSourceText(resources, content.bookTitle, content.author)
    val fullSource = content.page
        ?.let {
            resources.getString(R.string.quote_source_with_page, source, pageText(resources, it))
        }
        ?: source
    val metrics = resources.displayMetrics
    val paint = Paint().apply {
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            style.fontSize.value,
            metrics,
        )
    }
    val fits = paint.measureText(fullSource) <= width.value * metrics.density
    return if (fits) fullSource else content.bookTitle
}

internal val UnderlineWidth = 56.dp
internal val UnderlineHeight = 4.dp
private val SmallMarkSize = 16.dp
private const val MIN_LINES = 2
