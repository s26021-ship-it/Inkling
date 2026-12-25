package com.project.inkling.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import com.project.inkling.ui.theme.InklingMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 눌린 정도(0~1). 그릴 때만 읽는다.
 *
 * 스크롤 안에서 짧게 누르면 누름과 뗌이 한꺼번에 와서 눌린 모습이 보이지 않는다. 그래서 손을 떼도
 * 누르는 움직임을 끝까지 보여 준 뒤 되돌린다.
 */
@Composable
internal fun rememberPressProgress(interactionSource: InteractionSource): State<Float> {
    val progress = remember(interactionSource) { Animatable(0f) }
    LaunchedEffect(interactionSource) {
        var pressing: Job? = null
        var returning: Job? = null
        suspend fun returnToRest() =
            progress.animateTo(0f, tween(InklingMotion.SHORT, easing = InklingMotion.standard))

        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    returning?.cancel()
                    pressing = launch {
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(InklingMotion.PRESS, easing = InklingMotion.enter),
                        )
                    }
                }

                is PressInteraction.Release -> {
                    val startedPress = pressing
                    returning = launch {
                        startedPress?.join()
                        returnToRest()
                    }
                }

                is PressInteraction.Cancel -> returning = launch { returnToRest() }
            }
        }
    }
    return progress.asState()
}
