package com.project.inkling.ui.component

import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTestConfig

/** 기기의 애니메이션 배율과 상관없이 [scale]로 움직이게 한다. */
internal fun motionTestConfig(scale: Float) = ComposeUiTestConfig(
    effectContext = object : MotionDurationScale {
        override val scaleFactor = scale
    },
)
