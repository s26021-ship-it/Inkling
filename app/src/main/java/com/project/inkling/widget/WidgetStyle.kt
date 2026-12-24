package com.project.inkling.widget

import android.content.Context
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontFamily
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.project.inkling.MainActivity
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingColors
import com.project.inkling.ui.theme.InklingSpacing
import com.project.inkling.ui.theme.InklingTypography

/** 위젯을 눌러 앱을 열 때 넘기는 문장 id. 문장 본문은 넘기지 않는다. 받는 쪽에서 있는 id인지 확인한다. */
const val EXTRA_QUOTE_ID = "com.project.inkling.extra.QUOTE_ID"

internal val WidgetColors = InklingColors()
internal val WidgetTypography = InklingTypography()
internal val WidgetSpacing = InklingSpacing()

// Glance는 Shape 대신 Dp를 받는다. Figma의 radius-xl 값이다.
private val WidgetCornerRadius = 24.dp

internal fun openAppAction(quoteId: String? = null): Action =
    if (quoteId == null) {
        actionStartActivity<MainActivity>()
    } else {
        actionStartActivity<MainActivity>(
            actionParametersOf(ActionParameters.Key<String>(EXTRA_QUOTE_ID) to quoteId),
        )
    }

internal fun GlanceModifier.widgetSurface(
    background: Color,
    onClick: Action,
    verticalPadding: Dp = WidgetSpacing.space16,
    horizontalPadding: Dp = WidgetSpacing.space16,
    cornerRadius: Dp = WidgetCornerRadius,
): GlanceModifier =
    fillMaxSize()
        .appWidgetBackground()
        .background(ColorProvider(background))
        .cornerRadius(cornerRadius)
        .clickable(onClick)
        .padding(horizontal = horizontalPadding, vertical = verticalPadding)

// 큰 글꼴에서는 장식을 빼고 문장과 숫자에 자리를 준다.
internal fun isLargeWidgetFont(fontScale: Float): Boolean = fontScale >= LARGE_FONT_SCALE

/** [reserved]를 뺀 높이에 온전히 들어가는 줄 수. */
internal fun wholeLines(height: Dp, reserved: Dp, lineHeight: Dp): Int =
    ((height - reserved) / lineHeight).toInt().coerceAtLeast(0)

// Glance는 줄 높이를 정할 수 없어 시스템 글꼴의 줄 높이를 어림한다.
// Android 14부터 sp가 비선형으로 커지므로 배율을 곱하지 않고 시스템 변환을 쓴다.
internal fun systemLineHeight(context: Context, style: ComposeTextStyle): Dp {
    val metrics = context.resources.displayMetrics
    val textSizePx = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP,
        style.fontSize.value,
        metrics,
    )
    return (textSizePx / metrics.density * LINE_HEIGHT_RATIO).dp
}

// 위젯은 앱 글꼴을 쓸 수 없어 글자 크기, 굵기, 색만 토큰을 따르고 글꼴은 시스템의 것을 쓴다.
@Composable
internal fun WidgetText(
    text: String,
    style: ComposeTextStyle,
    color: Color,
    modifier: GlanceModifier = GlanceModifier,
    fontFamily: FontFamily? = null,
    maxLines: Int = Int.MAX_VALUE,
    textAlign: TextAlign? = null,
) {
    val weight = style.fontWeight?.weight ?: REGULAR_WEIGHT
    Text(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = ColorProvider(color),
            fontSize = style.fontSize,
            fontWeight = when {
                weight >= BOLD_WEIGHT -> FontWeight.Bold
                weight >= MEDIUM_WEIGHT -> FontWeight.Medium
                else -> FontWeight.Normal
            },
            fontStyle = if (style.fontStyle == androidx.compose.ui.text.font.FontStyle.Italic) {
                FontStyle.Italic
            } else {
                FontStyle.Normal
            },
            fontFamily = fontFamily,
            textAlign = textAlign,
        ),
        maxLines = maxLines,
    )
}

@Composable
internal fun WidgetLogo(color: Color) {
    WidgetText(
        text = androidx.glance.LocalContext.current.getString(R.string.app_name),
        style = WidgetTypography.logoSm,
        color = color,
        fontFamily = FontFamily.Serif,
        maxLines = 1,
    )
}

private const val REGULAR_WEIGHT = 400
private const val MEDIUM_WEIGHT = 500
private const val BOLD_WEIGHT = 700
private const val LARGE_FONT_SCALE = 1.3f
private const val LINE_HEIGHT_RATIO = 1.45f
