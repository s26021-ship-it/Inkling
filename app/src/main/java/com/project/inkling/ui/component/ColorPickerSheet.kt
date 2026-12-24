package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingTheme
import kotlin.math.roundToInt

/**
 * 색을 직접 고르는 시트. 고르던 색은 화면이 회전해도 남는다.
 *
 * 버튼을 누르면 [onColorConfirmed]를 부르고 시트를 닫는다. 다 닫히면 [onDismissRequest]를 부른다.
 *
 * @param guide 고른 색이 어디에 쓰이는지 알리는 안내 글.
 */
@Composable
fun ColorPickerSheet(
    initialColor: Color,
    guide: String,
    onColorConfirmed: (Color) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pickerState = rememberColorPickerState(initialColor)
    InklingSheet(
        title = stringResource(R.string.color_picker_title),
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        contentSpacing = InklingTheme.spacing.space16,
    ) { close ->
        ColorPickerContent(
            state = pickerState,
            guide = guide,
            onConfirmClick = {
                onColorConfirmed(pickerState.color)
                close()
            },
        )
    }
}

@Composable
internal fun ColorPickerContent(
    state: ColorPickerState,
    guide: String,
    onConfirmClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space16),
    ) {
        SaturationValuePanel(state)
        HueBar(state)
        InklingTextField(
            state = state.codeState,
            label = stringResource(R.string.color_picker_code),
            placeholder = COLOR_CODE_EXAMPLE,
            errorMessage = if (state.isCodeValid) {
                null
            } else {
                stringResource(R.string.color_picker_code_error)
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done,
            ),
        )
        Text(
            text = guide,
            color = InklingTheme.colors.text.secondary,
            style = InklingTheme.typography.captionMd.breakingAtSpaces(),
        )
        InklingPrimaryButton(
            text = stringResource(R.string.color_picker_confirm),
            onClick = onConfirmClick,
            modifier = Modifier.fillMaxWidth(),
            enabled = state.isCodeValid,
        )
    }
}

@Composable
private fun SaturationValuePanel(state: ColorPickerState) {
    val shape = InklingTheme.shapes.md
    val hueColor = HsvColor(state.hsv.hue, saturation = 1f, value = 1f).toColor()
    val description = stringResource(R.string.color_picker_saturation_value)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(PanelHeight)
            .semantics { contentDescription = description }
            .pickByTouch { ratio ->
                state.pick(state.hsv.copy(saturation = ratio.x, value = 1f - ratio.y))
            }
            .background(hueColor, shape)
            .background(SaturationBrush, shape)
            .background(ValueBrush, shape),
    ) {
        val handleRange = maxWidth
        ColorHandle(
            color = state.color,
            modifier = Modifier.offset {
                IntOffset(
                    x = handleStart(state.hsv.saturation, handleRange).roundToPx(),
                    y = handleStart(1f - state.hsv.value, PanelHeight).roundToPx(),
                )
            },
        )
    }
}

@Composable
private fun HueBar(state: ColorPickerState) {
    val label = stringResource(R.string.color_picker_hue)
    val hueDescription = stringResource(R.string.color_picker_hue_value, state.hsv.hue.roundToInt())
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .reportHeight(HueBarHeight)
            .height(HueBarTouchHeight)
            .semantics {
                contentDescription = label
                stateDescription = hueDescription
                progressBarRangeInfo = ProgressBarRangeInfo(state.hsv.hue, 0f..FULL_HUE)
                setProgress { target ->
                    state.pick(state.hsv.copy(hue = target.coerceIn(0f, FULL_HUE)))
                    true
                }
            }
            .pickByTouch { ratio -> state.pick(state.hsv.copy(hue = ratio.x * FULL_HUE)) },
        contentAlignment = Alignment.CenterStart,
    ) {
        val handleRange = maxWidth
        Box(
            Modifier
                .fillMaxWidth()
                .height(HueBarHeight)
                .background(HueBrush, InklingTheme.shapes.full),
        )
        ColorHandle(
            color = state.color,
            modifier = Modifier.offset {
                IntOffset(
                    x = handleStart(state.hsv.hue / FULL_HUE, handleRange).roundToPx(),
                    y = 0,
                )
            },
        )
    }
}

@Composable
private fun ColorHandle(color: Color, modifier: Modifier = Modifier) {
    val colors = InklingTheme.colors
    val shadowColor = colors.bg.camera.copy(alpha = HANDLE_SHADOW_ALPHA)
    Box(
        modifier
            .size(HandleSize)
            .dropShadow(
                shape = CircleShape,
                shadow = Shadow(
                    radius = HandleShadowRadius,
                    color = shadowColor,
                    offset = DpOffset(x = 0.dp, y = HandleShadowOffsetY),
                ),
            )
            .background(color, CircleShape)
            .border(HandleBorderWidth, colors.surface.card, CircleShape),
    )
}

/** 손잡이의 중심을 비율대로 두되, 양 끝에서는 손잡이가 영역을 벗어나지 않게 멈춘다. */
internal fun handleStart(ratio: Float, length: Dp): Dp =
    (length * ratio - HandleSize / 2).coerceIn(0.dp, length - HandleSize)

/** 누른 자리와 민 자리를 0~1 비율로 알린다. 처음부터 소비해 시트와 본문이 함께 끌리지 않게 한다. */
private fun Modifier.pickByTouch(onPick: (Offset) -> Unit): Modifier = pointerInput(Unit) {
    fun pickAt(position: Offset) = onPick(
        Offset(
            x = (position.x / size.width).coerceIn(0f, 1f),
            y = (position.y / size.height).coerceIn(0f, 1f),
        ),
    )
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        pickAt(down.position)
        drag(down.id) { change ->
            change.consume()
            pickAt(change.position)
        }
    }
}

private const val COLOR_CODE_EXAMPLE = "#3D4F78"
private const val HANDLE_SHADOW_ALPHA = 0.3f
private val PanelHeight = 160.dp
private val HueBarHeight = 24.dp
private val HueBarTouchHeight = 48.dp
private val HandleSize = 24.dp
private val HandleBorderWidth = 3.dp

// Figma에서 이 손잡이에만 쓰는 그림자라 InklingShadows에 두지 않는다.
private val HandleShadowRadius = 4.dp
private val HandleShadowOffsetY = 1.dp

private val SaturationBrush =
    Brush.horizontalGradient(listOf(Color.White, Color.White.copy(alpha = 0f)))
private val ValueBrush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0f), Color.Black))
private val HueBrush = Brush.horizontalGradient(
    0f to Color.Red,
    0.17f to Color.Yellow,
    0.33f to Color.Green,
    0.5f to Color.Cyan,
    0.67f to Color.Blue,
    0.83f to Color.Magenta,
    1f to Color.Red,
)
