package com.project.inkling.ui.component

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color

/** 고르는 중인 색과 색상 코드 입력. 둘 중 하나를 바꾸면 다른 하나가 따라온다. */
@Stable
internal class ColorPickerState(
    private val hsvState: MutableState<HsvColor>,
    val codeState: TextFieldState,
) {
    val hsv: HsvColor get() = hsvState.value
    val color: Color get() = hsv.toColor()
    val isCodeValid: Boolean get() = parseHexCode(codeState.text) != null

    fun pick(picked: HsvColor) {
        hsvState.value = picked
        codeState.setTextAndPlaceCursorAtEnd(picked.toColor().toHexCode())
    }

    /** 끌어서 고른 색도 코드로 돌아오므로, 같은 색이면 색상과 채도를 다시 계산하지 않는다. */
    fun applyCode(code: CharSequence) {
        val typedColor = parseHexCode(code) ?: return
        if (typedColor != color) hsvState.value = typedColor.toHsv(fallback = hsv)
    }
}

@Composable
internal fun rememberColorPickerState(initialColor: Color): ColorPickerState {
    val hsvState = rememberSaveable(stateSaver = HsvColorSaver) {
        mutableStateOf(initialColor.toHsv())
    }
    val codeState = rememberTextFieldState(initialColor.toHexCode())
    val pickerState = remember(hsvState, codeState) { ColorPickerState(hsvState, codeState) }
    LaunchedEffect(pickerState) {
        snapshotFlow { codeState.text }.collect(pickerState::applyCode)
    }
    return pickerState
}

private val HsvColorSaver = listSaver<HsvColor, Float>(
    save = { listOf(it.hue, it.saturation, it.value) },
    restore = { (hue, saturation, value) -> HsvColor(hue, saturation, value) },
)
