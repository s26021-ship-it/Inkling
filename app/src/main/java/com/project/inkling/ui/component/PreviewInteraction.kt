package com.project.inkling.ui.component

import androidx.compose.foundation.interaction.Interaction
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 눌림과 포커스 모양을 Preview에 멈춘 그림으로 보여 주기 위한 값. 앱 화면에서는 넣지 않는다.
 *
 * 컴포넌트는 interactionSource를 밖으로 열지 않으므로 이 값으로만 상태를 정한다.
 */
internal val LocalPreviewInteraction = staticCompositionLocalOf<Interaction?> { null }
