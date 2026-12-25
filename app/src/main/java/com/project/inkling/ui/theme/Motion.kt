package com.project.inkling.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing

/** 움직임의 시간(ms)과 이징. Compose가 기기의 애니메이션 배율을 적용하므로 여기서 따로 다루지 않는다. */
object InklingMotion {
    /** 누름, 교체되는 내용의 사라짐 */
    const val PRESS = 100

    /** 토글, 색 변화, 사라짐 */
    const val SHORT = 150

    /** 나타남, 펼침, 내용 교체 */
    const val MEDIUM = 220

    /** 밑줄 긋기 전용 */
    const val LONG = 400

    /** 화면 안 이동 */
    val standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** 나타남 */
    val enter: Easing = CubicBezierEasing(0f, 0f, 0f, 1f)

    /** 사라짐 */
    val exit: Easing = CubicBezierEasing(0.3f, 0f, 1f, 1f)
}
