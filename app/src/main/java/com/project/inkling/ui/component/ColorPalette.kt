package com.project.inkling.ui.component

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingCardColor
import com.project.inkling.ui.theme.InklingCardColors
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import com.project.inkling.ui.theme.inklingCoverColorOf

/**
 * 표지 색과 카드 배경을 고르는 색 11개와 "직접".
 *
 * [selectedColor]가 null이면 아무것도 고르지 않은 상태이고, 목록에 없는 색이면 "직접"이 그 색으로 선택된다.
 * "직접"을 누르면 [onCustomClick]을 부르므로 화면이 [ColorPickerSheet]를 연다.
 */
@Composable
fun ColorPalette(
    selectedColor: Color?,
    onColorSelected: (Color) -> Unit,
    onCustomClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val swatches = paletteSwatches(InklingTheme.colors.card)
    val customColor = selectedColor?.takeIf { color -> swatches.none { it.background == color } }
    val nameWidth = with(LocalDensity.current) {
        InklingTheme.typography.captionSm.fontSize.toDp() * LONGEST_NAME_LENGTH
    }
    val isLargeFont = isLargeFontScale()
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = if (isLargeFont) {
            LargeFontColumns.firstOrNull { nameWidth * it <= maxWidth } ?: LargeFontColumns.last()
        } else {
            DEFAULT_COLUMNS
        }
        val cellWidth = minOf(maxOf(SwatchCellWidth, nameWidth), maxWidth / columns)
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space12),
        ) {
            (0..swatches.size).chunked(columns).forEach { rowIndices ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    rowIndices.forEach { index ->
                        val swatch = swatches.getOrNull(index)
                        if (swatch == null) {
                            CustomSwatch(
                                color = customColor,
                                onClick = onCustomClick,
                                modifier = Modifier.width(cellWidth),
                            )
                        } else {
                            PaletteSwatch(
                                swatch = swatch,
                                selected = swatch.background == selectedColor,
                                onClick = { onColorSelected(swatch.background) },
                                modifier = Modifier.width(cellWidth),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaletteSwatch(
    swatch: Swatch,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SwatchCell(
        name = stringResource(swatch.nameRes),
        selected = selected,
        onClick = onClick,
        modifier = modifier,
    ) {
        SwatchCircle(
            background = swatch.background,
            hasBorder = swatch.hasBorder,
            checkColor = swatch.content.takeIf { selected },
        )
    }
}

@Composable
private fun CustomSwatch(color: Color?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = InklingTheme.colors
    SwatchCell(
        name = stringResource(R.string.color_custom),
        selected = color != null,
        onClick = onClick,
        modifier = modifier,
    ) {
        if (color == null) {
            Box(
                modifier = Modifier
                    .size(SwatchCircleSize)
                    .background(colors.surface.card, CircleShape)
                    .dashedBorder(
                        color = colors.border.control,
                        cornerRadius = SwatchCircleSize / 2,
                        dashLength = SwatchDashLength,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(InklingIcons.Plus),
                    contentDescription = null,
                    modifier = Modifier.size(SwatchIconSize),
                    tint = colors.text.secondary,
                )
            }
        } else {
            val coverColor = inklingCoverColorOf(color)
            SwatchCircle(
                background = color,
                hasBorder = coverColor.hasBorder,
                checkColor = coverColor.content,
            )
        }
    }
}

@Composable
private fun SwatchCell(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    circle: @Composable () -> Unit,
) {
    val colors = InklingTheme.colors
    Column(
        modifier = modifier.selectable(
            selected = selected,
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(bounded = false, radius = SwatchRippleRadius),
            role = Role.RadioButton,
            onClick = onClick,
        ),
        verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(SwatchRingSize)
                .then(
                    if (selected) {
                        Modifier.border(SwatchRingWidth, colors.border.strong, CircleShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            circle()
        }
        val nameStyle = InklingTheme.typography.captionSm
        // 폭 320에서는 칸이 "아이보리"보다 1dp쯤 좁다. 줄을 바꾸지 않고 옆 여백으로 넘긴다.
        Text(
            text = name,
            modifier = Modifier
                .snapToLineHeight(nameStyle)
                .wrapContentWidth(unbounded = true),
            color = if (selected) colors.text.primary else colors.text.secondary,
            style = nameStyle,
            softWrap = false,
            maxLines = 1,
        )
    }
}

@Composable
private fun SwatchCircle(background: Color, hasBorder: Boolean, checkColor: Color?) {
    Box(
        modifier = Modifier
            .size(SwatchCircleSize)
            .background(background, CircleShape)
            .then(
                if (hasBorder) {
                    Modifier.border(
                        SwatchBorderWidth,
                        InklingTheme.colors.border.default,
                        CircleShape,
                    )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checkColor != null) {
            Icon(
                painter = painterResource(InklingIcons.Check),
                contentDescription = null,
                modifier = Modifier.size(SwatchIconSize),
                tint = checkColor,
            )
        }
    }
}

@Immutable
private data class Swatch(
    @param:StringRes val nameRes: Int,
    val background: Color,
    val content: Color,
    val hasBorder: Boolean = false,
) {
    constructor(@StringRes nameRes: Int, color: InklingCardColor, hasBorder: Boolean = false) :
        this(nameRes, color.background, color.content, hasBorder)
}

private fun paletteSwatches(colors: InklingCardColors): List<Swatch> = listOf(
    Swatch(R.string.color_navy, colors.navy),
    Swatch(R.string.color_blue, colors.blue),
    Swatch(R.string.color_blue_gray, colors.blueGray),
    Swatch(R.string.color_mist, colors.mist, hasBorder = true),
    Swatch(R.string.color_white, colors.white, hasBorder = true),
    Swatch(R.string.color_paper, colors.paper, hasBorder = true),
    Swatch(R.string.color_ivory, colors.ivory, hasBorder = true),
    Swatch(R.string.color_tan, colors.tan),
    Swatch(R.string.color_green, colors.green),
    Swatch(R.string.color_red, colors.red),
    Swatch(R.string.color_night, colors.night),
)

private const val DEFAULT_COLUMNS = 6

// "아이보리". 한글은 글자 폭이 글자 크기와 거의 같다.
private const val LONGEST_NAME_LENGTH = 4

// 12칸이 빈칸 없이 나뉘는 열 수
private val LargeFontColumns = listOf(4, 3, 2)
private val SwatchCellWidth = 48.dp

private val SwatchRingSize = 36.dp
private val SwatchRingWidth = 2.dp
private val SwatchCircleSize = 28.dp
private val SwatchBorderWidth = 1.dp
private val SwatchIconSize = 20.dp
private val SwatchDashLength = 3.dp
private val SwatchRippleRadius = 24.dp
