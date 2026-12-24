package com.project.inkling.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity

/** 가로로 나란히 둔 내용이 좁은 화면에 들어가지 않을 만큼 글꼴을 키운 상태. */
@Composable
internal fun isLargeFontScale(): Boolean =
    LocalDensity.current.fontScale >= LARGE_FONT_SCALE

private const val LARGE_FONT_SCALE = 1.3f
