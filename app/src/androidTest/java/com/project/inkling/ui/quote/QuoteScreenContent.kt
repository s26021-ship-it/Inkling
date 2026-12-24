package com.project.inkling.ui.quote

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/** 좁은 화면과 큰 글꼴(320 x 640dp, 200%)에서 그린다. */
@Composable
internal fun SmallLargeFontScreen(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2f)) {
        Box(Modifier.requiredSize(width = 320.dp, height = 640.dp)) {
            content()
        }
    }
}
